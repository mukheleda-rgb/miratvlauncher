package com.mokhalad.miratvlauncher
import com.mokhalad.miratvlauncher.data.*
import com.mokhalad.miratvlauncher.settings.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class Dashboard14Test {
    @Test fun legacySourcesMigrateWithoutLosingSettings(){
        val s=MiraSettings(onlineWallpaperSource=WallpaperSource.COMMONS,visibleWidgets=setOf(HomeWidget.WEATHER,HomeWidget.NEWS),showWeatherCard=false,gridColumns=6).sanitized()
        assertEquals(WallpaperSource.BING,s.onlineWallpaperSource)
        assertTrue(s.showWeatherCard)
        assertFalse(HomeWidget.WEATHER in s.visibleWidgets)
        assertEquals(6,s.gridColumns)
        assertEquals(listOf(WallpaperSource.BING, WallpaperSource.PICSUM), WallpaperSource.available)
    }
    @Test fun prayerCountdownCrossesMidnightAndIgnoresSunrise(){
        val start=ZonedDateTime.parse("2026-12-20T18:00:00+03:00")
        val list=listOf(ScheduledPrayer("Isha",start),ScheduledPrayer("Fajr",start.plusHours(11)),ScheduledPrayer("Sunrise",start.plusHours(12)))
        val countdown=prayerCountdown(list,start.plusHours(5))!!
        assertEquals("Fajr",countdown.next.key)
        assertEquals(6*3600L,countdown.seconds)
        assertEquals(5f/11f,countdown.progress,.001f)
    }
    @Test fun opacityRangeAllowsTransparentBackground(){
        val s=MiraSettings(cardOpacity=-4f,buttonOpacity=3f).sanitized()
        assertEquals(0f,s.cardOpacity,.001f)
        assertEquals(1f,s.buttonOpacity,.001f)
    }
}
