package com.mokhalad.miratvlauncher.streaming

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.mokhalad.miratvlauncher.R

class ReceiveStreamActivity : AppCompatActivity() {
    private lateinit var info: TextView
    private lateinit var title: TextView
    private lateinit var artwork: PlayerView
    private lateinit var player: ExoPlayer
    private lateinit var root: FrameLayout
    private lateinit var header: LinearLayout
    private lateinit var controls: LinearLayout
    private lateinit var bottom: LinearLayout
    private lateinit var timeline: LinearLayout
    private lateinit var seekBar: SeekBar
    private lateinit var elapsed: TextView
    private lateinit var duration: TextView
    private lateinit var playButton: ImageButton
    private lateinit var fullScreenButton: ImageButton
    private var listener: NsdManager.RegistrationListener? = null
    private var nsd: NsdManager? = null
    private var server: ReceiverServer? = null
    private var showing = false
    private var ar = false
    private var address = ""
    private var mediaLoaded = false
    private var fullScreen = false
    private var rememberedFocus: View? = null
    private var wakeKey: Pair<Int, Long>? = null
    private var wakingTouch = false
    private var dragging = false
    private var retryTask: Runnable? = null
    private var lastProgress = 0L
    private val retries = ReceiverRetryBudget()
    private val overlay = ReceiverOverlayPolicy()
    private val handler = Handler(Looper.getMainLooper())
    private val hideAction = Runnable {
        if (overlay.hideIfPlaying()) applyOverlayVisibility()
    }

    private val tick = object : Runnable {
        override fun run() {
            if (!showing) return
            if (mediaLoaded && player.isPlaying) {
                val position = player.currentPosition.coerceAtLeast(0L)
                retries.recordProgress(position, lastProgress)
                lastProgress = position
            }
            if (overlay.visible) updateTimeline()
            handler.postDelayed(this, 500L)
        }
    }

    private fun tr(a: String, e: String) = if (ar) a else e
    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
    private val preferences get() = getSharedPreferences("mira_receiver_display", MODE_PRIVATE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ar = resources.configuration.locales[0].language == "ar"
        fullScreen = preferences.getBoolean("fullscreen", false)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // In boxed mode respect system bars, including gesture and three-button navigation.
        WindowCompat.setDecorFitsSystemWindows(window, true)
        // Keep LAN media reads alive through intermittent Wi-Fi stalls.
        val sourceFactory = DefaultMediaSourceFactory(this).setDataSourceFactory(
            DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(15000)
                .setReadTimeoutMs(30000)
                .setAllowCrossProtocolRedirects(false)
        )
        player = ExoPlayer.Builder(this).setMediaSourceFactory(sourceFactory).build()
        root = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(12, 19, 35))
            layoutDirection = if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            isFocusableInTouchMode = true
            descendantFocusability = android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS
        }
        setContentView(root)
        artwork = PlayerView(this).apply {
            player = this@ReceiveStreamActivity.player
            useController = false
            isFocusable = false
            isFocusableInTouchMode = false
            descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
            setBackgroundColor(Color.BLACK)
        }
        root.addView(artwork, FrameLayout.LayoutParams(-1, -1))

        header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(0xBC0C1323.toInt())
        }
        root.addView(header, FrameLayout.LayoutParams(-1, -2, Gravity.TOP))
        fun label(size: Float) = TextView(this).apply {
            textSize = size
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            maxLines = 2
            header.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
        label(23f).text = tr("MIRA — استقبال البث", "MIRA — Receive stream")
        info = label(17f)
        title = label(18f)

        bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xBC0C1323.toInt())
        }
        root.addView(bottom, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
        addTimeline()
        controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        bottom.addView(controls, LinearLayout.LayoutParams(-1, -2))
        playButton = button(R.drawable.ic_receiver_play, tr("تشغيل", "Play")) {
            if (player.playWhenReady) player.pause() else player.play()
        }
        button(R.drawable.ic_receiver_back, tr("رجوع 10 ثوانٍ", "Back 10 seconds")) { handle("back") }
        button(R.drawable.ic_receiver_forward, tr("تقديم 10 ثوانٍ", "Forward 10 seconds")) { handle("forward") }
        button(R.drawable.ic_receiver_stop, tr("إيقاف", "Stop")) { handle("stop") }
        fullScreenButton = button(R.drawable.ic_receiver_fullscreen, tr("ملء الشاشة", "Full screen")) {
            fullScreen = !fullScreen
            preferences.edit().putBoolean("fullscreen", fullScreen).apply()
            updateVideoBounds()
            updateIcons()
        }
        button(R.drawable.ic_receiver_exit, tr("خروج", "Exit")) { finish() }.requestFocus()
        header.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateVideoBounds() }
        bottom.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> updateVideoBounds() }
        updateIcons()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncControls()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                updateIcons()
            }

            override fun onPlayerError(error: PlaybackException) {
                if (isRetryableTransportError(error) && recoverPlayback(false)) return
                android.util.Log.w("MiraReceiver", "Stream playback failed: " + error.errorCodeName, error)
                clearPlayback()
                title.text = tr("تعذر تشغيل الملف: ", "Unable to play media: ") + error.errorCodeName
            }

            override fun onPlaybackStateChanged(state: Int) {
                updateTimeline()
                if (state == Player.STATE_READY && retryTask == null) {
                    if (mediaLoaded) showStreamingStatus()
                }
                if (state == Player.STATE_ENDED && mediaLoaded) {
                    if (isPrematureEnd(player.currentPosition, player.duration) && recoverPlayback(true)) return
                    clearPlayback()
                    title.text = tr("انتهى تشغيل الملف.", "Playback ended.")
                }
            }
        })
    }

    private fun addTimeline() {
        timeline = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPadding(dp(16), dp(4), dp(16), 0)
            visibility = View.GONE
        }
        bottom.addView(timeline, LinearLayout.LayoutParams(-1, -2))
        fun timeLabel() = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            minWidth = dp(58)
            text = "0:00"
        }
        elapsed = timeLabel()
        duration = timeLabel()
        timeline.addView(elapsed)
        seekBar = SeekBar(this).apply {
            id = View.generateViewId()
            max = ReceiverTimeline.SCALE
            isFocusable = true
            progressTintList = ColorStateList.valueOf(0xFF8AD1FF.toInt())
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            progressBackgroundTintList = ColorStateList.valueOf(0xFF526578.toInt())
            background = StateListDrawable().apply {
                val focus = GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(0x34234C75)
                    setStroke(dp(2), 0xFF8AD1FF.toInt())
                }
                addState(intArrayOf(android.R.attr.state_focused), focus)
            }
            contentDescription = tr("موضع التشغيل", "Playback position")
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onStartTrackingTouch(seekBar: SeekBar) {
                    dragging = true
                    cancelHide()
                }

                override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (!fromUser || !player.isCurrentMediaItemSeekable) return
                    val target = ReceiverTimeline.position(progress, player.duration) ?: return
                    elapsed.text = ReceiverTimeline.time(target)
                    if (!dragging) {
                        player.seekTo(target)
                        scheduleHide()
                    }
                }

                override fun onStopTrackingTouch(seekBar: SeekBar) {
                    dragging = false
                    if (player.isCurrentMediaItemSeekable) {
                        ReceiverTimeline.position(seekBar.progress, player.duration)?.let { player.seekTo(it) }
                    }
                    scheduleHide()
                }
            })
        }
        timeline.addView(seekBar, LinearLayout.LayoutParams(0, dp(44), 1f))
        timeline.addView(duration)
    }

    private fun updateTimeline() {
        timeline.visibility = if (mediaLoaded) View.VISIBLE else View.GONE
        if (!mediaLoaded || dragging) return
        val total = player.duration
        val position = player.currentPosition.coerceAtLeast(0L)
        val known = total != C.TIME_UNSET && total > 0
        seekBar.isEnabled = known && player.isCurrentMediaItemSeekable
        seekBar.progress = ReceiverTimeline.progress(position, total)
        seekBar.keyProgressIncrement = ReceiverTimeline.keyIncrement(total)
        elapsed.text = ReceiverTimeline.time(position)
        duration.text = if (known) ReceiverTimeline.time(total) else "—:—"
    }

    private fun showStreamingStatus() {
        info.text = tr("بث من MMplayer — الشبكة المحلية", "Streaming from MMplayer — local network")
    }

    private fun cancelRetry() {
        retryTask?.let(handler::removeCallbacks)
        retryTask = null
    }

    private fun isRetryableTransportError(error: PlaybackException): Boolean = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED -> true
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> generateSequence(error.cause) { it.cause }
            .filterIsInstance<androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException>()
            .any { it.responseCode == 408 || it.responseCode == 429 || it.responseCode in 500..599 }
        else -> false
    }

    private fun recoverPlayback(prematureEnd: Boolean): Boolean {
        if (!showing || !mediaLoaded || retryTask != null) return false
        val delay = retries.nextDelay() ?: return false
        val position = player.currentPosition.coerceAtLeast(0L)
        info.text = tr("انقطع الاتصال مؤقتاً، جاري استئناف البث…", "Connection interrupted; resuming stream…")
        android.util.Log.w("MiraReceiver", "Retrying stream at $position ms in $delay ms")
        val retry = Runnable {
            retryTask = null
            if (showing && mediaLoaded) {
                // prepare() preserves the existing MediaItem and position after a fatal I/O error.
                if (prematureEnd) player.seekTo(position)
                player.prepare()
            }
        }
        retryTask = retry
        handler.postDelayed(retry, delay)
        return true
    }

    private fun button(icon: Int, description: String, action: () -> Unit) = ImageButton(this).apply {
        id = View.generateViewId()
        setImageResource(icon)
        imageTintList = ColorStateList.valueOf(Color.WHITE)
        contentDescription = description
        tooltipText = description
        isFocusable = true
        // Keep D-pad focus, but activate on the first direct touch rather than
        // spending that touch acquiring focus in touch mode.
        isFocusableInTouchMode = false
        setPadding(dp(11), dp(11), dp(11), dp(11))
        fun shape(color: Int, stroke: Int) = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(color)
            setStroke(dp(2), stroke)
        }
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(0xFF234C75.toInt(), Color.WHITE))
            addState(intArrayOf(android.R.attr.state_focused), shape(0xFF234C75.toInt(), 0xFF8AD1FF.toInt()))
            addState(intArrayOf(), shape(0x401C354F, Color.TRANSPARENT))
        }
        setOnClickListener {
            action()
            scheduleHide()
        }
        controls.addView(this, LinearLayout.LayoutParams(dp(54), dp(48)).apply {
            marginStart = dp(4)
            marginEnd = dp(4)
        })
    }

    private fun updateIcons() {
        val pause = player.playWhenReady && mediaLoaded
        playButton.setImageResource(if (pause) R.drawable.ic_receiver_pause else R.drawable.ic_receiver_play)
        playButton.contentDescription = if (pause) tr("إيقاف مؤقت", "Pause") else tr("تشغيل", "Play")
        playButton.tooltipText = playButton.contentDescription
        fullScreenButton.setImageResource(if (fullScreen) R.drawable.ic_receiver_boxed else R.drawable.ic_receiver_fullscreen)
        fullScreenButton.contentDescription = if (fullScreen) tr("عرض داخل إطار", "Boxed view") else tr("ملء الشاشة", "Full screen")
        fullScreenButton.tooltipText = fullScreenButton.contentDescription
    }

    private fun updateVideoBounds() {
        // Hidden controls remain measured in boxed mode; revealing them cannot resize the video.
        val expanded = fullScreen && mediaLoaded
        val margin = if (expanded) 0 else dp(12)
        val top = if (expanded) 0 else header.height
        val bottom = if (expanded) 0 else bottom.height
        val params = artwork.layoutParams as FrameLayout.LayoutParams
        if (params.leftMargin != margin || params.rightMargin != margin ||
            params.topMargin != top || params.bottomMargin != bottom
        ) {
            params.setMargins(margin, top, margin, bottom)
            artwork.layoutParams = params
        }
        val systemUi = WindowCompat.getInsetsController(window, root)
        systemUi.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (expanded) systemUi.hide(WindowInsetsCompat.Type.systemBars())
        else systemUi.show(WindowInsetsCompat.Type.systemBars())
    }

    private fun cancelHide() = handler.removeCallbacks(hideAction)

    private fun scheduleHide() {
        cancelHide()
        if (showing && !dragging && overlay.shouldScheduleHide()) handler.postDelayed(hideAction, 3000L)
    }

    private fun syncControls() {
        overlay.setPlaying(mediaLoaded && player.isPlaying)
        applyOverlayVisibility()
        updateIcons()
        updateTimeline()
        scheduleHide()
    }

    private fun applyOverlayVisibility() {
        val visible = overlay.visible
        if (!visible && bottom.visibility == View.VISIBLE) {
            rememberedFocus = bottom.findFocus()
        }
        header.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        bottom.visibility = if (visible) View.VISIBLE else View.INVISIBLE
        if (!visible) root.requestFocus()
        if (visible) updateTimeline()
        if (visible && (currentFocus == root || currentFocus == null)) {
            if (!(rememberedFocus ?: playButton).requestFocus()) playButton.requestFocus()
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val key = event.keyCode
        val token = key to event.downTime
        if (wakeKey == token) {
            if (event.action == KeyEvent.ACTION_UP) wakeKey = null
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && !ReceiverOverlayPolicy.isVolumeKey(key)) {
            if (overlay.reveal()) {
                applyOverlayVisibility()
                scheduleHide()
                wakeKey = token
                return true
            }
            scheduleHide()
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN && overlay.reveal()) {
            wakingTouch = true
            applyOverlayVisibility()
            scheduleHide()
            return true
        }
        if (wakingTouch) {
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                wakingTouch = false
            }
            return true
        }
        if (event.actionMasked == MotionEvent.ACTION_DOWN) scheduleHide()
        return super.dispatchTouchEvent(event)
    }

    private fun clearPlayback() {
        cancelRetry()
        retries.reset()
        dragging = false
        mediaLoaded = false
        player.stop()
        player.clearMediaItems()
        server?.clear()
        showWaiting()
        updateVideoBounds()
        syncControls()
    }

    override fun onStart() {
        super.onStart()
        showing = true
        handler.removeCallbacks(tick)
        handler.post(tick)
        address = lanAddress(this).orEmpty()
        if (address.isBlank()) {
            info.text = tr("اتصل بشبكة Wi-Fi أو Ethernet محلية ثم أعد فتح الاستقبال.", "Connect to local Wi-Fi or Ethernet, then reopen the receiver.")
            return
        }
        try {
            val running = ReceiverServer(address, { media ->
                runOnUiThread {
                    if (!showing) return@runOnUiThread
                    cancelRetry()
                    retries.reset()
                    lastProgress = media.position
                    mediaLoaded = true
                    updateTimeline()
                    updateVideoBounds()
                    title.text = media.title
                    showStreamingStatus()
                    player.setMediaItem(MediaItem.Builder().setUri(media.url).setMimeType(media.mime).build(), media.position)
                    player.prepare()
                    player.play()
                    syncControls()
                }
            }, { action -> runOnUiThread { if (showing) handle(action) } })
            running.start(5000, false)
            server = running
            showWaiting()
            advertise(running.listeningPort)
        } catch (e: Exception) {
            server?.stop(); server = null
            info.text = tr("تعذر بدء الاستقبال: ", "Unable to start receiver: ") + (e.localizedMessage ?: "")
        }
    }

    private fun showWaiting() {
        val running = server ?: return
        info.text = tr("عنوان التلفاز: ", "TV address: ") + address + ":" + running.listeningPort +
            "\n" + tr("رمز الاقتران: ", "Pairing code: ") + running.pin
        title.text = tr("افتح البث من MMplayer واختر هذا التلفاز أو أدخل العنوان والمنفذ والرمز.", "Open streaming in MMplayer, select this TV or enter IP, port and code.")
    }

    private fun handle(action: String) {
        when (action) {
            "play" -> player.play()
            "pause" -> player.pause()
            "back" -> if (player.isCurrentMediaItemSeekable) player.seekTo((player.currentPosition - 10000).coerceAtLeast(0L))
            "forward" -> if (player.isCurrentMediaItemSeekable) player.seekTo((player.currentPosition + 10000).coerceAtMost(player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE))
            "stop" -> {
                clearPlayback()
            }
        }
    }

    private fun advertise(port: Int) {
        val manager = getSystemService(NsdManager::class.java)
        nsd = manager
        val registration = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, code: Int) {}
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, code: Int) {}
        }
        listener = registration
        val service = NsdServiceInfo().apply {
            serviceName = "MIRA TV " + android.os.Build.MODEL.take(25)
            serviceType = "_mira-stream._tcp."
            setPort(port)
        }
        runCatching { manager.registerService(service, NsdManager.PROTOCOL_DNS_SD, registration) }
    }

    override fun onStop() {
        showing = false
        handler.removeCallbacks(tick)
        cancelHide()
        mediaLoaded = false
        player.stop()
        player.clearMediaItems()
        updateVideoBounds()
        syncControls()
        listener?.let { runCatching { nsd?.unregisterService(it) } }
        listener = null
        server?.stop()
        server = null
        super.onStop()
    }

    override fun onDestroy() {
        cancelHide()
        cancelRetry()
        handler.removeCallbacks(tick)
        artwork.player = null
        player.release()
        super.onDestroy()
    }
}
