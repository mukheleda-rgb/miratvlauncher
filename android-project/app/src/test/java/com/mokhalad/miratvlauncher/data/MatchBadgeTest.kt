package com.mokhalad.miratvlauncher.data

import com.mokhalad.miratvlauncher.settings.FavoriteTeam
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class MatchBadgeTest {
    private val date = LocalDate.of(2026, 12, 31)
    private val favorite = FavoriteTeam("123", "Arsenal", badge = "https://example.org/arsenal.png")
    private val fixture = Fixture("one", "Arsenal FC", "Rival", "18:00", "League", "", date = date)

    @Test fun selectedLogoFillsMissingBadgeWithoutInventingOpponentLogo() {
        val row = withFavoriteBadges(listOf(fixture), listOf(favorite)).single()
        assertEquals(favorite.badge, row.homeBadge)
        assertEquals("", row.awayBadge)
    }

    @Test fun duplicateSourcesPreserveActualBadges() {
        val badge = "https://example.org/rival.png"
        val row = mergeSportsFixtures(listOf(fixture, fixture.copy(id = "two", awayBadge = badge))).single()
        assertEquals(badge, row.awayBadge)
        assertEquals(fixture.id, row.id)
    }
}
