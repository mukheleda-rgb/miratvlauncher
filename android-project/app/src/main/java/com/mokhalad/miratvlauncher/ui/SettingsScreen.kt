package com.mokhalad.miratvlauncher.ui

import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Border
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import android.view.KeyEvent
import kotlin.math.roundToInt
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokhalad.miratvlauncher.overlay.MiraAccessibilityService
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.MainViewModel
import com.mokhalad.miratvlauncher.data.displayName
import com.mokhalad.miratvlauncher.data.supportsAutomatic
import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.system.DeviceCapabilities
import com.mokhalad.miratvlauncher.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun SettingsScreen(settings: MiraSettings, capabilities: DeviceCapabilities, palette: MiraPalette,
                   isArabic: Boolean, viewModel: MainViewModel,
                   onNavigate: (MiraNavDestination) -> Unit = {},
                   onWallpaper: () -> Unit = {},
                   onWidget: (HomeWidget) -> Unit = {},
                   onOpenScreensaver: () -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val actualService by MiraAccessibilityService.serviceRunning.collectAsStateWithLifecycle()
    val saverLoading by viewModel.screensaverWallpaperLoading.collectAsStateWithLifecycle()
    val overlayError by MiraAccessibilityService.overlayError.collectAsStateWithLifecycle()
    fun l(ar: String, en: String) = if (isArabic) ar else en
    fun update(transform: (MiraSettings) -> MiraSettings) = viewModel.updateSettings(transform)
    var fontLanguage by remember { mutableStateOf("ar") }
    var message by remember { mutableStateOf("") }
    var folderName by remember { mutableStateOf("") }
    var resetArmed by remember { mutableStateOf(false) }
    val tvReadPermission="android.permission.READ_TV_LISTINGS"
    val channelAccess=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){ granted->
        update{it.copy(showAppChannels=granted)}
        if(!granted)message=l("لم يمنح إذن قراءة القنوات؛ قد لا يدعمه الجهاز","TV channel permission was not granted or is not supported")
    }
    fun toggleChannels(){
        if(settings.showAppChannels){update{it.copy(showAppChannels=false)};return}
        val permissionExists=runCatching{context.packageManager.getPermissionInfo(tvReadPermission,0)}.isSuccess
        if(!permissionExists || androidx.core.content.ContextCompat.checkSelfPermission(context,tvReadPermission)==android.content.pm.PackageManager.PERMISSION_GRANTED)
            update{it.copy(showAppChannels=true)}
        else runCatching{channelAccess.launch(tvReadPermission)}.onFailure{message=l("إذن القنوات غير متاح","Channel permission unavailable")}
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            if (persistRead(context, uri)) {
                update { s -> s.copy(wallpaperUri = uri.toString(), wallpaperMode = WallpaperMode.SHARED) }
                message = l("تم حفظ الخلفية", "Wallpaper saved")
            } else message = l("تعذر حفظ إذن الملف", "Could not retain file permission")
        }
    }
    val multiPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val allowed = uris.take(20).filter { persistRead(context, it) }.map(Uri::toString)
        if (allowed.isNotEmpty()) update { it.copy(rotatingWallpapers = allowed, wallpaperMode = WallpaperMode.ROTATING, wallpaperRotationIndex=0) }
    }
    val screensaverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val allowed = uris.take(20).filter { persistRead(context, it) }.map(Uri::toString)
        if (allowed.isNotEmpty()) update { current ->
            current.copy(screensaverPhotoUris = (current.screensaverPhotoUris + allowed).distinct().take(20),
                screensaverWallpaperSource = null)
        }
        else if (uris.isNotEmpty()) message = l("تعذر حفظ إذن الصور", "Could not retain photo permissions")
    }
    val saverGooglePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isNotEmpty()) viewModel.importScreensaverGooglePhotos(uris)
    }
    val saverGoogleFallback = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) viewModel.importScreensaverGooglePhotos(uris)
    }
    val googlePhotoSingle = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            viewModel.importProviderImage(uri, WallpaperSource.GOOGLE_PHOTOS)
            message = l("جاري استيراد الصورة من صور غوغل…", "Importing photo from Google Photos…")
        }
    }
    val googlePhotoMulti = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(20)) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importProviderImages(uris, WallpaperSource.GOOGLE_PHOTOS)
            message = l("جاري استيراد ${uris.size} صور من صور غوغل…", "Importing ${uris.size} photos from Google Photos…")
        }
    }
    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val lang = fontLanguage
            scope.launch {
                val result = withContext(Dispatchers.IO) { importFont(context, uri, lang) }
                if (result != null) {
                    update { if (lang == "ar") it.copy(customArabicFontPath = result) else it.copy(customEnglishFontPath = result) }
                    message = l("تم استيراد الخط", "Font imported")
                } else message = l("خط غير صالح أو أكبر من 8MB", "Invalid font or larger than 8 MB")
            }
        }
    }
    val exportPicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val json = viewModel.exportSettingsJson()
            val ok = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } ?: error("No stream") }.isSuccess }
            message = if (ok) l("تم حفظ النسخة الاحتياطية", "Backup saved") else l("تعذر حفظ النسخة", "Backup failed")
        }
    }
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val data = withContext(Dispatchers.IO) { runCatching {
                context.contentResolver.openInputStream(uri)?.use { readLimited(it, 512 * 1024).toString(Charsets.UTF_8) }
            }.getOrNull() }
            if (data != null) viewModel.importSettingsJson(data) else message = l("ملف غير صالح", "Invalid file")
        }
    }
    fun invokePicker(action: () -> Unit) {
        runCatching(action).onFailure { message = l("لا يوجد منتقي ملفات متوافق", "No compatible file picker is available") }
    }
    var defaultHomePkg by remember { mutableStateOf(viewModel.systemActions.getCurrentDefaultHomePackage()) }
    var isDefaultHome by remember { mutableStateOf(viewModel.systemActions.isDefaultHomeApp()) }
    fun refreshDefaultHomeStatus() {
        defaultHomePkg = viewModel.systemActions.getCurrentDefaultHomePackage()
        isDefaultHome = viewModel.systemActions.isDefaultHomeApp()
    }
    val defaultHomeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshDefaultHomeStatus()
        message = if (isDefaultHome) {
            l("تم تعيين MIRA TV كاللانشر الافتراضي بنجاح.", "MIRA TV is now set as the default launcher.")
        } else {
            l("لم يُعيَّن التطبيق كافتراضي؛ يمكنك استخدام شاشة النظام أو أوامر ADB.", "App is not set as default; use system home settings or ADB.")
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refreshDefaultHomeStatus()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var category by rememberSaveable { mutableIntStateOf(0) }
    val categories=listOf(
        l("التطبيقات والرئيسية","Apps & home") to Icons.Default.Dashboard,
        l("الخلفيات","Wallpapers") to Icons.Default.Wallpaper,
        l("شاشة التوقف","Screensaver") to Icons.Default.Bedtime,
        l("المظهر واللغة","Appearance & language") to Icons.Default.Palette,
        l("الودجت","Widgets") to Icons.Default.Widgets,
        l("إدارة التلفاز","TV management") to Icons.Default.Tv,
        l("لوحة التحكم","Control panel") to Icons.Default.Tune,
        l("الأداء والخدمات","Performance & services") to Icons.Default.Speed,
        l("النسخ الاحتياطي","Backup & restore") to Icons.Default.Backup
    )
    Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
        LazyColumn(Modifier.weight(.32f).fillMaxHeight().background(palette.background,RoundedCornerShape(16.dp)).padding(9.dp),
            verticalArrangement=Arrangement.spacedBy(5.dp),contentPadding=PaddingValues(vertical=6.dp)){
            items(categories.size){index->
                val active=category==index
                Surface(onClick={category=index},modifier=Modifier.fillMaxWidth(),
                    colors=ClickableSurfaceDefaults.colors(containerColor=if(active)palette.primary.copy(alpha=.24f)else palette.surface.copy(alpha=.55f),
                        focusedContainerColor=palette.primary.copy(alpha=.35f)),
                    border=ClickableSurfaceDefaults.border(focusedBorder=Border(BorderStroke(2.dp,palette.focusBorder),shape=RoundedCornerShape(10.dp))),
                    shape=ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp))){
                    Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)){
                        Icon(categories[index].second,null,tint=if(active)palette.primary else palette.textSecondary,modifier=Modifier.size(21.dp))
                        Text(categories[index].first,color=if(active)palette.primary else palette.textPrimary,fontSize=14.sp,fontWeight=if(active)FontWeight.SemiBold else FontWeight.Normal,modifier=Modifier.weight(1f))
                        if(active)Icon(Icons.Default.Check,null,tint=palette.primary,modifier=Modifier.size(16.dp))
                    }
                }
            }
        }
        Column(Modifier.weight(.68f).fillMaxHeight().background(palette.surfaceElevated.copy(alpha=.97f),RoundedCornerShape(16.dp)).padding(14.dp)){
            if(message.isNotBlank())Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(message,color=palette.primary,fontSize=12.sp,modifier=Modifier.weight(1f))
                TvIconAction(Icons.Default.Close,l("إغلاق الرسالة","Dismiss message"),palette,{message=""})
            }
            key(category){
                LazyColumn(Modifier.fillMaxSize(),verticalArrangement=Arrangement.spacedBy(17.dp),contentPadding=PaddingValues(bottom=30.dp)){
                    when(category){
                        0 -> {
        item {
            Heading(l("البطاقات والشاشة الرئيسية", "Cards & home"), palette)
            Text(l("تصميم الشاشة الرئيسية", "Home screen design"), color = palette.textPrimary)
            HomeDesignPicker(settings.homeDesign, palette, isArabic) { design ->
                update { it.copy(homeDesign = design) }
            }
            Text(l("التصاميم الجديدة لا تغيّر تخطيطك الحالي المحفوظ.",
                "New designs do not overwrite your saved classic layout."),
                color = palette.textSecondary, fontSize = 12.sp)
            NumberControl(l("حجم الساعة في الرئيسية", "Home clock size"),
                settings.resolvedHomeClockSize().toInt(), 16..120, 2) { n ->
                update { it.copy(homeClockSizeSp = n.toFloat()) }
            }
            if (settings.homeClockSizeSp != null) Button(onClick = { update { it.copy(homeClockSizeSp = null) } }) {
                Text(l("الحجم الافتراضي للساعة", "Default clock size"))
            }
            NumberControl(l("عرض الودجت الأفقي", "Horizontal widget width"),
                settings.compactWidgetWidthDp, 140..420, 10) { n ->
                update { it.copy(compactWidgetWidthDp = n) }
            }
            NumberControl(l("ارتفاع الودجت الأفقي", "Horizontal widget height"),
                settings.compactWidgetHeightDp, 110..340, 10) { n ->
                update { it.copy(compactWidgetHeightDp = n) }
            }
            Text(l("محاذاة الصفوف عندما تكون العناصر أقل من عرض الشاشة", "Row alignment when items fit"), color = palette.primary)
            fun alignmentLabel(value: HomeRowAlignment): String = when (value) {
                HomeRowAlignment.AUTO -> l("تلقائي", "Auto")
                HomeRowAlignment.CENTER -> l("وسط", "Center")
                HomeRowAlignment.RIGHT -> l("يمين", "Right")
                HomeRowAlignment.LEFT -> l("يسار", "Left")
            }
            Text(l("محاذاة الودجت الأفقية", "Widget row alignment"), color = palette.textPrimary)
            Choices(HomeRowAlignment.entries, settings.widgetRowAlignment, ::alignmentLabel) { value ->
                update { it.copy(widgetRowAlignment = value) }
            }
            Text(l("محاذاة التطبيقات", "App alignment"), color = palette.textPrimary)
            Choices(HomeRowAlignment.entries, settings.appRowAlignment, ::alignmentLabel) { value ->
                update { it.copy(appRowAlignment = value) }
            }
            Text(l("محاذاة التطبيقات المفضلة", "Favorites alignment"), color = palette.textPrimary)
            Choices(HomeRowAlignment.entries, settings.favoriteRowAlignment, ::alignmentLabel) { value ->
                update { it.copy(favoriteRowAlignment = value) }
            }
            Text(l("ترتيب التطبيقات","App arrangement"),color=palette.textPrimary)
            Choices(AppLayoutStyle.available,settings.activeHomeLayout(),{ layoutLabel(it,isArabic) }) { style -> update { it.withActiveHomeLayout(style) } }
            Text(l("فرز التطبيقات حسب", "Sort apps by"), color = palette.textPrimary)
            Choices(AppSortOrder.entries, settings.sortOrder, { it.label(isArabic) }) { order ->
                update { it.copy(sortOrder = order) }
            }
            Text(l("الحجم بحسب ملفات التطبيق المثبتة دون بياناته والكاش.",
                "Size uses installed APK files, excluding data and cache."), color = palette.textSecondary, fontSize = 11.sp)
            Text(l("شكل التطبيق","Tile appearance"),color=palette.textPrimary)
            Choices(AppTileStyle.entries,settings.appTileStyle,{ tileLabel(it,isArabic) }) { style -> update { it.copy(appTileStyle=style) } }
            if(settings.activeHomeLayout()==AppLayoutStyle.GRID) NumberControl(l("عدد الأعمدة", "Columns"), settings.gridColumns, 2..7) { n -> update { it.copy(gridColumns = n) } }
            if(settings.appTileStyle==AppTileStyle.ICON) NumberControl(l("حجم الأيقونة","Icon size"),settings.appIconSizeDp.toInt(),40..140,5){n->update{it.copy(appIconSizeDp=n.toFloat())}}
            else {
                NumberControl(l("عرض البطاقة","Card width"),settings.cardWidthDp.toInt(),100..300,10){n->update{it.copy(cardWidthDp=n.toFloat())}}
                NumberControl(l("ارتفاع البطاقة", "Card height"), settings.cardHeightDp.toInt(), 80..220, 10) { n -> update { it.copy(cardHeightDp = n.toFloat()) } }
            }
            NumberControl(l("شفافية البطاقة %", "Card opacity %"), (settings.cardOpacity * 100).toInt(), 0..100, 5) { n -> update { it.copy(cardOpacity = n / 100f) } }
            NumberControl(l("شفافية الأزرار %","Button opacity %"),(settings.buttonOpacity*100).toInt(),0..100,5){ n -> update { it.copy(buttonOpacity=n/100f) } }
            if(settings.appTileStyle==AppTileStyle.CARD) Toggle(l("خلفية بطاقة التطبيق","App card background"),settings.showAppCardBackground){update{it.copy(showAppCardBackground=!it.showAppCardBackground)}}
            Choices(AppFocusShape.entries,settings.appFocusShape,{if(it==AppFocusShape.ROUND) l("مؤشر دائري","Round focus") else l("مؤشر مربع","Square focus")}){ shape->update{it.copy(appFocusShape=shape)} }
            Toggle(l("قنوات التطبيقات المتاحة","Available app channels"),settings.showAppChannels){toggleChannels()}
            if(settings.showAppChannels){
                Toggle(l("تظليل بطاقات القنوات","Channel card background"),settings.showChannelCardBackground){
                    update{it.copy(showChannelCardBackground=!it.showChannelCardBackground)}
                }
                if(settings.showChannelCardBackground){
                    NumberControl(l("درجة تظليل القنوات %","Channel background opacity %"),((settings.channelCardOpacity?:settings.cardOpacity)*100).roundToInt(),0..100,5){ n ->
                        update{it.copy(channelCardOpacity=n/100f)}
                    }
                    if(settings.channelCardOpacity!=null) Button(onClick={update{it.copy(channelCardOpacity=null)}}){
                        Text(l("استخدام شفافية البطاقات العامة","Use global card opacity"))
                    }
                }
            }
            Text(l("تعرض القنوات التي تسمح التطبيقات والنظام بقراءتها فقط.","Only channels published and readable through the TV system are shown."),fontSize=12.sp,color=palette.textSecondary)
            NumberControl(l("استدارة", "Corner radius"), settings.cardCornerRadiusDp.toInt(), 0..32, 2) { n -> update { it.copy(cardCornerRadiusDp = n.toFloat()) } }
            NumberControl(l("التباعد", "Spacing"), settings.itemSpacingDp.toInt(), 4..28, 2) { n -> update { it.copy(itemSpacingDp = n.toFloat()) } }
            Choices(listOf(true,false),settings.clock24Hour,{if(it) l("24 ساعة","24 hours") else l("12 ساعة","12 hours")}){ v->update{it.copy(clock24Hour=v)}}
            Toggle(l("الطقس بجانب الساعة","Weather by clock"),settings.showWeatherCard){ update { it.copy(showWeatherCard=!it.showWeatherCard) } }
            Button(onClick={onWidget(HomeWidget.WEATHER)}){Text(l("إعدادات الطقس","Weather settings"))}
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Toggle(l("الساعة", "Clock"), settings.showClock) { update { s -> s.copy(showClock = !s.showClock) } }
                Toggle("Wi-Fi", settings.showWifiStatus) { update { s -> s.copy(showWifiStatus = !s.showWifiStatus) } }
            }
        }
        item {
            Heading(l("ترتيب أقسام الرئيسية", "Home section order"), palette)
            Toggle(l("عرض صف المفضلة الثابت","Show pinned favorites"),"favorites" !in settings.hiddenHomeSections){update{it.copy(hiddenHomeSections=if("favorites" in it.hiddenHomeSections)it.hiddenHomeSections-"favorites" else it.hiddenHomeSections+"favorites")}}
            Toggle(l("عرض التطبيقات المستخدمة مؤخراً", "Show recently used apps"), settings.showsRecentHomeApps()) {
                update { it.withRecentHomeAppsVisible(!it.showsRecentHomeApps()) }
            }
            OrderedControls(
                (settings.homeSectionOrder + listOf("recent", "apps", "folders")).distinct()
                    .filterNot { it == "inputs" || it == "favorites" },
                settings.hiddenHomeSections,
                onOrder = { order -> update { it.copy(homeSectionOrder = listOf("favorites") + order) } },
                onHidden = { hidden -> update { it.copy(hiddenHomeSections = hidden) } },
                label = { id -> when (id) {
                    "recent" -> l("المستخدمة مؤخراً", "Recently used")
                    "apps" -> l("كل التطبيقات", "All apps")
                    "folders" -> l("المجلدات", "Folders")
                    else -> id
                } },
                visibilityManagedSeparately = setOf("recent")
            )
        }
        item {
            Heading(l("المجلدات", "App folders"), palette)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = folderName, onValueChange = { folderName = it.take(40) }, singleLine = true, placeholder = { Text(l("اسم المجلد", "Folder name")) }, modifier = Modifier.weight(1f))
                Button(onClick = { viewModel.createFolder(folderName); folderName = "" }, enabled = folderName.isNotBlank()) { Text(l("إضافة", "Add")) }
            }
            settings.folders.forEach { f ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${f.name} (${f.packageNames.size})", color = palette.textPrimary, modifier = Modifier.weight(1f))
                    Button(onClick = { viewModel.deleteFolder(f.id) }) { Text(l("حذف المجلد فقط", "Remove folder only")) }
                }
            }
        }
                        }
                        1 -> {
        item {
            Heading(l("الخلفيات", "Wallpapers"), palette)
            Choices(WallpaperMode.available, settings.wallpaperMode, { when (it) {
                WallpaperMode.NONE -> l("بدون", "None")
                WallpaperMode.SHARED -> l("خلفية واحدة", "Shared")
                WallpaperMode.PER_SECTION, WallpaperMode.PANORAMIC -> l("خلفية واحدة","Shared")
                WallpaperMode.ROTATING -> l("متغيرة", "Rotating")
                WallpaperMode.ONLINE -> l("من الإنترنت","Online")
            } }) { mode ->
                if (mode == WallpaperMode.ONLINE && settings.onlineWallpaper == null) onWallpaper()
                else update { it.copy(wallpaperMode = mode) }
            }
            Button(onClick=onWallpaper){Text(l("مصادر الخلفيات المتجددة والمحفوظه","Online & saved wallpapers"))}
            Text(l("صور غوغل", "Google Photos"), color = palette.textPrimary, fontSize = 13.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Button(onClick = {
                        val ok = runCatching { googlePhotoSingle.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.isSuccess
                        if (!ok) invokePicker { imagePicker.launch(arrayOf("image/*")) }
                    }) { Text(l("اختيار من صور غوغل", "Pick from Google Photos")) }
                }
                item {
                    Button(onClick = {
                        val ok = runCatching { googlePhotoMulti.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.isSuccess
                        if (!ok) invokePicker { multiPicker.launch(arrayOf("image/*")) }
                    }) { Text(l("عدة صور (غوغل)", "Multiple (Google Photos)")) }
                }
                item {
                    Button(onClick = {
                        if (!openGooglePhotos(context)) message = l("تعذر فتح صور غوغل", "Could not open Google Photos")
                    }) { Text(l("فتح صور غوغل", "Open Google Photos")) }
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Button(onClick = { invokePicker { imagePicker.launch(arrayOf("image/*")) } }) { Text(l("اختيار صورة", "Choose image")) } }
                item { Button(onClick = { invokePicker { multiPicker.launch(arrayOf("image/*")) } }) { Text(l("عدة صور", "Multiple images")) } }
                item { Button(onClick = { update { it.copy(wallpaperUri = null, sectionWallpapers = emptyMap(), rotatingWallpapers = emptyList(),wallpaperMode=WallpaperMode.NONE,wallpaperRotationIndex=0) } }) { Text(l("إزالة الخلفيات", "Clear wallpapers")) } }
            }
            NumberControl(l("تعتيم %", "Dim %"), (settings.wallpaperDimAlpha * 100).toInt(), 0..90, 5) { n -> update { it.copy(wallpaperDimAlpha = n / 100f) } }
            NumberControl(l("ضبابية", "Blur"), settings.wallpaperBlurDp.toInt(), 0..24, 2) { n -> update { it.copy(wallpaperBlurDp = n.toFloat()) } }
            Toggle(l("استخراج لون من الخلفية", "Wallpaper accent"), settings.extractPaletteFromWallpaper) { update { s -> s.copy(extractPaletteFromWallpaper = !s.extractPaletteFromWallpaper) } }
        }
                        }
                        2 -> {
        item {
            Heading(l("شاشة التوقف الذكية", "Ambient screensaver"), palette)
            Button(onClick = onOpenScreensaver) {
                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(l("معاينة شاشة التوقف الآن", "Preview screensaver now"))
            }
            Toggle(l("تشغيل تلقائي عند الخمول", "Start automatically when idle"), settings.screensaverEnabled) {
                update { it.copy(screensaverEnabled = !it.screensaverEnabled) }
            }
            Text(l("مدة الانتظار قبل التشغيل", "Idle timeout"), color = palette.textPrimary, fontSize = 13.sp)
            Choices(listOf(0, 1, 2, 5, 10, 15, 30), settings.screensaverIdleMinutes, { n ->
                if (n == 0) l("يدوي فقط", "Manual only") else l("$n دقيقة", "$n min")
            }) { n -> update { it.copy(screensaverIdleMinutes = n) } }
            NumberControl(l("دقائق الخمول", "Idle minutes"), settings.screensaverIdleMinutes, 0..60, 1) { n ->
                update { it.copy(screensaverIdleMinutes = n) }
            }
            Text(l("محتوى الخلفية", "Background mode"), color = palette.textPrimary, fontSize = 13.sp)
            Choices(ScreensaverMode.entries, settings.screensaverMode, { mode ->
                when (mode) {
                    ScreensaverMode.PHOTOS -> l("صور متغيرة فقط", "Photos only")
                    ScreensaverMode.EFFECTS -> l("تأثيرات متحركة فقط", "Effects only")
                    ScreensaverMode.BOTH -> l("صور + تأثيرات", "Photos + effects")
                }
            }) { mode -> update { it.copy(screensaverMode = mode) } }
            Heading(l("صور شاشة التوقف المستقلة", "Separate screensaver photos"), palette)
            Text(l("اختيار هذه الصور لا يغيّر خلفية الرئيسية.", "These selections do not change the home wallpaper."),
                color = palette.textSecondary, fontSize = 12.sp)
            Text(l("مصدر صور شاشة التوقف", "Screensaver photo source"), color = palette.primary)
            val saverSource = settings.screensaverWallpaperSource
            Button(onClick = { viewModel.selectScreensaverSource(null) }, enabled = !saverLoading,
                modifier = Modifier.fillMaxWidth()) {
                Text((if (saverSource == null) "✓ " else "○ ") + l("الصور المحلية والمحفوظة", "Local & saved photos"))
            }
            Button(onClick = { viewModel.selectScreensaverSource(WallpaperSource.GOOGLE_PHOTOS) },
                enabled = !saverLoading, modifier = Modifier.fillMaxWidth()) {
                Text((if (saverSource == WallpaperSource.GOOGLE_PHOTOS) "✓ " else "○ ") +
                    l("صور غوغل", "Google Photos"))
            }
            WallpaperSource.direct.forEach { source ->
                Button(onClick = { viewModel.selectScreensaverSource(source) }, enabled = !saverLoading,
                    modifier = Modifier.fillMaxWidth()) {
                    Text((if (saverSource == source) "✓ " else "○ ") + source.displayName())
                }
            }
            if (saverSource == WallpaperSource.GOOGLE_PHOTOS) {
                Button(onClick = {
                    val picked = runCatching {
                        saverGooglePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }.isSuccess
                    if (!picked) invokePicker { saverGoogleFallback.launch(arrayOf("image/*")) }
                }, enabled = !saverLoading) {
                    Text(l("اختيار صور غوغل لشاشة التوقف فقط", "Pick Google Photos for screensaver only"))
                }
                Text(l("صور غوغل المحفوظة: ${settings.screensaverGoogleWallpapers.size}",
                    "Saved Google Photos: ${settings.screensaverGoogleWallpapers.size}"), color = palette.textSecondary)
                if (settings.screensaverGoogleWallpapers.isNotEmpty()) {
                    Button(onClick = { update { it.copy(screensaverGoogleWallpapers = emptyList()) } },
                        enabled = !saverLoading) {
                        Text(l("مسح اختيار صور غوغل لشاشة التوقف", "Clear screensaver Google Photos selection"))
                    }
                }
            }
            if (saverSource?.supportsAutomatic() == true) {
                Button(onClick = { viewModel.nextScreensaverWallpaper() }, enabled = !saverLoading) {
                    Text(if (saverLoading) l("جاري جلب صورة…", "Fetching image…")
                        else l("جلب صورة جديدة لشاشة التوقف", "Fetch new screensaver photo"))
                }
                Text(l("تحديث مستقل من الإنترنت أثناء عرض شاشة التوقف؛ صفر = يدوي",
                    "Independent online refresh while screensaver is visible; zero = manual"),
                    color = palette.textSecondary, fontSize = 12.sp)
                Choices(listOf(0, 1, 5, 15, 30, 60, 120), settings.screensaverOnlineIntervalMinutes,
                    { n -> if (n == 0) l("يدوي", "Manual") else l("$n دقيقة", "$n min") }) { n ->
                    update { it.copy(screensaverOnlineIntervalMinutes = n) }
                }
                NumberControl(l("مدة تحديث صور شاشة التوقف بالدقائق", "Screensaver refresh minutes"),
                    settings.screensaverOnlineIntervalMinutes, 0..1440) { n ->
                    update { it.copy(screensaverOnlineIntervalMinutes = n) }
                }
                settings.screensaverProviderAssets().firstOrNull()?.let { asset ->
                    Text(asset.title, color = palette.textPrimary)
                    Text("${asset.creator} · ${asset.license}", color = palette.textSecondary, fontSize = 11.sp)
                }
                Text(l("تبقى الصور المجلوبة محفوظة للتبديل دون اتصال.",
                    "Fetched images stay cached for offline slideshow."), color = palette.textSecondary, fontSize = 11.sp)
            }
            Button(onClick = { invokePicker { screensaverPicker.launch(arrayOf("image/*")) } }) {
                Text(l("إضافة صور من الملفات", "Add photos from files"))
            }
            settings.screensaverPhotoUris.forEachIndexed { index, uri ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(l("صورة محلية ${index + 1}", "Local photo ${index + 1}"),
                        color = palette.textPrimary, modifier = Modifier.weight(1f))
                    TvIconAction(Icons.Default.DeleteOutline, l("إزالة الصورة", "Remove photo"), palette, {
                        update { it.copy(screensaverPhotoUris = it.screensaverPhotoUris.filterNot { item -> item == uri }) }
                    })
                }
            }
            val selectable = (listOfNotNull(settings.onlineWallpaper) + settings.savedOnlineWallpapers +
                settings.screensaverSavedWallpapers).distinctBy { it.fileName }
            if (selectable.isNotEmpty()) {
                Text(l("اختيار من الصور المحفوظة", "Choose from saved images"), color = palette.primary)
                selectable.forEach { asset ->
                    val chosen = settings.screensaverSavedWallpapers.any { it.fileName == asset.fileName }
                    Button(onClick = {
                        update { current ->
                            val old = current.screensaverSavedWallpapers
                            current.copy(screensaverSavedWallpapers = if (old.any { it.fileName == asset.fileName })
                                old.filterNot { it.fileName == asset.fileName } else (old + asset).take(20),
                                screensaverWallpaperSource = null)
                        }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text((if (chosen) "✓ " else "○ ") + asset.title.take(45))
                    }
                }
            }
            Button(onClick = { update { it.copy(screensaverPhotoUris = emptyList(), screensaverSavedWallpapers = emptyList()) } }) {
                Text(l("مسح اختيار صور شاشة التوقف فقط", "Clear screensaver photo selection only"))
            }
            Text(l("نوع التأثير المتحرك", "Animated effect"), color = palette.textPrimary, fontSize = 13.sp)
            Choices(ScreensaverEffect.entries, settings.screensaverEffect, { fx ->
                when (fx) {
                    ScreensaverEffect.AURORA -> l("شفق قطبي", "Aurora")
                    ScreensaverEffect.COSMIC_STARS -> l("نجوم وسدم", "Cosmic stars")
                    ScreensaverEffect.FLOATING_ORBS -> l("كرات ضوئية", "Floating orbs")
                    ScreensaverEffect.COLOR_MESH -> l("تدرج لوني حي", "Color mesh")
                }
            }) { fx -> update { it.copy(screensaverEffect = fx) } }
            Text(l("مدة عرض كل صورة (ثانية)", "Photo slide duration (sec)"), color = palette.textPrimary, fontSize = 13.sp)
            Choices(listOf(5, 8, 12, 20, 30, 60), settings.screensaverPhotoIntervalSec, { "${it}s" }) { sec ->
                update { it.copy(screensaverPhotoIntervalSec = sec) }
            }
            Heading(l("المعلومات المعروضة على شاشة التوقف", "Displayed widgets"), palette)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Toggle(l("ساعة كبيرة", "Big clock"), settings.screensaverShowClock) { update { it.copy(screensaverShowClock = !it.screensaverShowClock) } }
                Toggle(l("الطقس", "Weather"), settings.screensaverShowWeather) { update { it.copy(screensaverShowWeather = !it.screensaverShowWeather) } }
                Toggle(l("التاريخ", "Date"), settings.screensaverShowDate) { update { it.copy(screensaverShowDate = !it.screensaverShowDate) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Toggle(l("الصلاة التالية", "Next prayer"), settings.screensaverShowPrayer) { update { it.copy(screensaverShowPrayer = !it.screensaverShowPrayer) } }
                Toggle(l("المباريات (صفان)", "Matches (2 rows)"), settings.screensaverShowMatches) { update { it.copy(screensaverShowMatches = !it.screensaverShowMatches) } }
                Toggle(l("شريط الأخبار", "News ticker"), settings.screensaverShowNews) { update { it.copy(screensaverShowNews = !it.screensaverShowNews) } }
            }
            Button(onClick = {
                val intent = Intent("android.settings.DREAM_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (runCatching { context.startActivity(intent) }.isFailure) {
                    message = l("إعدادات شاشة التوقف في النظام غير متاحة مباشرة على هذا الجهاز.", "System screensaver settings are not directly exposed on this TV.")
                }
            }) { Text(l("إعدادات شاشة التوقف بالنظام (Dream)", "System screensaver settings")) }
            Text(
                l(
                    "تستخدم شاشة التوقف المصدر المختار هنا فقط، وتنتقل إلى التأثيرات إن لم تتوفر صور. اضغط أي زر على الريموت للعودة.",
                    "Uses only the selected screensaver source; falls back to animations if no photos are available. Press any remote key to wake."
                ),
                color = palette.textSecondary,
                fontSize = 11.sp
            )
        }
                        }
                        3 -> {
        item {
            Heading(l("المظهر واللغة", "Appearance & language"), palette)
            Choices(listOf("ar", "en"), settings.languageCode, { if (it == "ar") "العربية" else "English" }) { lang -> update { it.copy(languageCode = lang) } }
            Choices(AppearanceMode.entries, settings.appearanceMode, { it.name }) { mode -> update { it.copy(appearanceMode = mode) } }
            Choices(MiraThemeId.entries, settings.themeId, { if (isArabic) it.displayNameAr else it.displayName }) { id -> update { it.copy(themeId = id) } }
        }
        item {
            Heading(l("العنوان والخطوط", "Brand & fonts"), palette)
            Toggle(l("عرض اسم MIRA TV في الرئيسية", "Show MIRA TV name on Home"), settings.showMiraTitle) {
                update { it.copy(showMiraTitle = !it.showMiraTitle) }
            }
            Toggle(l("توقيع by MOKHALAD", "Brand signature"), settings.showBrandSignature) { update { s -> s.copy(showBrandSignature = !s.showBrandSignature) } }
            Choices(TitleEffect.entries, settings.titleEffect, { it.name }) { effect -> update { it.copy(titleEffect = effect) } }
            NumberControl(l("حجم العنوان", "Title size"), settings.titleFontSizeSp.toInt(), 24..52, 2) { n -> update { it.copy(titleFontSizeSp = n.toFloat()) } }
            NumberControl(l("حجم النص %", "Text scale %"), (settings.bodyFontScale * 100).toInt(), 85..130, 5) { n -> update { it.copy(bodyFontScale = n / 100f) } }
            Text(l("الخطوط المدمجة", "Built-in fonts"), color = palette.textPrimary, fontSize = 13.sp)
            Choices(BundledFont.entries, settings.bundledFont, { if (isArabic) it.labelAr else it.labelEn }) { chosen ->
                update {
                    it.copy(
                        bundledFont = chosen,
                        customArabicFontPath = null,
                        customEnglishFontPath = null
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Button(onClick = { fontLanguage = "ar"; invokePicker { fontPicker.launch(arrayOf("*/*")) } }) { Text(l("استيراد خط عربي", "Import Arabic font")) } }
                item { Button(onClick = { fontLanguage = "en"; invokePicker { fontPicker.launch(arrayOf("*/*")) } }) { Text(l("استيراد خط إنجليزي", "Import English font")) } }
                item { Button(onClick = { update { it.copy(bundledFont = BundledFont.SYSTEM, customArabicFontPath = null, customEnglishFontPath = null) } }) { Text(l("الخط الافتراضي", "Default fonts")) } }
            }
            Text(
                l(
                    "ملاحظة: الخطوط غير المفتوحة أو التجارية (مثل Dubai وHooj وTeshrin) يمكنك استيراد ملفاتها المُرخصة مباشرةً عبر أزرار الاستيراد أعلاه.",
                    "Note: Import licensed files for proprietary or commercial fonts (such as Dubai, Hooj, or Teshrin) via the import buttons above."
                ),
                color = palette.textSecondary,
                fontSize = 11.sp
            )
        }
                        }
                        4 -> {
        item {
            Heading(l("ودجت الرئيسية", "Home widgets"), palette)
            Toggle(l("إظهار جميع الودجت", "Show widgets"), settings.widgetsEnabled) { update { it.copy(widgetsEnabled = !it.widgetsEnabled) } }
            NumberControl(l("عرض الودجت %","Widget width %"),settings.widgetWidthPercent,25..45){ width -> update { it.copy(widgetWidthPercent=width) } }
            NumberControl(l("شفافية الودجت %","Widget opacity %"),(settings.widgetOpacity*100).toInt(),25..100,5){ v->update{it.copy(widgetOpacity=v/100f)} }
            Choices(WidgetSide.entries,settings.widgetSide,{ side -> if(side == WidgetSide.START)l("بداية الشاشة","Start") else l("نهاية الشاشة","End") }) { side->update{it.copy(widgetSide=side)} }
            Toggle(l("معلومات التطبيق داخل البطاقة البارزة – تصميم هـ", "Featured app details inside card – Hero"),
                settings.heroInfoPlacement != HeroInfoPlacement.NONE) {
                update { it.copy(heroInfoPlacement = if (it.heroInfoPlacement == HeroInfoPlacement.NONE)
                    HeroInfoPlacement.BESIDE else HeroInfoPlacement.NONE) }
            }
            Toggle(l("ترشيحات الأفلام والمسلسلات – تصميم هـ", "Movie and series picks – Hero"),
                settings.heroRecommendationsEnabled) { update { it.copy(heroRecommendationsEnabled = !it.heroRecommendationsEnabled) } }
            HeroRecommendationsSettings(viewModel, palette, isArabic)
            HomeWidget.entries.filterNot { it == HomeWidget.WEATHER }.forEach { id ->
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Text(widgetLabel(id,isArabic),color=palette.textPrimary,modifier=Modifier.weight(1f))
                    Toggle(if(id in settings.visibleWidgets)l("ظاهر","Shown")else l("مخفي","Hidden"),id in settings.visibleWidgets){
                        update{s->s.copy(visibleWidgets=if(id in s.visibleWidgets)s.visibleWidgets-id else s.visibleWidgets+id)}
                    }
                    Button(onClick={onWidget(id)}){Text(l("تخصيص","Configure"))}
                }
            }
        }
                        }
                        5 -> {
        item {
            Heading(l("إدارة التلفاز والتطبيقات", "TV & app management"), palette)
            listOf(MiraNavDestination.INPUTS, MiraNavDestination.APPS, MiraNavDestination.REMOTE, MiraNavDestination.STORAGE, MiraNavDestination.DEVICE).chunked(2).forEach { group ->
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    group.forEach { dest -> Button(onClick={onNavigate(dest)},modifier=Modifier.weight(1f)){Text(if(isArabic)dest.labelAr else dest.labelEn)} }
                }
            }
        }
        item {
            Heading(l("وضع التطبيق واللانشر الافتراضي", "Operation mode & default launcher"), palette)
            Choices(OperationMode.entries, settings.operationMode, { when (it) {
                OperationMode.FULL_LAUNCHER -> l("لانشر فقط", "Launcher")
                OperationMode.OVERLAY_ONLY -> l("لوحة فقط", "Overlay only")
                OperationMode.COMBINED -> l("مدمج", "Combined")
            } }) { mode -> update { it.copy(operationMode = mode) } }
            Text(
                text = if (isDefaultHome) {
                    l("الحالة: MIRA TV هو اللانشر الافتراضي حالياً ✓", "Status: MIRA TV is currently the default launcher ✓")
                } else {
                    l(
                        "الحالة: غير افتراضي (الافتراضي الحالي: ${defaultHomePkg ?: "غير محدد"})",
                        "Status: Not default (current: ${defaultHomePkg ?: "unknown"})"
                    )
                },
                color = if (isDefaultHome) palette.primary else palette.textSecondary,
                fontSize = 13.sp
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Button(onClick = {
                        val roleIntent = viewModel.systemActions.createDefaultHomeRoleIntent()
                        if (roleIntent != null) {
                            runCatching { defaultHomeLauncher.launch(roleIntent) }
                                .onFailure { viewModel.systemActions.openDefaultHomeChooser() }
                        } else if (!isDefaultHome) {
                            if (!viewModel.systemActions.openDefaultHomeChooser()) {
                                message = l("لا يدعم النظام شاشة اختيار اللانشر مباشرة؛ استخدم أوامر ADB في الدليل.", "System home picker unavailable; see ADB_GUIDE.md.")
                            }
                        } else {
                            message = l("MIRA TV مُعيَّن بالفعل كاللانشر الافتراضي.", "MIRA TV is already set as default home.")
                        }
                    }) { Text(l("تعيين كاللانشر الافتراضي", "Set as default launcher")) }
                }
                item { Button(onClick = { viewModel.systemActions.openDefaultHomeChooser() }) { Text(l("اختيار الشاشة الرئيسية", "Choose default home")) } }
                item { Button(onClick = { viewModel.systemActions.openGoogleTvHomeSafe() }) { Text(l("العودة إلى Google TV", "Return to Google TV")) } }
            }
            Toggle(
                l("إعادة فتح MIRA تلقائياً بعد إيقاف التشغيل وإعادته", "Auto-open MIRA after shutdown/reboot"),
                settings.launchHomeOnBoot
            ) { update { it.copy(launchHomeOnBoot = !it.launchHomeOnBoot) } }
            Text(
                text = l(
                    "ملاحظة: يعتمد بقاء اللانشر الافتراضي بعد إعادة التشغيل على سياسة Android 14 / Xiaomi. عند تفعيل الخيار أعلاه (ومنح إذن الظهور فوق التطبيقات أو Accessibility)، يحاول التطبيق إعادة الفتح تلقائياً إذا أعاد التلفاز لانشر النظام. للتثبيت الدائم عبر ADB دون تعطيل Google TV:\ncmd role add-role-holder android.app.role.HOME ${context.packageName}",
                    "Note: Keeping a third-party default launcher across reboots depends on Android 14 / Xiaomi policy. With the toggle enabled (and Overlay or Accessibility permission granted), MIRA attempts to reopen automatically if firmware resets HOME. Permanent non-root ADB command:\ncmd role add-role-holder android.app.role.HOME ${context.packageName}"
                ),
                color = palette.textSecondary,
                fontSize = 11.sp
            )
        }
                        }
                        6 -> {
        item {
            Heading(l("لوحة التحكم العائمة", "Floating control panel"), palette)
            Text(l("حالة الخدمة: ", "Service: ") + if (actualService) l("متصلة", "connected") else l("غير متصلة", "not connected"), color = palette.textSecondary)
            overlayError?.let { Text(it, color = palette.textSecondary, fontSize = 12.sp) }
            Button(onClick = {
                if (!MiraAccessibilityService.requestShowOverlay()) message = l("تعذر فتح اللوحة: تحقق من وضع التشغيل وخدمة إمكانية الوصول.", "Cannot show overlay; check mode and accessibility service.")
            }) { Text(l("اختبار اللوحة", "Test overlay")) }
            Toggle(l("تفعيل اللوحة", "Enable panel"), settings.overlayEnabled) { update { s -> s.copy(overlayEnabled = !s.overlayEnabled) } }
            Choices(OverlaySide.entries, settings.overlaySide, { it.name }) { side -> update { it.copy(overlaySide = side) } }
            NumberControl(l("عرض اللوحة", "Panel width"), settings.overlayWidthDp.toInt(), 280..520, 20) { n -> update { it.copy(overlayWidthDp = n.toFloat()) } }
            NumberControl(l("الشفافية %", "Opacity %"), (settings.overlayAlpha * 100).toInt(), 40..100, 5) { n -> update { it.copy(overlayAlpha = n / 100f) } }
            NumberControl(l("تعتيم الخلفية %", "Backdrop dim %"), (settings.overlayBackdropDim * 100).toInt(), 0..75, 5) { n -> update { it.copy(overlayBackdropDim = n / 100f) } }
            NumberControl(l("حواف اللوحة", "Panel corners"), settings.overlayCornerRadiusDp.toInt(), 0..36, 2) { n -> update { it.copy(overlayCornerRadiusDp = n.toFloat()) } }
            Toggle(l("ضبابية خلف اللوحة إذا دعمها النظام", "Backdrop blur if supported"), settings.overlayBlurEnabled) { update { s -> s.copy(overlayBlurEnabled = !s.overlayBlurEnabled) } }
        }
        item {
            Heading(l("ترتيب الإعدادات السريعة", "Quick settings order"), palette)
            OrderedControls(settings.quickSettingOrder.distinct(), settings.hiddenQuickSettings,
                onOrder = { order -> update { it.copy(quickSettingOrder = order) } },
                onHidden = { hidden -> update { it.copy(hiddenQuickSettings = hidden) } })
        }
                        }
                        7 -> {
        item {
            Heading(l("الأداء والخدمات", "Performance & services"), palette)
            Toggle(l("اقتصاد الذاكرة", "Low-resource mode"), settings.lowResourceMode) { update { s -> s.copy(lowResourceMode = !s.lowResourceMode) } }
            Toggle(l("تعطيل التأثيرات", "Disable effects"), settings.disableAllEffects) { update { s -> s.copy(disableAllEffects = !s.disableAllEffects) } }
            NumberControl(l("سرعة التأثيرات %", "Animation speed %"), (settings.animationSpeedFactor * 100).toInt(), 50..200, 25) { n -> update { it.copy(animationSpeedFactor = n / 100f) } }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Button(onClick = { viewModel.systemActions.openAccessibilitySettings() }) { Text(l("إمكانية الوصول", "Accessibility") + if (capabilities.hasAccessibilityEnabled) " ✓" else " ✕") } }
                item { Button(onClick = { viewModel.systemActions.openUsageAccessSettings() }) { Text(l("بيانات الاستخدام", "Usage access") + if (capabilities.hasUsageStatsPermission) " ✓" else " ✕") } }
                item { Button(onClick = { viewModel.refreshAll() }) { Text(l("تحديث البيانات", "Refresh data")) } }
            }
        }
                        }
                        8 -> {
        item {
            Heading(l("النسخ الاحتياطي", "Backup & restore"), palette)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Button(onClick = { invokePicker { exportPicker.launch("MIRA-TV-settings.json") } }) { Text(l("تصدير JSON", "Export JSON")) } }
                item { Button(onClick = { invokePicker { importPicker.launch(arrayOf("application/json", "text/plain", "*/*")) } }) { Text(l("استيراد JSON", "Import JSON")) } }
                item { Button(onClick = {
                    if (resetArmed) { viewModel.resetAllSettings(); resetArmed = false } else resetArmed = true
                }) { Text(if (resetArmed) l("تأكيد إعادة الضبط", "Confirm reset") else l("إعادة الضبط", "Reset")) } }
                if (resetArmed) item { Button(onClick = { resetArmed = false }) { Text(l("إلغاء", "Cancel")) } }
            }
        }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String, palette: MiraPalette) {
    Text(text, color = palette.primary, fontSize = 20.sp, modifier = Modifier.padding(bottom = 6.dp))
}
@Composable
internal fun <T> Choices(values: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 5.dp)) {
        items(values) { value -> Button(onClick = { onSelect(value) }) { Text((if (value == selected) "✓ " else "") + label(value)) } }
    }
}
@Composable
private fun Toggle(name: String, enabled: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick) { Text((if (enabled) "✓ " else "○ ") + name) }
}
@Composable
internal fun NumberControl(name: String, value: Int, range: IntRange, step: Int = 1, onChange: (Int) -> Unit) {
    var position by remember(value,range) { mutableIntStateOf(value.coerceIn(range)) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var focused by remember { mutableStateOf(false) }
    val colors = androidx.tv.material3.MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    fun change(n: Int) {
        val next = n.coerceIn(range)
        if (next != position) { position = next; onChange(next) }
    }
    // Observe the Slider's own focus target; don't add a second stop for the D-pad.
    // Keep padding and border width stable so focusing a control never jumps the list.
    Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)
        .background(if (focused) colors.primary.copy(alpha = .10f) else Color.Transparent, shape)
        .border(2.dp, if (focused) colors.primary else Color.Transparent, shape)
        .padding(horizontal = 10.dp, vertical = 5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, modifier = Modifier.weight(1f), color = if (focused) colors.primary else colors.onBackground,
                fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal)
            Text(position.toString(), color = if (focused) colors.onPrimary else colors.onBackground,
                modifier = Modifier.background(if (focused) colors.primary else Color.Transparent,
                    RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
        }
        Slider(value=position.toFloat(), onValueChange={ v ->
            change(range.first+((v-range.first)/step.coerceAtLeast(1)).roundToInt()*step.coerceAtLeast(1))
        }, valueRange=range.first.toFloat()..range.last.toFloat(),
            colors=androidx.compose.material3.SliderDefaults.colors(
                thumbColor=androidx.tv.material3.MaterialTheme.colorScheme.primary,
                activeTrackColor=androidx.tv.material3.MaterialTheme.colorScheme.primary,
                inactiveTrackColor=androidx.tv.material3.MaterialTheme.colorScheme.onBackground.copy(alpha=0.25f)
            ),
            modifier=Modifier.fillMaxWidth().onFocusChanged { focused = it.hasFocus }.onPreviewKeyEvent { event ->
                val e=event.nativeKeyEvent
                if(e.keyCode==KeyEvent.KEYCODE_DPAD_LEFT || e.keyCode==KeyEvent.KEYCODE_DPAD_RIGHT){
                    if(e.action==KeyEvent.ACTION_DOWN) {
                        val positive=(e.keyCode==KeyEvent.KEYCODE_DPAD_RIGHT) != rtl
                        change(position+if(positive) step else -step)
                    }; true
                } else false
            })
    }
}
@Composable
private fun OrderedControls(order: List<String>, hidden: Set<String>, onOrder: (List<String>) -> Unit,
    onHidden: (Set<String>) -> Unit, label: (String) -> String = { it.replace('_', ' ') },
    visibilityManagedSeparately: Set<String> = emptySet()) {
    order.forEachIndexed { i, id ->
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label(id), color = androidx.tv.material3.MaterialTheme.colorScheme.onBackground, modifier = Modifier.weight(1f))
            if (id !in visibilityManagedSeparately) {
                Button(onClick = { onHidden(if (id in hidden) hidden - id else hidden + id) }) {
                    Text(if (id in hidden) "○" else "✓")
                }
            }
            Button(onClick = { val list = order.toMutableList(); list.add(i - 1, list.removeAt(i)); onOrder(list) }, enabled = i > 0) { Text("↑") }
            Button(onClick = { val list = order.toMutableList(); list.add(i + 1, list.removeAt(i)); onOrder(list) }, enabled = i < order.lastIndex) { Text("↓") }
        }
    }
}
private fun persistRead(context: Context, uri: Uri): Boolean = runCatching {
    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    true
}.getOrDefault(false)
private fun readLimited(input: java.io.InputStream, max: Int): ByteArray {
    val result = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val len = input.read(buffer)
        if (len < 0) break
        require(result.size() + len <= max) { "File too large" }
        result.write(buffer, 0, len)
    }
    return result.toByteArray()
}
private fun importFont(context: Context, uri: Uri, lang: String): String? = runCatching {
    val bytes = context.contentResolver.openInputStream(uri)?.use { readLimited(it, 8 * 1024 * 1024) } ?: error("No font")
    val candidate = File(context.filesDir, "mira-font-${lang}-${System.currentTimeMillis()}.ttf")
    try {
        candidate.writeBytes(bytes)
        Typeface.createFromFile(candidate)
        // Remove superseded imported file, while failed imports preserve the current font.
        context.filesDir.listFiles()?.filter { it.name.startsWith("mira-font-$lang-") && it != candidate }?.forEach { it.delete() }
        candidate.absolutePath
    } catch (e: Exception) { candidate.delete(); throw e }
}.getOrNull()
