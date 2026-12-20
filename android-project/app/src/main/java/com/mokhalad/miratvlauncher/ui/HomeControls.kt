package com.mokhalad.miratvlauncher.ui

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokhalad.miratvlauncher.MainViewModel
import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.system.TvInputSource
import com.mokhalad.miratvlauncher.theme.MiraPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Activation is deliberately dispatched on key-up, never on the repeat/down event.
 * This prevents the release belonging to a long press from activating a new dialog button. */
fun Modifier.remoteReleaseClick(onClick: () -> Unit, onLongClick: () -> Unit): Modifier = composed {
    var downAt by remember { mutableLongStateOf(-1L) }
    val short by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLongClick)
    this.onFocusChanged { if (!it.hasFocus) downAt = -1L }
        .onPreviewKeyEvent { event ->
            val e = event.nativeKeyEvent
            if (e.keyCode !in setOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER, KeyEvent.KEYCODE_BUTTON_A)) return@onPreviewKeyEvent false
            when (e.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (e.repeatCount == 0 || downAt < 0) downAt = e.eventTime
                    true
                }
                KeyEvent.ACTION_UP -> {
                    val start = downAt
                    downAt = -1L
                    if (start >= 0 && !e.isCanceled) {
                        if (e.eventTime - start >= 500L) long() else short()
                    }
                    true
                }
                else -> false
            }
        }
}

@Composable
fun TvIconAction(icon: ImageVector, label: String, palette: MiraPalette, onClick: () -> Unit,
                 modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
                 tint: androidx.compose.ui.graphics.Color = palette.textPrimary) {
    val input = if (onLongClick != null) modifier.remoteReleaseClick(onClick, onLongClick) else modifier
    Surface(onClick = onClick, onLongClick = onLongClick,
        modifier = input.size(48.dp),
        colors = ClickableSurfaceDefaults.colors(containerColor = palette.surface.copy(alpha=.84f), focusedContainerColor = palette.surfaceElevated),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = RoundedCornerShape(14.dp))),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp))) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(icon, label, tint = tint, modifier = Modifier.size(25.dp)) }
    }
}

data class NetworkIndicator(val wifi: Boolean = false, val ethernet: Boolean = false, val online: Boolean = false)
@Composable fun rememberNetworkIndicator(): NetworkIndicator {
    val context = LocalContext.current.applicationContext
    val state by produceState(NetworkIndicator(), context) {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        while (true) {
            value = runCatching {
                val caps = manager?.getNetworkCapabilities(manager.activeNetwork)
                NetworkIndicator(caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
                    caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true,
                    caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true)
            }.getOrDefault(NetworkIndicator())
            delay(4000L)
        }
    }
    return state
}

@Composable
fun FloatingMenu(title: String, palette: MiraPalette, ar: Boolean, onDismiss: () -> Unit,
                 content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { delay(120); runCatching { focus.requestFocus() } }
        Box(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 20.dp), contentAlignment = Alignment.TopEnd) {
            Column(Modifier.widthIn(max = 550.dp).fillMaxWidth(.9f).heightIn(max = 480.dp)
                .background(palette.surface, RoundedCornerShape(22.dp)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = palette.primary, fontSize = 20.sp, modifier = Modifier.weight(1f))
                    TvIconAction(Icons.Default.Close, if (ar) "إغلاق" else "Close", palette, onDismiss, Modifier.focusRequester(focus))
                }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
            }
        }
    }
}

@Composable
fun InputPopup(inputs: List<TvInputSource>, palette: MiraPalette, ar: Boolean, viewModel: MainViewModel,
               onDismiss: () -> Unit, openSettings: () -> Unit) {
    LaunchedEffect(Unit) { viewModel.refreshInputs() }
    FloatingMenu(if (ar) "مصادر الإدخال" else "Input sources", palette, ar, onDismiss) {
        val visible = inputs.filterNot { it.isHidden }
        visible.forEach { input ->
            Button(onClick = { onDismiss(); viewModel.tvInputRepository.switchToInput(input.id) }, modifier = Modifier.fillMaxWidth()) {
                Icon(if (input.iconName == "hdmi") Icons.Default.SettingsInputHdmi else Icons.Default.Tv, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(input.label, Modifier.weight(1f))
                Text(if (input.isConnected) (if (ar) "متصل" else "Connected") else (if (ar) "غير متصل" else "Disconnected"), fontSize = 11.sp)
            }
        }
        if (visible.isEmpty()) Text(if (ar) "لا توجد مصادر ظاهرة في القائمة" else "No visible inputs", color = palette.textSecondary)
        Button(onClick = { onDismiss(); viewModel.systemActions.openInputChooserShortcut() }) { Text(if (ar) "مصادر النظام" else "System input chooser") }
        Button(onClick = { onDismiss(); openSettings() }) { Text(if (ar) "إدارة المصادر وإظهار المخفية" else "Manage and restore inputs") }
    }
}

fun layoutLabel(style: AppLayoutStyle, ar: Boolean) = when (style) {
    AppLayoutStyle.CARDS -> if (ar) "بطاقات" else "Cards"
    AppLayoutStyle.GRID -> if (ar) "شبكة" else "Grid"
    AppLayoutStyle.LIST -> if (ar) "قائمة" else "List"
    AppLayoutStyle.HORIZONTAL_ROWS -> if (ar) "صفوف" else "Rows"
}

@Composable
fun LayoutChooser(settings: MiraSettings, palette: MiraPalette, ar: Boolean, viewModel: MainViewModel, onDismiss: () -> Unit) {
    FloatingMenu(if (ar) "طريقة العرض" else "App layout", palette, ar, onDismiss) {
        listOf(AppLayoutStyle.CARDS, AppLayoutStyle.GRID, AppLayoutStyle.LIST).forEach { style ->
            Button(onClick = { viewModel.updateSettings { it.copy(layoutStyle = style) }; onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                Icon(when(style) { AppLayoutStyle.CARDS -> Icons.Default.Dashboard; AppLayoutStyle.LIST -> Icons.Default.ViewList; else -> Icons.Default.GridView }, null)
                Spacer(Modifier.width(12.dp)); Text(layoutLabel(style, ar), Modifier.weight(1f))
                if (settings.layoutStyle == style) Icon(Icons.Default.Check, null)
            }
        }
    }
}

@Composable
fun WallpaperPopup(settings: MiraSettings, palette: MiraPalette, ar: Boolean, viewModel: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loading by viewModel.wallpaperLoading.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf("") }
    var exportAsset by remember { mutableStateOf<OnlineWallpaper?>(null) }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        val file = viewModel.onlineWallpapers.file(exportAsset)
        if (uri != null && file != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: error("No output") }.isSuccess }
            message = if (ok) (if (ar) "تم تصدير الصورة؛ احتفظ بنسبة المصدر والترخيص." else "Image exported; retain source credit and license.") else (if (ar) "تعذر حفظ الصورة" else "Export failed")
        }
    }
    fun l(a: String, e: String) = if (ar) a else e
    FloatingMenu(l("الخلفيات المتجددة", "Online wallpapers"), palette, ar, onDismiss) {
        Text(l("المصدر", "Source"), color = palette.primary)
        WallpaperSource.entries.forEach { source ->
            Button(onClick = { viewModel.updateSettings { it.copy(onlineWallpaperSource = source) }; viewModel.refreshOnlineWallpaper(source) },
                enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text((if(settings.onlineWallpaperSource == source) "✓  " else "") + when(source) { WallpaperSource.COMMONS -> "Wikimedia Commons"; WallpaperSource.OPENVERSE -> "Openverse"; WallpaperSource.NASA_EPIC -> "NASA EPIC" })
            }
        }
        Button(onClick = { viewModel.refreshOnlineWallpaper() }, enabled = !loading) { Text(if (loading) l("جاري جلب الصورة…", "Fetching…") else l("خلفية جديدة", "Next wallpaper")) }
        Text(l("التغيير التلقائي أثناء فتح اللانشر", "Auto refresh while launcher is open"), color = palette.primary)
        listOf(0,15,30,60,180,720,1440).chunked(3).forEach { group ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) { group.forEach { minutes ->
                Button(onClick = { viewModel.updateSettings { it.copy(onlineWallpaperIntervalMinutes = minutes) } }) {
                    Text((if(settings.onlineWallpaperIntervalMinutes == minutes) "✓ " else "") + if(minutes == 0) l("يدوي", "Manual") else if(minutes >= 60) "${minutes/60}h" else "${minutes}m")
                }
            } }
        }
        NumberControl(l("تعتيم %", "Dim %"), (settings.wallpaperDimAlpha * 100).toInt(), 0..90, 5) { v -> viewModel.updateSettings { it.copy(wallpaperDimAlpha = v/100f) } }
        NumberControl(l("ضبابية", "Blur"), settings.wallpaperBlurDp.toInt(), 0..24, 2) { v -> viewModel.updateSettings { it.copy(wallpaperBlurDp = v.toFloat()) } }
        settings.onlineWallpaper?.let { asset ->
            Text(asset.title, color = palette.textPrimary, fontSize = 14.sp)
            Text("${asset.creator.ifBlank { l("صاحب الصورة: صفحة المصدر", "Author: see source") }} · ${asset.license}", color = palette.textSecondary, fontSize = 12.sp)
            Button(onClick = { viewModel.saveCurrentWallpaper() }, enabled = settings.savedOnlineWallpapers.none { it.fileName == asset.fileName }) { Text(l("حفظ في الخلفيات المحفوظة", "Save wallpaper")) }
            // Export only open-license images with source details shown to the user.
            if (asset.page.startsWith("https://")) Button(onClick = { openWeb(context, asset.page) }) { Text(l("صفحة الصورة والترخيص", "Image source & license")) }
            Button(onClick = { exportAsset = asset; runCatching { export.launch("MIRA-wallpaper.jpg") }.onFailure { message = l("لا يوجد منتقي ملفات", "No file picker") } }) { Text(l("تصدير الصورة", "Export image")) }
        }
        Text(l("المحفوظات", "Saved wallpapers") + " (${settings.savedOnlineWallpapers.size})", color = palette.primary)
        settings.savedOnlineWallpapers.forEach { asset ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Button(onClick = { viewModel.selectSavedWallpaper(asset); onDismiss() }, modifier = Modifier.weight(1f)) { Text(asset.title.take(42)) }
                TvIconAction(Icons.Default.DeleteOutline, l("حذف", "Remove"), palette, { viewModel.forgetSavedWallpaper(asset) })
            }
        }
        if (message.isNotBlank()) Text(message, color = palette.textSecondary)
    }
}

fun openWeb(context: Context, url: String): Boolean = runCatching {
    val uri = Uri.parse(url)
    require(uri.scheme == "https")
    context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
}.getOrDefault(false)
