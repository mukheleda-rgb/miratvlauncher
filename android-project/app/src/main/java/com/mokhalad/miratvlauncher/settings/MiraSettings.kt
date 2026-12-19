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
enum class AppLayoutStyle {
    CARDS, GRID, LIST, HORIZONTAL_ROWS
}

@Serializable
enum class AppSortOrder {
    MANUAL, NAME, INSTALL_DATE, RECENT_USAGE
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
    val version: Int = 1,
    val operationMode: OperationMode = OperationMode.COMBINED,
    val languageCode: String = "ar",
    val themeId: MiraThemeId = MiraThemeId.OCEAN_BLUE,
    val appearanceMode: AppearanceMode = AppearanceMode.DARK,
    val showBrandSignature: Boolean = true,
    val titleEffect: TitleEffect = TitleEffect.GRADIENT_FLOW,
    val titleFontSizeSp: Float = 38f,
    val bodyFontScale: Float = 1.0f,
    val cardCornerRadiusDp: Float = 18f,
    val cardOpacity: Float = 0.88f,
    val gridColumns: Int = 5,
    val cardHeightDp: Float = 128f,
    val itemSpacingDp: Float = 16f,
    val disableAllEffects: Boolean = false,
    val lowResourceMode: Boolean = false,
    val animationSpeedFactor: Float = 1.0f,
    val layoutStyle: AppLayoutStyle = AppLayoutStyle.HORIZONTAL_ROWS,
    val sortOrder: AppSortOrder = AppSortOrder.MANUAL,
    val showClock: Boolean = true,
    val showWeatherCard: Boolean = false,
    val showWifiStatus: Boolean = true,
    val showCurrentInput: Boolean = true,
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
    val quickSettingOrder: List<String> = listOf(
        "volume", "mute", "sound", "picture", "wifi", "bluetooth",
        "hdmi", "device", "favorites", "storage", "system_settings",
        "sleep_timer", "play_store", "system_update"
    ),
    val hiddenQuickSettings: Set<String> = emptySet(),
    val wallpaperUri: String? = null,
    val wallpaperDimAlpha: Float = 0.45f,
    val wallpaperBlurDp: Float = 0f,
    val extractPaletteFromWallpaper: Boolean = false,
    val autoStartOverlayHintOnBoot: Boolean = true,
    val customArabicFontPath: String? = null,
    val customEnglishFontPath: String? = null,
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
