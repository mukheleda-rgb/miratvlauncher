package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.settings.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HomeBrandVisibilityTest {
    @Test fun titleAndSignatureAreIndependent() {
        val defaults = Json.decodeFromString<MiraSettings>("{}")
        assertTrue(defaults.showMiraTitle)
        assertEquals("MIRA TV · by MOKHALAD", defaults.homeBrandCaption())
        assertEquals("by MOKHALAD", defaults.copy(showMiraTitle = false).homeBrandCaption())
        assertEquals("MIRA TV", defaults.copy(showBrandSignature = false).homeBrandCaption())
        assertEquals("", defaults.copy(showMiraTitle = false, showBrandSignature = false).homeBrandCaption())
    }

    @Test fun hiddenTitlePersistsAcrossAllHomeDesignsWithoutHidingClock() {
        for (design in HomeDesign.available) {
            val hidden = MiraSettings(homeDesign = design, showMiraTitle = false, showClock = true)
            val restored = Json.decodeFromString<MiraSettings>(Json.encodeToString(hidden)).sanitized()
            assertFalse(restored.showMiraTitle)
            assertTrue(restored.showClock)
            assertEquals(design, restored.homeDesign)
        }
    }
}
