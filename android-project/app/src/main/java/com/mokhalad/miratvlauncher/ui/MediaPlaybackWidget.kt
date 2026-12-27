package com.mokhalad.miratvlauncher.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.system.MiraPlaybackListener
import com.mokhalad.miratvlauncher.theme.MiraPalette
import kotlinx.coroutines.delay

internal fun supportsMediaAction(actions: Long, action: Long): Boolean = actions and action != 0L

private data class MediaSnapshot(
    val controller: MediaController,
    val label: String,
    val title: String,
    val artwork: Bitmap?,
    val state: Int,
    val actions: Long
)

private data class MediaFeed(val allowed: Boolean = false, val sessions: List<MediaSnapshot> = emptyList())

private fun accessGranted(context: Context) =
    context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

@Composable
internal fun MediaAccessSettings(palette: MiraPalette, ar: Boolean) {
    val context = LocalContext.current
    var unavailable by remember { mutableStateOf(false) }
    Text(if (ar)
        "يتطلب التحكم بالوسائط سماح الوصول إلى الإشعارات من النظام. نستخدم جلسات الوسائط فقط ولا نقرأ محتوى الإشعارات أو نخزنه."
    else
        "Media controls need Android notification access. Only media sessions are used; notification contents are not read or saved.",
        color = palette.textSecondary, fontSize = 11.sp)
    Button(onClick = {
        unavailable = runCatching {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }.onFailure { Log.w("MiraMedia", "Notification settings unavailable", it) }.isFailure
    }) { Text(if (ar) "سماح الوصول" else "Notification access") }
    if (unavailable) Text(if (ar) "هذا التلفاز لا يتيح إعداد الوصول للإشعارات" else
        "Notification access settings are unavailable on this TV", color = palette.textSecondary, fontSize = 11.sp)
}

@Composable
internal fun MediaPlaybackWidget(palette: MiraPalette, ar: Boolean, packageFilter: String? = null,
    showArtwork: Boolean = false) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val feed by produceState(MediaFeed(), context, lifecycle, packageFilter, showArtwork) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val manager = context.getSystemService(MediaSessionManager::class.java)
            val listener = ComponentName(context, MiraPlaybackListener::class.java)
            var deniedLogged = false
            while (true) {
                val allowed = accessGranted(context)
                val sessions = if (allowed) try {
                    manager?.getActiveSessions(listener).orEmpty()
                        .filter { packageFilter == null || it.packageName == packageFilter }
                        .mapNotNull { controller ->
                            runCatching {
                                val metadata = controller.metadata
                                val state = controller.playbackState
                                MediaSnapshot(controller,
                                    runCatching { context.packageManager.getApplicationLabel(
                                        context.packageManager.getApplicationInfo(controller.packageName, 0)).toString()
                                    }.getOrDefault(controller.packageName),
                                    metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
                                        ?: metadata?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                                    if (showArtwork) metadata?.description?.iconBitmap else null,
                                    state?.state ?: PlaybackState.STATE_NONE, state?.actions ?: 0L)
                            }.onFailure { Log.w("MiraMedia", "Cannot read media session", it) }.getOrNull()
                        }.sortedByDescending { it.state == PlaybackState.STATE_PLAYING }
                } catch (e: RuntimeException) {
                    if (!deniedLogged) Log.w("MiraMedia", "Media session access unavailable", e)
                    deniedLogged = true
                    emptyList()
                } else emptyList()
                value = MediaFeed(allowed, sessions)
                delay(2_000)
            }
        }
    }
    var chosenPackage by remember(packageFilter) { mutableStateOf<String?>(null) }
    val current = feed.sessions.firstOrNull { it.controller.packageName == chosenPackage } ?: feed.sessions.firstOrNull()
    if (!feed.allowed) {
        MediaAccessSettings(palette, ar)
    } else if (current == null) {
        Text(if (ar) "شغّل وسائط في تطبيق يدعم التحكم ثم ارجع للرئيسية"
            else "Play media in a supported app, then return home", color = palette.textSecondary, fontSize = 11.sp)
    } else {
        val playing = current.state == PlaybackState.STATE_PLAYING || current.state == PlaybackState.STATE_BUFFERING
        val controls = current.controller.transportControls
        fun send(command: () -> Unit) {
            runCatching(command).onFailure { Log.w("MiraMedia", "Media control failed", it) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            val artwork = current.artwork
            if (artwork != null && !artwork.isRecycled) {
                Image(artwork.asImageBitmap(), null, Modifier.size(36.dp), contentScale = ContentScale.Crop)
            }
            Column(Modifier.weight(1f)) {
                Text(current.label, color = palette.primary, fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(current.title.ifBlank { if (ar) "وسائط" else "Media" }, color = palette.textPrimary,
                    fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        CompositionLocalProvider(LocalCompactHeader provides true) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                if (supportsMediaAction(current.actions, PlaybackState.ACTION_SKIP_TO_PREVIOUS))
                    TvIconAction(Icons.Default.SkipPrevious, if (ar) "السابق" else "Previous", palette,
                        { send { controls.skipToPrevious() } })
                val required = if (playing) PlaybackState.ACTION_PAUSE else PlaybackState.ACTION_PLAY
                if (supportsMediaAction(current.actions, required) ||
                    supportsMediaAction(current.actions, PlaybackState.ACTION_PLAY_PAUSE))
                    TvIconAction(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        if (playing) (if (ar) "إيقاف مؤقت" else "Pause") else (if (ar) "تشغيل" else "Play"),
                        palette, { send { if (playing) controls.pause() else controls.play() } })
                if (supportsMediaAction(current.actions, PlaybackState.ACTION_SKIP_TO_NEXT))
                    TvIconAction(Icons.Default.SkipNext, if (ar) "التالي" else "Next", palette,
                        { send { controls.skipToNext() } })
            }
            if (current.controller.sessionActivity != null)
                TvIconAction(Icons.Default.OpenInNew, if (ar) "فتح المشغل" else "Open player", palette,
                    { send { current.controller.sessionActivity?.send() } })
        }
        val distinct = feed.sessions.distinctBy { it.controller.packageName }
        if (distinct.size > 1) Button(onClick = {
            val index = distinct.indexOfFirst { it.controller.packageName == current.controller.packageName }
            chosenPackage = distinct[(index + 1) % distinct.size].controller.packageName
        }) { Text(if (ar) "تبديل المشغل" else "Switch player") }
    }
}
