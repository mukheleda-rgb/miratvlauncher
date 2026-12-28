package com.mokhalad.miratvlauncher

import com.mokhalad.miratvlauncher.data.*
import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.ui.scrollingHomeSections
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class Dashboard16Test {
    @Test fun newProvidersDoNotNeedAccountsAndOldSettingsMigrate() {
        assertEquals(listOf(WallpaperSource.BING, WallpaperSource.PICSUM), WallpaperSource.direct)
        assertTrue(WallpaperSource.direct.all{it.supportsAutomatic()})
        assertFalse(WallpaperSource.PEXELS.supportsAutomatic())
        assertFalse(WallpaperSource.PIXABAY.supportsAutomatic())
        assertFalse(WallpaperSource.GOOGLE_PHOTOS.supportsAutomatic())
        val migrated=MiraSettings(onlineWallpaperSource=WallpaperSource.PIXABAY,onlineWallpaperIntervalMinutes=15).sanitized()
        assertEquals(WallpaperSource.BING,migrated.onlineWallpaperSource)
        assertEquals(15,migrated.onlineWallpaperIntervalMinutes)
        assertTrue(openLicense("CC BY-SA 4.0"))
        assertFalse(openLicense("CC BY-NC 4.0"))
        assertFalse(openLicense("All rights reserved"))
    }
    @Test fun timerMeasuresFromLastSuccessfulDownload() {
        assertEquals(0L,wallpaperDelayMs(5,0,900000))
        assertEquals(240000L,wallpaperDelayMs(5,100000,160000))
        assertEquals(0L,wallpaperDelayMs(5,100000,900000))
        assertEquals(Long.MAX_VALUE,wallpaperDelayMs(0,100000,900000))
        assertEquals(60000L,wallpaperDelayMs(1,200000,100000))
    }
    @Test fun currentSeasonSnapshotsContainAllTeamsAndSyntheticIdsPersist() {
        val date=LocalDate.of(2026,12,20)
        for(league in openLeagues) {
            val teams=rosterFromMatches(league,cachedOpenRoster(league,date),emptyList())
            assertEquals(league.name,league.count,teams.size)
            assertEquals(12,MiraSettings(favoriteTeams=teams.take(12)).sanitized().favoriteTeams.size)
        }
        val league=openLeagues.first()
        val teams=rosterFromMatches(league,cachedOpenRoster(league,date),listOf(FavoriteTeam("1","Arsenal",badge="https://example.org/arsenal.png")))
        assertEquals("https://example.org/arsenal.png",teams.first{it.name=="Arsenal FC"}.badge)
        assertTrue(sameFavoriteTeam(teams.first{it.name=="Arsenal FC"},FavoriteTeam("1","Arsenal","4328","English Premier League")))
        assertTrue(cachedOpenRoster(league,date.plusYears(1)).isEmpty())
    }
    @Test fun fallbackFixtureUsesLeagueTimezoneAndSelectedClub() {
        val league=openLeagues.first()
        val day=LocalDate.of(2026,12,20)
        val team=FavoriteTeam(openTeamId(league.code,"Arsenal FC"),"Arsenal FC","of:en.1",league.name)
        val result=OpenFootball.todaysFixtures(league,listOf(OpenMatch(day,"20:00","Arsenal FC","Chelsea FC",""),OpenMatch(day,"12:00","Coventry City FC","Leeds United FC","")),listOf(team),day,ZoneId.of("Asia/Baghdad"))
        assertEquals(1,result.size);assertEquals("23:00",result.first().time)
    }
    @Test fun favoritesNeverBelongToScrollingSections() {
        val s=MiraSettings(homeSectionOrder=listOf("recent","apps","favorites","folders","inputs"),hiddenHomeSections=setOf("folders"))
        assertEquals(listOf("recent","apps"),scrollingHomeSections(s))
    }
    @Test fun additionalKeylessSourceParsersEnforceLandscapeAndOpenLicenses() {
        val picsumJson = org.json.JSONObject("""{"items":[{"id":"10","author":"Paul Jarvis","width":2500,"height":1667,"url":"https://unsplash.com/photos/6J--NXulQCs"},{"id":"11","author":"Portrait","width":800,"height":1200,"url":"https://unsplash.com/photos/bad"}]}""")
        val picsum = picsumCandidates(picsumJson)
        assertEquals(1, picsum.size)
        assertEquals("https://picsum.photos/id/10/1920/1080", picsum.first().url)

        val clevelandJson = org.json.JSONObject("""{"data":[{"id":1,"title":"Mountain View","share_license_status":"CC0","creators":[{"description":"Artist"}],"images":{"print":{"url":"https://openaccess-cdn.clevelandart.org/1/1_print.jpg","width":"2400","height":"1600"}}},{"id":2,"title":"Restricted","share_license_status":"Copyright","images":{"print":{"url":"https://openaccess-cdn.clevelandart.org/2/2_print.jpg","width":"2400","height":"1600"}}}]}""")
        val cleveland = clevelandCandidates(clevelandJson)
        assertEquals(1, cleveland.size)
        assertTrue(cleveland.first().title.startsWith("Mountain View"))

        val locJson = org.json.JSONObject("""{"results":[{"title":"Grand Canyon","rights_advisory":"No known restrictions on publication.","contributor":["Ansel"],"url":"https://www.loc.gov/item/1/","image_url":["https://tile.loc.gov/storage-services/1.jpg"]},{"title":"Restricted Photo","rights_advisory":"Publication may be restricted.","url":"https://www.loc.gov/item/2/","image_url":["https://tile.loc.gov/storage-services/2.jpg"]}]}""")
        val loc = locCandidates(locJson)
        assertEquals(1, loc.size)
        assertTrue(loc.first().title.startsWith("Grand Canyon"))
    }
}
