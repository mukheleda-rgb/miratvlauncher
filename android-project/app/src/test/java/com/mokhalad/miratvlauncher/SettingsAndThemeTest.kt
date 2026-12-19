package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.OperationMode
import com.mokhalad.miratvlauncher.theme.AppearanceMode
import com.mokhalad.miratvlauncher.theme.MiraThemeEngine
import com.mokhalad.miratvlauncher.theme.MiraThemeId
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
}
