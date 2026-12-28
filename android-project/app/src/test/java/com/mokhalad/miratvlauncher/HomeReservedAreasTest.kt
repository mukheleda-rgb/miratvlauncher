package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.ui.reservedWidgetStripHeightDp
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HomeReservedAreasTest {
    @Test fun retiredDesignsMigrateWithoutResettingSettings() {
        val timeline = MiraSettings(homeDesign = HomeDesign.TIMELINE,
            homeDesignLayouts = mapOf(HomeDesign.TIMELINE to AppLayoutStyle.LIST),
            favoritePackages = listOf("example.app"), widgetsEnabled = false)
        val restored = Json.decodeFromString<MiraSettings>(Json.encodeToString(timeline)).sanitized()
        assertEquals(HomeDesign.MAIN, restored.homeDesign)
        assertEquals(AppLayoutStyle.LIST, restored.activeHomeLayout())
        assertEquals(timeline.favoritePackages, restored.favoritePackages)
        assertFalse(restored.widgetsEnabled)
        val bento = timeline.copy(homeDesign = HomeDesign.BENTO,
            homeDesignLayouts = mapOf(HomeDesign.BENTO to AppLayoutStyle.LIST,
                HomeDesign.SPLIT to AppLayoutStyle.GRID)).sanitized()
        assertEquals(HomeDesign.SPLIT, bento.homeDesign)
        assertEquals(AppLayoutStyle.GRID, bento.activeHomeLayout())
        assertEquals(listOf(HomeDesign.CLASSIC, HomeDesign.MAIN, HomeDesign.SPLIT,
            HomeDesign.ZEN, HomeDesign.HERO), HomeDesign.available)
    }

    @Test fun widgetStripReservesFullCardAndPaddingHeight() {
        assertEquals(168, reservedWidgetStripHeightDp(160, 8))
        assertEquals(118, reservedWidgetStripHeightDp(110, 8))
        assertEquals(78, reservedWidgetStripHeightDp(68, 10))
    }
}
