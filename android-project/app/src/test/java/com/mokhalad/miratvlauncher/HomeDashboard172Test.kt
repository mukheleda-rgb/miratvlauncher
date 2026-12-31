package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.settings.HomeDesign
import com.mokhalad.miratvlauncher.settings.HomeWidget
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.ui.pinnedWidgetHeightDp
import com.mokhalad.miratvlauncher.ui.supportsMediaAction
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HomeDashboard172Test {
    @Test fun widgetsLeaveSpaceForApps() {
        assertEquals(168, pinnedWidgetHeightDp(400f, 340, HomeDesign.MAIN))
        assertEquals(168, pinnedWidgetHeightDp(400f, 340, HomeDesign.TIMELINE))
        assertTrue(pinnedWidgetHeightDp(400f, 340, HomeDesign.ZEN) <= 116)
        assertTrue(pinnedWidgetHeightDp(400f, 340, HomeDesign.BENTO) <= 136)
        assertEquals(110, pinnedWidgetHeightDp(600f, 110, HomeDesign.MAIN))
    }

    @Test fun mediaAccessIsOptInAndPersisted() {
        val old = Json.decodeFromString<MiraSettings>("{}")
        assertFalse(old.heroPlaybackPreview)
        assertFalse(HomeWidget.MEDIA in old.visibleWidgets)
        val updated = old.copy(heroPlaybackPreview = true,
            visibleWidgets = old.visibleWidgets + HomeWidget.MEDIA)
        assertEquals(updated, Json.decodeFromString<MiraSettings>(Json.encodeToString(updated)))
    }

    @Test fun mediaActionsRespectSessionCapabilities() {
        assertTrue(supportsMediaAction(4L or 32L, 4L))
        assertTrue(supportsMediaAction(4L or 32L, 32L))
        assertFalse(supportsMediaAction(4L, 32L))
        assertFalse(supportsMediaAction(0L, 4L))
    }
}
