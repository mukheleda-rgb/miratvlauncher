package com.mokhalad.miratvlauncher

import android.view.KeyEvent
import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.ui.*
import org.junit.Assert.*
import org.junit.Test

class Dashboard15Test {
    @Test fun legacyLayoutAndWallpaperMigrateWithoutLosingImage(){
        val settings=MiraSettings(version=2,layoutStyle=AppLayoutStyle.CARDS,wallpaperMode=WallpaperMode.PER_SECTION,
            sectionWallpapers=mapOf("HOME" to "content://photos/home")).sanitized()
        assertEquals(AppLayoutStyle.GRID,settings.layoutStyle)
        assertEquals(AppTileStyle.CARD,settings.appTileStyle)
        assertEquals(WallpaperMode.SHARED,settings.wallpaperMode)
        assertEquals("content://photos/home",settings.wallpaperUri)
        assertFalse(WallpaperMode.PANORAMIC in WallpaperMode.available)
        assertFalse(AppLayoutStyle.CARDS in AppLayoutStyle.available)
        assertEquals(AppTileStyle.ICON,MiraSettings(version=2,layoutStyle=AppLayoutStyle.GRID).sanitized().appTileStyle)
    }
    @Test fun appearanceAndArrangementRemainIndependent(){
        val grid=MiraSettings(layoutStyle=AppLayoutStyle.GRID,appTileStyle=AppTileStyle.CARD,cardWidthDp=150f,gridColumns=7,itemSpacingDp=10f)
        val icons=grid.copy(appTileStyle=AppTileStyle.ICON,appIconSizeDp=60f).sanitized()
        assertEquals(AppLayoutStyle.GRID,icons.layoutStyle)
        assertEquals(3,homeColumns(grid,500f))
        assertEquals(5,homeColumns(icons,500f))
        assertEquals(icons.appIconSizeDp+32,tileHeight(icons,false),.001f)
        assertEquals(icons.appTileStyle,icons.copy(layoutStyle=AppLayoutStyle.HORIZONTAL_ROWS).sanitized().appTileStyle)
    }
    @Test fun filteredRotationKeepsOtherAppsAndCancelsAtRowEdges(){
        assertEquals(listOf("c","b","a","d"),applySubsetOrder(listOf("a","b","c","d"),listOf("c","a")))
        val draft=InlineMove("apps","a",listOf("a","b","c"))
        assertEquals(listOf("b","a","c"),draft.moveTo(1).order)
        assertEquals(listOf("a","b","c"),draft.order)
        assertEquals(0,reorderTarget(0,3,3,KeyEvent.KEYCODE_DPAD_DOWN,false))
        assertEquals(2,reorderTarget(2,3,3,KeyEvent.KEYCODE_DPAD_RIGHT,false))
        assertEquals(1,reorderTarget(0,3,3,KeyEvent.KEYCODE_DPAD_LEFT,true))
    }
    @Test fun rotationWrapsAndSizesAreSafe(){
        assertEquals(0,nextRotationIndex(2,3))
        assertEquals(0,nextRotationIndex(-1,3))
        assertEquals(0,nextRotationIndex(0,0))
        val s=MiraSettings(appIconSizeDp=-10f,cardWidthDp=999f,cardHeightDp=Float.NaN).sanitized()
        assertEquals(40f,s.appIconSizeDp,.001f)
        assertEquals(300f,s.cardWidthDp,.001f)
        assertEquals(128f,s.cardHeightDp,.001f)
    }
}
