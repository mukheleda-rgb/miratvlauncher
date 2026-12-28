package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.ui.scrollingHomeSections
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class RecentHomeVisibilityTest {
    @Test fun recentsVisibilityPersistsAcrossAllDesignsAndPreservesOtherHiddenSections() {
        for (design in HomeDesign.available) {
            val original = MiraSettings(homeDesign = design, hiddenHomeSections = setOf("favorites"))
            val hidden = original.withRecentHomeAppsVisible(false)
            val restored = Json.decodeFromString<MiraSettings>(Json.encodeToString(hidden)).sanitized()
            assertFalse(restored.showsRecentHomeApps())
            assertFalse("recent" in scrollingHomeSections(restored))
            assertTrue("favorites" in restored.hiddenHomeSections)
            val shown = restored.withRecentHomeAppsVisible(true)
            assertTrue(shown.showsRecentHomeApps())
            assertTrue("recent" in scrollingHomeSections(shown))
            assertEquals(setOf("favorites"), shown.hiddenHomeSections)
            assertEquals(original.sanitized().homeSectionOrder, shown.homeSectionOrder)
        }
    }
}
