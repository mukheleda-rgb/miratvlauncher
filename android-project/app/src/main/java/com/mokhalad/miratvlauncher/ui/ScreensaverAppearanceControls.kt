package com.mokhalad.miratvlauncher.ui

import androidx.compose.runtime.Composable
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.ScreensaverCorner
import com.mokhalad.miratvlauncher.settings.ScreensaverMode
import com.mokhalad.miratvlauncher.settings.WallpaperSource
import com.mokhalad.miratvlauncher.data.displayName
import com.mokhalad.miratvlauncher.theme.MiraPalette
import kotlin.math.roundToInt

/** Shared by the quick screensaver menu and full screensaver settings page. */
@Composable
internal fun ScreensaverAppearanceControls(
    settings: MiraSettings,
    ar: Boolean,
    update: ((MiraSettings) -> MiraSettings) -> Unit
) {
    fun label(arabic: String, english: String) = if (ar) arabic else english
    fun cornerLabel(corner: ScreensaverCorner) = when (corner) {
        ScreensaverCorner.TOP_LEFT -> label("أعلى يسار", "Top left")
        ScreensaverCorner.TOP_RIGHT -> label("أعلى يمين", "Top right")
        ScreensaverCorner.BOTTOM_LEFT -> label("أسفل يسار", "Bottom left")
        ScreensaverCorner.BOTTOM_RIGHT -> label("أسفل يمين", "Bottom right")
    }
    Text(label("موقع الساعة", "Clock position"))
    Choices(ScreensaverCorner.entries, settings.screensaverClockCorner, ::cornerLabel) { value ->
        update { it.copy(screensaverClockCorner = value) }
    }
    Text(label("موقع الودجت", "Widget position"))
    Choices(ScreensaverCorner.entries, settings.screensaverWidgetCorner, ::cornerLabel) { value ->
        update { it.copy(screensaverWidgetCorner = value) }
    }
    NumberControl(
        label("شفافية خلفية الودجت", "Widget background opacity"),
        (settings.screensaverWidgetOpacity * 100).roundToInt(),
        0..100, 5
    ) { value ->
        update { it.copy(screensaverWidgetOpacity = value / 100f) }
    }
    Text(label(
        "عند اختيار نفس الزاوية، ترتب الودجت والساعة دون تداخل. يبقى شريط الأخبار أسفل الشاشة.",
        "When corners match, clock and widgets stack. The news ticker remains at the bottom."
    ))
}

@Composable
internal fun ScreensaverSettingsPopup(
    settings: MiraSettings,
    palette: MiraPalette,
    ar: Boolean,
    update: ((MiraSettings) -> MiraSettings) -> Unit,
    onPreview: () -> Unit,
    onDismiss: () -> Unit
) {
    fun l(a: String, e: String) = if (ar) a else e
    InlineQuickMenu(l("إعدادات شاشة التوقف", "Screensaver settings"), palette, ar, onDismiss) {
        Button(onClick = onPreview) { Text(l("معاينة الآن", "Preview now")) }
        ScreensaverAppearanceControls(settings, ar, update)
        Button(onClick = { update { it.copy(screensaverEnabled = !it.screensaverEnabled) } }) {
            Text((if (settings.screensaverEnabled) "✓ " else "○ ") + l("التشغيل عند الخمول", "Start when idle"))
        }
        NumberControl(l("مدة الانتظار بالدقائق", "Idle minutes"),
            settings.screensaverIdleMinutes, 0..60) { n -> update { it.copy(screensaverIdleMinutes = n) } }
        Text(l("محتوى الخلفية", "Background mode"))
        Choices(ScreensaverMode.entries, settings.screensaverMode, { mode ->
            when (mode) {
                ScreensaverMode.PHOTOS -> l("صور", "Photos")
                ScreensaverMode.EFFECTS -> l("تأثيرات", "Effects")
                ScreensaverMode.BOTH -> l("صور وتأثيرات", "Both")
            }
        }) { mode -> update { it.copy(screensaverMode = mode) } }
        Text(l("مصدر الخلفيات المستقل", "Independent wallpaper source"))
        Choices(listOf<WallpaperSource?>(null) + WallpaperSource.direct,
            settings.screensaverWallpaperSource,
            { source -> source?.displayName() ?: l("الصور المحلية والمحفوظة", "Local and saved") }
        ) { source -> update { it.copy(screensaverWallpaperSource = source) } }
        NumberControl(l("مدة تبديل الصورة بالثواني", "Photo interval seconds"),
            settings.screensaverPhotoIntervalSec, 5..120) { n ->
            update { it.copy(screensaverPhotoIntervalSec = n) }
        }
        Text(l("المعلومات المعروضة", "Displayed information"))
        @Composable fun visibility(label: String, selected: Boolean, toggle: () -> Unit) {
            Button(onClick = toggle) { Text((if (selected) "✓ " else "○ ") + label) }
        }
        visibility(l("الساعة", "Clock"), settings.screensaverShowClock) { update { it.copy(screensaverShowClock = !it.screensaverShowClock) } }
        visibility(l("التاريخ", "Date"), settings.screensaverShowDate) { update { it.copy(screensaverShowDate = !it.screensaverShowDate) } }
        visibility(l("الطقس", "Weather"), settings.screensaverShowWeather) { update { it.copy(screensaverShowWeather = !it.screensaverShowWeather) } }
        visibility(l("الصلاة", "Prayer"), settings.screensaverShowPrayer) { update { it.copy(screensaverShowPrayer = !it.screensaverShowPrayer) } }
        visibility(l("مباريات الفريق", "Favorite-team matches"), settings.screensaverShowMatches) { update { it.copy(screensaverShowMatches = !it.screensaverShowMatches) } }
        visibility(l("الأخبار", "News ticker"), settings.screensaverShowNews) { update { it.copy(screensaverShowNews = !it.screensaverShowNews) } }
    }
}
