package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.ui.appRowHeightDp
import com.mokhalad.miratvlauncher.ui.forHomeDesign
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HomePolishTest {
    @Test fun channelRowReservesSameHeightRegardlessOfWhichOwnerIsVisible() {
        assertEquals(120f + 14f, appRowHeightDp(120f, false, 160f), 0f)
        assertEquals(120f + 14f + 8f + 160f, appRowHeightDp(120f, true, 160f), 0f)
    }

    @Test fun independentClockAndWidgetDimensionsClampAndRoundTrip() {
        val original = MiraSettings(homeDesign = HomeDesign.ZEN, titleFontSizeSp = 34f)
        assertEquals(96f, original.resolvedHomeClockSize(), 0f)
        val settings = original.copy(homeClockSizeSp = 140f, compactWidgetWidthDp = 900,
            compactWidgetHeightDp = 5).sanitized()
        assertEquals(120f, settings.resolvedHomeClockSize(), 0f)
        assertEquals(34f, settings.titleFontSizeSp, 0f)
        assertEquals(420, settings.compactWidgetWidthDp)
        assertEquals(110, settings.compactWidgetHeightDp)
        val restored = Json.decodeFromString<MiraSettings>(Json.encodeToString(settings)).sanitized()
        assertEquals(settings, restored)
    }

    @Test fun migratingSaverCopiesPhotosOnceAndNeverFollowsHomeAgain() {
        val first = OnlineWallpaper("wall_a.jpg", "A")
        val second = OnlineWallpaper("wall_b.jpg", "B")
        val migrated = MiraSettings(version = 3, wallpaperUri = "content://home/one",
            rotatingWallpapers = listOf("content://home/two"),
            onlineWallpaper = first, savedOnlineWallpapers = listOf(second)).sanitized()
        assertEquals(4, migrated.version)
        assertEquals(setOf("content://home/one", "content://home/two"), migrated.screensaverPhotoUris.toSet())
        assertEquals(setOf(first, second), migrated.screensaverSavedWallpapers.toSet())
        val changed = migrated.copy(wallpaperUri = "content://home/three",
            rotatingWallpapers = emptyList(), onlineWallpaper = null, savedOnlineWallpapers = emptyList()).sanitized()
        assertEquals(migrated.screensaverPhotoUris, changed.screensaverPhotoUris)
        assertEquals(setOf("wall_a.jpg", "wall_b.jpg"), changed.referencedWallpaperFiles())
        val cleared = changed.copy(screensaverPhotoUris = emptyList(), screensaverSavedWallpapers = emptyList()).sanitized()
        assertTrue(cleared.screensaverPhotoUris.isEmpty())
        assertTrue(cleared.screensaverSavedWallpapers.isEmpty())
        assertEquals("content://home/three", cleared.wallpaperUri)
    }

    @Test fun newDesignsUseIndependentDefaults() {
        val classic = MiraSettings(layoutStyle = AppLayoutStyle.LIST)
        assertEquals(5, HomeDesign.available.size)
        assertEquals(AppLayoutStyle.GRID, classic.copy(homeDesign = HomeDesign.BENTO).forHomeDesign().layoutStyle)
        assertEquals(AppLayoutStyle.HORIZONTAL_ROWS, classic.copy(homeDesign = HomeDesign.HERO).forHomeDesign().layoutStyle)
        assertEquals(AppLayoutStyle.HORIZONTAL_ROWS, classic.copy(homeDesign = HomeDesign.ZEN).forHomeDesign().layoutStyle)
        val bento = classic.copy(homeDesign = HomeDesign.BENTO).withActiveHomeLayout(AppLayoutStyle.HORIZONTAL_ROWS)
        assertEquals(AppLayoutStyle.LIST, bento.copy(homeDesign = HomeDesign.CLASSIC).activeHomeLayout())
    }
}
