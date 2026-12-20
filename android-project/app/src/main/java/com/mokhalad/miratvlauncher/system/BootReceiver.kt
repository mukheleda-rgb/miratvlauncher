package com.mokhalad.miratvlauncher.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mokhalad.miratvlauncher.MainActivity
import com.mokhalad.miratvlauncher.settings.OperationMode

/**
 * Lightweight BroadcastReceiver supporting standard boot and TV fast/quick-boot actions.
 * Never disables stock Google TV launcher or bypasses Android 14 security restrictions.
 *
 * When the user explicitly enables `launchHomeOnBoot` (and mode is not OVERLAY_ONLY),
 * it attempts to bring MIRA TV Launcher to the foreground after power-off/reboot—helpful
 * on TV firmwares that reset the default HOME role after a power cycle.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val isBootEvent = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        if (!isBootEvent) return

        val prefs = context.getSharedPreferences("mira_runtime_state", Context.MODE_PRIVATE)
        val caps = CapabilityManager(context)
        val actions = SystemActionsHelper(context)
        val isDefault = actions.isDefaultHomeApp()
        val launchOnBoot = prefs.getBoolean("launch_home_on_boot", false)
        val mode = prefs.getString("operation_mode", OperationMode.COMBINED.name)
        val canLaunchHome = launchOnBoot &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            mode != OperationMode.OVERLAY_ONLY.name

        var launchSucceeded = false
        if (canLaunchHome && !isDefault) {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra("start_destination", "home")
                putExtra("launched_from_boot", true)
            }
            launchSucceeded = runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
        }

        prefs.edit()
            .putLong("last_boot_seen_ms", System.currentTimeMillis())
            .putBoolean("overlay_service_enabled_at_boot", caps.isAccessibilityServiceEnabled())
            .putBoolean("default_home_at_boot", isDefault)
            .putBoolean("boot_launch_attempted", canLaunchHome && !isDefault)
            .putBoolean("boot_launch_succeeded", launchSucceeded)
            .apply()
    }
}
