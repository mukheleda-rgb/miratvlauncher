package com.mokhalad.miratvlauncher

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.ui.homeRowArrangement
import com.mokhalad.miratvlauncher.ui.gridScrollIndex
import com.mokhalad.miratvlauncher.ui.fittedStripWidth
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HomeRowAlignmentTest {
    private fun positions(alignment: HomeRowAlignment, direction: LayoutDirection, count: Int): IntArray {
        val sizes = IntArray(count) { 200 }
        val positions = IntArray(count)
        with(homeRowArrangement(10.dp, alignment)) {
            Density(1f).arrange(1000, sizes, direction, positions)
        }
        return positions.sortedArray()
    }

    @Test fun physicalAlignmentsAreConsistentInArabicAndEnglish() {
        for (direction in LayoutDirection.entries) {
            assertArrayEquals(intArrayOf(400), positions(HomeRowAlignment.CENTER, direction, 1))
            assertArrayEquals(intArrayOf(295, 505), positions(HomeRowAlignment.CENTER, direction, 2))
            assertArrayEquals(intArrayOf(0, 210), positions(HomeRowAlignment.LEFT, direction, 2))
            assertArrayEquals(intArrayOf(590, 800), positions(HomeRowAlignment.RIGHT, direction, 2))
        }
    }

    @Test fun eachAlignmentPersistsIndependently() {
        val s = MiraSettings(widgetRowAlignment = HomeRowAlignment.CENTER,
            appRowAlignment = HomeRowAlignment.RIGHT, favoriteRowAlignment = HomeRowAlignment.LEFT)
        val restored = Json.decodeFromString<MiraSettings>(Json.encodeToString(s)).sanitized()
        assertEquals(HomeRowAlignment.CENTER, restored.widgetRowAlignment)
        assertEquals(HomeRowAlignment.RIGHT, restored.appRowAlignment)
        assertEquals(HomeRowAlignment.LEFT, restored.favoriteRowAlignment)
    }
    @Test fun explicitGridRowsScrollToTheCorrectGroupDuringReorder() {
        assertEquals(0, gridScrollIndex(2, 5, true))
        assertEquals(1, gridScrollIndex(5, 5, true))
        assertEquals(2, gridScrollIndex(11, 5, true))
        assertEquals(11, gridScrollIndex(11, 5, false))
    }
    @Test fun boundedViewportFitsGroupOrPreservesScrollOnOverflow() {
        assertEquals(214.dp, fittedStripWidth(1000.dp, 1, 200.dp, 10.dp, 7.dp, HomeRowAlignment.CENTER))
        assertEquals(424.dp, fittedStripWidth(1000.dp, 2, 200.dp, 10.dp, 7.dp, HomeRowAlignment.LEFT))
        assertEquals(424.dp, fittedStripWidth(1000.dp, 2, 200.dp, 10.dp, 7.dp, HomeRowAlignment.RIGHT))
        assertEquals(300.dp, fittedStripWidth(300.dp, 2, 200.dp, 10.dp, 7.dp, HomeRowAlignment.RIGHT))
        assertEquals(1000.dp, fittedStripWidth(1000.dp, 2, 200.dp, 10.dp, 7.dp, HomeRowAlignment.AUTO))
    }
}
