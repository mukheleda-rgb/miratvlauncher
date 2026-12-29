package com.mokhalad.miratvlauncher.settings

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreensaverAppearanceTest {
    @Test
    fun legacySettingsUseIndependentDefaults() {
        val legacy = Json.decodeFromString<MiraSettings>("{}")
        assertEquals(ScreensaverCorner.BOTTOM_RIGHT, legacy.screensaverClockCorner)
        assertEquals(ScreensaverCorner.BOTTOM_LEFT, legacy.screensaverWidgetCorner)
        assertEquals(.62f, legacy.screensaverWidgetOpacity, 0f)
    }

    @Test
    fun savedCornersAndOpacityRoundTrip() {
        val settings = MiraSettings(
            screensaverClockCorner = ScreensaverCorner.TOP_LEFT,
            screensaverWidgetCorner = ScreensaverCorner.TOP_RIGHT,
            screensaverWidgetOpacity = .35f,
            widgetOpacity = .88f
        )
        val actual = Json.decodeFromString<MiraSettings>(Json.encodeToString(MiraSettings.serializer(), settings))
        assertEquals(settings, actual)
        assertTrue(actual.screensaverClockCorner.isLeft)
        assertTrue(actual.screensaverWidgetCorner.isTop)
        assertEquals(.35f, actual.screensaverWidgetOpacity, 0f)
        assertEquals(.88f, actual.widgetOpacity, 0f)
    }

    @Test
    fun opacitySanitizedWithoutAffectingHome() {
        val settings = MiraSettings(widgetOpacity = .5f, screensaverWidgetOpacity = Float.NaN).sanitized()
        assertEquals(.5f, settings.widgetOpacity, 0f)
        assertEquals(.62f, settings.screensaverWidgetOpacity, 0f)
        assertEquals(1f, settings.copy(screensaverWidgetOpacity = 9f).sanitized().screensaverWidgetOpacity, 0f)
        assertEquals(0f, settings.copy(screensaverWidgetOpacity = -1f).sanitized().screensaverWidgetOpacity, 0f)
    }
}
