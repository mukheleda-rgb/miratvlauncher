package com.mokhalad.miratvlauncher.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.mokhalad.miratvlauncher.data.DashboardFeeds
import com.mokhalad.miratvlauncher.data.Fixture
import com.mokhalad.miratvlauncher.data.NewsHeadline
import com.mokhalad.miratvlauncher.data.label
import com.mokhalad.miratvlauncher.data.OnlineWallpaperRepository
import com.mokhalad.miratvlauncher.data.ScreensaverWallpaperController
import com.mokhalad.miratvlauncher.data.displayName
import com.mokhalad.miratvlauncher.data.supportsAutomatic
import com.mokhalad.miratvlauncher.settings.SettingsRepository
import com.mokhalad.miratvlauncher.settings.screensaverProviderAssets
import com.mokhalad.miratvlauncher.data.PrayerSchedule
import com.mokhalad.miratvlauncher.data.WeatherSnapshot
import com.mokhalad.miratvlauncher.data.prayerCountdown
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.NewsSource
import com.mokhalad.miratvlauncher.settings.ScreensaverEffect
import com.mokhalad.miratvlauncher.settings.ScreensaverMode
import com.mokhalad.miratvlauncher.settings.ScreensaverCorner
import com.mokhalad.miratvlauncher.theme.MiraPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class SaverPhoto(val model: Any, val credit: String = "")

@Composable
fun MiraScreensaver(
    settings: MiraSettings,
    palette: MiraPalette,
    isArabic: Boolean,
    sportsKey: String = "",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val focus = remember { FocusRequester() }
    val interaction = remember { MutableInteractionSource() }
    val onlineRepo = remember(context) { OnlineWallpaperRepository(context) }
    val providerRepo = remember(context) { OnlineWallpaperRepository(context, screensaver = true) }
    val settingsRepo = remember(context) { SettingsRepository(context.applicationContext) }
    LaunchedEffect(settings.screensaverWallpaperSource, settings.screensaverOnlineIntervalMinutes,
        settings.screensaverMode) {
        if (settings.screensaverMode == ScreensaverMode.EFFECTS ||
            settings.screensaverWallpaperSource?.supportsAutomatic() != true) return@LaunchedEffect
        while (true) {
            ScreensaverWallpaperController.refresh(context.applicationContext, settingsRepo, force = false)
            if (settings.screensaverOnlineIntervalMinutes == 0) return@LaunchedEffect
            delay(60_000L) // Bounded network checks and retry, not one request per slide.
        }
    }

    BackHandler { onDismiss() }
    LaunchedEffect(Unit) {
        delay(80)
        runCatching { focus.requestFocus() }
    }

    val photoSources = remember(settings.screensaverSavedWallpapers, settings.screensaverPhotoUris,
        settings.screensaverWallpaperSource, settings.screensaverOnlineWallpapers, settings.screensaverGoogleWallpapers) {
        buildList<SaverPhoto> {
            if (settings.screensaverWallpaperSource == null) {
                settings.screensaverSavedWallpapers.forEach { asset ->
                    onlineRepo.file(asset)?.let { file ->
                        add(SaverPhoto(file, listOf(asset.creator, asset.license, asset.source.displayName())
                            .filter { it.isNotBlank() }.joinToString(" · ")))
                    }
                }
                // Photos previously imported from Google are local files, not a live source.
                settings.screensaverGoogleWallpapers.forEach { asset ->
                    providerRepo.file(asset)?.let { file -> add(SaverPhoto(file, asset.title)) }
                }
                settings.screensaverPhotoUris.forEach { raw ->
                    runCatching { Uri.parse(raw).takeIf { it.scheme == "content" } }
                        .getOrNull()?.let { add(SaverPhoto(it)) }
                }
            } else {
                settings.screensaverProviderAssets().forEach { asset ->
                    providerRepo.file(asset)?.let { file ->
                        add(SaverPhoto(file, listOf(asset.creator, asset.license, asset.source.displayName())
                            .filter { it.isNotBlank() }.joinToString(" · ")))
                    }
                }
            }
        }.distinctBy { it.model }
    }

    val intervalMs = settings.screensaverPhotoIntervalSec.coerceIn(5, 120) * 1000L
    var slideIndex by remember { mutableIntStateOf(0) }
    var showEffectCycle by remember { mutableStateOf(settings.screensaverMode == ScreensaverMode.EFFECTS) }

    LaunchedEffect(settings.screensaverMode, photoSources, intervalMs) {
        slideIndex = 0
        showEffectCycle = settings.screensaverMode == ScreensaverMode.EFFECTS || photoSources.isEmpty()
        var photoTurns = 0
        while (true) {
            delay(intervalMs)
            when (settings.screensaverMode) {
                ScreensaverMode.EFFECTS -> showEffectCycle = true
                ScreensaverMode.PHOTOS -> {
                    showEffectCycle = photoSources.isEmpty()
                    if (photoSources.isNotEmpty()) slideIndex = (slideIndex + 1) % photoSources.size
                }
                ScreensaverMode.BOTH -> {
                    if (photoSources.isEmpty()) {
                        showEffectCycle = true
                    } else {
                        if (showEffectCycle) {
                            showEffectCycle = false
                            photoTurns = 0
                            slideIndex = (slideIndex + 1) % photoSources.size
                        } else {
                            // Count intervals, not index, so even a single image alternates with effects.
                            photoTurns++
                            if (photoTurns >= 2) {
                                showEffectCycle = true
                            } else {
                                slideIndex = (slideIndex + 1) % photoSources.size
                            }
                        }
                    }
                }
            }
        }
    }

    // Live clock, date, and subtle anti-burn-in drift.
    var nowDate by remember { mutableStateOf(Date()) }
    var nowZoned by remember { mutableStateOf(ZonedDateTime.now()) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    var driftTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            nowDate = Date()
            nowZoned = ZonedDateTime.now()
            val d = LocalDate.now()
            if (d != today) today = d
            if (nowZoned.second == 0) driftTick = (driftTick + 1) % 12
            delay(1000L)
        }
    }
    val driftX = (sin(driftTick * 0.52) * 8.0).roundToInt()
    val driftY = (cos(driftTick * 0.52) * 5.0).roundToInt()

    // Live widget feeds (real data, graceful error handling).
    var news by remember { mutableStateOf<List<NewsHeadline>>(emptyList()) }
    var prayerSchedule by remember { mutableStateOf<PrayerSchedule?>(null) }
    var fixtures by remember { mutableStateOf<List<Fixture>>(emptyList()) }
    var fixturesLoading by remember { mutableStateOf(false) }
    var fixturesError by remember { mutableStateOf(false) }
    var weather by remember { mutableStateOf<WeatherSnapshot?>(null) }

    LaunchedEffect(settings.screensaverShowNews, settings.newsSource) {
        if (!settings.screensaverShowNews) { news = emptyList(); return@LaunchedEffect }
        while (true) {
            try { news = DashboardFeeds.news(settings.newsSource) }
            catch (c: CancellationException) { throw c }
            catch (_: Exception) { }
            delay(20 * 60_000L)
        }
    }
    LaunchedEffect(
        settings.screensaverShowPrayer,
        settings.widgetCity,
        settings.widgetCountry,
        settings.prayerMethod,
        settings.prayerSchool,
        today
    ) {
        if (!settings.screensaverShowPrayer) { prayerSchedule = null; return@LaunchedEffect }
        while (true) {
            try {
                prayerSchedule = DashboardFeeds.prayer(
                    settings.widgetCity,
                    settings.widgetCountry,
                    settings.prayerMethod,
                    settings.prayerSchool,
                    today
                )
            } catch (c: CancellationException) { throw c }
            catch (_: Exception) { }
            delay(60 * 60_000L)
        }
    }
    LaunchedEffect(settings.screensaverShowMatches, settings.favoriteTeams, today, sportsKey) {
        fixtures = emptyList()
        fixturesError = false
        fixturesLoading = false
        if (!settings.screensaverShowMatches || settings.favoriteTeams.isEmpty()) return@LaunchedEffect
        while (true) {
            fixturesLoading = true
            try {
                fixtures = DashboardFeeds.matches(settings.favoriteTeams, today, sportsKey)
                fixturesError = false
            } catch (c: CancellationException) { throw c }
            catch (_: Exception) { fixturesError = true }
            finally { fixturesLoading = false }
            delay(30 * 60_000L)
        }
    }
    LaunchedEffect(
        settings.screensaverShowWeather,
        settings.weatherCity,
        settings.weatherCountry,
        settings.weatherFahrenheit
    ) {
        if (!settings.screensaverShowWeather) { weather = null; return@LaunchedEffect }
        while (true) {
            try {
                weather = DashboardFeeds.weather(
                    settings.weatherCity,
                    settings.weatherCountry,
                    settings.weatherFahrenheit
                )
            } catch (c: CancellationException) { throw c }
            catch (_: Exception) { }
            delay(30 * 60_000L)
        }
    }

    val locale = if (isArabic) Locale("ar") else Locale.ENGLISH
    val clockPattern = if (settings.clock24Hour) "HH:mm" else "hh:mm"
    val amPmText = if (settings.clock24Hour) "" else SimpleDateFormat("a", locale).format(nowDate)
    val clockDisplay = remember(nowDate, clockPattern) {
        SimpleDateFormat(clockPattern, Locale.US).format(nowDate)
    }
    val dateDisplay = remember(nowDate, isArabic) {
        SimpleDateFormat("EEEE, d MMMM yyyy", locale).format(nowDate)
    }

    val arabicPrayers = remember {
        mapOf(
            "Fajr" to "الفجر",
            "Sunrise" to "الشروق",
            "Dhuhr" to "الظهر",
            "Asr" to "العصر",
            "Maghrib" to "المغرب",
            "Isha" to "العشاء"
        )
    }
    val nextPrayerCountdown = remember(prayerSchedule, nowZoned) {
        prayerSchedule?.let { prayerCountdown(it.prayers, nowZoned) }
    }

    // Screensaver always uses a dark cinematic backdrop so crisp light text stays readable.
    val lightText = Color(0xFFF8FAFC)
    val softText = Color(0xFFE2E8F0)
    val subtleText = Color(0xFFCBD5E1)
    val panelBg = Color(0xFF060B14).copy(alpha = settings.screensaverWidgetOpacity)
    val accent = if (palette.isDark) palette.primary else
        com.mokhalad.miratvlauncher.theme.MiraThemeEngine.resolve(
            settings.themeId, com.mokhalad.miratvlauncher.theme.AppearanceMode.DARK, true).primary

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF03060C))
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp) {
                    onDismiss()
                }
                true
            }
            .clickable(interactionSource = interaction, indication = null) { onDismiss() }
    ) {
        val screenHeight = maxHeight
        val screenWidth = maxWidth
        // Clock sized prominently at roughly half-a-quarter of the screen height (~12.5% - 16% scaled cleanly).
        val clockFontSp = minOf(screenHeight.value * 0.165f, screenWidth.value * .115f)
            .coerceIn(36f, 118f).sp
        val newsBarHeight = if (settings.screensaverShowNews && news.isNotEmpty()) 44.dp else 0.dp

        val showPhotos = settings.screensaverMode != ScreensaverMode.EFFECTS && photoSources.isNotEmpty() && !showEffectCycle
        val activePhoto = if (showPhotos) photoSources.getOrNull(slideIndex) else null
        Crossfade(targetState = activePhoto, animationSpec = tween(1400), label = "screensaver-bg") { photo ->
            if (photo != null) ScreensaverPhotoFrame(photo.model, intervalMs)
            else ScreensaverEffectCanvas(settings.screensaverEffect, palette)
        }
        if (activePhoto != null && activePhoto.credit.isNotBlank()) {
            Text(activePhoto.credit, color = Color.White, fontSize = 10.sp, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.align(Alignment.TopStart)
                    .padding(12.dp).background(Color.Black.copy(alpha = .55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp))
        }

        // Gradient readability scrim concentrated near the bottom edge for clock, prayer, matches, and news ticker.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = if (settings.screensaverClockCorner.isTop ||
                             settings.screensaverWidgetCorner.isTop) .48f else .12f),
                        0.5f to Color.Black.copy(alpha = 0.25f),
                        0.78f to Color.Black.copy(alpha = 0.58f),
                        1f to Color.Black.copy(alpha = 0.84f)
                    )
                )
        )

        // Physical corners stay the same in Arabic and English. Keep local text direction.
        val clockCorner = settings.screensaverClockCorner
        val widgetCorner = settings.screensaverWidgetCorner
        val cornerWidth = ((screenWidth - 56.dp) * .48f).coerceAtLeast(1.dp)
        val clockVisible = settings.screensaverShowClock || settings.screensaverShowWeather ||
            settings.screensaverShowDate
        val widgetsVisible = (settings.screensaverShowPrayer && nextPrayerCountdown != null) ||
            settings.screensaverShowMatches
        val clockBlock: @Composable () -> Unit = {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    if (settings.screensaverShowClock || settings.screensaverShowWeather || settings.screensaverShowDate) {
                        Column(
                            horizontalAlignment = cornerHorizontalAlignment(settings.screensaverClockCorner),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (settings.screensaverShowClock) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (amPmText.isNotBlank()) {
                                        Text(
                                            text = amPmText,
                                            color = softText,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(bottom = 14.dp)
                                        )
                                    }
                                    Text(
                                        text = clockDisplay,
                                        maxLines = 1,
                                        color = lightText,
                                        fontSize = clockFontSp,
                                        lineHeight = (clockFontSp.value * 0.95f).sp,
                                        fontWeight = FontWeight.Bold,
                                        style = androidx.compose.ui.text.TextStyle(
                                            shadow = Shadow(
                                                color = Color.Black.copy(alpha = 0.72f),
                                                offset = Offset(0f, 4f),
                                                blurRadius = 18f
                                            )
                                        )
                                    )
                                }
                            }
                            if (settings.screensaverShowWeather || settings.screensaverShowDate) {
                                CompositionLocalProvider(
                                    LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (settings.screensaverShowWeather && weather != null) {
                                            val w = weather!!
                                            val wIcon = when (w.descriptionCode) {
                                                0 -> Icons.Default.WbSunny
                                                in 51..99 -> Icons.Default.Grain
                                                else -> Icons.Default.Cloud
                                            }
                                            Icon(wIcon, null, tint = accent, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = "${w.temperature} ${w.city}",
                                                color = softText,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                        if (settings.screensaverShowWeather && weather != null && settings.screensaverShowDate) {
                                            Text("·", color = subtleText, fontSize = 14.sp)
                                        }
                                        if (settings.screensaverShowDate) {
                                            Text(
                                                text = dateDisplay,
                                                color = subtleText,
                                                fontSize = 13.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
            }
        }
        val widgetsBlock: @Composable () -> Unit = {
            Column(
                modifier = Modifier.width(cornerWidth),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = cornerHorizontalAlignment(widgetCorner)
            ) {
            // Next-prayer pill, placed with the widget group.
            if (settings.screensaverShowPrayer && nextPrayerCountdown != null) {
                val h = nextPrayerCountdown.seconds / 3600
                val m = (nextPrayerCountdown.seconds % 3600) / 60
                val s = nextPrayerCountdown.seconds % 60
                val prayerName = if (isArabic) {
                    arabicPrayers[nextPrayerCountdown.next.key] ?: nextPrayerCountdown.next.key
                } else {
                    nextPrayerCountdown.next.key
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(panelBg)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.AccessTime, null, tint = accent, modifier = Modifier.size(22.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (isArabic) "الصلاة التالية: $prayerName" else "Next: $prayerName",
                                color = softText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = String.format(Locale.US, "%02d:%02d:%02d", h, m, s),
                                color = lightText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        LinearProgressIndicator(
                            progress = { nextPrayerCountdown.progress },
                            modifier = Modifier.width(190.dp).height(3.dp).clip(RoundedCornerShape(2.dp)),
                            color = accent,
                            trackColor = Color.White.copy(alpha = 0.2f)
                        )
                    }
                }
            }
                        val visibleMatches = if (settings.screensaverShowMatches) fixtures.take(2) else emptyList()
                        if (settings.screensaverShowMatches) {
                            CompositionLocalProvider(
                                LocalLayoutDirection provides if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
                            ) {
                                Column(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(panelBg)
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (visibleMatches.isEmpty()) {
                                        val favoriteNames = settings.favoriteTeams.joinToString(" · ") { it.name }
                                        Text(if (favoriteNames.isBlank()) {
                                            if (isArabic) "مباريات الفرق المفضلة" else "Favorite-team matches"
                                        } else favoriteNames, color = accent, fontSize = 13.sp,
                                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(when {
                                            settings.favoriteTeams.isEmpty() -> if (isArabic) "اختر فريقاً من إعدادات الرياضة" else "Choose a team in sports settings"
                                            fixturesLoading -> if (isArabic) "جاري تحديث المباريات…" else "Loading matches…"
                                            fixturesError -> if (isArabic) "تعذر تحديث المباريات" else "Matches unavailable"
                                            else -> if (isArabic) "لا توجد مباريات مؤكدة خلال 7 أيام" else "No confirmed matches in the next 7 days"
                                        }, color = softText, fontSize = 12.sp, maxLines = 2)
                                    }
                                    visibleMatches.forEach { fixture ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Default.SportsSoccer, null, tint = accent, modifier = Modifier.size(16.dp))
                                            if (settings.showTeamBadges && fixture.homeBadge.startsWith("https://")) {
                                                AsyncImage(
                                                    model = fixture.homeBadge,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Text(
                                                text = "${fixture.home} – ${fixture.away}",
                                                color = lightText,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (settings.showTeamBadges && fixture.awayBadge.startsWith("https://")) {
                                                AsyncImage(
                                                    model = fixture.awayBadge,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Text(
                                                text = fixture.score.ifBlank { fixture.displayTime(today) },
                                                color = accent,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1
                                            )
                                            if (fixture.league.isNotBlank() && screenWidth > 720.dp) {
                                                Text(
                                                    text = fixture.league,
                                                    color = subtleText,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(driftX, driftY) }
                .padding(start = 28.dp, end = 28.dp, top = 44.dp, bottom = newsBarHeight + 14.dp)
        ) {
            // If both occupy the same corner, stack instead of drawing on top of one another.
            if (clockCorner == widgetCorner && clockVisible && widgetsVisible) {
                Column(
                    modifier = Modifier.align(cornerAlignment(clockCorner)),
                    horizontalAlignment = cornerHorizontalAlignment(clockCorner),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (clockCorner.isTop) {
                        clockBlock()
                        widgetsBlock()
                    } else {
                        widgetsBlock()
                        clockBlock()
                    }
                }
            } else {
                if (clockVisible) {
                    Box(Modifier.align(cornerAlignment(clockCorner)).widthIn(max = cornerWidth)) {
                        clockBlock()
                    }
                }
                if (widgetsVisible) {
                    Box(Modifier.align(cornerAlignment(widgetCorner))) {
                        widgetsBlock()
                    }
                }
            }
        }

        // Bottom full-width News Ticker Strip.
        if (settings.screensaverShowNews && news.isNotEmpty()) {
            ScreensaverNewsTicker(
                headlines = news,
                source = settings.newsSource,
                opacity = settings.screensaverWidgetOpacity,
                accent = accent,
                isArabic = isArabic,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(newsBarHeight)
            )
        }
    }
}

private fun cornerAlignment(corner: ScreensaverCorner): Alignment = when (corner) {
    ScreensaverCorner.TOP_LEFT -> AbsoluteAlignment.TopLeft
    ScreensaverCorner.TOP_RIGHT -> AbsoluteAlignment.TopRight
    ScreensaverCorner.BOTTOM_LEFT -> AbsoluteAlignment.BottomLeft
    ScreensaverCorner.BOTTOM_RIGHT -> AbsoluteAlignment.BottomRight
}

private fun cornerHorizontalAlignment(corner: ScreensaverCorner): Alignment.Horizontal =
    if (corner.isLeft) AbsoluteAlignment.Left else AbsoluteAlignment.Right

@Composable
private fun ScreensaverPhotoFrame(model: Any, intervalMs: Long) {
    val transition = rememberInfiniteTransition(label = "ken-burns")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(intervalMs.toInt().coerceAtLeast(6000), easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "zoom"
    )
    AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val scale = 1.03f + (progress * 0.08f)
                scaleX = scale
                scaleY = scale
                translationX = (progress - 0.5f) * 28f
                translationY = (progress - 0.5f) * 14f
            }
    )
}

@Composable
private fun ScreensaverEffectCanvas(effect: ScreensaverEffect, palette: MiraPalette) {
    val transition = rememberInfiniteTransition(label = "screensaver-effect")
    val t by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 22_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )
    val stars = remember {
        val rng = Random(42)
        List(95) {
            Triple(rng.nextFloat(), rng.nextFloat(), 1f + rng.nextFloat() * 2.6f)
        }
    }
    val orbs = remember {
        val rng = Random(7)
        List(10) {
            FloatArray(4).apply {
                this[0] = rng.nextFloat()
                this[1] = rng.nextFloat()
                this[2] = 0.12f + rng.nextFloat() * 0.22f
                this[3] = rng.nextFloat() * (2f * PI.toFloat())
            }
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // Deep cinematic night base.
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF02040B), Color(0xFF060E1F), Color(0xFF03070F))
            )
        )

        when (effect) {
            ScreensaverEffect.AURORA -> {
                // Twinkling background stars.
                stars.forEachIndexed { idx, (sx, sy, radius) ->
                    val twinkle = 0.35f + 0.65f * ((sin(t * 2f + idx) + 1f) * 0.5f)
                    drawCircle(
                        color = Color.White.copy(alpha = twinkle * 0.65f),
                        radius = radius,
                        center = Offset(sx * w, sy * h * 0.72f)
                    )
                }
                // Three flowing northern-lights ribbons.
                val ribbons = listOf(
                    Triple(palette.primary.copy(alpha = 0.28f), 0.34f, 0f),
                    Triple(Color(0xFF2DD4BF).copy(alpha = 0.22f), 0.44f, 2.1f),
                    Triple(palette.secondary.copy(alpha = 0.24f), 0.52f, 4.0f)
                )
                ribbons.forEach { (color, baseY, shift) ->
                    val path = Path().apply {
                        moveTo(0f, h)
                        val steps = 28
                        for (i in 0..steps) {
                            val x = (i.toFloat() / steps) * w
                            val wave = sin(i * 0.32f + t + shift) * h * 0.085f +
                                cos(i * 0.16f - t * 0.7f + shift) * h * 0.045f
                            lineTo(x, h * baseY + wave)
                        }
                        lineTo(w, h)
                        close()
                    }
                    drawPath(
                        path = path,
                        brush = Brush.verticalGradient(
                            colors = listOf(color, color.copy(alpha = 0.05f), Color.Transparent),
                            startY = h * (baseY - 0.14f),
                            endY = h * (baseY + 0.34f)
                        ),
                        style = Fill
                    )
                }
            }
            ScreensaverEffect.COSMIC_STARS -> {
                // Soft nebula glow pools.
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.primary.copy(alpha = 0.26f), Color.Transparent),
                        center = Offset(w * (0.3f + 0.08f * sin(t)), h * (0.38f + 0.06f * cos(t))),
                        radius = w * 0.42f
                    ),
                    radius = w * 0.42f,
                    center = Offset(w * (0.3f + 0.08f * sin(t)), h * (0.38f + 0.06f * cos(t)))
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFA855F7).copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(w * (0.72f + 0.07f * cos(t)), h * (0.3f + 0.08f * sin(t))),
                        radius = w * 0.38f
                    ),
                    radius = w * 0.38f,
                    center = Offset(w * (0.72f + 0.07f * cos(t)), h * (0.3f + 0.08f * sin(t)))
                )
                stars.forEachIndexed { idx, (sx, sy, radius) ->
                    val drift = ((sx + t / (2 * PI.toFloat()) * (0.04f + (idx % 3) * 0.025f)) % 1f)
                    val twinkle = 0.4f + 0.6f * ((sin(t * 3f + idx * 1.7f) + 1f) * 0.5f)
                    drawCircle(
                        color = Color.White.copy(alpha = twinkle * 0.85f),
                        radius = radius,
                        center = Offset(drift * w, sy * h)
                    )
                }
            }
            ScreensaverEffect.FLOATING_ORBS -> {
                orbs.forEachIndexed { idx, orb ->
                    val cx = w * (orb[0] + sin(t + orb[3]) * 0.1f)
                    val cy = h * (orb[1] + cos(t * 0.8f + orb[3]) * 0.1f)
                    val r = minOf(w, h) * orb[2]
                    val col = if (idx % 3 == 0) palette.primary
                    else if (idx % 3 == 1) palette.secondary
                    else Color(0xFF818CF8)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(col.copy(alpha = 0.32f), col.copy(alpha = 0.0f)),
                            center = Offset(cx, cy),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(cx, cy)
                    )
                }
            }
            ScreensaverEffect.COLOR_MESH -> {
                val c1 = Offset(w * (0.2f + 0.25f * sin(t)), h * (0.25f + 0.2f * cos(t)))
                val c2 = Offset(w * (0.8f - 0.25f * cos(t)), h * (0.4f + 0.25f * sin(t)))
                val c3 = Offset(w * (0.5f + 0.22f * cos(t * 0.9f)), h * (0.75f - 0.18f * sin(t)))
                listOf(
                    Triple(c1, palette.primary, 0.42f),
                    Triple(c2, palette.gradientEnd, 0.38f),
                    Triple(c3, Color(0xFF0EA5E9), 0.34f)
                ).forEach { (center, col, alpha) ->
                    val r = maxOf(w, h) * 0.62f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(col.copy(alpha = alpha), Color.Transparent),
                            center = center,
                            radius = r
                        ),
                        radius = r,
                        center = center
                    )
                }
            }
        }
    }
}

@Composable
private fun ScreensaverNewsTicker(
    headlines: List<NewsHeadline>,
    source: NewsSource,
    opacity: Float,
    accent: Color,
    isArabic: Boolean,
    modifier: Modifier = Modifier
) {
    val combined = remember(headlines) {
        headlines.take(10).joinToString("     •     ") { it.title.trim() }
    }
    var containerWidth by remember { mutableFloatStateOf(1280f) }
    var textWidth by remember { mutableFloatStateOf(2400f) }
    val durationMs = ((textWidth + containerWidth) * 10f).roundToInt().coerceIn(14_000, 90_000)
    val transition = rememberInfiniteTransition(label = "news-ticker")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scroll"
    )

    Row(
        modifier = modifier
            .background(Color(0xFF040914).copy(alpha = opacity))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(accent.copy(alpha = 0.2f))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Default.Newspaper, null, tint = accent, modifier = Modifier.size(16.dp))
            Text(
                text = source.label(isArabic),
                color = Color(0xFFF8FAFC),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .clipToBounds()
                .onSizeChanged { containerWidth = it.width.toFloat().coerceAtLeast(1f) },
            contentAlignment = Alignment.CenterStart
        ) {
            val totalDistance = containerWidth + textWidth
            val offsetX = if (isArabic) {
                // Scroll right -> left visually for natural Arabic reading flow.
                -containerWidth + progress * totalDistance
            } else {
                containerWidth - progress * totalDistance
            }
            Text(
                text = combined,
                color = Color(0xFFF1F5F9),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .onSizeChanged { textWidth = it.width.toFloat().coerceAtLeast(1f) }
                    .graphicsLayer { translationX = offsetX }
            )
        }
    }
}
