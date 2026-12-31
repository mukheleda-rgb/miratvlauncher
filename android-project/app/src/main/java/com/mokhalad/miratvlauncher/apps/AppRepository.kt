package com.mokhalad.miratvlauncher.apps

import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import com.mokhalad.miratvlauncher.settings.AppSortOrder
import com.mokhalad.miratvlauncher.settings.MiraSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class InstalledTvApp(
    val packageName: String,
    val label: String,
    val versionName: String,
    val isTvLeanbackApp: Boolean,
    val isSystemApp: Boolean,
    val firstInstallTime: Long,
    val lastUsedTime: Long,
    val estimatedApkSizeBytes: Long
)

class AppRepository(private val context: Context) {
    private val pm: PackageManager = context.packageManager
    private val launchHistory = context.getSharedPreferences("mira_launch_history", Context.MODE_PRIVATE)

    private fun recordLaunch(packageName: String) {
        val previous = launchHistory.all.mapNotNull { (key, value) ->
            (value as? Long)?.let { key to it }
        }.toMap()
        val kept = (previous + (packageName to System.currentTimeMillis())).entries
            .sortedByDescending { it.value }.take(32)
        launchHistory.edit().clear().also { edit ->
            kept.forEach { edit.putLong(it.key, it.value) }
        }.apply()
    }

    suspend fun refreshRecentUsage(apps: List<InstalledTvApp>, hasUsageStatsPermission: Boolean) =
        withContext(Dispatchers.IO) {
            val usage = recentUsage(hasUsageStatsPermission)
            apps.map { it.copy(lastUsedTime = usage[it.packageName] ?: 0L) }
        }

    private fun recentUsage(hasUsageStatsPermission: Boolean): Map<String, Long> {
        val system = if (hasUsageStatsPermission) queryRecentUsageMap() else emptyMap()
        val local = launchHistory.all.mapNotNull { (key, value) ->
            (value as? Long)?.let { key to it }
        }.toMap()
        return (system.keys + local.keys).associateWith { maxOf(system[it] ?: 0L, local[it] ?: 0L) }
    }

    // Memory-bounded LRU caches tailored for low-RAM TV hardware (MiTV_MZTU0).
    private val iconCache = LruCache<String, Drawable>(48)
    private val bannerCache = LruCache<String, Drawable>(24)

    suspend fun loadInstalledApps(hasUsageStatsPermission: Boolean): List<InstalledTvApp> =
        withContext(Dispatchers.IO) {
            val leanbackPackages = queryPackagesForCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
            val standardPackages = queryPackagesForCategory(Intent.CATEGORY_LAUNCHER)
            val allPackages = (leanbackPackages + standardPackages)
                .filter { it != context.packageName }
                .distinct()

            val usageMap = recentUsage(hasUsageStatsPermission)

            allPackages.mapNotNull { pkg ->
                runCatching {
                    val appInfo = pm.getApplicationInfo(pkg, 0)
                    val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                    }
                    val apkFile = File(appInfo.sourceDir)
                    val apkSize = (if (apkFile.exists()) apkFile.length() else 0L) +
                        (appInfo.splitSourceDirs?.sumOf { File(it).length() } ?: 0L)
                    InstalledTvApp(
                        packageName = pkg,
                        label = pm.getApplicationLabel(appInfo).toString(),
                        versionName = pkgInfo.versionName ?: "—",
                        isTvLeanbackApp = leanbackPackages.contains(pkg),
                        isSystemApp = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                        firstInstallTime = pkgInfo.firstInstallTime,
                        lastUsedTime = usageMap[pkg] ?: 0L,
                        estimatedApkSizeBytes = apkSize
                    )
                }.getOrNull()
            }.sortedBy { it.label.lowercase() }
        }

    fun getAppBannerOrIcon(packageName: String): Drawable? {
        bannerCache.get(packageName)?.let { return it }
        val banner = runCatching { pm.getApplicationBanner(packageName) }.getOrNull()
        if (banner != null) {
            bannerCache.put(packageName, banner)
            return banner
        }
        return getAppIcon(packageName)
    }

    fun getAppIcon(packageName: String): Drawable? {
        iconCache.get(packageName)?.let { return it }
        val icon = runCatching { pm.getApplicationIcon(packageName) }.getOrNull()
        if (icon != null) {
            iconCache.put(packageName, icon)
        }
        return icon
    }

    fun clearCaches() {
        iconCache.evictAll()
        bannerCache.evictAll()
    }

    fun launchApp(packageName: String): Boolean {
        val leanbackIntent = pm.getLeanbackLaunchIntentForPackage(packageName)
        val launchIntent = leanbackIntent ?: pm.getLaunchIntentForPackage(packageName) ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            recordLaunch(packageName)
            true
        }.getOrDefault(false)
    }

    fun sortAndFilter(
        apps: List<InstalledTvApp>,
        settings: MiraSettings,
        query: String,
        includeHidden: Boolean = false
    ): List<InstalledTvApp> = sortInstalledApps(apps, settings, query, includeHidden)

    private fun queryPackagesForCategory(category: String): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(category)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolved.mapNotNull { it.activityInfo?.packageName }.toSet()
    }

    private fun queryRecentUsageMap(): Map<String, Long> {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return emptyMap()
        val now = System.currentTimeMillis()
        val weekAgo = now - 7L * 24L * 60L * 60L * 1000L
        return runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, weekAgo, now)
                ?.groupBy { it.packageName }
                ?.mapValues { entry -> entry.value.maxOfOrNull { it.lastTimeUsed } ?: 0L }
                ?: emptyMap()
        }.getOrDefault(emptyMap())
    }
}


/** Uses locally available package metadata and the existing manual/usage history. */
internal fun sortInstalledApps(
    apps: List<InstalledTvApp>,
    settings: MiraSettings,
    query: String = "",
    includeHidden: Boolean = false
): List<InstalledTvApp> {
    val normalized = query.trim().lowercase()
    val filtered = apps.filter { app ->
        (includeHidden || app.packageName !in settings.hiddenPackages) &&
            (normalized.isEmpty() || app.label.lowercase().contains(normalized) ||
                app.packageName.lowercase().contains(normalized))
    }
    val name = compareBy<InstalledTvApp> { it.label.lowercase() }.thenBy { it.packageName }
    val comparator = when (settings.sortOrder) {
        AppSortOrder.NAME -> name
        AppSortOrder.INSTALL_DATE -> compareByDescending<InstalledTvApp> { it.firstInstallTime }.then(name)
        AppSortOrder.SIZE -> compareByDescending<InstalledTvApp> { it.estimatedApkSizeBytes }.then(name)
        AppSortOrder.RECENT_USAGE -> compareByDescending<InstalledTvApp> { it.lastUsedTime }.then(name)
        AppSortOrder.MANUAL -> {
            val orderIndex = settings.manualAppOrder.withIndex().associate { it.value to it.index }
            compareBy<InstalledTvApp> { orderIndex[it.packageName] ?: Int.MAX_VALUE }.then(name)
        }
    }
    return filtered.sortedWith(comparator)
}
