package com.mokhalad.miratvlauncher

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.mokhalad.miratvlauncher.settings.HomeDesign
import com.mokhalad.miratvlauncher.ui.homeWidgetArrangement
import org.junit.Assert.assertArrayEquals
import org.junit.Test

class ZenWidgetCenterTest {
    private fun positions(design: HomeDesign, direction: LayoutDirection, count: Int): IntArray {
        val sizes = IntArray(count) { 200 }
        val positions = IntArray(count)
        with(homeWidgetArrangement(design)) {
            Density(1f).arrange(1000, sizes, direction, positions)
        }
        return positions
    }

    @Test fun singleWidgetIsCenteredInBothDirections() {
        for (direction in LayoutDirection.entries) {
            assertArrayEquals(intArrayOf(400), positions(HomeDesign.ZEN, direction, 1))
        }
    }

    @Test fun twoAndThreeWidgetsAreCenteredAsAGroup() {
        assertArrayEquals(intArrayOf(295, 505), positions(HomeDesign.ZEN, LayoutDirection.Ltr, 2))
        assertArrayEquals(intArrayOf(505, 295), positions(HomeDesign.ZEN, LayoutDirection.Rtl, 2))
        assertArrayEquals(intArrayOf(190, 400, 610), positions(HomeDesign.ZEN, LayoutDirection.Ltr, 3))
        assertArrayEquals(intArrayOf(610, 400, 190), positions(HomeDesign.ZEN, LayoutDirection.Rtl, 3))
    }

    @Test fun otherDesignKeepsStartAlignment() {
        assertArrayEquals(intArrayOf(0, 210), positions(HomeDesign.MAIN, LayoutDirection.Ltr, 2))
    }
}
