package com.mokhalad.miratvlauncher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.device.DeviceInfoSnapshot
import com.mokhalad.miratvlauncher.settings.activeHomeLayout
import com.mokhalad.miratvlauncher.settings.HomeDesign
import com.mokhalad.miratvlauncher.settings.HomeWidget
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.theme.MiraPalette

/**
 * Geometry for the reference designs is a presentation-only copy.
 * Never persist this over the user's classic grid, card sizes or tile style.
 */
internal fun MiraSettings.forHomeDesign(): MiraSettings = when (homeDesign) {
    HomeDesign.CLASSIC -> this
    HomeDesign.MAIN -> copy(layoutStyle = activeHomeLayout(),
        cardWidthDp = (112f * cardWidthDp / 196f).coerceIn(72f, 230f),
        cardHeightDp = (106f * cardHeightDp / 128f).coerceIn(72f, 180f))
    HomeDesign.SPLIT -> copy(layoutStyle = activeHomeLayout(),
        gridColumns = (gridColumns - 1).coerceIn(2, 7),
        cardWidthDp = (136f * cardWidthDp / 196f).coerceIn(88f, 230f),
        cardHeightDp = (136f * cardHeightDp / 128f).coerceIn(78f, 210f))
    HomeDesign.TIMELINE -> copy(layoutStyle = activeHomeLayout(),
        cardWidthDp = (105f * cardWidthDp / 196f).coerceIn(72f, 230f),
        cardHeightDp = (96f * cardHeightDp / 128f).coerceIn(72f, 180f))
}

/** Leave custom/online backgrounds in place; gradients are the reference fallback. */
@Composable
internal fun HomeDesignBackdrop(design: HomeDesign, palette: MiraPalette) {
    val brush = when (design) {
        HomeDesign.CLASSIC -> return
        HomeDesign.MAIN -> Brush.verticalGradient(listOf(
            Color(0xFF1E1145), Color(0xFF0A0A16), Color(0xFF04140D)))
        HomeDesign.SPLIT -> Brush.verticalGradient(listOf(
            palette.background, Color(0xFF080B14)))
        HomeDesign.TIMELINE -> Brush.radialGradient(listOf(
            Color(0xFF3B1670), Color(0xFF07070F)))
    }
    Box(Modifier.fillMaxSize().background(brush))
}

@Composable
internal fun HomeDesignClock(
    settings: MiraSettings, palette: MiraPalette, clock: String, date: String,
    onWeather: () -> Unit, modifier: Modifier = Modifier
) {
    val ar = settings.languageCode.startsWith("ar")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (settings.showClock) {
            Text(clock, color = palette.textPrimary,
                fontSize = (if (settings.homeDesign == HomeDesign.MAIN) 54 else 43).sp,
                fontWeight = FontWeight.Bold, maxLines = 1)
            Text(date, color = palette.textSecondary, fontSize = 13.sp, maxLines = 1)
        }
        if (settings.showWeatherCard && settings.homeDesign == HomeDesign.SPLIT) {
            HeaderWeather(settings, ar, palette, onWeather)
        }
    }
}

@Composable
internal fun HomeDesignPicker(
    selected: HomeDesign, palette: MiraPalette, ar: Boolean, onSelect: (HomeDesign) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HomeDesign.entries.forEach { design ->
            val shape = RoundedCornerShape(12.dp)
            Surface(onClick = { onSelect(design) }, modifier = Modifier.fillMaxWidth(),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = if (selected == design) palette.primary.copy(alpha = .22f)
                        else palette.surface,
                    focusedContainerColor = palette.surfaceElevated
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(BorderStroke(1.dp, if (selected == design) palette.primary
                        else palette.surfaceElevated), shape = shape),
                    focusedBorder = Border(BorderStroke(3.dp, palette.focusBorder), shape = shape)
                ),
                shape = ClickableSurfaceDefaults.shape(shape)) {
                Row(Modifier.padding(9.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DesignThumbnail(design, palette)
                    Text(design.label(ar), fontSize = 14.sp, color = palette.textPrimary,
                        modifier = Modifier.weight(1f))
                    if (selected == design) Text("✓", color = palette.primary, fontSize = 20.sp)
                }
            }
        }
    }
}

@Composable
private fun DesignThumbnail(design: HomeDesign, palette: MiraPalette) {
    val block = palette.primary.copy(alpha = .7f)
    val muted = palette.textSecondary.copy(alpha = .35f)
    Column(Modifier.size(106.dp, 60.dp).background(palette.background,
        RoundedCornerShape(6.dp)).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (design == HomeDesign.SPLIT) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(Modifier.weight(.30f).fillMaxHeight().background(muted, RoundedCornerShape(3.dp)))
                Column(Modifier.weight(.70f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(2) {
                        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            repeat(4) {
                                Box(Modifier.weight(1f).fillMaxHeight().background(block,
                                    RoundedCornerShape(2.dp)))
                            }
                        }
                    }
                }
            }
        } else {
            Box(Modifier.width(28.dp).height(if (design == HomeDesign.MAIN) 13.dp else 8.dp)
                .background(muted, RoundedCornerShape(3.dp)))
            if (design == HomeDesign.MAIN) Spacer(Modifier.weight(1f))
            if (design != HomeDesign.CLASSIC) {
                Box(Modifier.fillMaxWidth().height(7.dp).background(muted, RoundedCornerShape(3.dp)))
            }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(if (design == HomeDesign.TIMELINE) 3 else 5) {
                    Box(Modifier.weight(1f).fillMaxHeight().background(block, RoundedCornerShape(3.dp)))
                }
            }
            if (design == HomeDesign.TIMELINE || design == HomeDesign.CLASSIC) {
                Row(Modifier.height(9.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(5) {
                        Box(Modifier.weight(1f).fillMaxHeight().background(muted, RoundedCornerShape(2.dp)))
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeDesignPrayerBar(
    settings: MiraSettings, palette: MiraPalette, ar: Boolean, onConfigure: () -> Unit
) {
    if (!settings.widgetsEnabled || HomeWidget.PRAYER !in settings.visibleWidgets) return
    Column(Modifier.fillMaxWidth().background(palette.surface.copy(alpha = settings.widgetOpacity),
        RoundedCornerShape(16.dp)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        WidgetDesignHeading(HomeWidget.PRAYER, palette, ar, onConfigure)
        DesignPrayer(settings, palette, ar, timeline = true)
    }
}

@Composable
internal fun HomeDesignWidgetStrip(
    settings: MiraSettings, palette: MiraPalette, ar: Boolean, info: DeviceInfoSnapshot,
    sportsKey: String, onConfigure: (HomeWidget) -> Unit
) {
    if (!settings.widgetsEnabled) return
    val widgets = HomeWidget.entries.filter {
        it in settings.visibleWidgets && it != HomeWidget.WEATHER &&
            !(it == HomeWidget.PRAYER && settings.homeDesign == HomeDesign.TIMELINE)
    }
    if (widgets.isEmpty()) return
    LazyRow(
        Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(widgets, key = { it.name }) { id ->
            Column(Modifier.width(if (id == HomeWidget.NEWS) 245.dp else 190.dp)
                .background(palette.surface.copy(alpha = settings.widgetOpacity), RoundedCornerShape(14.dp))
                .padding(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                WidgetDesignHeading(id, palette, ar) { onConfigure(id) }
                DesignWidgetBody(id, settings, palette, ar, info, sportsKey)
            }
        }
    }
}

@Composable
private fun WidgetDesignHeading(id: HomeWidget, palette: MiraPalette, ar: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(8.dp)
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(),
        colors = ClickableSurfaceDefaults.colors(containerColor = palette.surfaceElevated.copy(alpha = .5f),
            focusedContainerColor = palette.surfaceElevated),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = shape)),
        shape = ClickableSurfaceDefaults.shape(shape)) {
        Text(widgetLabel(id, ar), color = palette.textPrimary, maxLines = 1,
            overflow = TextOverflow.Ellipsis, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
    }
}
