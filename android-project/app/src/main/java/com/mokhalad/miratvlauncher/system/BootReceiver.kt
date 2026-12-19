package com.mokhalad.miratvlauncher.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Safe, lightweight BroadcastReceiver.
 * Never attempts to bypass Android 14 Accessibility restrictions or force-enable services.
 * It only records boot readiness so the app UI can display accurate status when opened.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val prefs = context.getSharedPreferences("mira_runtime_state", Context.MODE_PRIVATE)
            prefs.edit()
                .putLong("last_boot_seen_ms", System.currentTimeMillis())
                .putBoolean("overlay_service_enabled_at_boot", CapabilityManager(context).isAccessibilityServiceEnabled())
                .apply()
        }
    }
}
