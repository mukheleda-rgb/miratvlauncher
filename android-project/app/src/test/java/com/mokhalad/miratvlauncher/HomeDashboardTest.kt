package com.mokhalad.miratvlauncher

import android.view.KeyEvent
import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.ui.homeColumns
import com.mokhalad.miratvlauncher.ui.moveItem
import com.mokhalad.miratvlauncher.ui.reorderTarget
import org.junit.Assert.*
import org.junit.Test

class HomeDashboardTest {
    @Test fun gridRespectsAvailableWidth() {
        assertEquals(1, homeColumns(AppLayoutStyle.LIST, 7, 700f))
        assertEquals(3, homeColumns(AppLayoutStyle.CARDS, 7, 450f))
        assertEquals(4, homeColumns(AppLayoutStyle.GRID, 7, 450f))
    }
    @Test fun arrowMovementHonorsRtlAndRows() {
        assertEquals(1,reorderTarget(0,9,3,KeyEvent.KEYCODE_DPAD_RIGHT,false))
        assertEquals(1,reorderTarget(0,9,3,KeyEvent.KEYCODE_DPAD_LEFT,true))
        assertEquals(2,reorderTarget(2,9,3,KeyEvent.KEYCODE_DPAD_RIGHT,false))
        assertEquals(4,reorderTarget(1,9,3,KeyEvent.KEYCODE_DPAD_DOWN,false))
    }
    @Test fun reorderingIsImmutableAndPreservesApps() {
        val original=listOf("a","b","c","d")
        val moved=moveItem(original,0,3)
        assertEquals(listOf("b","c","d","a"),moved)
        assertEquals(listOf("a","b","c","d"),original)
        assertEquals(original.toSet(),moved.toSet())
    }
    @Test fun widgetAndWallpaperValidation() {
        val s=MiraSettings(widgetWidthPercent=90,widgetOpacity=-3f,onlineWallpaperIntervalMinutes=-5,
            onlineWallpaper=OnlineWallpaper("../bad","bad"),favoriteTeams=listOf(FavoriteTeam("123","A"),FavoriteTeam("123","A"))).sanitized()
        assertEquals(45,s.widgetWidthPercent)
        assertEquals(.25f,s.widgetOpacity,.001f)
        assertEquals(0,s.onlineWallpaperIntervalMinutes)
        assertNull(s.onlineWallpaper)
        assertEquals(1,s.favoriteTeams.size)
    }
}
