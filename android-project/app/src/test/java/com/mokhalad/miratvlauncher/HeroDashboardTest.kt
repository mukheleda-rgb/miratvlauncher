package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.data.*
import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.ui.appStoragePercent
import com.mokhalad.miratvlauncher.ui.heroPinnedHeightDp
import com.mokhalad.miratvlauncher.ui.heroCardWidthFraction
import com.mokhalad.miratvlauncher.ui.heroShortcutSizeDp
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HeroDashboardTest {
    @Test fun pinnedFeaturedAreaLeavesRoomForScrollingApps() {
        for (placement in HeroInfoPlacement.entries) {
            assertTrue(heroPinnedHeightDp(350f, placement) <= 175f)
            assertTrue(heroPinnedHeightDp(600f, placement) <= 185f)
        }
        assertEquals(2.5, appStoragePercent(25, 1000)!!, .0001)
        assertNull(appStoragePercent(25, 0))
    }

    @Test fun embeddedDetailsAndShortcutGeometry() {
        assertEquals(.43f, heroCardWidthFraction(HeroInfoPlacement.NONE), 0f)
        assertEquals(.72f, heroCardWidthFraction(HeroInfoPlacement.BESIDE), 0f)
        assertEquals(.72f, heroCardWidthFraction(HeroInfoPlacement.BELOW), 0f)
        assertEquals(66f, heroShortcutSizeDp(220f), 0f)
        assertEquals(47f, heroShortcutSizeDp(100f), 0f)
    }

    @Test fun independentHeroFlagsAndWidgetSelectionRoundTrip() {
        val s = MiraSettings(homeDesign = HomeDesign.HERO, heroPlaybackPreview = false,
            heroInfoPlacement = HeroInfoPlacement.BELOW, heroRecommendationsEnabled = false,
            visibleWidgets = setOf(HomeWidget.RECOMMENDATIONS))
        val restored = Json.decodeFromString<MiraSettings>(Json.encodeToString(s)).sanitized()
        assertEquals(HeroInfoPlacement.BELOW, restored.heroInfoPlacement)
        assertFalse(restored.heroPlaybackPreview)
        assertFalse(restored.heroRecommendationsEnabled)
        assertTrue(HomeWidget.RECOMMENDATIONS in restored.visibleWidgets)
    }

    @Test fun sevenDistinctPicksRotateEveryTwoMinutesAndRenewEveryTwoHours() {
        val choices = (0 until 18).map { i ->
            ScreenPick("id$i", "Title $i", listOf("ar", "international", "ko")[i % 3],
                if (i % 2 == 0) "movie" else "tv", sourcePage = "https://example.org/$i",
                source = "test")
        }
        val first = chooseScreenPicks(choices, emptySet(), 42L)
        assertEquals(7, first.size)
        assertEquals(7, first.map { it.id }.distinct().size)
        assertEquals(setOf("ar", "ko", "international"), first.map { it.group }.toSet())
        val next = chooseScreenPicks(choices, first.map { it.id }.toSet(), 43L)
        assertTrue(first.map { it.id }.toSet().intersect(next.map { it.id }.toSet()).isEmpty())
        assertEquals(0, currentPickIndex(119_999, 0, 7))
        assertEquals(1, currentPickIndex(120_000, 0, 7))
        assertEquals(0, currentPickIndex(7 * PICK_ROTATION_MS, 0, 7))
        assertEquals(7_200_000L, PICK_REFRESH_MS)
        assertEquals(0, currentPickIndex(100, 100, 0))
    }
}
