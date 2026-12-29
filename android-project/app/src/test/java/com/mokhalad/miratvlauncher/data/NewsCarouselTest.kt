package com.mokhalad.miratvlauncher.data

import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.NewsDisplayMode
import com.mokhalad.miratvlauncher.settings.NewsSource
import com.mokhalad.miratvlauncher.settings.effectiveNewsSources
import com.mokhalad.miratvlauncher.settings.sanitized
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class NewsCarouselTest {
    @Test fun oldSourceIsKeptAndNewCategoriesAreAvailable() {
        val old = Json { ignoreUnknownKeys = true }.decodeFromString<MiraSettings>(
            """{"newsSource":"DW_ARABIC","languageCode":"ar"}"""
        )
        assertTrue(NewsSource.DW_ARABIC in old.effectiveNewsSources())
        assertTrue(NewsSource.FRANCE24_SPORT_ARABIC in old.effectiveNewsSources())
        assertTrue(NewsSource.FRANCE24_ECONOMY_ARABIC in old.effectiveNewsSources())
        val selected = setOf(NewsSource.BBC_BUSINESS_ENGLISH, NewsSource.FRANCE24_SPORT_ARABIC)
        val changed = old.copy(newsSources = selected, newsDisplayMode = NewsDisplayMode.TICKER,
            newsRotationSeconds = 15)
        val json = Json { encodeDefaults = true }
        val restored = json.decodeFromString<MiraSettings>(json.encodeToString(changed)).sanitized()
        assertEquals(selected, restored.effectiveNewsSources())
        assertEquals(NewsDisplayMode.TICKER, restored.newsDisplayMode)
        assertEquals(15, restored.newsRotationSeconds)
        assertEquals(5, changed.copy(newsRotationSeconds = 0).sanitized().newsRotationSeconds)
        assertEquals(60, changed.copy(newsRotationSeconds = 500).sanitized().newsRotationSeconds)
    }

    @Test fun rotateAcrossSourcesAndDeduplicate() {
        fun item(title: String, id: Int, source: NewsSource) =
            NewsHeadline(title, "https://example.org/$id", source)
        val a = item("headline A", 1, NewsSource.BBC_ARABIC)
        val b = item("headline B", 2, NewsSource.FRANCE24_SPORT_ARABIC)
        val c = item("headline C", 3, NewsSource.BBC_BUSINESS_ENGLISH)
        val d = item("headline D", 4, NewsSource.BBC_ARABIC)
        val result = mergeNewsFeeds(listOf(listOf(a, d), listOf(b, a), listOf(c)))
        assertEquals(listOf(a, b, c, d), result)
        assertEquals(listOf(0, 1, 2, 3, 0), generateSequence(0) { newsIndex(it, result.size) }.take(5).toList())
        assertEquals(3, newsIndex(0, 4, -1))
        assertEquals(0, newsIndex(0, 0))
        assertEquals(0, newsIndex(0, 1))
        assertEquals(listOf(a), mergeNewsFeeds(listOf(listOf(a), listOf(a.copy(link = "https://elsewhere.test/1")))))
        assertEquals(listOf(b), mergeNewsFeeds(listOf(emptyList(), listOf(b))))
    }

    @Test fun explicitSectionAndMetadataDetermineCategory() {
        val url = "https://example.org/story"
        assertEquals(NewsCategory.SPORT, rssHeadline("خبر جديد", url, NewsSource.FRANCE24_SPORT_ARABIC)?.category)
        assertEquals(NewsCategory.ECONOMY, rssHeadline("New headline", url, NewsSource.BBC_BUSINESS_ENGLISH)?.category)
        assertEquals(NewsCategory.ECONOMY, rssHeadline("ارتفاع أسعار النفط", url)?.category)
        assertEquals(NewsCategory.HEALTH, rssHeadline("New study", url, NewsSource.DW_ENGLISH, "Health")?.category)
        assertEquals(NewsCategory.TECHNOLOGY, rssHeadline("New AI", url, NewsSource.BBC_TECH_ENGLISH)?.category)
        assertEquals(NewsCategory.CULTURE, rssHeadline("خبر جديد", url, NewsSource.FRANCE24_CULTURE_ARABIC)?.category)
        assertEquals(NewsCategory.WORLD, rssHeadline("خبر جديد", url, NewsSource.BBC_ENGLISH)?.category)
        assertNull(rssHeadline("Unsafe", "http://example.org/news", NewsSource.BBC_ARABIC))
    }
}
