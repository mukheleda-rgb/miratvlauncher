package com.mokhalad.miratvlauncher.system

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings

class SystemActionsHelper(private val context: Context, private val afterActivityLaunch: () -> Unit = {}) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun getMediaVolume(): Int = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    fun getMaxMediaVolume(): Int = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    fun isMuted(): Boolean {
        return audioManager.isStreamMute(AudioManager.STREAM_MUSIC) || getMediaVolume() == 0
    }

    fun setMediaVolume(level: Int) {
        val clamped = level.coerceIn(0, getMaxMediaVolume())
        runCatching { audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, AudioManager.FLAG_SHOW_UI) }
    }

    fun adjustVolumeUp() {
        runCatching { audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_RAISE,
            AudioManager.FLAG_SHOW_UI
        ) }
    }

    fun adjustVolumeDown() {
        runCatching { audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI
        ) }
    }

    fun toggleMute() {
        runCatching { audioManager.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_TOGGLE_MUTE,
            AudioManager.FLAG_SHOW_UI
        ) }
    }

    fun safeStart(intent: Intent): Boolean {
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                afterActivityLaunch()
                true
            } else {
                false
            }
        }.getOrDefault(false)
    }

    fun openSystemSettings(): Boolean = safeStart(Intent(Settings.ACTION_SETTINGS))
    fun openWifiSettings(): Boolean = safeStart(Intent(Settings.ACTION_WIFI_SETTINGS))
    fun openBluetoothSettings(): Boolean = safeStart(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    fun openDisplaySettings(): Boolean = safeStart(Intent(Settings.ACTION_DISPLAY_SETTINGS))
    fun openSoundSettings(): Boolean = safeStart(Intent(Settings.ACTION_SOUND_SETTINGS))
    fun openStorageSettings(): Boolean = safeStart(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
    fun openAccessibilitySettings(): Boolean = safeStart(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    fun openUsageAccessSettings(): Boolean = safeStart(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))

    fun openOverlayPermissionSettings(): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        return safeStart(intent) || openSystemSettings()
    }

    fun openAppDetails(packageName: String): Boolean {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        )
        return safeStart(intent)
    }

    fun requestUninstall(packageName: String): Boolean {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
        return safeStart(intent)
    }

    fun openPictureSettingsShortcut(): Boolean {
        // Attempt standard Android TV display/picture intents before falling back to system Settings.
        val candidates = listOf(
            Intent("com.android.tv.action.OPEN_DISPLAY_SETTINGS"),
            Intent("com.xiaomi.mitv.settings.PICTURE"),
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        return candidates.any { safeStart(it) }
    }

    fun openAudioOutputShortcut(): Boolean {
        val candidates = listOf(
            Intent("com.android.tv.action.OPEN_SOUND_SETTINGS"),
            Intent(Settings.ACTION_SOUND_SETTINGS),
            Intent(Settings.ACTION_BLUETOOTH_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        return candidates.any { safeStart(it) }
    }

    fun openSleepSettings(): Boolean = safeStart(Intent("android.settings.BATTERY_SAVER_SETTINGS")) ||
        openDisplaySettings()

    fun openSystemUpdateShortcut(): Boolean {
        val candidates = listOf(
            Intent("android.settings.SYSTEM_UPDATE_SETTINGS"),
            Intent(Settings.ACTION_DEVICE_INFO_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
        return candidates.any { safeStart(it) }
    }

    fun openPlayStore(): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://featured"))
            .setPackage("com.android.vending")
        return safeStart(intent) || safeStart(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MARKET))
    }

    fun openInputChooserShortcut(): Boolean {
        val candidates = listOf(
            Intent("com.android.tv.action.VIEW_INPUTS"),
            Intent("android.media.tv.action.SETUP_INPUTS"),
            Intent(Settings.ACTION_SETTINGS)
        )
        return candidates.any { safeStart(it) }
    }

    fun getCurrentDefaultHomePackage(): String? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.resolveActivity(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        return resolveInfo?.activityInfo?.packageName
    }

    fun isDefaultHomeApp(): Boolean = getCurrentDefaultHomePackage() == context.packageName

    fun createDefaultHomeRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val roleManager = context.getSystemService(Context.ROLE_SERVICE) as? RoleManager ?: return null
        return if (roleManager.isRoleAvailable(RoleManager.ROLE_HOME) && !roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
            roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
        } else {
            null
        }
    }

    fun openDefaultHomeChooser(): Boolean {
        return safeStart(Intent(Settings.ACTION_HOME_SETTINGS)) || openSystemSettings()
    }

    fun openGoogleTvHomeSafe(): Boolean {
        val knownLaunchers = listOf(
            "com.google.android.apps.tv.launcherx",
            "com.google.android.tvlauncher",
            "com.mitv.tvhome"
        )
        for (pkg in knownLaunchers) {
            val launchIntent = context.packageManager.getLeanbackLaunchIntentForPackage(pkg) ?: context.packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null && safeStart(launchIntent)) {
                return true
            }
        }
        return openDefaultHomeChooser()
    }
}
