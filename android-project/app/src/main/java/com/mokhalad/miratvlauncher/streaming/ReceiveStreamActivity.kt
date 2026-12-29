package com.mokhalad.miratvlauncher.streaming

import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.util.Locale

class ReceiveStreamActivity : AppCompatActivity() {
    private lateinit var info: TextView
    private lateinit var title: TextView
    private lateinit var artwork: PlayerView
    private lateinit var player: ExoPlayer
    private var listener: NsdManager.RegistrationListener? = null
    private var nsd: NsdManager? = null
    private var server: ReceiverServer? = null
    private var showing = false
    private var ar = false
    private var address = ""

    private fun tr(a: String, e: String) = if (ar) a else e

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ar = resources.configuration.locales[0].language == "ar"
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        player = ExoPlayer.Builder(this).build()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(android.graphics.Color.rgb(12, 19, 35))
            setPadding(28, 20, 28, 20)
            layoutDirection = if (ar) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        }
        setContentView(root)
        fun label(size: Float) = TextView(this).apply {
            textSize = size
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER
            root.addView(this, LinearLayout.LayoutParams(-1, -2))
        }
        label(25f).text = tr("MIRA — استقبال البث", "MIRA — Receive stream")
        info = label(18f)
        title = label(19f)
        artwork = PlayerView(this).apply {
            player = this@ReceiveStreamActivity.player
            useController = false
            root.addView(this, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; root.addView(this) }
        fun button(value: String, action: () -> Unit) = Button(this).apply {
            text = value; isFocusable = true; setOnClickListener { action() }; controls.addView(this)
        }
        button(tr("تشغيل / إيقاف مؤقت", "Play / Pause")) { if (player.isPlaying) player.pause() else player.play() }
        button(tr("رجوع 10 ث", "Back 10s")) { handle("back") }
        button(tr("تقديم 10 ث", "Forward 10s")) { handle("forward") }
        button(tr("إيقاف", "Stop")) { handle("stop") }
        button(tr("خروج", "Exit")) { finish() }.requestFocus()
        player.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                player.stop()
                server?.clear()
                showWaiting()
                title.text = tr("تعذر تشغيل الملف: ", "Unable to play media: ") + error.errorCodeName
            }
            override fun onPlaybackStateChanged(state: Int) {
                if (state == Player.STATE_ENDED) {
                    server?.clear()
                    showWaiting()
                    title.text = tr("انتهى تشغيل الملف.", "Playback ended.")
                }
            }
        })
    }

    override fun onStart() {
        super.onStart()
        showing = true
        address = lanAddress(this).orEmpty()
        if (address.isBlank()) {
            info.text = tr("اتصل بشبكة Wi-Fi أو Ethernet محلية ثم أعد فتح الاستقبال.", "Connect to local Wi-Fi or Ethernet, then reopen the receiver.")
            return
        }
        try {
            val running = ReceiverServer(address, { media ->
                runOnUiThread {
                    if (!showing) return@runOnUiThread
                    title.text = media.title
                    info.text = tr("بث من MMplayer — الشبكة المحلية", "Streaming from MMplayer — local network")
                    player.setMediaItem(MediaItem.Builder().setUri(media.url).setMimeType(media.mime).build(), media.position)
                    player.prepare()
                    player.play()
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
            "back" -> player.seekTo((player.currentPosition - 10000).coerceAtLeast(0L))
            "forward" -> player.seekTo((player.currentPosition + 10000).coerceAtMost(player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE))
            "stop" -> {
                player.stop()
                player.clearMediaItems()
                server?.clear()
                showWaiting()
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
        player.stop()
        player.clearMediaItems()
        listener?.let { runCatching { nsd?.unregisterService(it) } }
        listener = null
        server?.stop()
        server = null
        super.onStop()
    }

    override fun onDestroy() {
        artwork.player = null
        player.release()
        super.onDestroy()
    }
}
