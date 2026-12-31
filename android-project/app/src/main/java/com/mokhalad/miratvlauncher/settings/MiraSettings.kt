package com.mokhalad.miratvlauncher.settings

import com.mokhalad.miratvlauncher.theme.AppearanceMode
import com.mokhalad.miratvlauncher.theme.MiraThemeId
import com.mokhalad.miratvlauncher.theme.TitleEffect
import kotlinx.serialization.Serializable

@Serializable
enum class OperationMode {
    FULL_LAUNCHER,
    OVERLAY_ONLY,
    COMBINED
}

@Serializable
enum class WallpaperMode { NONE, SHARED, PER_SECTION, PANORAMIC, ROTATING, ONLINE;
    companion object { val available = listOf(NONE, SHARED, ROTATING, ONLINE) }
}

@Serializable enum class WallpaperSource { COMMONS, OPENVERSE, NASA_EPIC, BING, GOOGLE_PHOTOS, PIKWIZARD, PIXABAY, PEXELS, LIFE_OF_PIX, NASA_IMAGES, ART_INSTITUTE, MET_MUSEUM, PICSUM, CLEVELAND_ART, WIKIMEDIA_POTD, LOC_PHOTOS;
    companion object {
        // Legacy names are retained only to decode saved images and backups.
        val direct = listOf(BING, PICSUM)
        val available = direct
    }
}
@Serializable enum class HeroInfoPlacement { NONE, BESIDE, BELOW }
@Serializable enum class AppTileStyle { CARD, ICON }
@Serializable enum class AppFocusShape { ROUND, SQUARE }
@Serializable enum class HomeWidget { MATCHES, PRAYER, NEWS, WEATHER, DEVICE, DATE, MEDIA, RECOMMENDATIONS }
@Serializable enum class WidgetSide { START, END }
@Serializable enum class HomeRowAlignment { AUTO, CENTER, LEFT, RIGHT }
@Serializable enum class NewsSource {
    BBC_ARABIC, BBC_ENGLISH, AL_JAZEERA_ARABIC, FRANCE24_ARABIC, UN_ARABIC,
    DW_ARABIC, AL_JAZEERA_ENGLISH, DW_ENGLISH,
    FRANCE24_SPORT_ARABIC, FRANCE24_ECONOMY_ARABIC, FRANCE24_CULTURE_ARABIC,
    BBC_SPORT_ENGLISH, BBC_BUSINESS_ENGLISH, BBC_TECH_ENGLISH, BBC_HEALTH_ENGLISH,
    BBC_CULTURE_ENGLISH, FRANCE24_SPORT_ENGLISH, FRANCE24_BUSINESS_ENGLISH
}
@Serializable enum class NewsDisplayMode { CARDS, TICKER }
@Serializable enum class BundledFont(val labelEn: String, val labelAr: String) {
    SYSTEM("System Default", "خط النظام الافتراضي"),
    EL_MESSIRI("El Messiri", "المسيري (El Messiri)"),
    CAIRO("Cairo", "القاهرة (Cairo)"),
    TAJAWAL("Tajawal", "تجول (Tajawal)"),
    ALMARAI("Almarai", "المراعي (Almarai)"),
    IBM_PLEX_SANS_ARABIC("IBM Plex Sans Arabic", "IBM Plex عربي")
}
/** Physical display corners, deliberately independent of language direction. */
@Serializable
enum class ScreensaverCorner(val isTop: Boolean, val isLeft: Boolean) {
    TOP_LEFT(true, true),
    TOP_RIGHT(true, false),
    BOTTOM_LEFT(false, true),
    BOTTOM_RIGHT(false, false)
}
@Serializable enum class ScreensaverMode { PHOTOS, EFFECTS, BOTH }
@Serializable enum class ScreensaverEffect { AURORA, COSMIC_STARS, FLOATING_ORBS, COLOR_MESH }
@Serializable data class FavoriteTeam(val id: String, val name: String, val leagueId: String = "", val league: String = "", val badge: String = "")
@Serializable data class OnlineWallpaper(val fileName: String, val title: String, val creator: String = "", val license: String = "", val page: String = "", val source: WallpaperSource = WallpaperSource.COMMONS, val capturedAt: Long = 0L)

/** A home design is independent of the saved classic app arrangement. */
@Serializable
enum class HomeDesign(val labelAr: String, val labelEn: String) {
    CLASSIC("التصميم الحالي", "Classic"),
    MAIN("أ · الساعة والمفضلة", "A · Clock & favorites"),
    SPLIT("ب · اللوحة الجانبية", "B · Split dashboard"),
    TIMELINE("ج · الخط الزمني", "C · Timeline"),
    ZEN("د · الساعة الهادئة", "D · Zen"),
    HERO("هـ · التطبيق البارز", "E · Hero"),
    BENTO("و · شبكة المعلومات", "F · Bento");

    fun label(ar: Boolean): String = if (ar) labelAr else labelEn

    /** Keep retired enum names readable from older backups, but never offer them again. */
    fun activeDesign(): HomeDesign = when (this) {
        TIMELINE -> MAIN
        BENTO -> SPLIT
        else -> this
    }

    companion object {
        val available = listOf(CLASSIC, MAIN, SPLIT, ZEN, HERO)
    }
}

@Serializable
enum class AppLayoutStyle {
    CARDS, GRID, LIST, HORIZONTAL_ROWS;
    companion object { val available = listOf(GRID, HORIZONTAL_ROWS, LIST) }
}

@Serializable
enum class AppSortOrder {
    MANUAL, NAME, INSTALL_DATE, RECENT_USAGE, SIZE
}

@Serializable
enum class OverlaySide {
    LEFT, RIGHT, END_EDGE
}

@Serializable
enum class RemoteButtonId {
    RED, GREEN, YELLOW, BLUE
}

@Serializable
enum class RemotePressType {
    SINGLE, LONG, DOUBLE
}

@Serializable
enum class RemoteActionType {
    NONE,
    TOGGLE_MAIN_PANEL,
    OPEN_FAVORITES_PANEL,
    OPEN_PICTURE_SOUND_PANEL,
    OPEN_SYSTEM_QUICK_PANEL,
    OPEN_INPUTS_PANEL,
    LAUNCH_APP,
    OPEN_HOME_LAUNCHER,
    OPEN_SETTINGS_SCREEN
}

@Serializable
data class RemoteButtonBinding(
    val buttonId: RemoteButtonId,
    val pressType: RemotePressType,
    val action: RemoteActionType,
    val targetPackage: String? = null,
    val customKeyCode: Int? = null,
    val customScanCode: Int? = null,
    val enabled: Boolean = true
)

@Serializable
data class CustomFolder(
    val id: String,
    val name: String,
    val packageNames: List<String> = emptyList()
)

@Serializable
data class CustomInputMeta(
    val inputId: String,
    val customLabel: String? = null,
    val iconName: String = "hdmi",
    val hidden: Boolean = false
)

@Serializable
data class MiraSettings(
    val version: Int = 4,
    val operationMode: OperationMode = OperationMode.COMBINED,
    val languageCode: String = "ar",
    val themeId: MiraThemeId = MiraThemeId.OCEAN_BLUE,
    val appearanceMode: AppearanceMode = AppearanceMode.DARK,
    val showBrandSignature: Boolean = true,
    val showMiraTitle: Boolean = true,
    val titleEffect: TitleEffect = TitleEffect.GRADIENT_FLOW,
    val titleFontSizeSp: Float = 38f,
    val bodyFontScale: Float = 1.0f,
    val cardCornerRadiusDp: Float = 18f,
    val cardOpacity: Float = 0.88f,
    val buttonOpacity: Float = .84f,
    val showAppCardBackground: Boolean = true,
    val appFocusShape: AppFocusShape = AppFocusShape.SQUARE,
    val showAppChannels: Boolean = false,
    val showChannelCardBackground: Boolean = true,
    // Null inherits the existing global card opacity until the user customizes channels.
    val channelCardOpacity: Float? = null,
    val clock24Hour: Boolean = true,
    val homeClockSizeSp: Float? = null,
    val compactWidgetWidthDp: Int = 200,
    val compactWidgetHeightDp: Int = 160,
    val widgetRowAlignment: HomeRowAlignment = HomeRowAlignment.AUTO,
    val appRowAlignment: HomeRowAlignment = HomeRowAlignment.AUTO,
    val favoriteRowAlignment: HomeRowAlignment = HomeRowAlignment.AUTO,
    val heroPlaybackPreview: Boolean = false,
    val heroInfoPlacement: HeroInfoPlacement = HeroInfoPlacement.BESIDE,
    val heroRecommendationsEnabled: Boolean = true,
    val gridColumns: Int = 5,
    val cardHeightDp: Float = 128f,
    val cardWidthDp: Float = 196f,
    val appIconSizeDp: Float = 76f,
    val appTileStyle: AppTileStyle = AppTileStyle.CARD,
    val itemSpacingDp: Float = 16f,
    val disableAllEffects: Boolean = false,
    val lowResourceMode: Boolean = false,
    val animationSpeedFactor: Float = 1.0f,
    val layoutStyle: AppLayoutStyle = AppLayoutStyle.HORIZONTAL_ROWS,
    val homeDesign: HomeDesign = HomeDesign.CLASSIC,
    val homeDesignLayouts: Map<HomeDesign, AppLayoutStyle> = emptyMap(),
    val sortOrder: AppSortOrder = AppSortOrder.MANUAL,
    val showClock: Boolean = true,
    val showWeatherCard: Boolean = true,
    val weatherCity: String = "Basra",
    val weatherCountry: String = "Iraq",
    val weatherFahrenheit: Boolean = false,
    val showTeamBadges: Boolean = true,
    val showWifiStatus: Boolean = true,
    val showCurrentInput: Boolean = true,
    val widgetsEnabled: Boolean = true,
    val visibleWidgets: Set<HomeWidget> = setOf(HomeWidget.MATCHES, HomeWidget.PRAYER, HomeWidget.NEWS),
    val widgetWidthPercent: Int = 30,
    val widgetOpacity: Float = .88f,
    val widgetSide: WidgetSide = WidgetSide.END,
    val favoriteTeams: List<FavoriteTeam> = emptyList(),
    val widgetCity: String = "Basra",
    val widgetCountry: String = "Iraq",
    val prayerMethod: Int = 3,
    val prayerSchool: Int = 0,
    val newsSource: NewsSource = NewsSource.BBC_ARABIC,
    // Empty means migrate from the previous single-source setting and include varied sections.
    val newsSources: Set<NewsSource> = emptySet(),
    val newsDisplayMode: NewsDisplayMode = NewsDisplayMode.CARDS,
    val newsRotationSeconds: Int = 10,
    val homeSectionOrder: List<String> = listOf("favorites", "recent", "inputs", "apps"),
    val hiddenHomeSections: Set<String> = emptySet(),
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val manualAppOrder: List<String> = emptyList(),
    val folders: List<CustomFolder> = emptyList(),
    val customInputs: List<CustomInputMeta> = emptyList(),
    val overlaySide: OverlaySide = OverlaySide.END_EDGE,
    val overlayWidthDp: Float = 360f,
    val overlayAlpha: Float = 0.86f,
    val overlayBackdropDim: Float = 0.35f,
    val overlayCornerRadiusDp: Float = 24f,
    val overlayBlurEnabled: Boolean = true,
    val softwareDimmerPercent: Float = 0f,
    val overlayEnabled: Boolean = true,
    val quickSettingOrder: List<String> = listOf(
        "volume", "mute", "sound", "picture", "wifi", "bluetooth",
        "hdmi", "device", "favorites", "storage", "system_settings",
        "sleep_timer", "play_store", "system_update"
    ),
    val hiddenQuickSettings: Set<String> = emptySet(),
    val wallpaperUri: String? = null,
    val wallpaperMode: WallpaperMode = WallpaperMode.SHARED,
    val onlineWallpaperSource: WallpaperSource = WallpaperSource.BING,
    val onlineWallpaperIntervalMinutes: Int = 30,
    val onlineWallpaper: OnlineWallpaper? = null,
    val savedOnlineWallpapers: List<OnlineWallpaper> = emptyList(),
    val sectionWallpapers: Map<String, String> = emptyMap(),
    val rotatingWallpapers: List<String> = emptyList(),
    val wallpaperRotationIndex: Int = 0,
    val wallpaperDimAlpha: Float = 0.45f,
    val wallpaperBlurDp: Float = 0f,
    val extractPaletteFromWallpaper: Boolean = false,
    val autoStartOverlayHintOnBoot: Boolean = true,
    val launchHomeOnBoot: Boolean = false,
    val bundledFont: BundledFont = BundledFont.SYSTEM,
    val customArabicFontPath: String? = null,
    val customEnglishFontPath: String? = null,
    val screensaverEnabled: Boolean = true,
    val screensaverIdleMinutes: Int = 5,
    val screensaverMode: ScreensaverMode = ScreensaverMode.BOTH,
    val screensaverPhotoUris: List<String> = emptyList(),
    val screensaverSavedWallpapers: List<OnlineWallpaper> = emptyList(),
    // Null retains the explicitly selected local/saved gallery. Providers are independent of Home.
    val screensaverWallpaperSource: WallpaperSource? = null,
    val screensaverOnlineIntervalMinutes: Int = 5,
    val screensaverOnlineWallpapers: List<OnlineWallpaper> = emptyList(),
    val screensaverGoogleWallpapers: List<OnlineWallpaper> = emptyList(),
    val screensaverEffect: ScreensaverEffect = ScreensaverEffect.AURORA,
    val screensaverPhotoIntervalSec: Int = 12,
    val screensaverShowClock: Boolean = true,
    val screensaverShowWeather: Boolean = true,
    val screensaverShowDate: Boolean = true,
    val screensaverShowPrayer: Boolean = true,
    val screensaverShowMatches: Boolean = true,
    val screensaverShowNews: Boolean = true,
    val screensaverClockCorner: ScreensaverCorner = ScreensaverCorner.BOTTOM_RIGHT,
    val screensaverWidgetCorner: ScreensaverCorner = ScreensaverCorner.BOTTOM_LEFT,
    val screensaverWidgetOpacity: Float = .62f,
    val remoteBindings: List<RemoteButtonBinding> = defaultRemoteBindings()
) {
    companion object {
        fun defaultRemoteBindings(): List<RemoteButtonBinding> = listOf(
            RemoteButtonBinding(
                buttonId = RemoteButtonId.RED,
                pressType = RemotePressType.SINGLE,
                action = RemoteActionType.TOGGLE_MAIN_PANEL
            ),
            RemoteButtonBinding(
                buttonId = RemoteButtonId.GREEN,
                pressType = RemotePressType.SINGLE,
                action = RemoteActionType.OPEN_FAVORITES_PANEL
            ),
            RemoteButtonBinding(
                buttonId = RemoteButtonId.YELLOW,
                pressType = RemotePressType.SINGLE,
                action = RemoteActionType.OPEN_PICTURE_SOUND_PANEL
            ),
            RemoteButtonBinding(
                buttonId = RemoteButtonId.BLUE,
                pressType = RemotePressType.SINGLE,
                action = RemoteActionType.OPEN_SYSTEM_QUICK_PANEL
            )
        )
    }
}


/** Validate imported settings before they reach layout, input, or service code. */
fun MiraSettings.sanitized(): MiraSettings {
    fun safe(value: Float, min: Float, max: Float, fallback: Float) =
        if (value.isFinite()) value.coerceIn(min, max) else fallback
    val defaults = MiraSettings()
    val home = listOf("favorites", "recent", "inputs", "apps", "folders")
    val quick = defaults.quickSettingOrder
    val activeDesign = homeDesign.activeDesign()
    val activeLayouts = homeDesignLayouts.filterKeys { it in HomeDesign.available && it != HomeDesign.CLASSIC }
        .filterValues { it in AppLayoutStyle.available }.toMutableMap()
    if (homeDesign != activeDesign && activeDesign !in activeLayouts) {
        homeDesignLayouts[homeDesign]?.takeIf { it in AppLayoutStyle.available }?.let { activeLayouts[activeDesign] = it }
    }
    return copy(
        version = 4,
        newsRotationSeconds = newsRotationSeconds.coerceIn(5, 60),
        homeClockSizeSp = homeClockSizeSp?.let { safe(it, 16f, 120f, 48f) },
        compactWidgetWidthDp = compactWidgetWidthDp.coerceIn(140, 420),
        compactWidgetHeightDp = compactWidgetHeightDp.coerceIn(110, 340),
        screensaverPhotoUris = (if (version < 4)
            screensaverPhotoUris + rotatingWallpapers + listOfNotNull(wallpaperUri)
            else screensaverPhotoUris).filter { it.startsWith("content:") }.distinct().take(20),
        screensaverSavedWallpapers = (if (version < 4)
            screensaverSavedWallpapers + listOfNotNull(onlineWallpaper) + savedOnlineWallpapers
            else screensaverSavedWallpapers)
            .filter { it.fileName.matches(Regex("wall_[0-9a-f-]+\\.jpg")) }
            .distinctBy { it.fileName }.take(20),
        screensaverWallpaperSource = screensaverWallpaperSource?.takeIf {
            it in WallpaperSource.direct
        },
        screensaverOnlineIntervalMinutes = screensaverOnlineIntervalMinutes.coerceIn(0, 1440),
        screensaverOnlineWallpapers = screensaverOnlineWallpapers
            .filter { it.source in WallpaperSource.direct && validScreensaverFile(it) }
            .distinctBy { it.fileName }.take(8),
        screensaverGoogleWallpapers = screensaverGoogleWallpapers
            .filter { it.source == WallpaperSource.GOOGLE_PHOTOS && validScreensaverFile(it) }
            .distinctBy { it.fileName }.take(20),
        layoutStyle = if(layoutStyle == AppLayoutStyle.CARDS) AppLayoutStyle.GRID else layoutStyle,
        homeDesign = activeDesign,
        homeDesignLayouts = activeLayouts,
        appTileStyle = if(version < 3 && (layoutStyle == AppLayoutStyle.GRID || !showAppCardBackground)) AppTileStyle.ICON else appTileStyle,
        wallpaperMode = if(wallpaperMode in WallpaperMode.available) wallpaperMode else WallpaperMode.SHARED,
        wallpaperUri = if(wallpaperMode == WallpaperMode.PER_SECTION) sectionWallpapers["HOME"] ?: wallpaperUri ?: sectionWallpapers.values.firstOrNull() else wallpaperUri,
        wallpaperRotationIndex = if(rotatingWallpapers.isEmpty()) 0 else wallpaperRotationIndex.coerceIn(0,rotatingWallpapers.lastIndex),
        languageCode = if (languageCode.startsWith("ar")) "ar" else "en",
        titleFontSizeSp = safe(titleFontSizeSp, 24f, 52f, 38f),
        bodyFontScale = safe(bodyFontScale, .85f, 1.3f, 1f),
        cardCornerRadiusDp = safe(cardCornerRadiusDp, 0f, 32f, 18f),
        cardOpacity = safe(cardOpacity, 0f, 1f, .88f),
        channelCardOpacity = channelCardOpacity?.let { if (it.isFinite()) it.coerceIn(0f, 1f) else null },
        buttonOpacity = safe(buttonOpacity, 0f, 1f, .84f),
        onlineWallpaperSource = onlineWallpaperSource.takeIf { it in WallpaperSource.direct } ?: WallpaperSource.BING,
        showWeatherCard = version < 2 || showWeatherCard || HomeWidget.WEATHER in visibleWidgets,
        visibleWidgets = visibleWidgets - HomeWidget.WEATHER,
        weatherCity = (if(version<2)widgetCity else weatherCity).trim().take(60).ifBlank { "Basra" },
        weatherCountry = (if(version<2)widgetCountry else weatherCountry).trim().take(60).ifBlank { "Iraq" },
        gridColumns = gridColumns.coerceIn(2, 7),
        cardHeightDp = safe(cardHeightDp, 80f, 220f, 128f),
        cardWidthDp = safe(cardWidthDp, 100f, 300f, 196f),
        appIconSizeDp = safe(appIconSizeDp, 40f, 140f, 76f),
        itemSpacingDp = safe(itemSpacingDp, 4f, 28f, 16f),
        animationSpeedFactor = safe(animationSpeedFactor, .5f, 2f, 1f),
        overlayWidthDp = safe(overlayWidthDp, 280f, 520f, 360f),
        overlayAlpha = safe(overlayAlpha, .4f, 1f, .86f),
        overlayBackdropDim = safe(overlayBackdropDim, 0f, .75f, .35f),
        overlayCornerRadiusDp = safe(overlayCornerRadiusDp, 0f, 36f, 24f),
        softwareDimmerPercent = safe(softwareDimmerPercent, 0f, .7f, 0f),
        wallpaperDimAlpha = safe(wallpaperDimAlpha, 0f, .9f, .45f),
        widgetWidthPercent = widgetWidthPercent.coerceIn(25, 45),
        widgetOpacity = safe(widgetOpacity, .25f, 1f, .88f),
        widgetCity = widgetCity.trim().take(60).ifBlank { "Basra" },
        widgetCountry = widgetCountry.trim().take(60).ifBlank { "Iraq" },
        prayerMethod = prayerMethod.coerceIn(0, 23),
        prayerSchool = prayerSchool.coerceIn(0, 1),
        favoriteTeams = favoriteTeams.filter { (it.id.matches(Regex("[0-9]{1,12}")) || it.id.matches(Regex("of:[a-z]{2}\\.[1-4]:[a-z0-9-]{1,100}"))) && it.name.isNotBlank() }.distinctBy { it.id }.take(12).map { it.copy(name = it.name.take(100), league = it.league.take(100), leagueId = it.leagueId.take(32), badge = it.badge.take(500).takeIf { u -> u.startsWith("https://") }.orEmpty()) },
        onlineWallpaperIntervalMinutes = onlineWallpaperIntervalMinutes.coerceIn(0, 1440),
        onlineWallpaper = onlineWallpaper?.takeIf { it.fileName.matches(Regex("wall_[0-9a-f-]+\\.jpg")) },
        savedOnlineWallpapers = savedOnlineWallpapers.filter { it.fileName.matches(Regex("wall_[0-9a-f-]+\\.jpg")) }.distinctBy { it.fileName }.take(20),
        wallpaperBlurDp = safe(wallpaperBlurDp, 0f, 24f, 0f),
        homeSectionOrder = (homeSectionOrder.filter { it in home } + home).distinct(),
        hiddenHomeSections = hiddenHomeSections.intersect(home.toSet()),
        quickSettingOrder = (quickSettingOrder.filter { it in quick } + quick).distinct(),
        hiddenQuickSettings = hiddenQuickSettings.intersect(quick.toSet()),
        favoritePackages = favoritePackages.distinct().take(500),
        manualAppOrder = manualAppOrder.distinct().take(1000),
        folders = folders.distinctBy { it.id }.take(20).map { it.copy(name = it.name.take(40), packageNames = it.packageNames.distinct().take(500)) },
        remoteBindings = remoteBindings.distinctBy { it.buttonId to it.pressType }.take(12),
        rotatingWallpapers = rotatingWallpapers.filter { it.startsWith("content:") }.distinct().take(20),
        screensaverIdleMinutes = screensaverIdleMinutes.coerceIn(0, 60),
        screensaverPhotoIntervalSec = screensaverPhotoIntervalSec.coerceIn(5, 120),
        screensaverWidgetOpacity = safe(screensaverWidgetOpacity, 0f, 1f, .62f)
    )
}

fun nextRotationIndex(index:Int,count:Int):Int = if(count<=0)0 else if(index !in 0 until count)0 else (index+1)%count

/** Classic keeps its original preference; each added design has an independent default. */
fun MiraSettings.activeHomeLayout(): AppLayoutStyle =
    if (homeDesign == HomeDesign.CLASSIC) layoutStyle
    else homeDesignLayouts[homeDesign] ?: when (homeDesign) {
        HomeDesign.SPLIT, HomeDesign.BENTO -> AppLayoutStyle.GRID
        else -> AppLayoutStyle.HORIZONTAL_ROWS
    }

fun MiraSettings.withActiveHomeLayout(value: AppLayoutStyle): MiraSettings =
    if (homeDesign == HomeDesign.CLASSIC) copy(layoutStyle = value)
    else copy(homeDesignLayouts = homeDesignLayouts + (homeDesign to value))

/** The clock has its own size; the title, fonts, and card controls stay independent. */
fun MiraSettings.resolvedHomeClockSize(design: HomeDesign = homeDesign): Float =
    homeClockSizeSp ?: when (design) {
        HomeDesign.CLASSIC -> 30f
        HomeDesign.MAIN -> 62f
        HomeDesign.SPLIT, HomeDesign.TIMELINE, HomeDesign.HERO, HomeDesign.BENTO -> 50f
        HomeDesign.ZEN -> 96f
    }

/** Retain cached images referenced by either independent gallery. */
fun MiraSettings.referencedWallpaperFiles(): Set<String> =
    (savedOnlineWallpapers + listOfNotNull(onlineWallpaper) + screensaverSavedWallpapers)
        .map { it.fileName }.toSet()


/** One existing setting controls recents in every home layout, including Bento's footer. */
fun MiraSettings.showsRecentHomeApps(): Boolean = "recent" !in hiddenHomeSections

fun MiraSettings.withRecentHomeAppsVisible(visible: Boolean): MiraSettings =
    copy(hiddenHomeSections = if (visible) hiddenHomeSections - "recent" else hiddenHomeSections + "recent")


private fun validScreensaverFile(asset: OnlineWallpaper): Boolean =
    asset.fileName.matches(Regex("wall_[0-9a-f-]+\\.jpg"))

/** Only explicitly selected provider photos are displayed; home never enters this list. */
fun MiraSettings.screensaverProviderAssets(): List<OnlineWallpaper> = when (screensaverWallpaperSource) {
    null -> emptyList()
    in WallpaperSource.direct -> screensaverOnlineWallpapers.filter { it.source == screensaverWallpaperSource }
    else -> emptyList()
}

fun MiraSettings.screensaverProviderFiles(): Set<String> =
    (screensaverOnlineWallpapers + screensaverGoogleWallpapers).map { it.fileName }.toSet()


/** Compact clock layouts display title and signature independently. */
fun MiraSettings.homeBrandCaption(): String = listOfNotNull(
    "MIRA TV".takeIf { showMiraTitle },
    "by MOKHALAD".takeIf { showBrandSignature }
).joinToString(" · ")


fun AppSortOrder.label(ar: Boolean): String = when (this) {
    AppSortOrder.MANUAL -> if (ar) "يدوي" else "Manual"
    AppSortOrder.NAME -> if (ar) "الاسم" else "Name"
    AppSortOrder.INSTALL_DATE -> if (ar) "تاريخ التثبيت" else "Install date"
    AppSortOrder.SIZE -> if (ar) "الحجم (الأكبر أولاً)" else "Size (largest first)"
    AppSortOrder.RECENT_USAGE -> if (ar) "آخر استخدام" else "Recently used"
}

/** Preserve the old selected provider, while adding regional sports and finance feeds by default. */
fun MiraSettings.effectiveNewsSources(): Set<NewsSource> {
    if (newsSources.isNotEmpty()) return newsSources
    val extras = if (languageCode.startsWith("ar")) setOf(
        NewsSource.FRANCE24_SPORT_ARABIC, NewsSource.FRANCE24_ECONOMY_ARABIC,
        NewsSource.FRANCE24_CULTURE_ARABIC
    ) else setOf(NewsSource.BBC_SPORT_ENGLISH, NewsSource.BBC_BUSINESS_ENGLISH,
        NewsSource.BBC_TECH_ENGLISH, NewsSource.BBC_HEALTH_ENGLISH, NewsSource.BBC_CULTURE_ENGLISH)
    return setOf(newsSource) + extras
}
