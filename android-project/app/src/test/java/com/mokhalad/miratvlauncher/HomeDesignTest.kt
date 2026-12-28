package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.ui.forHomeDesign
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HomeDesignTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Test fun legacySettingsKeepClassicAndExistingArrangement() {
        val old = json.decodeFromString<MiraSettings>(
            """{"layoutStyle":"LIST","cardWidthDp":175,"favoritePackages":["example.app"]}"""
        ).sanitized()
        assertEquals(HomeDesign.CLASSIC, old.homeDesign)
        assertEquals(AppLayoutStyle.LIST, old.activeHomeLayout())
        assertEquals(listOf("example.app"), old.favoritePackages)
        assertEquals(old, old.forHomeDesign())
    }

    @Test fun designSelectionRoundTripsWithoutChangingOtherSettings() {
        val old = MiraSettings(layoutStyle = AppLayoutStyle.LIST,
            cardWidthDp = 180f, favoritePackages = listOf("example.app"), showAppChannels = true)
        HomeDesign.available.forEach { design ->
            val changed = old.copy(homeDesign = design)
            val restored = json.decodeFromString<MiraSettings>(json.encodeToString(changed)).sanitized()
            assertEquals(design, restored.homeDesign)
            assertEquals(old.layoutStyle, restored.layoutStyle)
            assertEquals(old.cardWidthDp, restored.cardWidthDp)
            assertEquals(old.favoritePackages, restored.favoritePackages)
            assertTrue(restored.showAppChannels)
        }
    }

    @Test fun defaultArrangementsAndIndependentOverrides() {
        val classic = MiraSettings(layoutStyle = AppLayoutStyle.LIST)
        val split = classic.copy(homeDesign = HomeDesign.SPLIT)
        assertEquals(AppLayoutStyle.GRID, split.forHomeDesign().layoutStyle)
        assertEquals(AppLayoutStyle.HORIZONTAL_ROWS,
            classic.copy(homeDesign = HomeDesign.MAIN).forHomeDesign().layoutStyle)
        assertEquals(AppLayoutStyle.HORIZONTAL_ROWS,
            classic.copy(homeDesign = HomeDesign.TIMELINE).forHomeDesign().layoutStyle)
        val edited = split.withActiveHomeLayout(AppLayoutStyle.HORIZONTAL_ROWS)
        assertEquals(AppLayoutStyle.HORIZONTAL_ROWS, edited.activeHomeLayout())
        assertEquals(AppLayoutStyle.LIST, edited.copy(homeDesign = HomeDesign.CLASSIC).activeHomeLayout())
        assertEquals(AppLayoutStyle.HORIZONTAL_ROWS, edited.copy(homeDesign = HomeDesign.MAIN).activeHomeLayout())
        val restored = json.decodeFromString<MiraSettings>(json.encodeToString(edited)).sanitized()
        assertEquals(edited.homeDesignLayouts, restored.homeDesignLayouts)
    }

    @Test fun alternateGeometryRetainsAppearanceAndChannelSettings() {
        val stored = MiraSettings(homeDesign = HomeDesign.TIMELINE,
            showAppChannels = true, showChannelCardBackground = false,
            cardOpacity = .45f, appTileStyle = AppTileStyle.ICON, cardWidthDp = 190f)
        val geometry = stored.forHomeDesign()
        assertTrue(geometry.showAppChannels)
        assertFalse(geometry.showChannelCardBackground)
        assertEquals(stored.cardOpacity, geometry.cardOpacity)
        assertEquals(AppTileStyle.ICON, geometry.appTileStyle)
        assertEquals(190f, stored.cardWidthDp)
    }
}
