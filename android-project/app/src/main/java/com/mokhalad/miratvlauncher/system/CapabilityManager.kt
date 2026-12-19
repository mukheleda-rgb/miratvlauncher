package com.mokhalad.miratvlauncher.system

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.tv.TvInputManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.mokhalad.miratvlauncher.overlay.MiraAccessibilityService

enum class FeatureAvailability {
    DIRECT_API,
    SYSTEM_SETTINGS_SHORTCUT,
    PERMISSION_REQUIRED,
    UNSUPPORTED_ON_NON_ROOT
}

data class DeviceCapabilities(
    val apiLevel: Int,
    val supportsBlurRenderEffect: Boolean,
    val supportsPerAppLocaleApi: Boolean,
    val hasAccessibilityEnabled: Boolean,
    val hasOverlayPermission: Boolean,
    val hasUsageStatsPermission: Boolean,
    val hasTvInputService: Boolean,
    val isXiaomiDevice: Boolean,
    val canControlVolumeDirectly: Boolean,
    val hardwarePictureControl: FeatureAvailability,
    val hardwareBacklightControl: FeatureAvailability,
    val globalEqualizerControl: FeatureAvailability,
    val otherAppsCacheClear: FeatureAvailability,
    val directHdmiSwitch: FeatureAvailability
)

class CapabilityManager(private val context: Context) {

    fun inspect(): DeviceCapabilities {
        val tvInputManager = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
        val hasTvInputs = try {
            !tvInputManager?.tvInputList.isNullOrEmpty()
        } catch (_: SecurityException) {
            false
        }

        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        val isXiaomi = manufacturer.contains("xiaomi") || brand.contains("xiaomi") || manufacturer.contains("mitv")

        val hasCanSwitchDirect = context.checkSelfPermission("android.permission.TV_INPUT_HARDWARE") ==
            PackageManager.PERMISSION_GRANTED

        return DeviceCapabilities(
            apiLevel = Build.VERSION.SDK_INT,
            supportsBlurRenderEffect = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
            supportsPerAppLocaleApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
            hasAccessibilityEnabled = isAccessibilityServiceEnabled(),
            hasOverlayPermission = Settings.canDrawOverlays(context),
            hasUsageStatsPermission = hasUsageStatsPermission(),
            hasTvInputService = hasTvInputs,
            isXiaomiDevice = isXiaomi,
            canControlVolumeDirectly = true,
            hardwarePictureControl = FeatureAvailability.SYSTEM_SETTINGS_SHORTCUT,
            hardwareBacklightControl = FeatureAvailability.UNSUPPORTED_ON_NON_ROOT,
            globalEqualizerControl = FeatureAvailability.SYSTEM_SETTINGS_SHORTCUT,
            otherAppsCacheClear = FeatureAvailability.SYSTEM_SETTINGS_SHORTCUT,
            directHdmiSwitch = if (hasCanSwitchDirect) {
                FeatureAvailability.DIRECT_API
            } else {
                FeatureAvailability.SYSTEM_SETTINGS_SHORTCUT
            }
        )
    }

    fun isAccessibilityServiceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val target = "${context.packageName}/${MiraAccessibilityService::class.java.name}"
        return enabled.split(':').any { it.equals(target, ignoreCase = true) }
    }

    fun hasUsageStatsPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun canResolveIntent(intent: Intent): Boolean {
        return intent.resolveActivity(context.packageManager) != null
    }
}
