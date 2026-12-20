package com.mokhalad.miratvlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import com.mokhalad.miratvlauncher.settings.HomeWidget
import com.mokhalad.miratvlauncher.settings.WidgetSide
import com.mokhalad.miratvlauncher.settings.WallpaperMode
import com.mokhalad.miratvlauncher.data.supportsAutomatic
import com.mokhalad.miratvlauncher.data.AppChannels
import com.mokhalad.miratvlauncher.data.AppChannel
import coil.compose.AsyncImage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.MainViewModel
import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import com.mokhalad.miratvlauncher.device.ByteFormatter
import com.mokhalad.miratvlauncher.overlay.MiraAccessibilityService
import com.mokhalad.miratvlauncher.overlay.OverlayTab
import com.mokhalad.miratvlauncher.settings.AppLayoutStyle
import com.mokhalad.miratvlauncher.settings.AppSortOrder
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.theme.MiraPalette
import com.mokhalad.miratvlauncher.theme.MiraThemeEngine
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MiraNavDestination(val labelEn: String, val labelAr: String) {
    HOME("Home", "الرئيسية"),
    APPS("Apps", "التطبيقات"),
    INPUTS("Inputs", "المصادر"),
    DEVICE("Device", "الجهاز"),
    STORAGE("Storage", "التخزين"),
    REMOTE("Remote", "الريموت"),
    SETTINGS("Settings", "الإعدادات")
}

@Composable
fun MiraLauncherRoot(
    viewModel: MainViewModel,
    initialDestination: MiraNavDestination = MiraNavDestination.HOME,
    navigationVersion: Int = 0
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val inputs by viewModel.inputs.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val deviceInfo by viewModel.deviceInfo.collectAsStateWithLifecycle()
    val storageSummary by viewModel.storageSummary.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val loadingWallpaper by viewModel.wallpaperLoading.collectAsStateWithLifecycle()
    val ar = settings.languageCode.startsWith("ar")
    val dark = isSystemInDarkTheme()
    val basePalette = remember(settings.themeId, settings.appearanceMode, dark) {
        MiraThemeEngine.resolve(settings.themeId, settings.appearanceMode, systemDark = dark)
    }

    var currentDest by remember(initialDestination, navigationVersion) { mutableStateOf(initialDestination) }
    val accent = rememberWallpaperAccent(settings, currentDest)
    val palette = if (accent != null) basePalette.copy(primary = accent, focusBorder = accent, gradientStart = accent) else basePalette
    var includeHidden by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedContextApp by remember { mutableStateOf<InstalledTvApp?>(null) }
    var movingApp by remember { mutableStateOf<InstalledTvApp?>(null) }
    var popup by remember { mutableStateOf<String?>(null) }
    var widgetConfig by remember { mutableStateOf<HomeWidget?>(null) }
    var clockText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    val network = rememberNetworkIndicator()
    val visibleApps = remember(apps, settings) { viewModel.appRepository.sortAndFilter(apps, settings, "") }

    BackHandler(enabled = currentDest != MiraNavDestination.HOME) {
        currentDest = if (currentDest == MiraNavDestination.SETTINGS) MiraNavDestination.HOME else MiraNavDestination.SETTINGS
    }
    LaunchedEffect(settings.operationMode) {
        if (settings.operationMode == com.mokhalad.miratvlauncher.settings.OperationMode.OVERLAY_ONLY) currentDest = MiraNavDestination.SETTINGS
    }
    LaunchedEffect(ar, settings.clock24Hour) {
        while (true) {
            val locale = if (ar) Locale("ar") else Locale.ENGLISH
            val now = Date()
            clockText = SimpleDateFormat(if(settings.clock24Hour) "HH:mm" else "hh:mm a", locale).format(now)
            dateText = SimpleDateFormat("EEEE, d MMM", locale).format(now)
            delay(15_000L)
        }
    }
    LaunchedEffect(settings.wallpaperMode, settings.onlineWallpaperIntervalMinutes, settings.onlineWallpaperSource, settings.onlineWallpaper?.capturedAt) {
        val interval = settings.onlineWallpaperIntervalMinutes
        if (settings.wallpaperMode != WallpaperMode.ONLINE || interval <= 0 || !settings.onlineWallpaperSource.supportsAutomatic()) return@LaunchedEffect
        val period = interval * 60_000L
        val age = System.currentTimeMillis() - (settings.onlineWallpaper?.capturedAt ?: 0L)
        delay((period - age).coerceIn(0L,period))
        viewModel.refreshOnlineWallpaper()
        // A failed fetch leaves the previous asset and avoids retrying in a tight loop.
        while (true) { delay(period); viewModel.refreshOnlineWallpaper() }
    }
    val density = LocalDensity.current
    CompositionLocalProvider(LocalButtonOpacity provides settings.buttonOpacity, LocalDensity provides Density(density.density, density.fontScale * settings.bodyFontScale.coerceIn(0.85f, 1.3f))) {
        MiraFontTheme(settings) {
            Box(Modifier.fillMaxSize().background(palette.background)) {
                MiraWallpaper(settings, currentDest, palette)
                Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                            MiraTitle(settings, palette)
                            if (settings.showBrandSignature) Text("by MOKHALAD", color = palette.textSecondary, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (currentDest != MiraNavDestination.HOME)
                                TvIconAction(Icons.Default.Home, if (ar) "الرئيسية" else "Home", palette, { currentDest = MiraNavDestination.HOME })
                            TvIconAction(Icons.Default.Wallpaper,
                                if (loadingWallpaper) (if(ar) "جاري تحميل خلفية" else "Fetching wallpaper") else (if (ar) "خلفية جديدة؛ ضغط مطول للإعدادات" else "Next wallpaper; long press for options"),
                                palette, { if (!loadingWallpaper) { if(settings.onlineWallpaperSource.supportsAutomatic()) viewModel.refreshOnlineWallpaper() else popup="wallpaper" } }, onLongClick = { popup = "wallpaper" },
                                tint = if (loadingWallpaper) palette.primary else palette.textPrimary)
                            TvIconAction(Icons.Default.SettingsInputHdmi, if(ar) "المصادر" else "Inputs", palette, { popup = "inputs" })
                            TvIconAction(Icons.Default.Settings, if(ar) "الإعدادات" else "Settings", palette, { currentDest = if (currentDest == MiraNavDestination.SETTINGS) MiraNavDestination.HOME else MiraNavDestination.SETTINGS })
                            if (settings.showWifiStatus) {
                                TvIconAction(
                                    if (network.ethernet) Icons.Default.SettingsEthernet else if (network.wifi) Icons.Default.Wifi else Icons.Default.WifiOff,
                                    if (network.online) (if(ar) "الشبكة متصلة بالإنترنت" else "Internet connected") else (if(ar) "لا يوجد اتصال إنترنت مؤكد" else "No validated internet connection"),
                                    palette, { viewModel.systemActions.openWifiSettings() }, tint = if (network.online) Color(0xFF6DDC9B) else palette.textSecondary)
                            }
                            if (settings.showWeatherCard) HeaderWeather(settings, ar, palette) { widgetConfig = HomeWidget.WEATHER }
                            if (settings.showClock) Column(horizontalAlignment = Alignment.End) {
                                Text(clockText, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                Text(dateText, color = palette.textSecondary, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (currentDest != MiraNavDestination.HOME) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (currentDest != MiraNavDestination.SETTINGS)
                                TvIconAction(Icons.Default.ArrowBack, if(ar) "الرجوع للإعدادات" else "Back to settings", palette, { currentDest = MiraNavDestination.SETTINGS })
                            Text(if(ar) currentDest.labelAr else currentDest.labelEn, color=palette.textPrimary, fontSize=19.sp)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if(statusMsg != null){
                        Row(Modifier.fillMaxWidth().background(palette.surfaceElevated,RoundedCornerShape(10.dp)).padding(6.dp),
                            verticalAlignment=Alignment.CenterVertically){
                            Text(statusMsg.orEmpty(),Modifier.weight(1f),color=palette.primary,fontSize=12.sp)
                            TvIconAction(Icons.Default.Close,if(ar) "إخفاء" else "Dismiss",palette,{viewModel.clearStatusMessage()})
                        }
                    }
                    if(settings.wallpaperMode==WallpaperMode.ONLINE && settings.onlineWallpaper?.source in setOf(com.mokhalad.miratvlauncher.settings.WallpaperSource.PEXELS,com.mokhalad.miratvlauncher.settings.WallpaperSource.PIXABAY)){
                        val asset=settings.onlineWallpaper
                        Text("${asset?.creator.orEmpty()} · ${asset?.source?.name.orEmpty()}",color=palette.textSecondary,fontSize=10.sp)
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (currentDest) {
                            MiraNavDestination.HOME -> {
                                val widgets = settings.widgetsEnabled && settings.visibleWidgets.any { it != HomeWidget.WEATHER }
                                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    val widgetFraction = settings.widgetWidthPercent / 100f
                                    if(widgets && settings.widgetSide == WidgetSide.START)
                                        HomeWidgets(settings,palette,ar,deviceInfo,Modifier.weight(widgetFraction)){widgetConfig=it}
                                    HomeDashboardSection(settings,palette,visibleApps,ar,viewModel,{ selectedContextApp=it },{popup="layout"},
                                        Modifier.weight(if(widgets) 1f-widgetFraction else 1f))
                                    if(widgets && settings.widgetSide == WidgetSide.END)
                                        HomeWidgets(settings,palette,ar,deviceInfo,Modifier.weight(widgetFraction)){widgetConfig=it}
                                }
                            }
                            MiraNavDestination.APPS -> AppsManagerSection(settings,palette,searchQuery,{searchQuery=it},
                                viewModel.appRepository.sortAndFilter(apps,settings,searchQuery,includeHidden),ar,includeHidden,{includeHidden=!includeHidden},
                                viewModel,{selectedContextApp=it})
                            MiraNavDestination.INPUTS -> InputsScreen(inputs,palette,ar,{viewModel.tvInputRepository.switchToInput(it)},
                                {viewModel.systemActions.openInputChooserShortcut()},{id,name,hidden->viewModel.customizeInput(id,name,hidden)},{viewModel.refreshInputs()})
                            MiraNavDestination.DEVICE -> DeviceInfoScreen(deviceInfo,capabilities,palette,ar)
                            MiraNavDestination.STORAGE -> StorageScreen(storageSummary,palette,ar,{viewModel.systemActions.openAppDetails(it)},
                                {viewModel.systemActions.requestUninstall(it)},{viewModel.systemActions.openStorageSettings()})
                            MiraNavDestination.REMOTE -> RemoteKeyTesterScreen(settings,capabilities,palette,ar,viewModel)
                            MiraNavDestination.SETTINGS -> SettingsScreen(settings,capabilities,palette,ar,viewModel,
                                onNavigate={currentDest=it}, onWallpaper={popup="wallpaper"}, onWidget={widgetConfig=it})
                        }
                    }
                }
            }
        }
    }

    CompositionLocalProvider(LocalButtonOpacity provides settings.buttonOpacity) {
    when(popup) {
        "inputs" -> InputPopup(inputs,palette,ar,viewModel,{popup=null},{currentDest=MiraNavDestination.INPUTS})
        "layout" -> LayoutChooser(settings,palette,ar,viewModel){popup=null}
        "wallpaper" -> WallpaperPopup(settings,palette,ar,viewModel){popup=null}
    }
    widgetConfig?.let { id -> WidgetSettingsPanel(id,settings,palette,ar,viewModel){widgetConfig=null} }
    selectedContextApp?.let { app ->
        AppContextDialog(app,settings,palette,ar,
            onDismiss={selectedContextApp=null},
            onOpen={selectedContextApp=null;viewModel.appRepository.launchApp(app.packageName)},
            onToggleFavorite={viewModel.toggleFavorite(app.packageName)},
            onToggleHidden={viewModel.toggleHidden(app.packageName);selectedContextApp=null},
            onStartMove={selectedContextApp=null;currentDest=MiraNavDestination.HOME;movingApp=app},
            onAddFolder={id->viewModel.toggleAppFolder(id,app.packageName)},
            onAppInfo={selectedContextApp=null;viewModel.systemActions.openAppDetails(app.packageName)},
            onUninstall={selectedContextApp=null;viewModel.systemActions.requestUninstall(app.packageName)})
    }
    movingApp?.let { selected ->
        ReorderAppsDialog(visibleApps,selected.packageName,settings,palette,ar,viewModel,
            onCancel={movingApp=null},onCommit={order->viewModel.saveAppOrder(order);movingApp=null})
    }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HomeDashboardSection(settings: MiraSettings, palette: MiraPalette, apps: List<InstalledTvApp>,
    ar: Boolean, viewModel: MainViewModel, onOpenContext: (InstalledTvApp)->Unit, onLayout:()->Unit, modifier: Modifier=Modifier) {
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val columns = homeColumns(settings.layoutStyle, settings.gridColumns, maxWidth.value)
        val context=LocalContext.current
        val channels by produceState<List<AppChannel>?>(null,settings.showAppChannels,apps.map{it.packageName}){
            value=if(settings.showAppChannels) runCatching{AppChannels.load(context)}.getOrDefault(emptyList()) else emptyList()
        }
        val gap = settings.itemSpacingDp.coerceIn(4f,20f).dp
        val favorites = apps.filter { it.packageName in settings.favoritePackages }
        val recent = apps.filter { it.lastUsedTime > 0 }.sortedByDescending { it.lastUsedTime }.take(8)
        LazyVerticalGrid(columns=GridCells.Fixed(columns), modifier=Modifier.fillMaxSize(),
            horizontalArrangement=Arrangement.spacedBy(gap),verticalArrangement=Arrangement.spacedBy(gap),
            contentPadding=PaddingValues(horizontal=4.dp,vertical=8.dp)) {
            val sections=(settings.homeSectionOrder + listOf("favorites","recent","apps","folders")).distinct()
                .filterNot{it in settings.hiddenHomeSections || it=="inputs"}
            sections.forEach { section ->
                when(section) {
                    "favorites" -> if(favorites.isNotEmpty()) item(span={GridItemSpan(maxLineSpan)}) {
                        HomeAppRow(if(ar)"التطبيقات المفضلة" else "Favorites",favorites,settings,palette,viewModel,onOpenContext)
                    }
                    "recent" -> if(recent.isNotEmpty()) item(span={GridItemSpan(maxLineSpan)}) {
                        HomeAppRow(if(ar)"المستخدمة مؤخراً" else "Recently used",recent,settings,palette,viewModel,onOpenContext)
                    }
                    "apps" -> {
                        item(span={GridItemSpan(maxLineSpan)}) {
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Text(if(ar)"التطبيقات (${apps.size})" else "Apps (${apps.size})",color=palette.textPrimary,fontSize=19.sp,modifier=Modifier.weight(1f))
                                if (apps.isEmpty()) Text(if(ar)"لا توجد تطبيقات ظاهرة" else "No visible apps",color=palette.textSecondary,fontSize=12.sp)
                                TvIconAction(when(settings.layoutStyle){ AppLayoutStyle.LIST->Icons.Default.ViewList;AppLayoutStyle.GRID->Icons.Default.GridView;else->Icons.Default.Dashboard },
                                    if(ar)"طريقة العرض" else "App layout",palette,onLayout)
                            }
                        }
                        if(settings.layoutStyle == AppLayoutStyle.HORIZONTAL_ROWS) item(span={GridItemSpan(maxLineSpan)}) {
                            HomeAppRow("", apps, settings, palette, viewModel, onOpenContext)
                        } else items(apps,key={ "home-"+it.packageName }) { app ->
                            TvAppCard(app,settings,palette,viewModel,onOpenContext,Modifier.fillMaxWidth(),
                                compact=settings.layoutStyle==AppLayoutStyle.GRID,listStyle=settings.layoutStyle==AppLayoutStyle.LIST)
                        }
                    }
                    "folders" -> settings.folders.forEach { folder ->
                        val list=folder.packageNames.mapNotNull { p->apps.find{it.packageName==p} }
                        if(list.isNotEmpty()) item(key="folder-"+folder.id,span={GridItemSpan(maxLineSpan)}){
                            HomeAppRow(folder.name,list,settings,palette,viewModel,onOpenContext)
                        }
                    }
                }
            }
            if(settings.showAppChannels) {
                val visible=channels.orEmpty().filter{channel->apps.any{it.packageName==channel.owner}}
                if(visible.isEmpty())item(span={GridItemSpan(maxLineSpan)}){
                    Text(if(channels==null){if(ar)"تحميل قنوات التطبيقات…" else "Loading app channels…"}else{if(ar)"لا توجد قنوات يتيحها نظام التلفاز لهذا اللانشر" else "No channels exposed to this launcher"},color=palette.textSecondary,fontSize=12.sp)
                }
                visible.forEach{channel->item(key="channel-"+channel.id,span={GridItemSpan(maxLineSpan)}){
                    Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Text(channel.name,color=palette.textPrimary,fontSize=16.sp)
                        LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            items(channel.programs){program->
                                Surface(onClick={if(!AppChannels.open(context,channel.owner,program))viewModel.appRepository.launchApp(channel.owner)},
                                    modifier=Modifier.width(180.dp),colors=ClickableSurfaceDefaults.colors(containerColor=palette.surface.copy(alpha=settings.cardOpacity),focusedContainerColor=palette.surfaceElevated)){
                                    Column(Modifier.padding(8.dp)){
                                        if(program.image.isNotBlank())AsyncImage(model=program.image,contentDescription=null,modifier=Modifier.fillMaxWidth().height(90.dp),contentScale=ContentScale.Crop)
                                        Text(program.title,maxLines=2,overflow=TextOverflow.Ellipsis,color=palette.textPrimary,fontSize=12.sp)
                                    }
                                }
                            }
                        }
                    }
                }}
            }
        }
    }
}

fun homeColumns(style: AppLayoutStyle, preferred: Int, widthDp: Float): Int {
    if(style==AppLayoutStyle.LIST) return 1
    val compact=style==AppLayoutStyle.GRID
    val maxFit=(widthDp/(if(compact) 100f else 150f)).toInt().coerceAtLeast(1)
    return minOf(if(compact) (preferred+2).coerceIn(3,9) else preferred.coerceIn(2,7),maxFit)
}

@Composable
private fun HomeAppRow(title:String, apps:List<InstalledTvApp>,settings:MiraSettings,palette:MiraPalette,viewModel:MainViewModel,onContext:(InstalledTvApp)->Unit){
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(title.isNotBlank()) Text(title,color=palette.textPrimary,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(horizontal=4.dp,vertical=4.dp)){
            items(apps,key={it.packageName}){app->TvAppCard(app,settings,palette,viewModel,onContext,Modifier.width(if(settings.layoutStyle==AppLayoutStyle.GRID) 106.dp else if(settings.layoutStyle==AppLayoutStyle.LIST) 180.dp else 196.dp), compact=settings.layoutStyle==AppLayoutStyle.GRID, listStyle=settings.layoutStyle==AppLayoutStyle.LIST)}
        }
    }
}

@Composable
private fun AppsManagerSection(
    settings: MiraSettings,
    palette: MiraPalette,
    query: String,
    onQueryChange: (String) -> Unit,
    apps: List<InstalledTvApp>,
    isArabic: Boolean,
    includeHidden: Boolean,
    onToggleHidden: () -> Unit,
    viewModel: MainViewModel,
    onOpenContext: (InstalledTvApp) -> Unit
) {
    fun l(ar: String, en: String) = if (isArabic) ar else en
    val spacing = settings.itemSpacingDp.coerceIn(4f, 28f).dp
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = query, onValueChange = onQueryChange,
            placeholder = { Text(l("ابحث عن تطبيق", "Search apps")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Button(onClick = onToggleHidden) { Text(if (includeHidden) l("إخفاء المخفية", "Hide hidden") else l("إظهار المخفية", "Show hidden")) } }
            items(AppSortOrder.entries) { order ->
                Button(onClick = { viewModel.updateSettings { it.copy(sortOrder = order) } }) {
                    Text((if (settings.sortOrder == order) "✓ " else "") + order.name.lowercase().replace('_', ' '))
                }
            }
            items(AppLayoutStyle.entries) { style ->
                Button(onClick = { viewModel.updateSettings { it.copy(layoutStyle = style) } }) {
                    Text((if (settings.layoutStyle == style) "✓ " else "") + style.name.lowercase().replace('_', ' '))
                }
            }
        }
        if (apps.isEmpty()) Text(l("لا توجد تطبيقات مطابقة", "No matching apps"), color = palette.textSecondary)
        when (settings.layoutStyle) {
            AppLayoutStyle.CARDS, AppLayoutStyle.GRID -> LazyVerticalGrid(
                columns = GridCells.Fixed(if (settings.layoutStyle == AppLayoutStyle.CARDS) settings.gridColumns.coerceIn(2, 7) else (settings.gridColumns + 2).coerceIn(3, 9)),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                verticalArrangement = Arrangement.spacedBy(spacing)
            ) {
                items(apps, key = { it.packageName }) { app ->
                    TvAppCard(app, settings, palette, viewModel, onOpenContext, Modifier.fillMaxWidth(), compact = settings.layoutStyle == AppLayoutStyle.GRID)
                }
            }
            AppLayoutStyle.LIST -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(apps, key = { it.packageName }) { app ->
                    TvAppCard(app,settings,palette,viewModel,onOpenContext,Modifier.fillMaxWidth(),listStyle=true)
                }
            }
            AppLayoutStyle.HORIZONTAL_ROWS -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing)) {
                items(apps.chunked(settings.gridColumns.coerceIn(2, 7))) { group ->
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                        items(group, key = { it.packageName }) { app -> TvAppCard(app, settings, palette, viewModel, onOpenContext) }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvAppCard(
    app: InstalledTvApp,
    settings: MiraSettings,
    palette: MiraPalette,
    viewModel: MainViewModel,
    onOpenContext: (InstalledTvApp) -> Unit,
    cardModifier: Modifier = Modifier.width(196.dp),
    compact: Boolean = false,
    listStyle: Boolean = false
) {
    val radius=settings.cardCornerRadiusDp.dp
    val shape = RoundedCornerShape(radius)
    val focusShape = if(settings.appFocusShape == com.mokhalad.miratvlauncher.settings.AppFocusShape.ROUND) RoundedCornerShape(50) else RoundedCornerShape(0.dp)
    val background = if(settings.showAppCardBackground) palette.surface.copy(alpha=settings.cardOpacity) else Color.Transparent
    var focused by remember { mutableStateOf(false) }
    val launch = { viewModel.appRepository.launchApp(app.packageName); Unit }
    Surface(onClick=launch,onLongClick={onOpenContext(app)},
        modifier=cardModifier.height(if(listStyle) 60.dp else if(compact) 94.dp else settings.cardHeightDp.dp)
            .onFocusChanged{focused=it.hasFocus}.remoteReleaseClick(launch,{onOpenContext(app)}),
        colors=ClickableSurfaceDefaults.colors(containerColor=background,focusedContainerColor=if(settings.showAppCardBackground) palette.surfaceElevated.copy(alpha=settings.cardOpacity) else Color.Transparent),
        border=ClickableSurfaceDefaults.border(focusedBorder=if(!settings.showAppCardBackground&&!listStyle) Border(BorderStroke(0.dp,Color.Transparent),shape=focusShape) else Border(BorderStroke(3.dp,palette.focusBorder),shape=focusShape)),
        shape=ClickableSurfaceDefaults.shape(shape)){
        AppTileContent(app,settings,palette,viewModel,compact,listStyle,focused)
    }
}

@Composable
internal fun AppTileContent(app:InstalledTvApp,settings:MiraSettings,palette:MiraPalette,viewModel:MainViewModel,compact:Boolean,listStyle:Boolean,focused:Boolean=false){
    val iconOnly = compact || listStyle || !settings.showAppCardBackground
    val bitmap by produceState<ImageBitmap?>(null,app.packageName,iconOnly){
        value=withContext(Dispatchers.IO){
            val drawable=if(iconOnly)viewModel.appRepository.getAppIcon(app.packageName) else viewModel.appRepository.getAppBannerOrIcon(app.packageName)
            runCatching{drawable?.let { synchronized(it){it.toBitmap(width=if(iconOnly)96 else 240,height=if(iconOnly)96 else 135).asImageBitmap()} }}.getOrNull()
        }
    }
    if(listStyle){
        Row(Modifier.fillMaxSize().padding(horizontal=12.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)).background(if(settings.showAppCardBackground) palette.surfaceElevated.copy(alpha=settings.cardOpacity) else Color.Transparent),contentAlignment=Alignment.Center){
                bitmap?.let{Image(it,app.label,contentScale=ContentScale.Fit,modifier=Modifier.fillMaxSize())}
                    ?:Text(app.label.take(2),color=palette.primary)
            }
            Text(app.label,color=palette.textPrimary,fontSize=15.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
            if(app.packageName in settings.favoritePackages)Icon(Icons.Default.Star,null,tint=palette.primary,modifier=Modifier.size(18.dp))
            if(app.packageName in settings.hiddenPackages)Icon(Icons.Default.VisibilityOff,null,tint=palette.textSecondary,modifier=Modifier.size(18.dp))
        }
    }else{
        Column(Modifier.fillMaxSize().padding(8.dp),verticalArrangement=Arrangement.SpaceBetween){
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(9.dp)).background(if(settings.showAppCardBackground) palette.surfaceElevated.copy(alpha=settings.cardOpacity) else Color.Transparent),contentAlignment=Alignment.Center){
                if(!settings.showAppCardBackground){
                    val marker=if(settings.appFocusShape==com.mokhalad.miratvlauncher.settings.AppFocusShape.ROUND) androidx.compose.foundation.shape.CircleShape else RoundedCornerShape(0.dp)
                    Box(Modifier.fillMaxHeight(.94f).aspectRatio(1f).then(if(focused) Modifier.border(3.dp,palette.focusBorder,marker) else Modifier).padding(5.dp),contentAlignment=Alignment.Center){
                        bitmap?.let{Image(it,app.label,contentScale=ContentScale.Fit,modifier=Modifier.fillMaxSize())}?:Text(app.label.take(2).uppercase(),color=palette.primary)
                    }
                }else bitmap?.let{Image(it,app.label,contentScale=ContentScale.Fit,modifier=Modifier.fillMaxSize())}
                    ?:Text(app.label.take(2).uppercase(),color=palette.primary,fontWeight=FontWeight.Bold)
            }
            Spacer(Modifier.height(5.dp))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(app.label,color=palette.textPrimary,fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                if(app.packageName in settings.favoritePackages)Icon(Icons.Default.Star,null,tint=palette.primary,modifier=Modifier.size(15.dp))
                if(app.packageName in settings.hiddenPackages)Icon(Icons.Default.VisibilityOff,null,tint=palette.textSecondary,modifier=Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun AppContextDialog(app:InstalledTvApp,settings:MiraSettings,palette:MiraPalette,isArabic:Boolean,
    onDismiss:()->Unit,onOpen:()->Unit,onToggleFavorite:()->Unit,onToggleHidden:()->Unit,onStartMove:()->Unit,
    onAddFolder:(String)->Unit,onAppInfo:()->Unit,onUninstall:()->Unit){
    fun l(a:String,e:String)=if(isArabic)a else e
    FloatingMenu(app.label,palette,isArabic,onDismiss){
        Text("${app.packageName} · v${app.versionName} · ${ByteFormatter.format(app.estimatedApkSizeBytes)}",color=palette.textSecondary,fontSize=12.sp)
        Button(onClick=onOpen,modifier=Modifier.fillMaxWidth()){Text(l("فتح التطبيق","Open app"))}
        Button(onClick=onToggleFavorite,modifier=Modifier.fillMaxWidth()){Text(if(app.packageName in settings.favoritePackages)l("إزالة من المفضلة","Remove from favorites")else l("إضافة للمفضلة","Add to favorites"))}
        Button(onClick=onStartMove,enabled=app.packageName !in settings.hiddenPackages,modifier=Modifier.fillMaxWidth()){
            Icon(Icons.Default.OpenWith,null);Spacer(Modifier.width(10.dp));Text(l("تحريك التطبيق","Move app"))
        }
        Button(onClick=onToggleHidden,modifier=Modifier.fillMaxWidth()){Text(if(app.packageName in settings.hiddenPackages)l("إظهار التطبيق","Show app")else l("إخفاء التطبيق","Hide app"))}
        settings.folders.forEach{folder->Button(onClick={onAddFolder(folder.id)}){Text((if(app.packageName in folder.packageNames)"− " else "+ ")+folder.name)}}
        Button(onClick=onAppInfo,modifier=Modifier.fillMaxWidth()){Text(l("معلومات التطبيق ومسح الكاش","App info & cache"))}
        if(!app.isSystemApp)Button(onClick=onUninstall,modifier=Modifier.fillMaxWidth()){Text(l("إزالة التثبيت","Uninstall"))}
    }
}
