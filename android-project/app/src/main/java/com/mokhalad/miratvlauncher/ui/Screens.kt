package com.mokhalad.miratvlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.tv.material3.Button
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.MainViewModel
import com.mokhalad.miratvlauncher.device.ByteFormatter
import com.mokhalad.miratvlauncher.device.DeviceInfoSnapshot
import com.mokhalad.miratvlauncher.device.StorageSummary
import com.mokhalad.miratvlauncher.remote.RemoteKeyDiagnosticsBus
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.OperationMode
import com.mokhalad.miratvlauncher.settings.OverlaySide
import com.mokhalad.miratvlauncher.settings.RemoteActionType
import com.mokhalad.miratvlauncher.settings.RemoteButtonId
import com.mokhalad.miratvlauncher.settings.RemotePressType
import com.mokhalad.miratvlauncher.system.DeviceCapabilities
import com.mokhalad.miratvlauncher.system.TvInputSource
import com.mokhalad.miratvlauncher.theme.AppearanceMode
import com.mokhalad.miratvlauncher.theme.MiraPalette
import com.mokhalad.miratvlauncher.theme.MiraThemeId

@Composable
fun InputsScreen(
    inputs: List<TvInputSource>,
    palette: MiraPalette,
    isArabic: Boolean,
    onSwitch: (String) -> Unit,
    onOpenChooser: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = if (isArabic) "مصادر الإدخال المتوفرة" else "Available TV & HDMI Inputs",
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Button(onClick = onOpenChooser) {
                    Text(if (isArabic) "محدد النظام" else "System Input Chooser")
                }
            }
            Text(
                text = if (isArabic) {
                    "ملاحظة: إذا قيد نظام Xiaomi التبديل المباشر للتطبيقات العادية، يتم فتح قائمة المصادر الأصلية تلقائياً."
                } else {
                    "If Xiaomi Google TV firmware blocks direct passthrough switching for non-system apps, the official input selector opens automatically."
                },
                color = palette.textSecondary,
                fontSize = 12.sp
            )
        }
        items(inputs) { src ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surface)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(src.label, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("${src.id} · ${src.stateLabel}", color = palette.textSecondary, fontSize = 12.sp)
                }
                Button(onClick = { onSwitch(src.id) }) {
                    Text(if (isArabic) "تبديل" else "Switch")
                }
            }
        }
    }
}

@Composable
fun DeviceInfoScreen(
    info: DeviceInfoSnapshot,
    capabilities: DeviceCapabilities,
    palette: MiraPalette,
    isArabic: Boolean
) {
    val ramUsed = (info.ramTotalBytes - info.ramAvailableBytes).coerceAtLeast(0L)
    val ramRatio = (ramUsed.toFloat() / info.ramTotalBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val storageUsed = (info.storageTotalBytes - info.storageAvailableBytes).coerceAtLeast(0L)
    val storageRatio = (storageUsed.toFloat() / info.storageTotalBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    val uptimeHours = info.uptimeMs / (1000 * 60 * 60)
    val uptimeMins = (info.uptimeMs / (1000 * 60)) % 60

    val rows = listOf(
        (if (isArabic) "اسم الجهاز" else "Device") to info.deviceName,
        (if (isArabic) "الشركة المصنعة" else "Manufacturer") to info.manufacturer,
        (if (isArabic) "الطراز / الكود" else "Model / Code") to "${info.model} (${info.deviceCode})",
        (if (isArabic) "إصدار Android" else "Android Version") to "${info.androidVersion} (API ${info.sdkInt})",
        (if (isArabic) "رقم البناء" else "Build ID") to info.buildId,
        (if (isArabic) "تحديث الأمان" else "Security Patch") to info.securityPatch,
        (if (isArabic) "بنية المعالج" else "CPU ABI") to info.cpuAbi,
        (if (isArabic) "الشبكة / IP" else "Network / IPv4") to "${info.networkType} · ${info.localIpv4}",
        (if (isArabic) "الدقة ومعدل التحديث" else "Display") to "${info.screenResolution} @ ${info.refreshRateHz.toInt()} Hz",
        (if (isArabic) "مدة التشغيل" else "Uptime") to "${uptimeHours}h ${uptimeMins}m",
        (if (isArabic) "خدمة إمكانية الوصول" else "Accessibility Service") to if (capabilities.hasAccessibilityEnabled) "Active" else "Inactive",
        (if (isArabic) "صلاحية الاستخدام" else "Usage Stats Access") to if (capabilities.hasUsageStatsPermission) "Granted" else "Not Granted"
    )

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            MeterBar(
                label = "RAM: ${ByteFormatter.format(ramUsed)} / ${ByteFormatter.format(info.ramTotalBytes)}",
                ratio = ramRatio,
                palette = palette
            )
            Spacer(Modifier.height(10.dp))
            MeterBar(
                label = "Storage: ${ByteFormatter.format(storageUsed)} / ${ByteFormatter.format(info.storageTotalBytes)}",
                ratio = storageRatio,
                palette = palette
            )
        }
        items(rows) { (k, v) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(k, color = palette.textSecondary, fontSize = 13.sp)
                Text(v, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun StorageScreen(
    summary: StorageSummary?,
    palette: MiraPalette,
    isArabic: Boolean,
    onOpenAppInfo: (String) -> Unit,
    onUninstall: (String) -> Unit,
    onOpenStorageSettings: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = if (isArabic) "إدارة التخزين الآمنة" else "Safe Storage Overview",
                    color = palette.textPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Button(onClick = onOpenStorageSettings) {
                    Text(if (isArabic) "إعدادات تخزين النظام" else "System Storage Settings")
                }
            }
            Text(
                text = if (isArabic) {
                    "يمنع Android 14 التطبيقات العادية من مسح Cache التطبيقات الأخرى تلقائياً أو حذف ملفات Xiaomi/Google/MediaTek."
                } else {
                    "Android 14 blocks third-party apps from clearing other apps' cache automatically or deleting Xiaomi/Google/MediaTek system files."
                },
                color = palette.textSecondary,
                fontSize = 12.sp
            )
        }
        if (summary != null) {
            item {
                val ratio = (summary.usedBytes.toFloat() / summary.totalBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                MeterBar(
                    label = "${ByteFormatter.format(summary.usedBytes)} used · ${ByteFormatter.format(summary.availableBytes)} free",
                    ratio = ratio,
                    palette = palette
                )
            }
            items(summary.largestApps) { entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.surface)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(entry.label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                        Text("${ByteFormatter.format(entry.sizeBytes)} · ${entry.packageName}", color = palette.textSecondary, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onOpenAppInfo(entry.packageName) }) {
                            Text(if (isArabic) "مسح كاش" else "App Info")
                        }
                        if (!entry.isSystemApp) {
                            Button(onClick = { onUninstall(entry.packageName) }) {
                                Text(if (isArabic) "إزالة" else "Uninstall")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RemoteKeyTesterScreen(
    settings: MiraSettings,
    capabilities: DeviceCapabilities,
    palette: MiraPalette,
    isArabic: Boolean,
    viewModel: MainViewModel
) {
    val lastEvent by RemoteKeyDiagnosticsBus.lastEvent.collectAsStateWithLifecycle()
    val candidate by RemoteKeyDiagnosticsBus.lastCandidate.collectAsStateWithLifecycle()
    val history by RemoteKeyDiagnosticsBus.history.collectAsStateWithLifecycle()
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    var pressType by remember { mutableStateOf(RemotePressType.SINGLE) }
    var launchTarget by remember { mutableStateOf<RemoteButtonId?>(null) }
    val owner = LocalLifecycleOwner.current
    fun lang(ar: String, en: String) = if (isArabic) ar else en

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) RemoteKeyDiagnosticsBus.setTesterActive(true)
            if (event == Lifecycle.Event.ON_PAUSE) RemoteKeyDiagnosticsBus.setTesterActive(false)
        }
        owner.lifecycle.addObserver(observer)
        RemoteKeyDiagnosticsBus.setTesterActive(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        onDispose {
            owner.lifecycle.removeObserver(observer)
            RemoteKeyDiagnosticsBus.setTesterActive(false)
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(lang("مختبر أزرار الريموت", "Remote key tester"), color = palette.textPrimary, fontSize = 22.sp)
            Text(
                if (capabilities.hasAccessibilityEnabled)
                    lang("اضغط الزر الملون، ثم احفظه. لا تُحفظ أحداث التنقل.", "Press a colored key, then assign it. Navigation keys are protected.")
                else lang("فعّل خدمة إمكانية الوصول للاختبار العام. يمكن اختبار الأحداث المحلية هنا.", "Enable accessibility for global testing. Local events can be tested here."),
                color = palette.textSecondary, fontSize = 13.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.systemActions.openAccessibilitySettings() }) { Text(lang("تفعيل الخدمة", "Enable service")) }
                Button(onClick = { RemoteKeyDiagnosticsBus.clear() }) { Text(lang("مسح الاختبار", "Clear test")) }
                Button(onClick = { viewModel.resetRemoteDefaults() }) { Text(lang("استعادة الافتراضي", "Reset")) }
            }
        }
        lastEvent?.let { e ->
            item {
                Text("KeyCode=${e.keyCode} · ScanCode=${e.scanCode} · ${e.action} · Repeat=${e.repeatCount}", color = palette.textPrimary)
                Text("Device=${e.deviceId} · ${e.source} · Accessibility=${e.receivedByAccessibility}", color = palette.textSecondary)
            }
        }
        candidate?.let { e ->
            item {
                Text(lang("آخر زر قابل للتخصيص", "Last assignable key") + ": ${e.detectedButtonName} (${e.keyCode}/${e.scanCode})", color = palette.primary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RemoteButtonId.entries) { btn ->
                        Button(onClick = { viewModel.calibrateButton(btn, e.keyCode, e.scanCode) }) { Text(btn.name) }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RemotePressType.entries.forEach { type ->
                    Button(onClick = { pressType = type; launchTarget = null }) {
                        Text((if (pressType == type) "✓ " else "") + when (type) {
                            RemotePressType.SINGLE -> lang("عادي", "Single")
                            RemotePressType.LONG -> lang("مطول", "Long")
                            RemotePressType.DOUBLE -> lang("مزدوج", "Double")
                        })
                    }
                }
            }
        }
        items(RemoteButtonId.entries) { btn ->
            val current = settings.remoteBindings.firstOrNull { it.buttonId == btn && it.pressType == pressType }
            val calibration = settings.remoteBindings.firstOrNull { it.buttonId == btn && (it.customKeyCode != null || it.customScanCode != null) }
            Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.surface).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val buttonLabel = when (btn) {
                    RemoteButtonId.RED -> lang("الأحمر", "Red")
                    RemoteButtonId.GREEN -> lang("الأخضر", "Green")
                    RemoteButtonId.YELLOW -> lang("الأصفر", "Yellow")
                    RemoteButtonId.BLUE -> lang("الأزرق", "Blue")
                }
                Text("$buttonLabel · ${current?.action?.name ?: "NONE"} · ${current?.targetPackage.orEmpty()}", color = palette.textPrimary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RemoteActionType.entries) { action ->
                        Button(onClick = {
                            if (action == RemoteActionType.LAUNCH_APP) launchTarget = btn
                            else {
                                launchTarget = null
                                viewModel.updateRemoteBinding(btn, pressType, action, calibration?.customKeyCode, calibration?.customScanCode)
                            }
                        }) { Text(action.name.lowercase().replace("_", " ")) }
                    }
                }
                if (launchTarget == btn) {
                    Text(lang("اختر التطبيق", "Choose an app"), color = palette.textPrimary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(apps, key = { it.packageName }) { app ->
                            Button(onClick = {
                                viewModel.updateRemoteBinding(btn, pressType, RemoteActionType.LAUNCH_APP,
                                    calibration?.customKeyCode, calibration?.customScanCode, app.packageName)
                                launchTarget = null
                            }) { Text(app.label) }
                        }
                    }
                }
            }
        }
        item { Text(lang("الأحداث في هذه الجلسة: ", "Events in this session: ") + history.size, color = palette.textSecondary) }
    }
}

@Composable
fun SettingsScreen(
    settings: MiraSettings,
    capabilities: DeviceCapabilities,
    palette: MiraPalette,
    isArabic: Boolean,
    viewModel: MainViewModel
) {
    var jsonBuffer by remember { mutableStateOf("") }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text(
                text = if (isArabic) "وضع التشغيل" else "Operation Mode",
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OperationMode.entries.forEach { mode ->
                    Button(onClick = { viewModel.updateSettings { it.copy(operationMode = mode) } }) {
                        Text("${if (settings.operationMode == mode) "✓ " else ""}${mode.name.replace("_", " ")}")
                    }
                }
                Button(onClick = { viewModel.systemActions.openDefaultHomeChooser() }) {
                    Text(if (isArabic) "اختيار اللانشر الافتراضي" else "Choose Default Home")
                }
                Button(onClick = { viewModel.systemActions.openGoogleTvHomeSafe() }) {
                    Text(if (isArabic) "العودة إلى Google TV" else "Return to Google TV")
                }
            }
        }

        item {
            Text(
                text = if (isArabic) "اللغة والمظهر (RTL / LTR)" else "Language & Appearance (RTL / LTR)",
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { viewModel.updateSettings { it.copy(languageCode = "ar") } }) { Text("العربية (RTL)") }
                Button(onClick = { viewModel.updateSettings { it.copy(languageCode = "en") } }) { Text("English (LTR)") }
                AppearanceMode.entries.forEach { mode ->
                    Button(onClick = { viewModel.updateSettings { it.copy(appearanceMode = mode) } }) { Text(mode.name) }
                }
            }
        }

        item {
            Text(
                text = if (isArabic) "ثيمات MIRA (12 ثيماً)" else "MIRA Themes (12 Palettes)",
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MiraThemeId.entries) { id ->
                    Button(onClick = { viewModel.updateSettings { it.copy(themeId = id) } }) {
                        Text("${if (settings.themeId == id) "✓ " else ""}${if (isArabic) id.displayNameAr else id.displayName}")
                    }
                }
            }
        }

        item {
            Text(
                text = if (isArabic) "إعدادات اللوحة العائمة" else "Floating Sidebar Settings",
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OverlaySide.entries.forEach { side ->
                    Button(onClick = { viewModel.updateSettings { it.copy(overlaySide = side) } }) {
                        Text("Side: ${side.name}")
                    }
                }
                Button(onClick = { viewModel.updateSettings { it.copy(overlayBlurEnabled = !it.overlayBlurEnabled) } }) {
                    Text("Blur: ${if (settings.overlayBlurEnabled) "On" else "Off"}")
                }
                Button(onClick = { viewModel.updateSettings { it.copy(lowResourceMode = !it.lowResourceMode) } }) {
                    Text("Low-RAM Mode: ${if (settings.lowResourceMode) "On" else "Off"}")
                }
            }
        }

        item {
            Text(
                text = if (isArabic) "الصلاحيات والخدمات" else "Permissions & Services",
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { viewModel.systemActions.openAccessibilitySettings() }) {
                    Text("Accessibility (${if (capabilities.hasAccessibilityEnabled) "Active" else "Off"})")
                }
                Button(onClick = { viewModel.systemActions.openOverlayPermissionSettings() }) {
                    Text("Overlay Permission (${if (capabilities.hasOverlayPermission) "Granted" else "Off"})")
                }
                Button(onClick = { viewModel.systemActions.openUsageAccessSettings() }) {
                    Text("Usage Stats (${if (capabilities.hasUsageStatsPermission) "Granted" else "Off"})")
                }
            }
        }

        item {
            Text(
                text = if (isArabic) "النسخ الاحتياطي واستيراد JSON" else "JSON Backup Export & Import",
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { jsonBuffer = viewModel.exportSettingsJson() }) {
                    Text(if (isArabic) "توليد نسخة JSON" else "Export JSON")
                }
                Button(onClick = { viewModel.importSettingsJson(jsonBuffer) }) {
                    Text(if (isArabic) "استيراد JSON" else "Import JSON")
                }
                Button(onClick = { viewModel.resetAllSettings() }) {
                    Text(if (isArabic) "إعادة ضبط الكل" else "Reset All Settings")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = jsonBuffer,
                onValueChange = { jsonBuffer = it },
                placeholder = { Text("JSON settings payload…") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            )
        }
    }
}

@Composable
private fun MeterBar(label: String, ratio: Float, palette: MiraPalette) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(palette.surfaceElevated)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction = ratio)
                    .fillMaxHeight()
                    .background(if (ratio > 0.85f) Color(0xFFEF4444) else palette.primary)
            )
        }
    }
}
