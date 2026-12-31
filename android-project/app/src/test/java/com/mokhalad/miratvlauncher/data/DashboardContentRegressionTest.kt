package com.mokhalad.miratvlauncher.data

import com.mokhalad.miratvlauncher.settings.FavoriteTeam
import com.mokhalad.miratvlauncher.settings.NewsSource
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class DashboardContentRegressionTest {
    private val today = LocalDate.parse("2026-12-29")
    private val zone = ZoneId.of("Asia/Baghdad")
    private val arsenal = FavoriteTeam("133604", "Arsenal", "4328", "English Premier League")

    @Test
    fun rssSourcesHaveUniqueHttpsEndpointsAndLabels() {
        val sources = NewsSource.entries
        assertTrue(sources.size >= 8)
        assertEquals(sources.size, sources.map { it.rssAddress() }.distinct().size)
        assertTrue(sources.all { it.rssAddress().startsWith("https://") && it.label(true).isNotBlank() })
        assertEquals("https://feeds.bbci.co.uk/arabic/rss.xml", NewsSource.BBC_ARABIC.rssAddress())
        assertEquals("https://feeds.bbci.co.uk/news/world/rss.xml", NewsSource.BBC_ENGLISH.rssAddress())
        assertEquals("أخبار", rssHeadline(" أخبار ", "https://example.com/1")?.title)
        assertNull(rssHeadline("خبر", "javascript:alert(1)"))
        assertNull(rssHeadline("خبر", "https://someone@example.com/1"))
    }

    @Test
    fun nextEventsIncludeFavoriteTeamAndUseLocalDate() {
        val row = JSONObject()
            .put("idEvent", "12345")
            .put("idHomeTeam", "133604")
            .put("idAwayTeam", "123")
            .put("strHomeTeam", "Arsenal")
            .put("strAwayTeam", "Fulham")
            .put("strTimestamp", "2026-12-29T22:30:00")
            .put("strLeague", "English Premier League")
        val fixtures = sportsFixtures(listOf(row), listOf(arsenal), today, today.plusDays(7), zone)
        assertEquals(1, fixtures.size)
        assertEquals(today.plusDays(1), fixtures.single().date)
        assertEquals("30/12 · 01:30", fixtures.single().displayTime(today))
        assertTrue(sportsFixtures(listOf(row), listOf(arsenal), today, today, zone).isEmpty())
        assertTrue(sportsFixtures(listOf(row), listOf(FavoriteTeam("99", "Other")), today, today.plusDays(7), zone).isEmpty())
    }

    @Test
    fun openFootballSuppliesUpcomingAndMergesSameDayDuplicates() {
        val league = openLeagues.first { it.code == "en.1" }
        val rows = listOf(
            OpenMatch(today.minusDays(1), "19:30", "Arsenal FC", "Fulham FC", "1 – 0"),
            OpenMatch(today.plusDays(1), "19:30", "Arsenal FC", "Fulham FC", ""),
            OpenMatch(today.plusDays(4), "19:30", "Arsenal FC", "Chelsea FC", ""),
            OpenMatch(today.plusDays(8), "19:30", "Arsenal FC", "Liverpool FC", "")
        )
        val matches = OpenFootball.upcomingFixtures(league, rows, listOf(arsenal), today, today.plusDays(7), zone)
        assertEquals(2, matches.size)
        assertTrue(OpenFootball.todaysFixtures(league, rows, listOf(arsenal), today, zone).isEmpty())
        val remote = matches.first().copy(id = "sports", home = "Arsenal", away = "Fulham")
        assertEquals(listOf("sports", matches[1].id), mergeSportsFixtures(listOf(remote) + matches).map { it.id })
    }
}
