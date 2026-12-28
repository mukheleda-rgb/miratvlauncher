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
import androidx.activity.result.PickVisualMediaRequest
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

/** Fire a supported D-pad hold at the shared threshold, not at key release.
 * A guarded release cannot click a newly opened dialog or another focused card. */
fun Modifier.remoteReleaseClick(onClick: () -> Unit, onLongClick: () -> Unit): Modifier = composed {
    var pending by remember { mutableStateOf<RemoteHeldPress?>(null) }
    val short by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLongClick)
    LaunchedEffect(pending) {
        val held = pending ?: return@LaunchedEffect
        delay(REMOTE_LONG_PRESS_MS)
        if (pending == held) {
            RemoteHoldReleaseGuard.arm(held)
            pending = null
            long()
        }
    }
    this.onFocusChanged { if (!it.hasFocus) pending = null }
        .onPreviewKeyEvent { event ->
            val e = event.nativeKeyEvent
            if (!isRemoteActivationKey(e.keyCode)) return@onPreviewKeyEvent false
            if (RemoteHoldReleaseGuard.consume(e)) {
                pending = null
                return@onPreviewKeyEvent true
            }
            when (e.action) {
                KeyEvent.ACTION_DOWN -> {
                    if (e.repeatCount == 0) pending = RemoteHeldPress(e.keyCode, e.deviceId, e.downTime)
                    true
                }
                KeyEvent.ACTION_UP -> {
                    val held = pending
                    pending = null
                    if (held != null && held.keyCode == e.keyCode && held.deviceId == e.deviceId && !e.isCanceled) {
                        // Fallback if rendering blocked the timer until the release.
                        if (e.eventTime - held.downTime >= REMOTE_LONG_PRESS_MS) long() else short()
                    }
                    true
                }
                else -> false
            }
        }
}

val LocalButtonOpacity = compositionLocalOf { .84f }
internal val LocalCompactHeader = compositionLocalOf { false }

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
        modifier = input.size(if (LocalCompactHeader.current) 31.dp else 40.dp),
        colors = ClickableSurfaceDefaults.colors(containerColor = palette.surface.copy(alpha=LocalButtonOpacity.current), focusedContainerColor = palette.surfaceElevated.copy(alpha = LocalButtonOpacity.current.coerceAtLeast(.12f))),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = CircleShape)),
        shape = ClickableSurfaceDefaults.shape(CircleShape)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(icon, label, tint = tint, modifier = Modifier.size(if (LocalCompactHeader.current) 17.dp else 21.dp)) }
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
        Box(Modifier.fillMaxSize().onPreviewKeyEvent { RemoteHoldReleaseGuard.consume(it.nativeKeyEvent) }
            .padding(horizontal = 20.dp, vertical = 20.dp), contentAlignment = Alignment.TopEnd) {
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
            Button(onClick = { viewModel.updateSettings { it.withActiveHomeLayout(style) } }, modifier = Modifier.fillMaxWidth()) {
                Icon(when(style) { AppLayoutStyle.LIST -> Icons.Default.ViewList; AppLayoutStyle.HORIZONTAL_ROWS -> Icons.Default.ViewStream; else -> Icons.Default.GridView }, null)
                Spacer(Modifier.width(12.dp)); Text(layoutLabel(style, ar), Modifier.weight(1f))
                if (settings.activeHomeLayout() == style) Icon(Icons.Default.Check, null)
            }
        }
        Text(if (ar) "فرز التطبيقات حسب" else "Sort apps by", color = palette.primary)
        AppSortOrder.entries.forEach { order ->
            Button(onClick = { viewModel.updateSettings { it.copy(sortOrder = order) } },
                modifier = Modifier.fillMaxWidth()) {
                Text(order.label(ar), modifier = Modifier.weight(1f))
                if (settings.sortOrder == order) Icon(Icons.Default.Check, null)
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
    Row(modifier,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp,Alignment.End)){
        if(expanded){
            OutlinedTextField(
                value=value,
                onValueChange=onChange,
                singleLine=true,
                placeholder={Text(label, color=palette.textSecondary)},
                colors=androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedTextColor=palette.textPrimary,
                    unfocusedTextColor=palette.textPrimary,
                    cursorColor=palette.primary,
                    focusedBorderColor=palette.primary,
                    unfocusedBorderColor=palette.textSecondary.copy(alpha=0.6f),
                    focusedPlaceholderColor=palette.textSecondary,
                    unfocusedPlaceholderColor=palette.textSecondary
                ),
                modifier=Modifier.weight(1f).focusRequester(focus)
            )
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
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        val file = viewModel.onlineWallpapers.file(exportAsset)
        if (uri != null && file != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } } ?: error("No output") }.isSuccess }
            message = if (ok) (if (ar) "تم تصدير الصورة؛ احتفظ بنسبة المصدر والترخيص." else "Image exported; retain source credit and license.") else (if (ar) "تعذر حفظ الصورة" else "Export failed")
        }
    }
    val googlePhotoSingle = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importProviderImage(uri, WallpaperSource.GOOGLE_PHOTOS)
    }
    val googlePhotoMulti = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isNotEmpty()) viewModel.importProviderImages(uris, WallpaperSource.GOOGLE_PHOTOS)
    }
    val googleDocSingle = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importProviderImage(uri, WallpaperSource.GOOGLE_PHOTOS)
    }
    val googleDocMulti = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) viewModel.importProviderImages(uris, WallpaperSource.GOOGLE_PHOTOS)
    }
    fun l(a: String, e: String) = if (ar) a else e
    fun pickGoogleSingle() {
        val ok = runCatching { googlePhotoSingle.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.isSuccess
        if (!ok) runCatching { googleDocSingle.launch(arrayOf("image/*")) }.onFailure { message = l("لا يوجد منتقي صور متوافق على الجهاز", "No compatible photo picker is available") }
    }
    fun pickGoogleMulti() {
        val ok = runCatching { googlePhotoMulti.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.isSuccess
        if (!ok) runCatching { googleDocMulti.launch(arrayOf("image/*")) }.onFailure { message = l("لا يوجد منتقي صور متوافق على الجهاز", "No compatible photo picker is available") }
    }
    FloatingMenu(l("الخلفيات المتجددة", "Online wallpapers"), palette, ar, onDismiss) {
        val status by viewModel.statusMessage.collectAsStateWithLifecycle()
        if(status!=null)Text(status.orEmpty(),color=palette.textSecondary,fontSize=12.sp)
        Text(l("صور غوغل (حسابك الشخصي)", "Google Photos (your library)"), color = palette.primary)
        Button(onClick = { pickGoogleSingle() }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(l("اختيار صورة من صور غوغل", "Pick a photo from Google Photos"))
        }
        Button(onClick = { pickGoogleMulti() }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Collections, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(l("اختيار عدة صور للتبديل (حتى 20)", "Pick multiple photos to cycle (up to 20)"))
        }
        Button(onClick = { if (!openGooglePhotos(context)) message = l("تعذر فتح صور غوغل على هذا الجهاز", "Could not open Google Photos on this device") }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(l("فتح تطبيق / موقع صور غوغل", "Open Google Photos app / web"))
        }
        val savedGoogleCount = settings.savedOnlineWallpapers.count { it.source == WallpaperSource.GOOGLE_PHOTOS }
        if (savedGoogleCount > 1) {
            Button(onClick = { viewModel.nextWallpaper() }, enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text(l("الصورة التالية من صور غوغل ($savedGoogleCount محفوظة)", "Next saved Google Photo ($savedGoogleCount saved)"))
            }
        }
        Text(
            l(
                "تُنسخ الصور المختارة محلياً داخل التطبيق لتبقى ثابتة بعد إعادة التشغيل. يعمل اختيار صور غوغل عبر منتقي النظام (أو ملفات الجهاز كبديل عند عدم توفره على نظام التلفاز).",
                "Selected photos are copied inside the app so they persist after reboots. Uses the system Photo Picker (with file picker fallback if unavailable on your TV ROM)."
            ),
            fontSize = 11.sp,
            color = palette.textSecondary
        )
        Text(l("مصادر مباشرة","Direct sources"),color=palette.primary)
        WallpaperSource.direct.forEach { source ->
            Button(onClick = { chosen=source;viewModel.refreshOnlineWallpaper(source) },
                enabled = !loading, modifier = Modifier.fillMaxWidth()) {
                Text((if(chosen == source) "✓  " else "") + source.displayName())
            }
        }
        Button(onClick={if(chosen.supportsAutomatic())viewModel.refreshOnlineWallpaper(chosen)else viewModel.nextWallpaper()},enabled=!loading){Text(if(loading)l("جاري جلب الصورة…","Fetching…")else l("خلفية جديدة الآن","Next wallpaper now"))}
        Text(l("تغيير تلقائي من الإنترنت أثناء ظهور اللانشر؛ صفر = يدوي","Online auto refresh while launcher is visible; zero = manual"),color=palette.primary)
        val periods=listOf(0,1,5,10,15,30,60,120,360,720,1440)
        Choices(periods,settings.onlineWallpaperIntervalMinutes,{n->if(n==0)l("يدوي","Manual")else if(n<60)l("$n د","$n min")else l("${n/60} س","${n/60} h")}){n->viewModel.updateSettings{it.copy(onlineWallpaperIntervalMinutes=n)}}
        NumberControl(l("المدة بالدقائق","Interval in minutes"),settings.onlineWallpaperIntervalMinutes,0..1440,1){v->viewModel.updateSettings{it.copy(onlineWallpaperIntervalMinutes=v)}}
        Text(l("جميع المصادر المعروضة تعمل دون حساب أو مفتاح API؛ قد تتأثر بتوفر خدماتها.","All listed sources require no account or API key; availability depends on the providers."),fontSize=11.sp,color=palette.textSecondary)
        NumberControl(l("تعتيم %", "Dim %"), (settings.wallpaperDimAlpha * 100).toInt(), 0..90, 5) { v -> viewModel.updateSettings { it.copy(wallpaperDimAlpha = v/100f) } }
        NumberControl(l("ضبابية", "Blur"), settings.wallpaperBlurDp.toInt(), 0..24, 2) { v -> viewModel.updateSettings { it.copy(wallpaperBlurDp = v.toFloat()) } }
        settings.onlineWallpaper?.let { asset ->
            Text(asset.title, color = palette.textPrimary, fontSize = 14.sp)
            Text("${asset.creator.ifBlank { l("صاحب الصورة: صفحة المصدر", "Author: see source") }} · ${asset.license}", color = palette.textSecondary, fontSize = 12.sp)
            Button(onClick = { viewModel.saveCurrentWallpaper() }, enabled = settings.savedOnlineWallpapers.none { it.fileName == asset.fileName }) { Text(l("حفظ في الخلفيات المحفوظة", "Save wallpaper")) }
            // Export only open-license images with source details shown to the user.
            if (asset.page.startsWith("https://")) Button(onClick = { openWeb(context, asset.page) }) { Text(l("صفحة الصورة والترخيص", "Image source & license")) }
            if(asset.source in setOf(WallpaperSource.NASA_EPIC,WallpaperSource.PICSUM,WallpaperSource.WIKIMEDIA_POTD,WallpaperSource.COMMONS,WallpaperSource.OPENVERSE,WallpaperSource.ART_INSTITUTE,WallpaperSource.MET_MUSEUM,WallpaperSource.CLEVELAND_ART,WallpaperSource.LOC_PHOTOS,WallpaperSource.GOOGLE_PHOTOS,WallpaperSource.PIKWIZARD,WallpaperSource.LIFE_OF_PIX)) Button(onClick = { exportAsset = asset; runCatching { export.launch("MIRA-wallpaper.jpg") }.onFailure { message = l("لا يوجد منتقي ملفات", "No file picker") } }) { Text(l("تصدير الصورة", "Export image")) }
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

fun openGooglePhotos(context: Context): Boolean {
    val launch = runCatching {
        context.packageManager.getLaunchIntentForPackage("com.google.android.apps.photos")
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }.getOrNull()
    if (launch != null && runCatching { context.startActivity(launch) }.isSuccess) return true
    return openWeb(context, "https://photos.google.com/")
}

@Composable
internal fun HomeSearchPopup(query: String, onQueryChange: (String) -> Unit,
    palette: MiraPalette, ar: Boolean, onDismiss: () -> Unit) {
    var draft by remember(query) { mutableStateOf(query) }
    FloatingMenu(if (ar) "بحث عن تطبيق" else "Search apps", palette, ar, onDismiss) {
        OutlinedTextField(value = draft, onValueChange = { draft = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(if (ar) "اسم التطبيق" else "App name") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onQueryChange(draft.trim()); onDismiss() }) {
                Text(if (ar) "بحث" else "Search")
            }
            Button(onClick = { onQueryChange(""); onDismiss() }) {
                Text(if (ar) "مسح البحث" else "Clear search")
            }
        }
    }
}
