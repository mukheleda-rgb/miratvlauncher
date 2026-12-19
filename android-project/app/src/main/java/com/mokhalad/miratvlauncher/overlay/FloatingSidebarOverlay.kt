package com.mokhalad.miratvlauncher.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.system.SystemActionsHelper
import com.mokhalad.miratvlauncher.system.TvInputSource
import com.mokhalad.miratvlauncher.theme.MiraPalette
import com.mokhalad.miratvlauncher.theme.MiraThemeEngine
import kotlinx.coroutines.delay

@Composable
fun FloatingSidebarOverlay(
    settings: MiraSettings,
    activeTab: OverlayTab,
    onSelectTab: (OverlayTab) -> Unit,
    favoriteApps: List<InstalledTvApp>,
    inputs: List<TvInputSource>,
    systemActions: SystemActionsHelper,
    onLaunchApp: (String) -> Unit,
    onSwitchInput: (String) -> Unit,
    onUpdateDimmer: (Float) -> Unit,
    onOpenFullSettings: () -> Unit,
    onOpenDevice: () -> Unit,
    onOpenStorage: () -> Unit,
    onClose: () -> Unit
) {
    val isArabic = settings.languageCode.startsWith("ar")
    fun l(ar: String, en: String) = if (isArabic) ar else en
    val systemDark = isSystemInDarkTheme()
    val palette = remember(settings.themeId, settings.appearanceMode, systemDark) {
        MiraThemeEngine.resolve(settings.themeId, settings.appearanceMode, systemDark)
    }
    var volume by remember { mutableIntStateOf(systemActions.getMediaVolume()) }
    val maxVolume = remember { systemActions.getMaxMediaVolume().coerceAtLeast(1) }
    var muted by remember { mutableStateOf(systemActions.isMuted()) }
    LaunchedEffect(Unit) {
        while (true) {
            volume = systemActions.getMediaVolume()
            muted = systemActions.isMuted()
            delay(500)
        }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val corner = settings.overlayCornerRadiusDp.coerceIn(0f, 36f).dp
    val bg = palette.surface.copy(alpha = settings.overlayAlpha.coerceIn(0.4f, 1f))
    Column(
        Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(corner)).background(bg).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Text("MIRA Control", color = palette.primary, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                if (settings.showBrandSignature) Text("by MOKHALAD", color = palette.textSecondary, fontSize = 11.sp)
            }
            Button(onClick = onClose, modifier = Modifier.focusRequester(focus)) { Text(l("إغلاق", "Close")) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(OverlayTab.entries) { tab ->
                val selected = tab == activeTab
                val name = when (tab) {
                    OverlayTab.QUICK -> l("سريعة", "Quick")
                    OverlayTab.FAVORITES -> l("المفضلة", "Favorites")
                    OverlayTab.PICTURE -> l("الصورة", "Picture")
                    OverlayTab.SOUND -> l("الصوت", "Sound")
                    OverlayTab.INPUTS -> l("المصادر", "Inputs")
                    OverlayTab.SYSTEM -> l("النظام", "System")
                }
                Surface(onClick = { onSelectTab(tab) },
                    colors = ClickableSurfaceDefaults.colors(containerColor = if (selected) palette.primary else palette.surfaceElevated, focusedContainerColor = palette.primary),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp))) {
                    Text(name, color = if (selected) Color(0xFF06101C) else palette.textPrimary, modifier = Modifier.padding(10.dp))
                }
            }
        }
        key(activeTab) {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (activeTab) {
                    OverlayTab.QUICK -> {
                        val ordered = settings.quickSettingOrder.distinct().filterNot { it in settings.hiddenQuickSettings }
                        items(ordered, key = { it }) { id ->
                            when (id) {
                                "volume" -> VolumeControls(palette, volume, maxVolume, muted, isArabic,
                                    { systemActions.adjustVolumeDown(); volume = systemActions.getMediaVolume() },
                                    { systemActions.adjustVolumeUp(); volume = systemActions.getMediaVolume() })
                                "mute" -> Action(l(if (muted) "استعادة الصوت" else "كتم الصوت", if (muted) "Unmute" else "Mute"), "", palette) {
                                    systemActions.toggleMute(); muted = systemActions.isMuted()
                                }
                                "sound" -> Action(l("الصوت والمخرج", "Sound & output"), l("إعدادات النظام", "System settings"), palette) { onSelectTab(OverlayTab.SOUND) }
                                "picture" -> Action(l("الصورة والسطوع", "Picture & brightness"), l("إعدادات النظام", "System settings"), palette) { onSelectTab(OverlayTab.PICTURE) }
                                "wifi" -> Action("Wi-Fi", l("إعدادات الشبكة", "Network settings"), palette) { systemActions.openWifiSettings() }
                                "bluetooth" -> Action("Bluetooth", l("الأجهزة المتصلة", "Connected devices"), palette) { systemActions.openBluetoothSettings() }
                                "hdmi" -> Action("HDMI / TV", l("مصادر الإدخال", "Sources"), palette) { onSelectTab(OverlayTab.INPUTS) }
                                "device" -> Action(l("معلومات الجهاز", "Device information"), "", palette, onOpenDevice)
                                "favorites" -> Action(l("التطبيقات المفضلة", "Favorite apps"), "", palette) { onSelectTab(OverlayTab.FAVORITES) }
                                "storage" -> Action(l("إدارة التخزين", "Storage"), "", palette, onOpenStorage)
                                "system_settings" -> Action(l("إعدادات التلفاز", "TV settings"), "", palette) { systemActions.openSystemSettings() }
                                "sleep_timer" -> Action(l("مؤقت النوم", "Sleep timer"), l("افتح إعدادات الطاقة إن توفرت", "Check system power settings"), palette) { systemActions.openSleepSettings() }
                                "play_store" -> Action("Google Play", "", palette) { systemActions.openPlayStore() }
                                "system_update" -> Action(l("تحديث النظام", "System update"), "", palette) { systemActions.openSystemUpdateShortcut() }
                            }
                        }
                    }
                    OverlayTab.FAVORITES -> {
                        if (favoriteApps.isEmpty()) item { Text(l("أضف التطبيقات للمفضلة من اللانشر.", "Pin apps in the launcher first."), color = palette.textSecondary) }
                        items(favoriteApps, key = { it.packageName }) { app -> Action(app.label, "", palette) { onLaunchApp(app.packageName) } }
                    }
                    OverlayTab.PICTURE -> {
                        item { Text(l("التحكم العتادي بالصورة يتم عبر إعدادات التلفاز الأصلية.", "Hardware picture controls are managed by the TV."), color = palette.textSecondary, fontSize = 12.sp) }
                        item { Action(l("إعدادات الصورة الأصلية", "Official picture settings"), l("السطوع والتباين والألوان وHDR", "Brightness, contrast, color, HDR"), palette) { systemActions.openPictureSettingsShortcut() } }
                        item { Action(l("أبعاد العرض", "Display & aspect ratio"), "", palette) { systemActions.openDisplaySettings() } }
                        item {
                            Text(l("تعتيم بصري فقط: ", "Visual dimmer only: ") + "${(settings.softwareDimmerPercent * 100).toInt()}%", color = palette.textPrimary)
                            Text(l("ليس تحكماً بالإضاءة الخلفية.", "Not hardware backlight control."), color = palette.textSecondary, fontSize = 11.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf(0f, 0.2f, 0.4f, 0.6f)) { n ->
                                    Button(onClick = { onUpdateDimmer(n) }) { Text("${(n * 100).toInt()}%") }
                                }
                            }
                        }
                    }
                    OverlayTab.SOUND -> {
                        item { VolumeControls(palette, volume, maxVolume, muted, isArabic, { systemActions.adjustVolumeDown() }, { systemActions.adjustVolumeUp() }) }
                        item { Action(l("الكتم", "Mute / unmute"), "", palette) { systemActions.toggleMute() } }
                        item { Action(l("إعدادات Dolby ومخرج الصوت", "Audio output & Dolby"), l("صفحة النظام", "System page"), palette) { systemActions.openAudioOutputShortcut() } }
                        item { Action(l("سماعات Bluetooth", "Bluetooth audio"), "", palette) { systemActions.openBluetoothSettings() } }
                    }
                    OverlayTab.INPUTS -> {
                        item { Action(l("محدد مصادر التلفاز", "TV input selector"), "", palette) { systemActions.openInputChooserShortcut() } }
                        items(inputs.filterNot { it.isHidden }, key = { it.id }) { input -> Action(input.label, input.stateLabel, palette) { onSwitchInput(input.id) } }
                    }
                    OverlayTab.SYSTEM -> {
                        item { Action(l("إعدادات MIRA", "MIRA settings"), "", palette, onOpenFullSettings) }
                        item { Action(l("معلومات الجهاز", "Device information"), "", palette, onOpenDevice) }
                        item { Action(l("التخزين", "Storage"), "", palette, onOpenStorage) }
                        item { Action(l("إعدادات Android", "Android settings"), "", palette) { systemActions.openSystemSettings() } }
                        item { Action(l("العودة إلى Google TV", "Return to Google TV"), "", palette) { systemActions.openGoogleTvHomeSafe() } }
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeControls(palette: MiraPalette, volume: Int, max: Int, muted: Boolean, ar: Boolean, down: () -> Unit, up: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text((if (ar) "الصوت" else "Volume") + " · $volume / $max" + if (muted) " (🔇)" else "", color = palette.textPrimary)
        Box(Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(5.dp)).background(palette.surfaceElevated)) {
            Box(Modifier.fillMaxWidth((volume.toFloat() / max).coerceIn(0f, 1f)).fillMaxHeight().background(palette.primary))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = down, modifier = Modifier.weight(1f)) { Text("−") }
            Button(onClick = up, modifier = Modifier.weight(1f)) { Text("+") }
        }
    }
}

@Composable
private fun Action(title: String, subtitle: String, palette: MiraPalette, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(),
        colors = ClickableSurfaceDefaults.colors(containerColor = palette.surfaceElevated, focusedContainerColor = palette.surface),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = RoundedCornerShape(12.dp))),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp))) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle.isNotBlank()) Text(subtitle, color = palette.textSecondary, fontSize = 11.sp)
        }
    }
}
