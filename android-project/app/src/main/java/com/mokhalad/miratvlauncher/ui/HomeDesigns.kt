package com.mokhalad.miratvlauncher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.device.DeviceInfoSnapshot
import com.mokhalad.miratvlauncher.settings.activeHomeLayout
import com.mokhalad.miratvlauncher.settings.resolvedHomeClockSize
import com.mokhalad.miratvlauncher.settings.HomeDesign
import com.mokhalad.miratvlauncher.settings.HomeWidget
import com.mokhalad.miratvlauncher.settings.HomeRowAlignment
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
    HomeDesign.SPLIT, HomeDesign.BENTO -> copy(layoutStyle = activeHomeLayout(),
        gridColumns = (gridColumns - 1).coerceIn(2, 7),
        cardWidthDp = (136f * cardWidthDp / 196f).coerceIn(88f, 230f),
        cardHeightDp = (136f * cardHeightDp / 128f).coerceIn(78f, 210f))
    HomeDesign.TIMELINE, HomeDesign.ZEN, HomeDesign.HERO -> copy(layoutStyle = activeHomeLayout(),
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
        HomeDesign.ZEN -> Brush.radialGradient(listOf(Color(0xFF13294A), Color(0xFF03070D)))
        HomeDesign.HERO -> Brush.verticalGradient(listOf(Color(0xFF281735), Color(0xFF0C101A)))
        HomeDesign.BENTO -> Brush.verticalGradient(listOf(Color(0xFF102437), Color(0xFF070D17)))
    }
    Box(Modifier.fillMaxSize().background(brush))
}

@Composable
internal fun HomeDesignClock(
    settings: MiraSettings, palette: MiraPalette, clock: String, date: String,
    onWeather: () -> Unit, modifier: Modifier = Modifier, centered: Boolean = false,
    includeWeather: Boolean = true, maxClockSp: Float = 120f,
    reserveClockSpace: Boolean = false
) {
    val ar = settings.languageCode.startsWith("ar")
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
        if (settings.showClock || reserveClockSpace) {
            val hidden = if (settings.showClock) Modifier else Modifier.clearAndSetSemantics { }
            Text(clock, modifier = hidden.then(if (settings.showClock) Modifier.testTag("mira-clock") else Modifier), color = if (settings.showClock) palette.textPrimary else Color.Transparent,
                fontSize = settings.resolvedHomeClockSize().coerceAtMost(maxClockSp).sp,
                fontWeight = FontWeight.Bold, maxLines = 1)
            Text(date, modifier = hidden, color = if (settings.showClock) palette.textSecondary else Color.Transparent,
                fontSize = 13.sp, maxLines = 1)
        }
        if (includeWeather && settings.showWeatherCard && settings.homeDesign in setOf(HomeDesign.SPLIT, HomeDesign.ZEN, HomeDesign.BENTO)) {
            HeaderWeather(settings, ar, palette, onWeather)
        }
    }
}

@Composable
internal fun HomeDesignPicker(
    selected: HomeDesign, palette: MiraPalette, ar: Boolean, onSelect: (HomeDesign) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        HomeDesign.available.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                pair.forEach { design ->
                    val shape = RoundedCornerShape(10.dp)
                    Surface(onClick = { onSelect(design) }, modifier = Modifier.weight(1f),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = if (selected == design) palette.primary.copy(alpha = .22f) else palette.surface,
                            focusedContainerColor = palette.surfaceElevated),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(1.dp, if (selected == design) palette.primary else palette.surfaceElevated), shape = shape),
                            focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = shape)),
                        shape = ClickableSurfaceDefaults.shape(shape)) {
                        Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DesignThumbnail(design, palette)
                            Text((if (selected == design) "✓ " else "") + design.label(ar),
                                fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                color = palette.textPrimary, modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun DesignThumbnail(design: HomeDesign, palette: MiraPalette) {
    val block = palette.primary.copy(alpha = .7f)
    val muted = palette.textSecondary.copy(alpha = .35f)
    Column(Modifier.size(66.dp, 38.dp).background(palette.background,
        RoundedCornerShape(6.dp)).padding(3.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (design == HomeDesign.ZEN) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.size(30.dp, 10.dp).background(muted, RoundedCornerShape(3.dp)))
            }
            Row(Modifier.height(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(5) { Box(Modifier.weight(1f).fillMaxHeight().background(block, RoundedCornerShape(2.dp))) }
            }
        } else if (design == HomeDesign.BENTO) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(3) { Box(Modifier.weight(1f).fillMaxHeight()
                    .background(muted, RoundedCornerShape(3.dp))) }
            }
            Row(Modifier.height(9.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(4) { Box(Modifier.weight(1f).fillMaxHeight().background(block, RoundedCornerShape(2.dp))) }
            }
        } else if (design == HomeDesign.TIMELINE) {
            Box(Modifier.width(28.dp).height(7.dp).background(muted, RoundedCornerShape(3.dp)))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(3) { Box(Modifier.weight(1f).fillMaxHeight().background(block, RoundedCornerShape(2.dp))) }
                repeat(2) { Box(Modifier.weight(1f).fillMaxHeight().background(muted, RoundedCornerShape(2.dp))) }
            }
            Row(Modifier.height(9.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(5) { Box(Modifier.weight(1f).fillMaxHeight().background(block, RoundedCornerShape(2.dp))) }
            }
        } else if (design == HomeDesign.SPLIT || design == HomeDesign.HERO) {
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

/** Reserve room for scrolling apps even with oversized custom widget settings. */
internal fun pinnedWidgetHeightDp(available: Float, requested: Int, design: HomeDesign): Int {
    val fraction = when (design) {
        HomeDesign.ZEN -> .29f
        HomeDesign.BENTO -> .34f
        else -> .42f
    }
    return minOf(requested, (available * fraction).toInt().coerceAtLeast(68))
}

/** Height is identical for visible and empty strips; no focusable placeholders. */
internal fun reservedWidgetStripHeightDp(cardHeight: Int, verticalPadding: Int): Int =
    cardHeight.coerceAtLeast(0) + verticalPadding.coerceAtLeast(0)

/** Zen centers the entire group when it fits; LazyRow scrolls normally on overflow. */
internal fun homeRowArrangement(gap: Dp, alignment: HomeRowAlignment, autoCenter: Boolean = false): Arrangement.Horizontal =
    when (alignment) {
        HomeRowAlignment.CENTER -> Arrangement.spacedBy(gap, Alignment.CenterHorizontally)
        HomeRowAlignment.LEFT -> Arrangement.spacedBy(gap, AbsoluteAlignment.Left)
        HomeRowAlignment.RIGHT -> Arrangement.spacedBy(gap, AbsoluteAlignment.Right)
        HomeRowAlignment.AUTO -> if (autoCenter) Arrangement.spacedBy(gap, Alignment.CenterHorizontally)
            else Arrangement.spacedBy(gap)
    }

internal fun homeWidgetArrangement(design: HomeDesign, alignment: HomeRowAlignment = HomeRowAlignment.AUTO): Arrangement.Horizontal =
    homeRowArrangement(10.dp, alignment, autoCenter = design == HomeDesign.ZEN)

internal fun homeAppCellAlignment(alignment: HomeRowAlignment): Alignment = when (alignment) {
    HomeRowAlignment.LEFT -> AbsoluteAlignment.CenterLeft
    HomeRowAlignment.RIGHT -> AbsoluteAlignment.CenterRight
    else -> Alignment.Center
}

/** Align the measured strip itself, rather than asking LazyRow's RTL
 * placement logic to align its items. Overflow retains a full scrolling viewport. */
internal fun fittedStripWidth(viewport: Dp, count: Int, cardWidth: Dp, gap: Dp,
                              horizontalPadding: Dp, alignment: HomeRowAlignment,
                              autoCenter: Boolean = false): Dp {
    if (alignment == HomeRowAlignment.AUTO && !autoCenter) return viewport
    val content = cardWidth * count.coerceAtLeast(0) +
        gap * (count - 1).coerceAtLeast(0) + horizontalPadding * 2
    return minOf(viewport, content)
}

@Composable
internal fun AlignedStripViewport(modifier: Modifier, count: Int, cardWidth: Dp, gap: Dp,
                                  horizontalPadding: Dp, alignment: HomeRowAlignment,
                                  autoCenter: Boolean = false, content: @Composable (Dp) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth(),
        contentAlignment = homeAppCellAlignment(alignment)) {
        content(fittedStripWidth(maxWidth, count, cardWidth, gap, horizontalPadding, alignment, autoCenter))
    }
}

@Composable
internal fun HomeDesignWidgetStrip(
    settings: MiraSettings, palette: MiraPalette, ar: Boolean, info: DeviceInfoSnapshot,
    sportsKey: String, heightDp: Int = settings.compactWidgetHeightDp, includeWeather: Boolean = false,
    onConfigure: (HomeWidget) -> Unit
) {
    val widgets = if (settings.widgetsEnabled) HomeWidget.entries.filter {
        it in settings.visibleWidgets && it != HomeWidget.WEATHER &&
            !(settings.homeDesign == HomeDesign.HERO && settings.heroRecommendationsEnabled &&
                it == HomeWidget.RECOMMENDATIONS)
    } else emptyList()
    val weather = includeWeather && settings.showWeatherCard
    val reserved = reservedWidgetStripHeightDp(heightDp, 8).dp
    if (widgets.isEmpty() && !weather) {
        Spacer(Modifier.fillMaxWidth().height(reserved))
        return
    }
    AlignedStripViewport(Modifier.height(reserved).testTag("widget-row"),
        widgets.size + if (weather) 1 else 0, settings.compactWidgetWidthDp.dp, 10.dp, 6.dp,
        settings.widgetRowAlignment, autoCenter = settings.homeDesign == HomeDesign.ZEN) { width ->
      LazyRow(
        Modifier.width(width).fillMaxHeight(), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (weather) item(key = "weather") {
            CompactWidgetCard(settings, palette, heightDp) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    HeaderWeather(settings, ar, palette) { onConfigure(HomeWidget.WEATHER) }
                }
            }
        }
        items(widgets, key = { it.name }) { id ->
            CompactWidgetCard(settings, palette, heightDp, Modifier.testTag("widget-card-" + id.name)) {
                WidgetDesignHeading(id, palette, ar) { onConfigure(id) }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DesignWidgetBody(id, settings, palette, ar, info, sportsKey)
                }
            }
        }
      }
    }
}

@Composable
private fun CompactWidgetCard(settings: MiraSettings, palette: MiraPalette, heightDp: Int,
    modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.size(settings.compactWidgetWidthDp.dp, heightDp.dp)
        .background(palette.surface.copy(alpha = settings.widgetOpacity), RoundedCornerShape(14.dp))
        .padding(7.dp), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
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

@Composable
internal fun ZenIntro(settings: MiraSettings, palette: MiraPalette, ar: Boolean, clock: String,
    date: String, info: DeviceInfoSnapshot, sportsKey: String, heightDp: Int,
    onConfigure: (HomeWidget) -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val clockLimit = if (settings.showWeatherCard)
                minOf(heightDp.toFloat().coerceIn(32f, 96f), (maxWidth.value * .20f).coerceAtLeast(18f))
                else heightDp.toFloat().coerceIn(32f, 96f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically) {
                HomeDesignClock(settings, palette, clock, date, { onConfigure(HomeWidget.WEATHER) },
                    centered = true, includeWeather = false, maxClockSp = clockLimit, reserveClockSpace = true)
                if (settings.showWeatherCard)
                    HeaderWeather(settings, ar, palette) { onConfigure(HomeWidget.WEATHER) }
            }
        }
        HomeDesignWidgetStrip(settings, palette, ar, info, sportsKey, heightDp,
            includeWeather = false, onConfigure = onConfigure)
    }
}

@Composable
internal fun BentoIntro(settings: MiraSettings, palette: MiraPalette, ar: Boolean, clock: String,
    date: String, info: DeviceInfoSnapshot, sportsKey: String, heightDp: Int,
    onConfigure: (HomeWidget) -> Unit) {
    // Clock, weather, prayer and all enabled cards use identical outer geometry.
    LazyRow(Modifier.fillMaxWidth().height(reservedWidgetStripHeightDp(heightDp, 10).dp), contentPadding = PaddingValues(5.dp),
        horizontalArrangement = homeRowArrangement(8.dp, settings.widgetRowAlignment)) {
        if (settings.showClock) item(key = "clock") {
            CompactWidgetCard(settings, palette, heightDp) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    HomeDesignClock(settings, palette, clock, date, {}, centered = true,
                        includeWeather = false, maxClockSp = (heightDp - 30f).coerceAtLeast(20f))
                }
            }
        }
        if (settings.showWeatherCard) item(key = "weather") {
            CompactWidgetCard(settings, palette, heightDp) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    HeaderWeather(settings, ar, palette) { onConfigure(HomeWidget.WEATHER) }
                }
            }
        }
        if (settings.widgetsEnabled) items(
            HomeWidget.entries.filter { it in settings.visibleWidgets && it != HomeWidget.WEATHER },
            key = { it.name }) { id ->
            CompactWidgetCard(settings, palette, heightDp) {
                WidgetDesignHeading(id, palette, ar) { onConfigure(id) }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    DesignWidgetBody(id, settings, palette, ar, info, sportsKey)
                }
            }
        }
    }
}
