package com.mokhalad.miratvlauncher.ui

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.SystemClock
import android.view.KeyEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.mokhalad.miratvlauncher.data.*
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

val LocalButtonOpacity = compositionLocalOf { .84f }

@Composable
internal fun Button(onClick:()->Unit,modifier:Modifier=Modifier,enabled:Boolean=true,content:@Composable RowScope.()->Unit){
    val opacity=LocalButtonOpacity.current
    val colors=androidx.tv.material3.MaterialTheme.colorScheme
    androidx.tv.material3.Button(onClick=onClick,modifier=modifier,enabled=enabled,
        colors=androidx.tv.material3.ButtonDefaults.colors(
            containerColor=colors.surfaceVariant.copy(alpha=opacity),
            contentColor=colors.onSurfaceVariant,
            focusedContainerColor=colors.primary.copy(alpha=opacity.coerceAtLeast(.2f)),
            focusedContentColor=colors.onPrimary),
        border=androidx.tv.material3.ButtonDefaults.border(focusedBorder=Border(BorderStroke(2.dp,colors.primary))),
        content=content)
}

@Composable
fun TvIconAction(icon: ImageVector, label: String, palette: MiraPalette, onClick: () -> Unit,
                 modifier: Modifier = Modifier, onLongClick: (() -> Unit)? = null,
                 tint: androidx.compose.ui.graphics.Color = palette.textPrimary) {
    val input = if (onLongClick != null) modifier.remoteReleaseClick(onClick, onLongClick) else modifier
    Surface(onClick = onClick, onLongClick = onLongClick,
        modifier = input.size(40.dp),
        colors = ClickableSurfaceDefaults.colors(containerColor = palette.surface.copy(alpha=LocalButtonOpacity.current), focusedContainerColor = palette.surfaceElevated.copy(alpha = LocalButtonOpacity.current.coerceAtLeast(.12f))),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = CircleShape)),
        shape = ClickableSurfaceDefaults.shape(CircleShape)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(icon, label, tint = tint, modifier = Modifier.size(21.dp)) }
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
    AppLayoutStyle.HORIZONTAL_ROWS -> if (ar) "صف أفقي" else "Horizontal row"
}

fun tileLabel(style:AppTileStyle,ar:Boolean)=when(style){
    AppTileStyle.CARD->if(ar)"بطاقة" else "Card"
    AppTileStyle.ICON->if(ar)"أيقونة عادية" else "App icon"
}

@Composable
fun LayoutChooser(settings: MiraSettings, palette: MiraPalette, ar: Boolean, viewModel: MainViewModel, onDismiss: () -> Unit) {
    FloatingMenu(if (ar) "طريقة العرض" else "App layout", palette, ar, onDismiss) {
        Text(if(ar)"ترتيب التطبيقات" else "Arrangement",color=palette.primary)
        AppLayoutStyle.available.forEach { style ->
            Button(onClick = { viewModel.updateSettings { it.copy(layoutStyle = style) } }, modifier = Modifier.fillMaxWidth()) {
                Icon(when(style) { AppLayoutStyle.LIST -> Icons.Default.ViewList; AppLayoutStyle.HORIZONTAL_ROWS -> Icons.Default.ViewStream; else -> Icons.Default.GridView }, null)
                Spacer(Modifier.width(12.dp)); Text(layoutLabel(style, ar), Modifier.weight(1f))
                if (settings.layoutStyle == style) Icon(Icons.Default.Check, null)
            }
        }
        Text(if(ar)"شكل أيقونة التطبيق" else "Tile appearance",color=palette.primary)
        AppTileStyle.entries.forEach{style->
            Button(onClick={viewModel.updateSettings{it.copy(appTileStyle=style)}},modifier=Modifier.fillMaxWidth()){
                Icon(if(style==AppTileStyle.CARD)Icons.Default.Dashboard else Icons.Default.Apps,null)
                Spacer(Modifier.width(12.dp));Text(tileLabel(style,ar),Modifier.weight(1f))
                if(settings.appTileStyle==style)Icon(Icons.Default.Check,null)
            }
        }
        Button(onClick=onDismiss){Text(if(ar)"تم" else "Done")}
    }
}

/** A search field occupies no space until the user opens it. Back/close clears its filter. */
@Composable
fun ExpandableSearchField(value:String,onChange:(String)->Unit,label:String,palette:MiraPalette,modifier:Modifier=Modifier,ar:Boolean=false){
    var expanded by remember { mutableStateOf(value.isNotBlank()) }
    val focus=remember{FocusRequester()}
    val keyboard=LocalSoftwareKeyboardController.current
    fun close(){expanded=false;onChange("");keyboard?.hide()}
    BackHandler(enabled=expanded){close()}
    Row(modifier,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        if(expanded){
            OutlinedTextField(value=value,onValueChange=onChange,singleLine=true,placeholder={Text(label)},
                modifier=Modifier.weight(1f).focusRequester(focus))
            LaunchedEffect(Unit){delay(100);runCatching{focus.requestFocus()}}
            TvIconAction(Icons.Default.Close,if(ar)"إغلاق البحث" else "Close search",palette,{close()})
        }else TvIconAction(Icons.Default.Search,label,palette,{expanded=true})
    }
}

@Composable
fun WallpaperPopup(settings: MiraSettings, palette: MiraPalette, ar: Boolean, viewModel: MainViewModel, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loading by viewModel.wallpaperLoading.collectAsStateWithLifecycle()
    var message by remember { mutableStateOf("") }
    var exportAsset by remember { mutableStateOf<OnlineWallpaper?>(null) }
    var chosen by remember(settings.onlineWallpaperSource){mutableStateOf(settings.onlineWallpaperSource)}
    var key by remember(chosen){mutableStateOf(viewModel.onlineWallpapers.apiKey(chosen))}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){ uri->
        if(uri!=null)viewModel.importProviderImage(uri,chosen)
    }
    fun pick(){runCatching{picker.launch("image/*")}.onFailure{message=if(ar)"لا يوجد منتقي صور على هذا الجهاز" else "No image picker available"}}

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
        WallpaperSource.available.forEach { source ->
            Button(onClick = { chosen=source;viewModel.updateSettings { it.copy(onlineWallpaperSource = source,onlineWallpaperIntervalMinutes=if(source.supportsAutomatic())it.onlineWallpaperIntervalMinutes else 0) } },
                enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text((if(chosen == source) "✓  " else "") + source.displayName())
            }
        }
        if(chosen==WallpaperSource.PIXABAY||chosen==WallpaperSource.PEXELS){
            OutlinedTextField(key,{key=it.take(250)},label={Text("API key")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
            Button(onClick={viewModel.onlineWallpapers.setApiKey(chosen,key);message=l("تم حفظ المفتاح محلياً","Key saved locally")}){Text(l("حفظ المفتاح","Save key"))}
            Button(onClick={if(!openWeb(context,if(chosen==WallpaperSource.PIXABAY)"https://pixabay.com/api/docs/" else "https://www.pexels.com/api/"))message=l("لا يوجد متصفح","No browser")}){Text(l("الحصول على مفتاح API","Get API key"))}
        }
        if(chosen.supportsAutomatic()){
            Button(onClick={viewModel.refreshOnlineWallpaper(chosen)},enabled=!loading){Text(if(loading)l("جاري جلب الصورة…","Fetching…")else l("خلفية جديدة","Next wallpaper"))}
            Text(l("التغيير التلقائي أثناء فتح اللانشر؛ صفر = يدوي","Auto refresh while launcher is open; zero = manual"),color=palette.primary)
            NumberControl(l("المدة بالدقائق","Interval in minutes"),settings.onlineWallpaperIntervalMinutes,0..1440,15){v->viewModel.updateSettings{it.copy(onlineWallpaperIntervalMinutes=v)}}
        } else {
            Text(if(chosen==WallpaperSource.GOOGLE_PHOTOS)l("اختر صورة من Google Photos إذا كان مزود الصور متاحاً على جهازك، أو من ملف محفوظ.","Select from Google Photos if available in the system picker, or a saved file.") else l("افتح الموقع ونزّل صورة مسموحاً باستخدامها ثم اخترها من ملفات الجهاز.","Open the site, download an image permitted for personal use, then import it."),fontSize=12.sp,color=palette.textSecondary)
            Button(onClick={if(!openWeb(context,chosen.website()))message=l("لا يوجد متصفح؛ انقل الصورة إلى التلفاز أولاً","No browser; transfer a photo to the TV first")}){Text(l("فتح المصدر","Open source"))}
            Button(onClick={pick()},enabled=!loading){Text(l("اختيار واستيراد صورة","Select and import image"))}
        }
        NumberControl(l("تعتيم %", "Dim %"), (settings.wallpaperDimAlpha * 100).toInt(), 0..90, 5) { v -> viewModel.updateSettings { it.copy(wallpaperDimAlpha = v/100f) } }
        NumberControl(l("ضبابية", "Blur"), settings.wallpaperBlurDp.toInt(), 0..24, 2) { v -> viewModel.updateSettings { it.copy(wallpaperBlurDp = v.toFloat()) } }
        settings.onlineWallpaper?.let { asset ->
            Text(asset.title, color = palette.textPrimary, fontSize = 14.sp)
            Text("${asset.creator.ifBlank { l("صاحب الصورة: صفحة المصدر", "Author: see source") }} · ${asset.license}", color = palette.textSecondary, fontSize = 12.sp)
            Button(onClick = { viewModel.saveCurrentWallpaper() }, enabled = settings.savedOnlineWallpapers.none { it.fileName == asset.fileName }) { Text(l("حفظ في الخلفيات المحفوظة", "Save wallpaper")) }
            // Export only open-license images with source details shown to the user.
            if (asset.page.startsWith("https://")) Button(onClick = { openWeb(context, asset.page) }) { Text(l("صفحة الصورة والترخيص", "Image source & license")) }
            if(asset.source !in setOf(WallpaperSource.PEXELS, WallpaperSource.PIXABAY)) Button(onClick = { exportAsset = asset; runCatching { export.launch("MIRA-wallpaper.jpg") }.onFailure { message = l("لا يوجد منتقي ملفات", "No file picker") } }) { Text(l("تصدير الصورة", "Export image")) }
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
