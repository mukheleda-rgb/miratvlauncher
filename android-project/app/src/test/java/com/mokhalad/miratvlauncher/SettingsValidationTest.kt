package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.settings.*
import org.junit.Assert.*
import org.junit.Test

class SettingsValidationTest {
    @Test fun clampsImportedLayoutValues() {
        val s = MiraSettings(gridColumns = -2, overlayAlpha = 5f, titleFontSizeSp = Float.NaN, wallpaperBlurDp = -3f).sanitized()
        assertEquals(2, s.gridColumns)
        assertEquals(1f, s.overlayAlpha, 0f)
        assertEquals(38f, s.titleFontSizeSp, 0f)
        assertEquals(0f, s.wallpaperBlurDp, 0f)
    }
    @Test fun restoresMissingSectionsAndRemovesUnknown() {
        val s = MiraSettings(homeSectionOrder = listOf("apps", "bogus", "apps"), quickSettingOrder = listOf("volume")).sanitized()
        assertEquals("apps", s.homeSectionOrder.first())
        assertFalse("bogus" in s.homeSectionOrder)
        assertTrue("favorites" in s.homeSectionOrder)
        assertTrue("wifi" in s.quickSettingOrder)
    }
}
