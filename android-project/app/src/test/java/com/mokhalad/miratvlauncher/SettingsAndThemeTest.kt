package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.OperationMode
import com.mokhalad.miratvlauncher.theme.AppearanceMode
import com.mokhalad.miratvlauncher.theme.MiraThemeEngine
import androidx.compose.ui.graphics.luminance
import com.mokhalad.miratvlauncher.ui.MiraNavDestination
import com.mokhalad.miratvlauncher.ui.headerClockSizeSp
import com.mokhalad.miratvlauncher.ui.SETTINGS_HEADER_CLOCK_SP
import com.mokhalad.miratvlauncher.theme.MiraThemeId
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsAndThemeTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun settingsRoundTripJsonPreservesAllValues() {
        val original = MiraSettings(
            operationMode = OperationMode.OVERLAY_ONLY,
            languageCode = "en",
            themeId = MiraThemeId.GOLDEN_LUXURY,
            appearanceMode = AppearanceMode.LIGHT,
            gridColumns = 6,
            favoritePackages = listOf("com.google.android.youtube.tv", "com.netflix.ninja"),
            hiddenPackages = setOf("com.example.hidden")
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString<MiraSettings>(encoded)
        assertEquals(original, decoded)
    }

    @Test
    fun allTwelveMiraThemesResolveLightAndDarkDistinctly() {
        assertEquals(12, MiraThemeId.entries.size)
        MiraThemeId.entries.forEach { themeId ->
            val dark = MiraThemeEngine.resolve(themeId, AppearanceMode.DARK, systemDark = true)
            val light = MiraThemeEngine.resolve(themeId, AppearanceMode.LIGHT, systemDark = false)
            assertEquals(themeId, dark.id)
            assertNotEquals(dark.background, light.background)
        }
    }
    @Test fun softenedLightPaletteRemainsLegible() {
        for (theme in MiraThemeId.entries) {
            val p = MiraThemeEngine.resolve(theme, AppearanceMode.LIGHT, systemDark = false)
            assertTrue(p.background.luminance() in .45f..0.76f)
            assertTrue(p.surface.luminance() < .85f)
            val contrast = (p.surfaceElevated.luminance() + .05f) / (p.primary.luminance() + .05f)
            assertTrue("theme=$theme contrast=$contrast", contrast >= 4.5f)
        }
    }

    @Test fun settingsClockDoesNotFollowHomeClockSlider() {
        val settings = MiraSettings(homeClockSizeSp = 110f)
        assertEquals(110f, headerClockSizeSp(settings, MiraNavDestination.HOME), 0f)
        assertEquals(SETTINGS_HEADER_CLOCK_SP, headerClockSizeSp(settings, MiraNavDestination.SETTINGS), 0f)
        assertEquals(SETTINGS_HEADER_CLOCK_SP, headerClockSizeSp(settings.copy(homeClockSizeSp = 18f),
            MiraNavDestination.SETTINGS), 0f)
    }
}
