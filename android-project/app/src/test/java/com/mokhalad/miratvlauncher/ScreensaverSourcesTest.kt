package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.settings.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ScreensaverSourcesTest {
    private val home = OnlineWallpaper("wall_a.jpg", "Home", source = WallpaperSource.BING)
    private val space = OnlineWallpaper("wall_b.jpg", "Space", source = WallpaperSource.PICSUM)
    private val art = OnlineWallpaper("wall_c.jpg", "Art", source = WallpaperSource.BING)
    private val google = OnlineWallpaper("wall_d.jpg", "Personal photo", source = WallpaperSource.GOOGLE_PHOTOS)

    @Test fun saverSourceAndIntervalDoNotAffectHome() {
        val original = MiraSettings(wallpaperMode = WallpaperMode.ONLINE,
            onlineWallpaperSource = WallpaperSource.BING, onlineWallpaper = home,
            onlineWallpaperIntervalMinutes = 60, savedOnlineWallpapers = listOf(home),
            screensaverSavedWallpapers = listOf(home))
        val changed = original.copy(screensaverWallpaperSource = WallpaperSource.PICSUM,
            screensaverOnlineIntervalMinutes = 15, screensaverOnlineWallpapers = listOf(space, art),
            screensaverGoogleWallpapers = listOf(google)).sanitized()
        val restored = Json.decodeFromString<MiraSettings>(Json.encodeToString(changed)).sanitized()
        assertEquals(WallpaperSource.BING, restored.onlineWallpaperSource)
        assertEquals(60, restored.onlineWallpaperIntervalMinutes)
        assertEquals(home, restored.onlineWallpaper)
        assertEquals(listOf(home), restored.screensaverSavedWallpapers)
        assertEquals(listOf(space), restored.screensaverProviderAssets())
        assertEquals(listOf(art), restored.copy(screensaverWallpaperSource = WallpaperSource.BING)
            .screensaverProviderAssets())
        assertTrue(restored.copy(screensaverWallpaperSource = WallpaperSource.GOOGLE_PHOTOS)
            .screensaverProviderAssets().isEmpty())
        assertEquals(listOf(google), restored.screensaverGoogleWallpapers)
        assertTrue(restored.copy(screensaverWallpaperSource = null).screensaverProviderAssets().isEmpty())
        assertEquals(setOf("wall_a.jpg"), restored.referencedWallpaperFiles())
        assertEquals(setOf("wall_b.jpg", "wall_c.jpg", "wall_d.jpg"), restored.screensaverProviderFiles())
    }

    @Test fun retiredSourcesMigrateAndKeepSavedPhotos() {
        for (source in WallpaperSource.entries - WallpaperSource.direct.toSet()) {
            val previous = MiraSettings(onlineWallpaperSource = source,
                savedOnlineWallpapers = listOf(google), screensaverWallpaperSource = source,
                screensaverSavedWallpapers = listOf(home), screensaverGoogleWallpapers = listOf(google))
            val migrated = previous.sanitized()
            assertEquals(WallpaperSource.BING, migrated.onlineWallpaperSource)
            assertNull(migrated.screensaverWallpaperSource)
            assertEquals(listOf(google), migrated.savedOnlineWallpapers)
            assertEquals(listOf(google), migrated.screensaverGoogleWallpapers)
            assertEquals(listOf(home), migrated.screensaverSavedWallpapers)
        }
    }

    @Test fun oldSettingsKeepManualGalleryAndUnsupportedSourcesAreRejected() {
        val old = MiraSettings(version = 4, screensaverSavedWallpapers = listOf(home))
        assertNull(old.sanitized().screensaverWallpaperSource)
        assertEquals(listOf(home), old.sanitized().screensaverSavedWallpapers)
        val bad = old.copy(screensaverWallpaperSource = WallpaperSource.PEXELS,
            screensaverOnlineIntervalMinutes = -1,
            screensaverOnlineWallpapers = listOf(space, google, space.copy(fileName = "../bad.jpg")),
            screensaverGoogleWallpapers = listOf(google, art)).sanitized()
        assertNull(bad.screensaverWallpaperSource)
        assertEquals(0, bad.screensaverOnlineIntervalMinutes)
        assertEquals(listOf(space), bad.screensaverOnlineWallpapers)
        assertEquals(listOf(google), bad.screensaverGoogleWallpapers)
    }
}
