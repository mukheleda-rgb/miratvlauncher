package com.mokhalad.miratvlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import com.mokhalad.miratvlauncher.settings.HomeWidget
import com.mokhalad.miratvlauncher.settings.HomeRowAlignment
import com.mokhalad.miratvlauncher.settings.homeBrandCaption
import com.mokhalad.miratvlauncher.settings.showsRecentHomeApps
import com.mokhalad.miratvlauncher.settings.HomeDesign
import com.mokhalad.miratvlauncher.settings.resolvedHomeClockSize
import com.mokhalad.miratvlauncher.settings.WidgetSide
import com.mokhalad.miratvlauncher.settings.WallpaperMode
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mokhalad.miratvlauncher.data.wallpaperDelayMs
import com.mokhalad.miratvlauncher.data.displayName
import com.mokhalad.miratvlauncher.data.supportsAutomatic
import com.mokhalad.miratvlauncher.data.AppChannels
import com.mokhalad.miratvlauncher.data.AppChannel
import com.mokhalad.miratvlauncher.data.ChannelProgramEntry
import com.mokhalad.miratvlauncher.data.channelProgramEntries
import com.mokhalad.miratvlauncher.data.channelsByVisibleApp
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.mokhalad.miratvlauncher.settings.AppTileStyle
import com.mokhalad.miratvlauncher.settings.AppFocusShape
import com.mokhalad.miratvlauncher.settings.nextRotationIndex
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
import com.mokhalad.miratvlauncher.settings.label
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

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun MiraLauncherRoot(
    viewModel: MainViewModel,
    initialDestination: MiraNavDestination = MiraNavDestination.HOME,
    navigationVersion: Int = 0,
    lastInteractionMs: Long = 0L,
    onUserActivity: () -> Unit = {}
) {
    val receiverContext = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val inputs by viewModel.inputs.collectAsStateWithLifecycle()
    val capabilities by viewModel.capabilities.collectAsStateWithLifecycle()
    val deviceInfo by viewModel.deviceInfo.collectAsStateWithLifecycle()
    val storageSummary by viewModel.storageSummary.collectAsStateWithLifecycle()
    val statusMsg by viewModel.statusMessage.collectAsStateWithLifecycle()
    val loadingWallpaper by viewModel.wallpaperLoading.collectAsStateWithLifecycle()
    val sportsKey by viewModel.sportsKey.collectAsStateWithLifecycle()
    val ar = settings.languageCode.startsWith("ar")
    val dark = isSystemInDarkTheme()
    val basePalette = remember(settings.themeId, settings.appearanceMode, dark) {
        MiraThemeEngine.resolve(settings.themeId, settings.appearanceMode, systemDark = dark)
    }

    var currentDest by remember(initialDestination, navigationVersion) { mutableStateOf(initialDestination) }
    val design = if (currentDest == MiraNavDestination.HOME) settings.homeDesign else HomeDesign.CLASSIC
    val accent = rememberWallpaperAccent(settings, currentDest)
    val palette = if (accent != null) basePalette.copy(primary = accent, focusBorder = accent, gradientStart = accent) else basePalette
    var includeHidden by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedContextApp by remember { mutableStateOf<InstalledTvApp?>(null) }
    var selectedContextSection by remember { mutableStateOf("apps") }
    var moveDraft by remember { mutableStateOf<InlineMove?>(null) }
    var homeQuery by remember { mutableStateOf("") }
    var popup by remember { mutableStateOf<String?>(null) }
    var widgetConfig by remember { mutableStateOf<HomeWidget?>(null) }
    var screensaverActive by remember { mutableStateOf(false) }
    var clockText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    val network = rememberNetworkIndicator()
    val allVisibleApps = remember(apps, settings) { viewModel.appRepository.sortAndFilter(apps, settings, "") }
    val visibleApps = remember(apps,settings,homeQuery) { viewModel.appRepository.sortAndFilter(apps,settings,homeQuery) }
    val managerApps=remember(apps,settings,searchQuery,includeHidden){viewModel.appRepository.sortAndFilter(apps,settings,searchQuery,includeHidden)}
    fun contextFor(app:InstalledTvApp,section:String){selectedContextSection=section;selectedContextApp=app}
    fun startMove(app:InstalledTvApp){
        val section=selectedContextSection
        val ordered=when{
            section=="manager"->managerApps
            section=="favorites"->allVisibleApps.filter{it.packageName in settings.favoritePackages}
            section.startsWith("folder:")->settings.folders.firstOrNull{it.id==section.removePrefix("folder:")}?.packageNames.orEmpty().mapNotNull{id->visibleApps.find{it.packageName==id}}
            else->visibleApps
        }.map{it.packageName}
        if(app.packageName in ordered){moveDraft=InlineMove(section,app.packageName,ordered)}
        selectedContextApp=null
    }
    fun commitMove(){
        val draft=moveDraft ?: return
        if(draft.section.startsWith("folder:")){
            val id=draft.section.removePrefix("folder:")
            viewModel.updateSettings{current->current.copy(folders=current.folders.map{folder->
                if(folder.id==id)folder.copy(packageNames=applySubsetOrder(folder.packageNames,draft.order))else folder
            })}
        }else {
            val full=if(draft.section=="manager")viewModel.appRepository.sortAndFilter(apps,settings,"",includeHidden).map{it.packageName} else allVisibleApps.map{it.packageName}
            viewModel.saveAppOrder(applySubsetOrder(full,draft.order))
        }
        moveDraft=null
    }
    BackHandler(enabled=moveDraft!=null){moveDraft=null}

    BackHandler(enabled = moveDraft==null && currentDest != MiraNavDestination.HOME) {
        currentDest = if (currentDest == MiraNavDestination.SETTINGS) MiraNavDestination.HOME else MiraNavDestination.SETTINGS
    }
    LaunchedEffect(currentDest){moveDraft=null;homeQuery="";searchQuery=""}
    LaunchedEffect(settings.wallpaperMode,settings.rotatingWallpapers){
        if(settings.wallpaperMode==WallpaperMode.ROTATING && settings.rotatingWallpapers.size>1){
            while(true){delay(30*60_000L);viewModel.updateSettings{it.copy(wallpaperRotationIndex=nextRotationIndex(it.wallpaperRotationIndex,it.rotatingWallpapers.size))}}
        }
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
    val wallpaperLifecycle=LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(
        wallpaperLifecycle,
        settings.screensaverEnabled,
        settings.screensaverIdleMinutes,
        lastInteractionMs,
        screensaverActive,
        currentDest,
        popup,
        widgetConfig,
        selectedContextApp
    ) {
        if (!settings.screensaverEnabled || settings.screensaverIdleMinutes <= 0 || screensaverActive) return@LaunchedEffect
        if (currentDest != MiraNavDestination.HOME || popup != null || widgetConfig != null || selectedContextApp != null) return@LaunchedEffect
        wallpaperLifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val timeoutMs = settings.screensaverIdleMinutes.coerceIn(1, 60) * 60_000L
            val elapsed = (System.currentTimeMillis() - lastInteractionMs).coerceAtLeast(0L)
            val wait = (timeoutMs - elapsed).coerceAtLeast(0L)
            delay(wait)
            screensaverActive = true
        }
    }
    LaunchedEffect(wallpaperLifecycle,settings.wallpaperMode, settings.onlineWallpaperIntervalMinutes, settings.onlineWallpaperSource,
        settings.onlineWallpaper?.capturedAt,settings.onlineWallpaper?.source) {
        val interval = settings.onlineWallpaperIntervalMinutes
        if (settings.wallpaperMode != WallpaperMode.ONLINE || interval <= 0 || !settings.onlineWallpaperSource.supportsAutomatic()) return@LaunchedEffect
        wallpaperLifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // Recalculate on resume using the persisted last-success timestamp.
            val captured=settings.onlineWallpaper?.takeIf{it.source==settings.onlineWallpaperSource}?.capturedAt ?: 0L
            delay(wallpaperDelayMs(interval,captured,System.currentTimeMillis()))
            while(true){
                viewModel.refreshOnlineWallpaper(automatic=true)?.join()
                // Success changes capturedAt and restarts this effect. Failure backs off.
                delay((interval*60_000L).coerceIn(60_000L,5*60_000L))
            }
        }
    }
    val density = LocalDensity.current
    CompositionLocalProvider(LocalButtonOpacity provides settings.buttonOpacity, LocalDensity provides Density(density.density, density.fontScale * settings.bodyFontScale.coerceIn(0.85f, 1.3f))) {
        MiraFontTheme(settings, paletteOverride = palette) {
            Box(Modifier.fillMaxSize().background(palette.background).semantics { testTagsAsResourceId = true }) {
                if (design != HomeDesign.CLASSIC && palette.isDark)
                    HomeDesignBackdrop(design, palette)
                MiraWallpaper(settings, currentDest, palette)
                Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 14.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                            if (design in setOf(HomeDesign.MAIN, HomeDesign.TIMELINE, HomeDesign.HERO)) {
                                BoxWithConstraints {
                                    val clockLimit = if (settings.showWeatherCard)
                                        (maxWidth.value * .20f).coerceIn(16f, 120f) else 120f
                                    Row(verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        HomeDesignClock(settings, palette, clockText, dateText,
                                            { widgetConfig = HomeWidget.WEATHER }, includeWeather = false,
                                            maxClockSp = clockLimit, reserveClockSpace = true)
                                        if (settings.showWeatherCard)
                                            HeaderWeather(settings, ar, palette) { widgetConfig = HomeWidget.WEATHER }
                                    }
                                }
                                settings.homeBrandCaption().takeIf { it.isNotEmpty() }?.let { caption ->
                                    Text(caption, color = palette.textSecondary, fontSize = 10.sp)
                                }
                            } else {
                                if (currentDest != MiraNavDestination.HOME || settings.showMiraTitle)
                                    MiraTitle(settings, palette)
                                if (settings.showBrandSignature) Text("by MOKHALAD", color = palette.textSecondary, fontSize = 10.sp)
                            }
                        }
                        CompositionLocalProvider(LocalCompactHeader provides true) {
                        Row(Modifier.testTag("top-controls"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(HEADER_CONTROL_GAP_DP.dp)) {
                            if (currentDest == MiraNavDestination.HOME) {
                                TvIconAction(Icons.Default.Search, if (ar) "بحث عن تطبيق" else "Search apps", palette,
                                    { popup = "search" }, onLongClick = { homeQuery = "" },
                                    tint = if (homeQuery.isNotBlank()) palette.primary else palette.textPrimary)
                                val homeLayout = settings.forHomeDesign().layoutStyle
                                TvIconAction(when (homeLayout) {
                                    AppLayoutStyle.LIST -> Icons.Default.ViewList
                                    AppLayoutStyle.HORIZONTAL_ROWS -> Icons.Default.ViewStream
                                    else -> Icons.Default.GridView
                                }, if (ar) "طريقة العرض" else "App layout", palette, { popup = "layout" })
                            TvIconAction(Icons.Default.Bedtime,
                                if (ar) "شاشة التوقف؛ ضغط مطول للإعدادات" else "Screensaver; long press for settings",
                                palette, { screensaverActive = true },
                                onLongClick = { popup = "screensaver-settings" })
                            TvIconAction(Icons.Default.Wallpaper,
                                if (loadingWallpaper) (if(ar) "جاري تحميل خلفية" else "Fetching wallpaper") else (if (ar) "خلفية جديدة؛ ضغط مطول للإعدادات" else "Next wallpaper; long press for options"),
                                palette, { if (!loadingWallpaper) viewModel.nextWallpaper() }, onLongClick = { popup = "wallpaper" },
                                tint = if (loadingWallpaper) palette.primary else palette.textPrimary)
                            val openReceiver: () -> Unit = {
                                receiverContext.startActivity(android.content.Intent(receiverContext,
                                    com.mokhalad.miratvlauncher.streaming.ReceiveStreamActivity::class.java))
                            }
                            // Use the explicit touch/air-mouse and D-pad handler for the new receiver.
                            TvIconAction(Icons.Default.Cast, if (ar) "استقبال البث" else "Receive stream", palette,
                                openReceiver, onLongClick = openReceiver)
                            TvIconAction(Icons.Default.SettingsInputHdmi, if(ar) "المصادر" else "Inputs", palette, { popup = "inputs" })
                            TvIconAction(Icons.Default.Settings, if(ar) "الإعدادات" else "Settings", palette, { currentDest = if (currentDest == MiraNavDestination.SETTINGS) MiraNavDestination.HOME else MiraNavDestination.SETTINGS })
                            if (settings.showWifiStatus) {
                                TvIconAction(
                                    if (network.ethernet) Icons.Default.SettingsEthernet else if (network.wifi) Icons.Default.Wifi else Icons.Default.WifiOff,
                                    if (network.online) (if(ar) "الشبكة متصلة بالإنترنت" else "Internet connected") else (if(ar) "لا يوجد اتصال إنترنت مؤكد" else "No validated internet connection"),
                                    palette, { viewModel.systemActions.openWifiSettings() }, tint = if (network.online) Color(0xFF6DDC9B) else palette.textSecondary)
                            }
                            } else {
                                TvIconAction(Icons.Default.Home, if (ar) "الرئيسية" else "Home", palette,
                                    { currentDest = MiraNavDestination.HOME })
                            }
                            if (settings.showWeatherCard && design == HomeDesign.CLASSIC)
                                HeaderWeather(settings, ar, palette) { widgetConfig = HomeWidget.WEATHER }
                            if (settings.showClock && design == HomeDesign.CLASSIC) Column(horizontalAlignment = Alignment.End) {
                                Text(clockText, modifier = Modifier.testTag("mira-clock"), color = palette.textPrimary, fontSize = headerClockSizeSp(settings, currentDest).sp, fontWeight = FontWeight.SemiBold)
                                Text(dateText, color = palette.textSecondary, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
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
                    if(settings.wallpaperMode==WallpaperMode.ONLINE && settings.onlineWallpaper != null){
                        val asset=settings.onlineWallpaper
                        Text("${asset?.creator.orEmpty()} · ${asset?.source?.displayName().orEmpty()}",color=palette.textSecondary,fontSize=10.sp)
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (currentDest) {
                            MiraNavDestination.HOME -> {
                                val widgets = settings.widgetsEnabled && settings.visibleWidgets.any { it != HomeWidget.WEATHER }
                                val homeSettings = settings.forHomeDesign()
                                val favorites = allVisibleApps.filter { it.packageName in settings.favoritePackages }
                                val beforeApps: (@Composable (Int) -> Unit)? = when (design) {
                                    HomeDesign.MAIN, HomeDesign.TIMELINE -> ({ height ->
                                        HomeDesignWidgetStrip(settings, palette, ar, deviceInfo, sportsKey,
                                            heightDp = height) { widgetConfig = it }
                                    })
                                    HomeDesign.ZEN -> ({ height ->
                                        ZenIntro(settings, palette, ar, clockText, dateText,
                                            deviceInfo, sportsKey, height) { widgetConfig = it }
                                    })
                                    HomeDesign.BENTO -> ({ height ->
                                        BentoIntro(settings, palette, ar, clockText, dateText,
                                            deviceInfo, sportsKey, height) { widgetConfig = it }
                                    })
                                    else -> null
                                }
                                val afterFavorites: (@Composable () -> Unit)? =
                                    if (design == HomeDesign.HERO) ({
                                        HomeDesignWidgetStrip(settings, palette, ar, deviceInfo, sportsKey) { widgetConfig = it }
                                    }) else null
                                val dashboard: @Composable (Modifier) -> Unit = { modifier ->
                                    HomeDashboardSection(homeSettings, palette, visibleApps, ar, viewModel,
                                        ::contextFor, { popup = "layout" }, modifier, homeQuery, { homeQuery = it },
                                        favorites, moveDraft, { moveDraft = it }, ::commitMove, { moveDraft = null },
                                        beforeApps, afterFavorites, allVisibleApps, storageSummary)
                                }
                                when (design) {
                                    HomeDesign.CLASSIC -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                        val widgetFraction = settings.widgetWidthPercent / 100f
                                        if (settings.widgetSide == WidgetSide.START) {
                                            if (widgets) HomeWidgets(settings, palette, ar, deviceInfo, Modifier.weight(widgetFraction), sportsKey) { widgetConfig = it }
                                            else Spacer(Modifier.weight(widgetFraction).fillMaxHeight())
                                        }
                                        dashboard(Modifier.weight(1f - widgetFraction))
                                        if (settings.widgetSide == WidgetSide.END) {
                                            if (widgets) HomeWidgets(settings, palette, ar, deviceInfo, Modifier.weight(widgetFraction), sportsKey) { widgetConfig = it }
                                            else Spacer(Modifier.weight(widgetFraction).fillMaxHeight())
                                        }
                                    }
                                    HomeDesign.SPLIT -> Row(Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                        // The reference puts the information panel at the reading start (right in Arabic).
                                        val showPanelContent = widgets || settings.showClock || settings.showWeatherCard
                                        Column(
                                            Modifier.weight(.29f).fillMaxHeight()
                                                .then(if (showPanelContent) Modifier.background(
                                                    palette.surface.copy(alpha = settings.widgetOpacity), RoundedCornerShape(18.dp)) else Modifier)
                                                .padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (settings.showClock || settings.showWeatherCard) BoxWithConstraints(Modifier.fillMaxWidth()) {
                                                val clockFraction = if (!settings.showWeatherCard) .34f
                                                    else if (settings.clock24Hour) .18f else .14f
                                                val maxClockSp = (maxWidth.value * clockFraction).coerceIn(18f, 120f)
                                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                                    if (settings.showClock)
                                                        HomeDesignClock(settings, palette, clockText, dateText,
                                                            { widgetConfig = HomeWidget.WEATHER }, Modifier.weight(1f),
                                                            includeWeather = false, maxClockSp = maxClockSp)
                                                    if (settings.showWeatherCard) Box(Modifier.weight(if (settings.showClock) .75f else 1f)) {
                                                        HeaderWeather(settings, ar, palette) { widgetConfig = HomeWidget.WEATHER }
                                                    }
                                                }
                                            }
                                            if (widgets) HomeWidgets(settings, palette, ar, deviceInfo,
                                                Modifier.weight(1f), sportsKey) { widgetConfig = it }
                                        }
                                        Column(Modifier.weight(.71f),
                                            verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Text(if (ar) "التطبيقات" else "Apps", color = palette.primary,
                                                    fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.weight(1f))
                                                TvIconAction(Icons.Default.Shop, if (ar) "المتجر" else "Store", palette,
                                                    { viewModel.systemActions.openPlayStore() })
                                            }
                                            dashboard(Modifier.weight(1f))
                                        }
                                    }
                                    HomeDesign.HERO -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        HeroSidebar(settings, palette, ar, viewModel, Modifier.weight(.25f))
                                        dashboard(Modifier.weight(.75f))
                                    }
                                    HomeDesign.MAIN, HomeDesign.TIMELINE, HomeDesign.ZEN, HomeDesign.BENTO -> dashboard(Modifier.fillMaxSize())
                                }
                            }
                            MiraNavDestination.APPS -> AppsManagerSection(settings,palette,searchQuery,{searchQuery=it},
                                managerApps,ar,includeHidden,{includeHidden=!includeHidden},
                                viewModel,{contextFor(it,"manager")},moveDraft,{moveDraft=it},::commitMove,{moveDraft=null})
                            MiraNavDestination.INPUTS -> InputsScreen(inputs,palette,ar,{viewModel.tvInputRepository.switchToInput(it)},
                                {viewModel.systemActions.openInputChooserShortcut()},{id,name,hidden->viewModel.customizeInput(id,name,hidden)},{viewModel.refreshInputs()})
                            MiraNavDestination.DEVICE -> DeviceInfoScreen(deviceInfo,capabilities,palette,ar)
                            MiraNavDestination.STORAGE -> StorageScreen(storageSummary,palette,ar,{viewModel.systemActions.openAppDetails(it)},
                                {viewModel.systemActions.requestUninstall(it)},{viewModel.systemActions.openStorageSettings()})
                            MiraNavDestination.REMOTE -> RemoteKeyTesterScreen(settings,capabilities,palette,ar,viewModel)
                            MiraNavDestination.SETTINGS -> SettingsScreen(
                                settings, capabilities, palette, ar, viewModel,
                                onNavigate = { currentDest = it },
                                onWallpaper = { popup = "wallpaper" },
                                onWidget = { widgetConfig = it },
                                onOpenScreensaver = { screensaverActive = true }
                            )
                        }
                    }
                }

                // Render all popups/dialogs INSIDE MiraFontTheme so custom fonts and contrast colors apply everywhere.
                when(popup) {
                    "screensaver-settings" -> ScreensaverSettingsPopup(settings, palette, ar,
                        { transform -> viewModel.updateSettings(transform) },
                        onPreview = { popup = null; screensaverActive = true },
                        onDismiss = { popup = null })
                    "inputs" -> InputPopup(inputs,palette,ar,viewModel,{popup=null},{currentDest=MiraNavDestination.INPUTS})
                    "layout" -> LayoutChooser(settings,palette,ar,viewModel){popup=null}
                    "search" -> HomeSearchPopup(homeQuery, { homeQuery = it }, palette, ar) { popup = null }
                    "hero-matches", "hero-news" -> {
                        val id = if (popup == "hero-matches") HomeWidget.MATCHES else HomeWidget.NEWS
                        FloatingMenu(widgetLabel(id, ar), palette, ar, { popup = null }) {
                            DesignWidgetBody(id, settings, palette, ar, deviceInfo, sportsKey)
                            Button(onClick = { popup = null; widgetConfig = id }) {
                                Text(if (ar) "إعدادات الودجت" else "Widget settings")
                            }
                        }
                    }
                    "wallpaper" -> WallpaperPopup(settings,palette,ar,viewModel){popup=null}
                }
                widgetConfig?.let { id -> WidgetSettingsPanel(id,settings,palette,ar,viewModel){widgetConfig=null} }
                selectedContextApp?.let { app ->
                    AppContextDialog(app,settings,palette,ar,
                        onDismiss={selectedContextApp=null},
                        onOpen={selectedContextApp=null;viewModel.appRepository.launchApp(app.packageName)},
                        onToggleFavorite={viewModel.toggleFavorite(app.packageName)},
                        onToggleHidden={viewModel.toggleHidden(app.packageName);selectedContextApp=null},
                        onStartMove={startMove(app)},
                        canMove=selectedContextSection!="recent",
                        onAddFolder={id->viewModel.toggleAppFolder(id,app.packageName)},
                        onAppInfo={selectedContextApp=null;viewModel.systemActions.openAppDetails(app.packageName)},
                        onUninstall={selectedContextApp=null;viewModel.systemActions.requestUninstall(app.packageName)})
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = screensaverActive,
                    enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(600)),
                    exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(350))
                ) {
                    MiraScreensaver(
                        settings = settings,
                        palette = palette,
                        isArabic = ar,
                        sportsKey = sportsKey,
                        onDismiss = {
                            screensaverActive = false
                            onUserActivity()
                        }
                    )
                }
            }
        }
    }
}

internal const val HEADER_CONTROL_GAP_DP = 2
internal const val SETTINGS_HEADER_CLOCK_SP = 28f

internal fun headerClockSizeSp(settings: MiraSettings, destination: MiraNavDestination): Float =
    if (destination == MiraNavDestination.HOME) settings.resolvedHomeClockSize(settings.homeDesign)
    else SETTINGS_HEADER_CLOCK_SP

private fun orderedForMove(apps:List<InstalledTvApp>,draft:InlineMove?):List<InstalledTvApp>{
    if(draft==null)return apps
    val map=apps.associateBy{it.packageName}
    return draft.order.mapNotNull{map[it]}+apps.filterNot{it.packageName in draft.order}
}

internal fun scrollingHomeSections(settings:MiraSettings):List<String> =
    (settings.homeSectionOrder+listOf("recent","apps","folders")).distinct().filterNot{
        it in settings.hiddenHomeSections||it=="inputs"||it=="favorites"
    }

fun tileWidth(settings:MiraSettings):Float=if(settings.appTileStyle==AppTileStyle.ICON) settings.appIconSizeDp+24f else settings.cardWidthDp
fun tileHeight(settings:MiraSettings,listStyle:Boolean):Float=if(listStyle){
    if(settings.appTileStyle==AppTileStyle.ICON)settings.appIconSizeDp+14f else (settings.cardHeightDp*.65f).coerceAtLeast(68f)
}else if(settings.appTileStyle==AppTileStyle.ICON)settings.appIconSizeDp+32f else settings.cardHeightDp

/** Grid column count respects the tile width and actual home area, independently of appearance. */
fun homeColumns(settings:MiraSettings,widthDp:Float):Int {
    if(settings.layoutStyle==AppLayoutStyle.LIST || settings.layoutStyle==AppLayoutStyle.HORIZONTAL_ROWS)return 1
    val width=tileWidth(settings)
    return minOf(settings.gridColumns,( (widthDp+settings.itemSpacingDp)/(width+settings.itemSpacingDp) ).toInt().coerceAtLeast(1))
}
// retained for callers/tests of legacy layouts
fun homeColumns(style: AppLayoutStyle, preferred: Int, widthDp: Float): Int {
    if(style==AppLayoutStyle.LIST) return 1
    val compact=style==AppLayoutStyle.GRID
    val maxFit=(widthDp/(if(compact) 100f else 150f)).toInt().coerceAtLeast(1)
    return minOf(if(compact) (preferred+2).coerceIn(3,9) else preferred.coerceIn(2,7),maxFit)
}

@Composable
private fun MoveStatus(draft:InlineMove,ar:Boolean,palette:MiraPalette,onConfirm:()->Unit,onCancel:()->Unit){
    Row(Modifier.fillMaxWidth().background(palette.surface.copy(alpha=.86f),RoundedCornerShape(10.dp)).padding(6.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        Icon(Icons.Default.OpenWith,null,tint=palette.primary,modifier=Modifier.size(21.dp))
        Text(if(ar)"تحريك ${draft.index+1}/${draft.order.size} · الأسهم للتحريك، OK للحفظ، رجوع للإلغاء" else "Move ${draft.index+1}/${draft.order.size} · arrows move · OK saves · Back cancels",
            fontSize=12.sp,color=palette.textPrimary,modifier=Modifier.weight(1f))
        Button(onClick=onCancel){Text(if(ar)"إلغاء" else "Cancel")}
        Button(onClick=onConfirm){Text(if(ar)"حفظ" else "Save")}
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HomeDashboardSection(settings:MiraSettings,palette:MiraPalette,apps:List<InstalledTvApp>,
    ar:Boolean,viewModel:MainViewModel,onOpenContext:(InstalledTvApp,String)->Unit,onLayout:()->Unit,
    modifier:Modifier=Modifier,query:String,onQueryChange:(String)->Unit,pinnedFavorites:List<InstalledTvApp>,
    draft:InlineMove?,onDraftChange:(InlineMove)->Unit,onConfirm:()->Unit,onCancel:()->Unit,
    beforeApps:(@Composable (Int) -> Unit)? = null, afterFavorites:(@Composable () -> Unit)? = null, recentSource: List<InstalledTvApp> = apps,
    storage: com.mokhalad.miratvlauncher.device.StorageSummary? = null) {
    BoxWithConstraints(modifier.fillMaxHeight()) {
        val columns=homeColumns(settings,(maxWidth.value-12f).coerceAtLeast(1f))
        val rowLayout=settings.layoutStyle==AppLayoutStyle.HORIZONTAL_ROWS
        val groupedGrid = !rowLayout && settings.layoutStyle != AppLayoutStyle.LIST &&
            settings.appRowAlignment != HomeRowAlignment.AUTO
        val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl
        val context=LocalContext.current
        val channels by produceState<List<AppChannel>?>(null,settings.showAppChannels,apps.map{it.packageName}){
            value=if(settings.showAppChannels) {
                value=null
                runCatching{AppChannels.load(context)}.getOrDefault(emptyList())
            } else emptyList()
        }
        val channelsByApp = remember(channels, apps, settings.showAppChannels) {
            if(settings.showAppChannels) channelsByVisibleApp(channels.orEmpty(), apps.map{it.packageName}.toSet())
            else emptyMap()
        }
        val listLayout=settings.layoutStyle==AppLayoutStyle.LIST
        val attachBeside=listLayout && channelsByApp.isNotEmpty() && draft==null
        val listAppWidth=(maxWidth.value*.38f).coerceIn(124f,300f).coerceAtMost(maxWidth.value*.55f).dp
        val channelViewportHeight=(maxHeight.value*.35f).coerceIn(116f,200f)
        val gap=settings.itemSpacingDp.dp
        val favorites=pinnedFavorites
        val customDesign = settings.homeDesign != HomeDesign.CLASSIC
        val timeline = settings.homeDesign == HomeDesign.TIMELINE
        val showFavorites = favorites.isNotEmpty() && "favorites" !in settings.hiddenHomeSections
        val scrollFavorites = customDesign && !timeline && showFavorites
        val pinnedHeight = pinnedWidgetHeightDp(maxHeight.value, settings.compactWidgetHeightDp,
            settings.homeDesign)
        val heroPinnedHeight = heroPinnedHeightDp(maxHeight.value, settings.heroInfoPlacement)
        var heroPackage by remember { mutableStateOf<String?>(null) }
        val heroApp = if (settings.homeDesign == HomeDesign.HERO && draft == null && "apps" !in settings.hiddenHomeSections)
            apps.firstOrNull { it.packageName == heroPackage } ?: favorites.firstOrNull { fav -> apps.any { it.packageName == fav.packageName } } ?: apps.firstOrNull()
            else null
        val onHeroFocus: (InstalledTvApp) -> Unit = { app ->
            if (settings.homeDesign == HomeDesign.HERO) heroPackage = app.packageName
        }
        val recent=recentSource.filter{it.lastUsedTime>0}.sortedByDescending{it.lastUsedTime}.take(8)
        val folders=settings.folders.map{folder->folder.id to folder.packageNames.mapNotNull{id->apps.find{it.packageName==id}}}.filter{it.second.isNotEmpty()}
        val sections=scrollingHomeSections(settings).filterNot { settings.homeDesign == HomeDesign.BENTO && it == "recent" }
            .let { if (timeline) it.sortedBy { section -> if (section == "apps") 0 else 1 } else it }
        val movingColumns=if(draft?.section=="apps"&&!rowLayout)columns else (draft?.order?.size ?: 1).coerceAtLeast(1)
        val state=rememberLazyGridState()
        // Account for headers and full-span rows before the selected tile. Lazy grid
        // only composes visible cells; scroll to a new position before requesting focus.
        val appStart=sections.takeWhile{it!="apps"}.sumOf { section->
            when(section){"recent"->if(recent.isNotEmpty())1 else 0;"folders"->folders.size;else->0}
        } + 1 + (if (scrollFavorites) 1 else 0) +
            (if (afterFavorites != null) 1 else 0)
        LaunchedEffect(draft?.section,draft?.index,columns,groupedGrid){
            if(draft?.section=="apps"&&!rowLayout&&draft.index>=0){
                val target=appStart+gridScrollIndex(draft.index, columns, groupedGrid)
                if(state.layoutInfo.visibleItemsInfo.none{it.index==target})state.scrollToItem(target)
            }
        }
        Column(Modifier.fillMaxSize().inlineReorderKeys(draft,movingColumns,rtl,onDraftChange,onConfirm),verticalArrangement=Arrangement.spacedBy(6.dp)){
            if (draft != null) MoveStatus(draft, ar, palette, onConfirm, onCancel)
            // Favorites live outside the vertically scrolling grid; horizontal scrolling and inline moving stay intact.
            if(!customDesign && favorites.isNotEmpty()&&"favorites" !in settings.hiddenHomeSections){
                HomeAppRow(if(ar)"التطبيقات المفضلة" else "Favorites",favorites,settings,palette,viewModel,{onOpenContext(it,"favorites")},
                    draft?.takeIf{it.section=="favorites"},onDraftChange,onConfirm,
                    rowAlignment = settings.favoriteRowAlignment, rowTag = "favorite-row")
            }
            // Information and timeline favorites are outside the app scroll container.
            if (timeline && (showFavorites || beforeApps != null)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (showFavorites) {
                        Box(Modifier.weight(if (beforeApps != null) .56f else 1f)) {
                            val compact = settings.copy(
                                cardHeightDp = minOf(settings.cardHeightDp, (pinnedHeight - 34f).coerceAtLeast(44f)),
                                appIconSizeDp = minOf(settings.appIconSizeDp, (pinnedHeight - 66f).coerceAtLeast(24f)))
                            HomeAppRow(if (ar) "المفضلة" else "Favorites", favorites, compact, palette,
                                viewModel, { onOpenContext(it, "favorites") },
                                draft?.takeIf { it.section == "favorites" }, onDraftChange, onConfirm,
                                rowAlignment = settings.favoriteRowAlignment, rowTag = "favorite-row")
                        }
                    }
                    if (beforeApps != null) Box(Modifier.weight(if (showFavorites) .44f else 1f)) {
                        beforeApps(pinnedHeight)
                    }
                }
            } else if (beforeApps != null) beforeApps(pinnedHeight)
            // Featured app is pinned outside the grid; scrolling changes selection, not its geometry.
            if (heroApp != null) HeroFeaturedRow(heroApp, settings, palette, ar, viewModel, storage,
                heroPinnedHeight,
                { onOpenContext(it, "apps") })
            LazyVerticalGrid(columns=GridCells.Fixed(columns),state=state,modifier=Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement=Arrangement.spacedBy(gap),verticalArrangement=Arrangement.spacedBy(gap),contentPadding=PaddingValues(horizontal=6.dp,vertical=8.dp)){
                if (scrollFavorites) item(key = "design-favorites", span = { GridItemSpan(maxLineSpan) }) {
                    HomeAppRow(if (ar) "المفضلة" else "Favorites", favorites, settings, palette, viewModel,
                        { onOpenContext(it, "favorites") }, draft?.takeIf { it.section == "favorites" },
                        onDraftChange, onConfirm, rowAlignment = settings.favoriteRowAlignment, onAppFocused = onHeroFocus, rowTag = "favorite-row")
                }
                if (afterFavorites != null) item(key = "design-extra-widgets", span = { GridItemSpan(maxLineSpan) }) {
                    afterFavorites()
                }
                sections.forEach{section->
                    when(section){
                        "recent"->if(recent.isNotEmpty())item(key="recent",span={GridItemSpan(maxLineSpan)}){
                            HomeAppRow(if(ar)"المستخدمة مؤخراً" else "Recently used",recent,settings,palette,viewModel,{onOpenContext(it,"recent")})
                        }
                        "apps"->{
                            item(key="apps-heading",span={GridItemSpan(maxLineSpan)}){
                                Text(if(ar)"كل التطبيقات" else "All apps",color=palette.textPrimary,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                            }
                            val appDraft=draft?.takeIf{it.section=="apps"}
                            if(rowLayout)item(key="all-apps-row",span={GridItemSpan(maxLineSpan)}){
                                HomeAppRow("",apps,settings,palette,viewModel,{onOpenContext(it,"apps")},appDraft,onDraftChange,onConfirm,
                                    channelsByApp=if(draft==null)channelsByApp else emptyMap(),channelViewportHeightDp=channelViewportHeight, onAppFocused = onHeroFocus)
                            } else if (groupedGrid) {
                                orderedForMove(apps, appDraft).chunked(columns).forEachIndexed { rowIndex, rowApps ->
                                    item(key = "app-grid-row-$rowIndex", span = { GridItemSpan(maxLineSpan) }) {
                                        AlignedAppGridRow(rowApps, settings, palette, viewModel,
                                            { onOpenContext(it, "apps") }, appDraft, onDraftChange,
                                            onConfirm, onHeroFocus, "app-grid-row-$rowIndex")
                                    }
                                }
                            } else items(orderedForMove(apps,appDraft),key={"app-"+it.packageName}){app->
                                Box(Modifier.animateItem().fillMaxWidth().zIndex(if(appDraft?.selectedId==app.packageName)2f else 0f),contentAlignment=homeAppCellAlignment(settings.appRowAlignment)){
                                    if(attachBeside){
                                        Row(Modifier.fillMaxWidth().height(maxOf(tileHeight(settings, true), CHANNEL_CARD_HEIGHT_DP + 12f).dp),
                                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(gap)) {
                                            TvAppCard(app,settings,palette,viewModel,{onOpenContext(it,"apps")},
                                                Modifier.width(listAppWidth),listStyle=true,draft=appDraft,onDraftChange=onDraftChange,onConfirm=onConfirm,
                                                onFocused = { onHeroFocus(app) })
                                            val owned=channelsByApp[app.packageName].orEmpty()
                                            if(owned.isNotEmpty()) AppChannelStrip(owned,settings,palette,viewModel,Modifier.weight(1f))
                                        }
                                    }else{
                                        TvAppCard(app,settings,palette,viewModel,{onOpenContext(it,"apps")},
                                            if(listLayout)Modifier.fillMaxWidth() else Modifier.width(tileWidth(settings).dp),
                                            listStyle=listLayout,draft=appDraft,onDraftChange=onDraftChange,onConfirm=onConfirm,
                                            onFocused = { onHeroFocus(app) })
                                    }
                                }
                            }
                            if(apps.isEmpty())item(span={GridItemSpan(maxLineSpan)}){Text(if(ar)"لا توجد تطبيقات مطابقة" else "No matching apps",color=palette.textSecondary)}
                        }
                        "folders"->folders.forEach{(id,list)->
                            val folder=settings.folders.first{it.id==id}
                            item(key="folder-"+id,span={GridItemSpan(maxLineSpan)}){
                                HomeAppRow(folder.name,list,settings,palette,viewModel,{onOpenContext(it,"folder:"+id)},draft?.takeIf{it.section=="folder:"+id},onDraftChange,onConfirm)
                            }
                        }
                    }
                }
                // The grid retains horizontal channel rows. List and single-row layouts attach
                // channels to their owner above, so never duplicate them here.
                if(settings.showAppChannels && "apps" in sections && draft==null){
                    if(channelsByApp.isEmpty())item(key="channel-status",span={GridItemSpan(maxLineSpan)}){
                        Text(if(channels==null){if(ar)"تحميل قنوات التطبيقات…" else "Loading app channels…"}else{if(ar)"لا توجد قنوات متاحة للتطبيقات المعروضة" else "No channels exposed for the displayed apps"},color=palette.textSecondary,fontSize=12.sp)
                    }
                    if(!listLayout&&!rowLayout){
                        channelsByApp.values.flatten().forEach{channel->item(key="channel-"+channel.id,span={GridItemSpan(maxLineSpan)}){
                            Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                                Text(channel.name,color=palette.textPrimary,fontSize=16.sp)
                                AppChannelStrip(listOf(channel),settings,palette,viewModel,Modifier.fillMaxWidth(),showChannelName=false)
                            }
                        }}
                    }
                }
            }
            if (settings.homeDesign == HomeDesign.BENTO && settings.showsRecentHomeApps()) {
                Column(Modifier.fillMaxWidth().background(palette.surface.copy(alpha = settings.widgetOpacity),
                    RoundedCornerShape(12.dp)).padding(5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (ar) "آخر ٣ تطبيقات" else "Last 3 apps", color = palette.textPrimary, fontSize = 12.sp)
                    if (recent.isEmpty()) Text(if (ar) "ستظهر التطبيقات بعد تشغيلها" else "Apps appear after launch",
                        color = palette.textSecondary, fontSize = 11.sp)
                    else Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        recent.take(3).forEach { app ->
                            TvAppCard(app, settings.copy(cardHeightDp = 80f, appTileStyle = AppTileStyle.CARD),
                                palette, viewModel, { onOpenContext(it, "recent") },
                                Modifier.weight(1f), listStyle = true)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HomeAppRow(title:String,apps:List<InstalledTvApp>,settings:MiraSettings,palette:MiraPalette,viewModel:MainViewModel,onContext:(InstalledTvApp)->Unit,
                       draft:InlineMove?=null,onDraftChange:(InlineMove)->Unit={},onConfirm:()->Unit={},
                       channelsByApp:Map<String,List<AppChannel>> = emptyMap(),channelViewportHeightDp:Float=220f,
                       rowAlignment: HomeRowAlignment = settings.appRowAlignment,
                       onAppFocused: (InstalledTvApp) -> Unit = {}, rowTag: String = "app-row"){
    val state=rememberLazyListState()
    LaunchedEffect(draft?.index){
        if(draft!=null&&draft.index>=0&&state.layoutInfo.visibleItemsInfo.none{it.index==draft.index})state.scrollToItem(draft.index)
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement=Arrangement.spacedBy(8.dp)){
        if(title.isNotBlank())Text(title,color=palette.textPrimary,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
        val reserveChannels = draft == null && channelsByApp.isNotEmpty()
        val reservedHeight = appRowHeightDp(tileHeight(settings, false), reserveChannels, channelViewportHeightDp)
        AlignedStripViewport(Modifier.height(reservedHeight.dp).testTag(rowTag),
            apps.size, tileWidth(settings).dp, settings.itemSpacingDp.dp, 7.dp, rowAlignment) { width ->
          LazyRow(state=state, modifier=Modifier.width(width).fillMaxHeight(),
            verticalAlignment=Alignment.Top, horizontalArrangement=Arrangement.spacedBy(settings.itemSpacingDp.dp),
            contentPadding=PaddingValues(horizontal=7.dp,vertical=7.dp)){
            items(orderedForMove(apps,draft),key={it.packageName}){app->
                val owned=channelsByApp[app.packageName].orEmpty()
                val placement=Modifier.animateItem().zIndex(if(draft?.selectedId==app.packageName)2f else 0f).width(tileWidth(settings).dp)
                if(reserveChannels){
                    Column(placement.fillMaxHeight(),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        TvAppCard(app,settings,palette,viewModel,onContext,Modifier.fillMaxWidth(),
                            draft=draft,onDraftChange=onDraftChange,onConfirm=onConfirm, onFocused = { onAppFocused(app) })
                        if (owned.isNotEmpty()) AppChannelColumn(owned, settings, palette, viewModel, channelViewportHeightDp)
                        else Spacer(Modifier.height(channelViewportHeightDp.dp))
                    }
                }else TvAppCard(app,settings,palette,viewModel,onContext,placement,
                    draft=draft,onDraftChange=onDraftChange,onConfirm=onConfirm, onFocused = { onAppFocused(app) })
            }
          }
        }
    }
}

/** Map the selected application to its lazy row when explicit alignment is used. */
internal fun gridScrollIndex(index: Int, columns: Int, grouped: Boolean): Int =
    if (grouped) index / columns.coerceAtLeast(1) else index

@Composable
private fun AlignedAppGridRow(apps: List<InstalledTvApp>, settings: MiraSettings,
    palette: MiraPalette, viewModel: MainViewModel, onContext: (InstalledTvApp) -> Unit,
    draft: InlineMove?, onDraftChange: (InlineMove) -> Unit, onConfirm: () -> Unit,
    onAppFocused: (InstalledTvApp) -> Unit = {}, rowTag: String) {
    AlignedStripViewport(Modifier.testTag(rowTag), apps.size, tileWidth(settings).dp,
        settings.itemSpacingDp.dp, 0.dp, settings.appRowAlignment) { width ->
      Row(Modifier.width(width),
        horizontalArrangement = Arrangement.spacedBy(settings.itemSpacingDp.dp),
        verticalAlignment = Alignment.CenterVertically) {
        apps.forEach { app ->
            androidx.compose.runtime.key(app.packageName) {
                TvAppCard(app, settings, palette, viewModel, onContext,
                    Modifier.width(tileWidth(settings).dp)
                        .zIndex(if (draft?.selectedId == app.packageName) 2f else 0f),
                    draft = draft, onDraftChange = onDraftChange, onConfirm = onConfirm,
                    onFocused = { onAppFocused(app) })
            }
        }
      }
    }
}

/** A horizontal, independently scrollable strip in the owning app's list row. */
@Composable
private fun AppChannelStrip(channels:List<AppChannel>,settings:MiraSettings,palette:MiraPalette,
                            viewModel:MainViewModel,modifier:Modifier=Modifier,showChannelName:Boolean=true){
    val entries=remember(channels){channelProgramEntries(channels)}
    LazyRow(modifier=modifier,horizontalArrangement=Arrangement.spacedBy(10.dp),
        contentPadding=PaddingValues(horizontal=6.dp,vertical=6.dp)){
        items(entries,key={it.key}){entry->
            ChannelProgramCard(entry,settings,palette,viewModel,Modifier.width(164.dp),showChannelName)
        }
    }
}

/** Finite height is essential: this column is inside the horizontally scrolling app row,
 * itself hosted by a vertical lazy grid. Each owner keeps its own vertical scroll state. */
@Composable
private fun AppChannelColumn(channels:List<AppChannel>,settings:MiraSettings,palette:MiraPalette,
                             viewModel:MainViewModel,viewportHeightDp:Float){
    val entries=remember(channels){channelProgramEntries(channels)}
    LazyColumn(Modifier.fillMaxWidth().height(viewportHeightDp.dp),
        verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(6.dp)){
        items(entries,key={it.key}){entry->
            ChannelProgramCard(entry,settings,palette,viewModel,Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun ChannelProgramCard(entry:ChannelProgramEntry,settings:MiraSettings,palette:MiraPalette,
                               viewModel:MainViewModel,modifier:Modifier=Modifier,showChannelName:Boolean=true){
    val context=LocalContext.current
    val channel=entry.channel
    val program=entry.program
    val alpha=settings.channelCardOpacity?:settings.cardOpacity
    val showBackground=settings.showChannelCardBackground
    val shape=RoundedCornerShape(settings.cardCornerRadiusDp.dp)
    val focusShape=if(settings.appFocusShape==AppFocusShape.ROUND)RoundedCornerShape(50)else RoundedCornerShape(0.dp)
    val open:()->Unit={
        if(!AppChannels.open(context,channel.owner,program))viewModel.appRepository.launchApp(channel.owner)
    }
    Surface(onClick=open,modifier=modifier.height(CHANNEL_CARD_HEIGHT_DP.dp),
        colors=ClickableSurfaceDefaults.colors(
            containerColor=if(showBackground)palette.surface.copy(alpha=alpha)else Color.Transparent,
            focusedContainerColor=if(showBackground)palette.surfaceElevated.copy(alpha=alpha)else Color.Transparent),
        shape=ClickableSurfaceDefaults.shape(shape),
        border=ClickableSurfaceDefaults.border(focusedBorder=Border(BorderStroke(2.dp,palette.focusBorder),shape=focusShape)),
        scale=ClickableSurfaceDefaults.scale(focusedScale=1.04f)){
        Column(Modifier.fillMaxWidth().padding(6.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
            if(program.image.isNotBlank())AsyncImage(model=program.image,contentDescription=null,
                modifier=Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(6.dp)),
                contentScale=ContentScale.Crop)
            else Spacer(Modifier.height(54.dp))
            if(showChannelName)Text(channel.name,color=palette.textSecondary,fontSize=10.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(program.title,maxLines=2,overflow=TextOverflow.Ellipsis,color=palette.textPrimary,fontSize=12.sp)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun AppsManagerSection(settings:MiraSettings,palette:MiraPalette,query:String,onQueryChange:(String)->Unit,apps:List<InstalledTvApp>,
                               isArabic:Boolean,includeHidden:Boolean,onToggleHidden:()->Unit,viewModel:MainViewModel,onOpenContext:(InstalledTvApp)->Unit,
                               draft:InlineMove?,onDraftChange:(InlineMove)->Unit,onConfirm:()->Unit,onCancel:()->Unit){
    fun l(a:String,e:String)=if(isArabic)a else e
    BoxWithConstraints(Modifier.fillMaxSize()){
        val columns=homeColumns(settings,(maxWidth.value-12f).coerceAtLeast(1f))
        val isRow=settings.layoutStyle==AppLayoutStyle.HORIZONTAL_ROWS
        val groupedGrid = !isRow && settings.layoutStyle != AppLayoutStyle.LIST &&
            settings.appRowAlignment != HomeRowAlignment.AUTO
        val movingColumns=if(isRow)(draft?.order?.size?:1)else columns
        val rtl=LocalLayoutDirection.current==LayoutDirection.Rtl
        val state=rememberLazyGridState()
        LaunchedEffect(draft?.index, columns, groupedGrid) {
            if (!isRow && draft != null && draft.index >= 0) {
                val target = gridScrollIndex(draft.index, columns, groupedGrid)
                if (state.layoutInfo.visibleItemsInfo.none { it.index == target }) state.scrollToItem(target)
            }
        }
        Column(Modifier.fillMaxSize().inlineReorderKeys(draft,movingColumns,rtl,onDraftChange,onConfirm),verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(draft!=null) MoveStatus(draft,isArabic,palette,onConfirm,onCancel)
            else{
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    ExpandableSearchField(query,onQueryChange,l("بحث عن تطبيق","Search apps"),palette,Modifier.weight(1f),isArabic)
                    Button(onClick=onToggleHidden){Text(if(includeHidden)l("إخفاء المخفية","Hide hidden")else l("إظهار المخفية","Show hidden"))}
                }
                LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    items(AppSortOrder.entries){order->Button(onClick={viewModel.updateSettings{it.copy(sortOrder=order)}}){Text((if(settings.sortOrder==order)"✓ " else "")+order.label(isArabic))}}
                    items(AppLayoutStyle.available){style->Button(onClick={viewModel.updateSettings{it.copy(layoutStyle=style)}}){Text((if(settings.layoutStyle==style)"✓ " else "")+layoutLabel(style,isArabic))}}
                    items(AppTileStyle.entries){style->Button(onClick={viewModel.updateSettings{it.copy(appTileStyle=style)}}){Text((if(settings.appTileStyle==style)"✓ " else "")+tileLabel(style,isArabic))}}
                }
            }
            if(apps.isEmpty())Text(l("لا توجد تطبيقات مطابقة","No matching apps"),color=palette.textSecondary)
            if(isRow)HomeAppRow("",apps,settings,palette,viewModel,onOpenContext,draft,onDraftChange,onConfirm)
            else LazyVerticalGrid(columns=GridCells.Fixed(columns),state=state,modifier=Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement=Arrangement.spacedBy(settings.itemSpacingDp.dp),verticalArrangement=Arrangement.spacedBy(settings.itemSpacingDp.dp),contentPadding=PaddingValues(6.dp)){
                if (groupedGrid) {
                    orderedForMove(apps, draft).chunked(columns).forEachIndexed { index, rowApps ->
                        item(key = "manager-grid-row-$index", span = { GridItemSpan(maxLineSpan) }) {
                            AlignedAppGridRow(rowApps, settings, palette, viewModel, onOpenContext,
                                draft, onDraftChange, onConfirm, rowTag = "app-grid-row-$index")
                        }
                    }
                } else items(orderedForMove(apps,draft),key={it.packageName}){app->
                    Box(Modifier.animateItem().fillMaxWidth().zIndex(if(draft?.selectedId==app.packageName)2f else 0f),contentAlignment=homeAppCellAlignment(settings.appRowAlignment)){
                        TvAppCard(app,settings,palette,viewModel,onOpenContext,if(settings.layoutStyle==AppLayoutStyle.LIST)Modifier.fillMaxWidth()else Modifier.width(tileWidth(settings).dp),
                            listStyle=settings.layoutStyle==AppLayoutStyle.LIST,draft=draft,onDraftChange=onDraftChange,onConfirm=onConfirm)
                    }
                }
            }
        }
    }
}

@Composable
internal fun TvAppCard(app:InstalledTvApp,settings:MiraSettings,palette:MiraPalette,viewModel:MainViewModel,
    onOpenContext:(InstalledTvApp)->Unit,cardModifier:Modifier=Modifier.width(tileWidth(settings).dp),listStyle:Boolean=false,
    draft:InlineMove?=null,onDraftChange:(InlineMove)->Unit={},onConfirm:()->Unit={},
    detailsContent: (@Composable () -> Unit)? = null, onFocused: () -> Unit = {}){
    val shape=RoundedCornerShape(settings.cardCornerRadiusDp.dp)
    val focusShape=if(settings.appFocusShape==AppFocusShape.ROUND)RoundedCornerShape(50)else RoundedCornerShape(0.dp)
    val iconStyle=settings.appTileStyle==AppTileStyle.ICON
    val picked=draft?.selectedId==app.packageName
    val focus=remember{FocusRequester()}
    var focused by remember{mutableStateOf(false)}
    LaunchedEffect(picked){if(picked){delay(150);runCatching{focus.requestFocus()}}}
    val scale by animateFloatAsState(if(picked&&!settings.disableAllEffects)1.08f else 1f,label="move-scale")
    val opacity by animateFloatAsState(if(draft!=null&&!picked).60f else 1f,label="move-alpha")
    val launch:()->Unit={
        if(draft!=null){
            if(picked)onConfirm() else onDraftChange(draft.moveTo(draft.order.indexOf(app.packageName)))
        }else viewModel.appRepository.launchApp(app.packageName)
    }
    val contextClick:()->Unit={if(draft==null)onOpenContext(app)}
    Surface(onClick=launch,onLongClick=contextClick,
        modifier=cardModifier.height(tileHeight(settings,listStyle).dp).testTag("app-card-" + app.packageName)
            .graphicsLayer{scaleX=scale;scaleY=scale;alpha=opacity}.focusRequester(focus).onFocusChanged {
                if (it.hasFocus && !focused) onFocused()
                focused = it.hasFocus
            }
            .remoteReleaseClick(launch,contextClick),
        colors=ClickableSurfaceDefaults.colors(containerColor=if(!iconStyle&&settings.showAppCardBackground)palette.surface.copy(alpha=settings.cardOpacity)else Color.Transparent,
            focusedContainerColor=if(!iconStyle&&settings.showAppCardBackground)palette.surfaceElevated.copy(alpha=settings.cardOpacity)else Color.Transparent),
        border=ClickableSurfaceDefaults.border(focusedBorder=Border(BorderStroke(if(iconStyle)0.dp else 3.dp,if(iconStyle)Color.Transparent else palette.focusBorder),shape=focusShape)),
        shape=ClickableSurfaceDefaults.shape(shape)){
        Box(Modifier.fillMaxSize().then(if(picked&&!iconStyle)Modifier.border(3.dp,palette.primary,focusShape)else Modifier)){
            if (detailsContent == null) {
                AppTileContent(app,settings,palette,viewModel,listStyle,focused||picked)
            } else Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(.44f).fillMaxHeight()) {
                    AppTileContent(app,settings,palette,viewModel,listStyle,focused||picked)
                }
                Box(Modifier.weight(.56f).fillMaxHeight()) { detailsContent() }
            }
            if(picked)Icon(Icons.Default.OpenWith,if(settings.languageCode=="ar")"جار التحريك"else "Moving",tint=palette.primary,modifier=Modifier.align(Alignment.TopEnd).padding(3.dp).size(18.dp))
        }
    }
}

@Composable
private fun AppTileContent(app:InstalledTvApp,settings:MiraSettings,palette:MiraPalette,viewModel:MainViewModel,listStyle:Boolean,focused:Boolean){
    val iconStyle=settings.appTileStyle==AppTileStyle.ICON
    val bitmap by produceState<ImageBitmap?>(null,app.packageName,iconStyle){
        value=withContext(Dispatchers.IO){
            val drawable=if(iconStyle)viewModel.appRepository.getAppIcon(app.packageName)else viewModel.appRepository.getAppBannerOrIcon(app.packageName)
            runCatching{drawable?.let{synchronized(it){
                val iw=it.intrinsicWidth.coerceAtLeast(1);val ih=it.intrinsicHeight.coerceAtLeast(1)
                val max=if(iconStyle)160 else 320
                val ratio=max.toFloat()/maxOf(iw,ih)
                it.toBitmap(width=(iw*ratio).toInt().coerceAtLeast(1),height=(ih*ratio).toInt().coerceAtLeast(1)).asImageBitmap()
            }}}.getOrNull()
        }
    }
    val marker=if(settings.appFocusShape==AppFocusShape.ROUND)androidx.compose.foundation.shape.CircleShape else RoundedCornerShape(0.dp)
    @Composable fun Artwork(modifier:Modifier){
        Box(modifier.then(if(iconStyle&&focused)Modifier.border(3.dp,palette.focusBorder,marker)else Modifier).padding(if(iconStyle)5.dp else 0.dp),contentAlignment=Alignment.Center){
            bitmap?.let{Image(it,app.label,contentScale=ContentScale.Fit,modifier=Modifier.fillMaxSize())}
                ?:Text(app.label.take(2).uppercase(),color=palette.primary,fontWeight=FontWeight.Bold)
        }
    }
    @Composable fun Labels(modifier:Modifier){
        Row(modifier,verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(3.dp)){
            Text(app.label,color=palette.textPrimary,fontSize=if(listStyle)15.sp else 12.sp,maxLines=1,overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
            if(app.packageName in settings.favoritePackages)Icon(Icons.Default.Star,null,tint=palette.primary,modifier=Modifier.size(15.dp))
            if(app.packageName in settings.hiddenPackages)Icon(Icons.Default.VisibilityOff,null,tint=palette.textSecondary,modifier=Modifier.size(15.dp))
        }
    }
    if(listStyle){
        BoxWithConstraints(Modifier.fillMaxSize().padding(7.dp)){
            val artWidth=if(iconStyle) minOf(settings.appIconSizeDp.dp,maxWidth*.42f) else minOf((settings.cardWidthDp*.75f).dp,maxWidth*.42f)
            Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Artwork(if(iconStyle)Modifier.size(artWidth)else Modifier.width(artWidth).fillMaxHeight())
                Labels(Modifier.weight(1f))
            }
        }
    }else Column(Modifier.fillMaxSize().padding(7.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center){
            Artwork(if(iconStyle)Modifier.size(settings.appIconSizeDp.dp)else Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(4.dp))
        Labels(Modifier.fillMaxWidth())
    }
}

@Composable
private fun AppContextDialog(app:InstalledTvApp,settings:MiraSettings,palette:MiraPalette,isArabic:Boolean,
    onDismiss:()->Unit,onOpen:()->Unit,onToggleFavorite:()->Unit,onToggleHidden:()->Unit,onStartMove:()->Unit,
    onAddFolder:(String)->Unit,onAppInfo:()->Unit,onUninstall:()->Unit,canMove:Boolean=true){
    fun l(a:String,e:String)=if(isArabic)a else e
    FloatingMenu(app.label,palette,isArabic,onDismiss){
        Text("${app.packageName} · v${app.versionName} · ${ByteFormatter.format(app.estimatedApkSizeBytes)}",color=palette.textSecondary,fontSize=12.sp)
        Button(onClick=onOpen,modifier=Modifier.fillMaxWidth()){Text(l("فتح التطبيق","Open app"))}
        Button(onClick=onToggleFavorite,modifier=Modifier.fillMaxWidth()){Text(if(app.packageName in settings.favoritePackages)l("إزالة من المفضلة","Remove from favorites")else l("إضافة للمفضلة","Add to favorites"))}
        Button(onClick=onStartMove,enabled=canMove && app.packageName !in settings.hiddenPackages,modifier=Modifier.fillMaxWidth()){
            Icon(Icons.Default.OpenWith,null);Spacer(Modifier.width(10.dp));Text(l("تحريك التطبيق","Move app"))
        }
        Button(onClick=onToggleHidden,modifier=Modifier.fillMaxWidth()){Text(if(app.packageName in settings.hiddenPackages)l("إظهار التطبيق","Show app")else l("إخفاء التطبيق","Hide app"))}
        settings.folders.forEach{folder->Button(onClick={onAddFolder(folder.id)}){Text((if(app.packageName in folder.packageNames)"− " else "+ ")+folder.name)}}
        Button(onClick=onAppInfo,modifier=Modifier.fillMaxWidth()){Text(l("معلومات التطبيق ومسح الكاش","App info & cache"))}
        if(!app.isSystemApp)Button(onClick=onUninstall,modifier=Modifier.fillMaxWidth()){Text(l("إزالة التثبيت","Uninstall"))}
    }
}

internal const val CHANNEL_CARD_HEIGHT_DP = 118f

internal fun appRowHeightDp(tileHeight: Float, reserveChannels: Boolean, channelViewport: Float): Float =
    tileHeight + 14f + if (reserveChannels) 8f + channelViewport else 0f
