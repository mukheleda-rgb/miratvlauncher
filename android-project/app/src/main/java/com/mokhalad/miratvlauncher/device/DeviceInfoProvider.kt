package com.mokhalad.miratvlauncher.device

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.hardware.display.DisplayManager
import android.view.Display
import java.net.Inet4Address
import java.net.NetworkInterface

data class DeviceInfoSnapshot(
    val deviceName: String,
    val manufacturer: String,
    val model: String,
    val deviceCode: String,
    val androidVersion: String,
    val sdkInt: Int,
    val buildId: String,
    val securityPatch: String,
    val cpuAbi: String,
    val ramTotalBytes: Long,
    val ramAvailableBytes: Long,
    val storageTotalBytes: Long,
    val storageAvailableBytes: Long,
    val networkType: String,
    val localIpv4: String,
    val screenResolution: String,
    val refreshRateHz: Float,
    val uptimeMs: Long
)

class DeviceInfoProvider(private val context: Context) {

    fun capture(): DeviceInfoSnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val statFs = StatFs(Environment.getDataDirectory().path)
        val storageTotal = statFs.totalBytes
        val storageAvailable = statFs.availableBytes

        val (width, height, refreshRate) = readDisplayMetrics()
        val networkType = readNetworkType()
        val ipv4 = readLocalIpv4()

        val name = "${Build.BRAND.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"

        return DeviceInfoSnapshot(
            deviceName = name,
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            deviceCode = Build.DEVICE,
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            buildId = Build.DISPLAY ?: Build.ID,
            securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Build.VERSION.SECURITY_PATCH
            } else {
                "Unavailable"
            },
            cpuAbi = Build.SUPPORTED_ABIS.joinToString(", "),
            ramTotalBytes = memInfo.totalMem,
            ramAvailableBytes = memInfo.availMem,
            storageTotalBytes = storageTotal,
            storageAvailableBytes = storageAvailable,
            networkType = networkType,
            localIpv4 = ipv4,
            screenResolution = "${width}×${height}",
            refreshRateHz = refreshRate,
            uptimeMs = SystemClock.elapsedRealtime()
        )
    }

    private fun readDisplayMetrics(): Triple<Int, Int, Float> {
        // Application contexts are not visual contexts on Android 14.
        // Query the physical display through DisplayManager rather than Context.display
        // (which can throw UnsupportedOperationException before MainActivity is drawn).
        return runCatching {
            val manager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
            val display = manager?.getDisplay(Display.DEFAULT_DISPLAY)
            val mode = display?.mode
            if (mode != null) Triple(mode.physicalWidth, mode.physicalHeight, mode.refreshRate)
            else {
                val dm = context.resources.displayMetrics
                Triple(dm.widthPixels, dm.heightPixels, 0f)
            }
        }.getOrElse {
            val dm = context.resources.displayMetrics
            Triple(dm.widthPixels, dm.heightPixels, 0f)
        }
    }

    private fun readNetworkType(): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return "Unknown"
        val active = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(active) ?: return "Offline"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            else -> "Connected"
        }
    }

    private fun readLocalIpv4(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return "—"
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        return addr.hostAddress ?: "—"
                    }
                }
            }
            "—"
        }.getOrDefault("—")
    }
}
