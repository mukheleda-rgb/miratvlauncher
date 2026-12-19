package com.mokhalad.miratvlauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.tv.material3.Button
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

    val isArabic = settings.languageCode.startsWith("ar")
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
    var clockText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    BackHandler(enabled = selectedContextApp != null || currentDest != MiraNavDestination.HOME) {
        if (selectedContextApp != null) selectedContextApp = null else currentDest = MiraNavDestination.HOME
    }

    LaunchedEffect(settings.operationMode) {
        if (settings.operationMode == com.mokhalad.miratvlauncher.settings.OperationMode.OVERLAY_ONLY) currentDest = MiraNavDestination.SETTINGS
    }

    LaunchedEffect(isArabic) {
        while (true) {
            val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
            val now = Date()
            clockText = SimpleDateFormat("HH:mm", locale).format(now)
            dateText = SimpleDateFormat("EEEE, d MMM", locale).format(now)
            delay(15_000L)
        }
    }

    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * settings.bodyFontScale.coerceIn(0.85f, 1.3f))) {
    MiraFontTheme(settings) {
    Box(Modifier.fillMaxSize().background(palette.background)) {
        MiraWallpaper(settings, currentDest, palette)
        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 30.dp, vertical = 20.dp)) {
            // Top TV Navigation Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiraTitle(settings, palette)
                    if (settings.showBrandSignature) {
                        Text(
                            text = "by MOKHALAD",
                            color = palette.textSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    if (settings.showWifiStatus) {
                        Text(
                            text = deviceInfo.networkType,
                            color = palette.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                    if (settings.showClock) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(clockText, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                            Text(dateText, color = palette.textSecondary, fontSize = 11.sp)
                        }
                    }
                    if (settings.operationMode != com.mokhalad.miratvlauncher.settings.OperationMode.FULL_LAUNCHER && settings.overlayEnabled) Button(onClick = {
                        val ok = MiraAccessibilityService.requestToggleOverlay(OverlayTab.QUICK)
                        if (!ok) {
                            viewModel.systemActions.openAccessibilitySettings()
                        }
                    }) {
                        Text(if (isArabic) "اللوحة العائمة" else "Floating Panel")
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Primary Navigation Tabs (D-pad reachable)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(MiraNavDestination.entries) { dest ->
                    val selected = dest == currentDest
                    Surface(
                        onClick = { currentDest = dest },
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = if (selected) palette.primary else palette.surface,
                            focusedContainerColor = palette.primary
                        ),
                        border = ClickableSurfaceDefaults.border(
                            focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = RoundedCornerShape(12.dp))
                        ),
                        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = if (isArabic) dest.labelAr else dest.labelEn,
                            color = if (selected) Color(0xFF06101C) else palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            if (statusMsg != null) {
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.surfaceElevated)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(statusMsg ?: "", color = palette.primary, fontSize = 12.sp)
                    Button(onClick = { viewModel.clearStatusMessage() }) {
                        Text(if (isArabic) "إخفاء" else "Dismiss")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Box(modifier = Modifier.weight(1f)) {
                when (currentDest) {
                    MiraNavDestination.HOME -> HomeDashboardSection(
                        settings = settings,
                        palette = palette,
                        apps = viewModel.appRepository.sortAndFilter(apps, settings, searchQuery),
                        inputs = inputs,
                        isArabic = isArabic,
                        viewModel = viewModel,
                        onOpenContext = { selectedContextApp = it },
                        onOpenInputs = { currentDest = MiraNavDestination.INPUTS }
                    )

                    MiraNavDestination.APPS -> AppsManagerSection(
                        settings = settings,
                        palette = palette,
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        apps = viewModel.appRepository.sortAndFilter(apps, settings, searchQuery, includeHidden = includeHidden),
                        includeHidden = includeHidden,
                        onToggleHidden = { includeHidden = !includeHidden },
                        isArabic = isArabic,
                        viewModel = viewModel,
                        onOpenContext = { selectedContextApp = it }
                    )

                    MiraNavDestination.INPUTS -> InputsScreen(
                        inputs = inputs,
                        palette = palette,
                        isArabic = isArabic,
                        onSwitch = { viewModel.tvInputRepository.switchToInput(it) },
                        onOpenChooser = { viewModel.systemActions.openInputChooserShortcut() },
                        onCustomize = { id, name, hidden -> viewModel.customizeInput(id, name, hidden) }
                    )

                    MiraNavDestination.DEVICE -> DeviceInfoScreen(
                        info = deviceInfo,
                        capabilities = capabilities,
                        palette = palette,
                        isArabic = isArabic
                    )

                    MiraNavDestination.STORAGE -> StorageScreen(
                        summary = storageSummary,
                        palette = palette,
                        isArabic = isArabic,
                        onOpenAppInfo = { viewModel.systemActions.openAppDetails(it) },
                        onUninstall = { viewModel.systemActions.requestUninstall(it) },
                        onOpenStorageSettings = { viewModel.systemActions.openStorageSettings() }
                    )

                    MiraNavDestination.REMOTE -> RemoteKeyTesterScreen(
                        settings = settings,
                        capabilities = capabilities,
                        palette = palette,
                        isArabic = isArabic,
                        viewModel = viewModel
                    )

                    MiraNavDestination.SETTINGS -> SettingsScreen(
                        settings = settings,
                        capabilities = capabilities,
                        palette = palette,
                        isArabic = isArabic,
                        viewModel = viewModel
                    )
                }
            }
        }

        // Context Menu Overlay on App Long-Press / OK Action
        selectedContextApp?.let { app ->
            AppContextDialog(
                app = app,
                settings = settings,
                palette = palette,
                isArabic = isArabic,
                onDismiss = { selectedContextApp = null },
                onOpen = {
                    selectedContextApp = null
                    viewModel.appRepository.launchApp(app.packageName)
                },
                onToggleFavorite = { viewModel.toggleFavorite(app.packageName) },
                onToggleHidden = {
                    viewModel.toggleHidden(app.packageName)
                    selectedContextApp = null
                },
                onMoveEarlier = { viewModel.moveAppInOrder(app.packageName, -1) },
                onAddFolder = { id -> viewModel.toggleAppFolder(id, app.packageName) },
                onMoveLater = { viewModel.moveAppInOrder(app.packageName, 1) },
                onAppInfo = {
                    selectedContextApp = null
                    viewModel.systemActions.openAppDetails(app.packageName)
                },
                onUninstall = {
                    selectedContextApp = null
                    viewModel.systemActions.requestUninstall(app.packageName)
                }
            )
        }
    }
    }
    }
}

@Composable
private fun HomeDashboardSection(
    settings: MiraSettings,
    palette: MiraPalette,
    apps: List<InstalledTvApp>,
    inputs: List<com.mokhalad.miratvlauncher.system.TvInputSource>,
    isArabic: Boolean,
    viewModel: MainViewModel,
    onOpenContext: (InstalledTvApp) -> Unit,
    onOpenInputs: () -> Unit
) {
    val favoriteApps = apps.filter { it.packageName in settings.favoritePackages }
    val recentApps = apps.filter { it.lastUsedTime > 0L }.sortedByDescending { it.lastUsedTime }.take(8)

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(22.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        val sections = (settings.homeSectionOrder + listOf("favorites", "recent", "inputs", "apps", "folders")).distinct()
            .filterNot { it in settings.hiddenHomeSections }
        sections.forEach { section ->
        when (section) {
        "favorites" -> {
            item {
                Text(
                    text = if (isArabic) "التطبيقات المفضلة" else "Favorites",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                if (favoriteApps.isEmpty()) Text(if (isArabic) "أضف تطبيقات عبر الضغط المطول." else "Long-press an app to pin it.", color = palette.textSecondary)
                val displayed = favoriteApps
                LazyRow(horizontalArrangement = Arrangement.spacedBy(settings.itemSpacingDp.dp)) {
                    items(displayed, key = { it.packageName }) { app ->
                        TvAppCard(app, settings, palette, viewModel, onOpenContext)
                    }
                }
            }
        }

        "recent" -> if (recentApps.isNotEmpty()) {
            item {
                Text(
                    text = if (isArabic) "المستخدمة مؤخراً" else "Recently Used",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(settings.itemSpacingDp.dp)) {
                    items(recentApps, key = { it.packageName }) { app ->
                        TvAppCard(app, settings, palette, viewModel, onOpenContext)
                    }
                }
            }
        }

        "inputs" -> {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "مصادر HDMI والإدخال" else "HDMI & TV Inputs",
                        color = palette.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(onClick = onOpenInputs) {
                        Text(if (isArabic) "إدارة المصادر" else "Manage Inputs")
                    }
                }
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (inputs.isEmpty()) {
                        item {
                            Surface(
                                onClick = { viewModel.systemActions.openInputChooserShortcut() },
                                colors = ClickableSurfaceDefaults.colors(containerColor = palette.surface),
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp))
                            ) {
                                Text(
                                    text = if (isArabic) "فتح قائمة مصادر التلفاز" else "Open TV Input Selector",
                                    color = palette.textPrimary,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                                )
                            }
                        }
                    } else {
                        items(inputs.filterNot { it.isHidden }) { input ->
                            Surface(
                                onClick = { viewModel.tvInputRepository.switchToInput(input.id) },
                                colors = ClickableSurfaceDefaults.colors(containerColor = palette.surface),
                                border = ClickableSurfaceDefaults.border(
                                    focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = RoundedCornerShape(14.dp))
                                ),
                                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp))
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                                    Text(input.label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                                    Text(input.stateLabel, color = palette.textSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        "apps" -> {
            item {
                Text(
                    text = if (isArabic) "جميع التطبيقات (${apps.size})" else "All Installed Apps (${apps.size})",
                    color = palette.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(settings.itemSpacingDp.dp)) {
                    items(apps, key = { it.packageName }) { app ->
                        TvAppCard(app, settings, palette, viewModel, onOpenContext)
                    }
                }
            }
        }
        "folders" -> settings.folders.forEach { folder ->
            item(key = "folder-${folder.id}") {
                Text(folder.name, color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                val folderApps = folder.packageNames.mapNotNull { pkg -> apps.find { it.packageName == pkg } }
                if (folderApps.isEmpty()) Text(if (isArabic) "المجلد فارغ" else "Empty folder", color = palette.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(settings.itemSpacingDp.coerceIn(4f, 28f).dp)) {
                    items(folderApps, key = { it.packageName }) { app -> TvAppCard(app, settings, palette, viewModel, onOpenContext) }
                }
            }
        }
        }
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
                    Surface(onClick = { viewModel.appRepository.launchApp(app.packageName) },
                        onLongClick = { onOpenContext(app) }, modifier = Modifier.fillMaxWidth(),
                        colors = ClickableSurfaceDefaults.colors(containerColor = palette.surface),
                        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = RoundedCornerShape(12.dp)))) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(app.label + if (app.packageName in settings.hiddenPackages) " · ${l("مخفي", "Hidden")}" else "", color = palette.textPrimary, modifier = Modifier.weight(1f))
                            Text(app.versionName, color = palette.textSecondary)
                        }
                    }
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
private fun TvAppCard(
    app: InstalledTvApp,
    settings: MiraSettings,
    palette: MiraPalette,
    viewModel: MainViewModel,
    onOpenContext: (InstalledTvApp) -> Unit,
    cardModifier: Modifier = Modifier.width(196.dp),
    compact: Boolean = false
) {
    val bitmap by produceState<ImageBitmap?>(null, app.packageName) {
        value = withContext(Dispatchers.IO) {
            val drawable = viewModel.appRepository.getAppBannerOrIcon(app.packageName)
            runCatching { drawable?.let { synchronized(it) { it.toBitmap(width = 240, height = 135).asImageBitmap() } } }.getOrNull()
        }
    }
    /* old drawable computation removed */
    val radius = settings.cardCornerRadiusDp.coerceIn(0f, 32f).dp

    Surface(
        onClick = { viewModel.appRepository.launchApp(app.packageName) },
        onLongClick = { onOpenContext(app) },
        modifier = cardModifier.height(if (compact) 96.dp else settings.cardHeightDp.coerceIn(90f, 180f).dp),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = palette.surface.copy(alpha = settings.cardOpacity.coerceIn(0.4f, 1f)),
            focusedContainerColor = palette.surfaceElevated
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(3.dp, palette.focusBorder), shape = RoundedCornerShape(radius))
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(radius))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(10.dp)).background(palette.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                bitmap?.let { img ->
                    Image(bitmap = img, contentDescription = app.label, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                } ?: Text(app.label.take(2).uppercase(), color = palette.primary, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(app.label, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (app.packageName in settings.favoritePackages) Text("★", color = palette.primary, fontSize = 12.sp)
                if (app.packageName in settings.hiddenPackages) Text("◌", color = palette.textSecondary, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun AppContextDialog(
    app: InstalledTvApp,
    settings: MiraSettings,
    palette: MiraPalette,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
    onMoveEarlier: () -> Unit,
    onAddFolder: (String) -> Unit,
    onMoveLater: () -> Unit,
    onAppInfo: () -> Unit,
    onUninstall: () -> Unit
) {
    val isFav = app.packageName in settings.favoritePackages
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(470.dp)
                .heightIn(max = 460.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(palette.surface)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(app.label, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                text = "${app.packageName} · v${app.versionName} · ${ByteFormatter.format(app.estimatedApkSizeBytes)}",
                color = palette.textSecondary,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(6.dp))
            Button(onClick = onOpen, modifier = Modifier.fillMaxWidth().focusRequester(focus)) { Text(if (isArabic) "فتح التطبيق" else "Open App") }
            Button(onClick = onToggleFavorite, modifier = Modifier.fillMaxWidth()) {
                Text(if (isFav) (if (isArabic) "إزالة من المفضلة" else "Remove from Favorites") else (if (isArabic) "إضافة للمفضلة" else "Add to Favorites"))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onMoveEarlier, modifier = Modifier.weight(1f)) { Text(if (isArabic) "نقل للأمام" else "Move Earlier") }
                Button(onClick = onMoveLater, modifier = Modifier.weight(1f)) { Text(if (isArabic) "نقل للخلف" else "Move Later") }
            }
            Button(onClick = onToggleHidden, modifier = Modifier.fillMaxWidth()) {
                val hidden = app.packageName in settings.hiddenPackages
                Text(if (isArabic) (if (hidden) "إظهار التطبيق" else "إخفاء التطبيق") else (if (hidden) "Show app" else "Hide app"))
            }
            if (settings.folders.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(settings.folders, key = { it.id }) { folder ->
                    Button(onClick = { onAddFolder(folder.id) }) {
                        Text((if (app.packageName in folder.packageNames) "− " else "+ ") + folder.name)
                    }
                }
            }
            Button(onClick = onAppInfo, modifier = Modifier.fillMaxWidth()) { Text(if (isArabic) "معلومات التطبيق ومسح الكاش" else "App Info & Cache") }
            if (!app.isSystemApp) {
                Button(onClick = onUninstall, modifier = Modifier.fillMaxWidth()) { Text(if (isArabic) "إزالة التثبيت" else "Uninstall App") }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text(if (isArabic) "إغلاق" else "Close") }
        }
    }
}
