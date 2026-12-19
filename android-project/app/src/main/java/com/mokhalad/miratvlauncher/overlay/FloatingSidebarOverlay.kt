package com.mokhalad.miratvlauncher.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.system.SystemActionsHelper
import com.mokhalad.miratvlauncher.system.TvInputSource
import com.mokhalad.miratvlauncher.theme.MiraThemeEngine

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
    onClose: () -> Unit
) {
    val palette = remember(settings.themeId, settings.appearanceMode) {
        MiraThemeEngine.resolve(settings.themeId, settings.appearanceMode, systemDark = true)
    }

    var currentVolume by remember { mutableIntStateOf(systemActions.getMediaVolume()) }
    val maxVolume = remember { systemActions.getMaxMediaVolume().coerceAtLeast(1) }
    var muted by remember { mutableStateOf(systemActions.isMuted()) }

    val corner = settings.overlayCornerRadiusDp.dp
    val surfaceBg = palette.surface.copy(alpha = settings.overlayAlpha.coerceIn(0.45f, 0.98f))

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .fillMaxWidth()
            .padding(12.dp)
            .clip(RoundedCornerShape(corner))
            .background(surfaceBg)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "MIRA Control",
                    color = palette.primary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                if (settings.showBrandSignature) {
                    Text(
                        text = "by MOKHALAD",
                        color = palette.textSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            Button(onClick = onClose) {
                Text("Close")
            }
        }

        Spacer(Modifier.height(12.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(OverlayTab.entries) { tab ->
                val selected = tab == activeTab
                Surface(
                    onClick = { onSelectTab(tab) },
                    colors = ClickableSurfaceDefaults.colors(
                        containerColor = if (selected) palette.primary else palette.surfaceElevated,
                        focusedContainerColor = palette.primary
                    ),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = tab.name.lowercase().replaceFirstChar { it.uppercase() },
                        color = if (selected) Color(0xFF06101C) else palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                OverlayTab.QUICK -> {
                    item {
                        Text(
                            text = "Volume: $currentVolume / $maxVolume ${if (muted) "(Muted)" else ""}",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                systemActions.adjustVolumeDown()
                                currentVolume = systemActions.getMediaVolume()
                                muted = systemActions.isMuted()
                            }) { Text("Vol -") }
                            Button(onClick = {
                                systemActions.toggleMute()
                                muted = systemActions.isMuted()
                            }) { Text(if (muted) "Unmute" else "Mute") }
                            Button(onClick = {
                                systemActions.adjustVolumeUp()
                                currentVolume = systemActions.getMediaVolume()
                                muted = systemActions.isMuted()
                            }) { Text("Vol +") }
                        }
                    }
                    item { OverlayActionItem("Wi-Fi & Network", "Direct shortcut", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openWifiSettings() } }
                    item { OverlayActionItem("Bluetooth", "Audio & remotes", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openBluetoothSettings() } }
                    item { OverlayActionItem("HDMI & TV Inputs", "System chooser", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openInputChooserShortcut() } }
                    item { OverlayActionItem("Picture Settings", "Official TV panel", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openPictureSettingsShortcut() } }
                    item { OverlayActionItem("Sound & Output", "Official TV panel", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openAudioOutputShortcut() } }
                    item { OverlayActionItem("Storage Settings", "Android 14 safe", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openStorageSettings() } }
                    item { OverlayActionItem("Google Play Store", "Open store", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openPlayStore() } }
                    item { OverlayActionItem("System Updates", "Check firmware", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openSystemUpdateShortcut() } }
                }

                OverlayTab.FAVORITES -> {
                    if (favoriteApps.isEmpty()) {
                        item {
                            Text(
                                text = "No favorites pinned yet. Long-press any app in MIRA TV Launcher to add it.",
                                color = palette.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                    } else {
                        items(favoriteApps) { app ->
                            OverlayActionItem(
                                title = app.label,
                                subtitle = app.packageName,
                                container = palette.surfaceElevated,
                                focusBorder = palette.focusBorder,
                                textPrimary = palette.textPrimary,
                                textSecondary = palette.textSecondary
                            ) { onLaunchApp(app.packageName) }
                        }
                    }
                }

                OverlayTab.PICTURE -> {
                    item {
                        Text(
                            text = "Note: Hardware brightness, contrast, HDR, saturation, and backlight are restricted to Xiaomi system settings on non-root Android 14.",
                            color = palette.textSecondary,
                            fontSize = 12.sp
                        )
                    }
                    item { OverlayActionItem("Open Official Picture Settings", "Brightness, Contrast, Color, HDR, Sharpness", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openPictureSettingsShortcut() } }
                    item { OverlayActionItem("Display & Aspect Ratio", "Resolution, Cinema, Sports, Game, Power modes", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openDisplaySettings() } }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Optional Visual Screen Dimmer (${(settings.softwareDimmerPercent * 100).toInt()}%)",
                            color = palette.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Visual tint layer only — NOT real hardware backlight control.",
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0f to "Off", 0.2f to "20%", 0.4f to "40%", 0.6f to "60%").forEach { (valPct, label) ->
                                Button(onClick = { onUpdateDimmer(valPct) }) { Text(label) }
                            }
                        }
                    }
                }

                OverlayTab.SOUND -> {
                    item {
                        Text(
                            text = "Media Stream Volume: $currentVolume / $maxVolume",
                            color = palette.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(palette.surfaceElevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction = currentVolume.toFloat() / maxVolume.toFloat())
                                    .fillMaxHeight()
                                    .background(palette.primary)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                systemActions.adjustVolumeDown()
                                currentVolume = systemActions.getMediaVolume()
                            }) { Text("- Down") }
                            Button(onClick = {
                                systemActions.toggleMute()
                                muted = systemActions.isMuted()
                            }) { Text(if (muted) "Unmute" else "Mute") }
                            Button(onClick = {
                                systemActions.adjustVolumeUp()
                                currentVolume = systemActions.getMediaVolume()
                            }) { Text("+ Up") }
                        }
                    }
                    item { OverlayActionItem("Audio Output & Dolby", "Open official TV sound settings", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openAudioOutputShortcut() } }
                    item { OverlayActionItem("Bluetooth Audio Devices", "Pair speakers or headphones", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openBluetoothSettings() } }
                    item {
                        Text(
                            text = "Global Equalizer Notice: Android does not allow normal apps to apply a global equalizer across YouTube, Netflix, or protected streaming audio.",
                            color = palette.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                OverlayTab.INPUTS -> {
                    if (inputs.isEmpty()) {
                        item {
                            OverlayActionItem("Open TV Input Selector", "Select HDMI 1/2/3, USB, AV, or Live TV", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) {
                                systemActions.openInputChooserShortcut()
                            }
                        }
                    } else {
                        items(inputs.filterNot { it.isHidden }) { source ->
                            OverlayActionItem(
                                title = source.label,
                                subtitle = source.stateLabel,
                                container = palette.surfaceElevated,
                                focusBorder = palette.focusBorder,
                                textPrimary = palette.textPrimary,
                                textSecondary = palette.textSecondary
                            ) { onSwitchInput(source.id) }
                        }
                    }
                }

                OverlayTab.SYSTEM -> {
                    item { OverlayActionItem("Open MIRA TV Settings", "Themes, remote keys, backup JSON", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { onOpenFullSettings() } }
                    item { OverlayActionItem("Android System Settings", "Full TV settings", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openSystemSettings() } }
                    item { OverlayActionItem("Return to Google TV Home", "Safe launcher exit", palette.surfaceElevated, palette.focusBorder, palette.textPrimary, palette.textSecondary) { systemActions.openGoogleTvHomeSafe() } }
                }
            }
        }
    }
}

@Composable
private fun OverlayActionItem(
    title: String,
    subtitle: String,
    container: Color,
    focusBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = container,
            focusedContainerColor = container.copy(alpha = 0.98f)
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(2.dp, focusBorder), shape = RoundedCornerShape(12.dp))
        ),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Text(text = title, color = textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, color = textSecondary, fontSize = 11.sp)
        }
    }
}
