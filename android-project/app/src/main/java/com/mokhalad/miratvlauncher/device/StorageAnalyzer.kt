package com.mokhalad.miratvlauncher.device

import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class StorageSummary(
    val totalBytes: Long,
    val usedBytes: Long,
    val availableBytes: Long,
    val largestApps: List<AppStorageEntry>,
    val accessibleDownloads: List<DownloadFileEntry>,
    val exactAppSizesAvailable: Boolean,
    val allAppSizes: Map<String, AppStorageEntry> = emptyMap()
)

data class AppStorageEntry(
    val packageName: String,
    val label: String,
    val sizeBytes: Long,
    val isSystemApp: Boolean,
    val exact: Boolean = false
)

data class DownloadFileEntry(
    val name: String,
    val path: String,
    val sizeBytes: Long
)

/**
 * Provides safe, transparent storage inspection without root.
 * Never deletes Xiaomi, Google, or MediaTek system files.
 */
class StorageAnalyzer(private val context: Context) {

    suspend fun analyze(
        apps: List<InstalledTvApp>,
        hasUsageStatsPermission: Boolean
    ): StorageSummary = withContext(Dispatchers.IO) {
        val statFs = StatFs(Environment.getDataDirectory().path)
        val total = statFs.totalBytes
        val avail = statFs.availableBytes
        val used = (total - avail).coerceAtLeast(0L)

        val storageStats = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
        var measuredCount = 0

        val appSizes = apps.map { app ->
            var exact = false
            val measuredSize = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasUsageStatsPermission && storageStats != null) {
                runCatching {
                    val user = android.os.Process.myUserHandle()
                    val stats = storageStats.queryStatsForPackage(
                        StorageManager.UUID_DEFAULT,
                        app.packageName,
                        user
                    )
                    measuredCount++
                    exact = true
                    stats.appBytes + stats.dataBytes
                }.getOrDefault(app.estimatedApkSizeBytes)
            } else {
                app.estimatedApkSizeBytes
            }
            AppStorageEntry(
                packageName = app.packageName,
                label = app.label,
                sizeBytes = measuredSize,
                isSystemApp = app.isSystemApp,
                exact = exact
            )
        }.sortedByDescending { it.sizeBytes }

        val downloads = readAccessibleDownloads()

        StorageSummary(
            totalBytes = total,
            usedBytes = used,
            availableBytes = avail,
            largestApps = appSizes.take(20),
            accessibleDownloads = downloads,
            exactAppSizesAvailable = apps.isNotEmpty() && measuredCount == apps.size,
            allAppSizes = appSizes.associateBy { it.packageName }
        )
    }

    private fun readAccessibleDownloads(): List<DownloadFileEntry> {
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS) ?: return emptyList()
        if (!dir.exists() || !dir.canRead()) return emptyList()
        return runCatching {
            dir.listFiles()
                ?.filter { it.isFile }
                ?.sortedByDescending { it.length() }
                ?.take(25)
                ?.map { file: File ->
                    DownloadFileEntry(
                        name = file.name,
                        path = file.absolutePath,
                        sizeBytes = file.length()
                    )
                } ?: emptyList()
        }.getOrDefault(emptyList())
    }
}

object ByteFormatter {
    fun format(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format("%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format("%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format("%.2f GB", gb)
    }
}
