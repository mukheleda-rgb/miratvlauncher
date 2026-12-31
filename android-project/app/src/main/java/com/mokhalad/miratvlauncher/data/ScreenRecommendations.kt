package com.mokhalad.miratvlauncher.data

import android.content.Context
import android.text.Html
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlin.random.Random

internal const val PICK_ROTATION_MS = 120_000L
internal const val PICK_REFRESH_MS = 7_200_000L
internal const val PICK_LIMIT = 7

@Serializable
internal data class ScreenPick(
    val id: String, val title: String, val group: String, val type: String,
    val poster: String = "", val date: String = "", val rating: String = "",
    val genre: String = "", val description: String = "", val sourcePage: String,
    val officialSite: String = "", val source: String,
    val imageCredit: String = "", val imageSource: String = "", val freeHint: Boolean = false
)

@Serializable
internal data class ScreenPickBatch(val fetchedAt: Long, val picks: List<ScreenPick>, val mode: String)

internal fun currentPickIndex(now: Long, fetchedAt: Long, count: Int): Int =
    if (count <= 0) 0 else (((now - fetchedAt).coerceAtLeast(0L) / PICK_ROTATION_MS) % count).toInt()

/** Select across Arabic, international and Korean groups, favoring new IDs each refresh. */
internal fun chooseScreenPicks(candidates: List<ScreenPick>, previous: Set<String>, seed: Long): List<ScreenPick> {
    val unique = candidates.distinctBy { it.id }
    val groups = listOf("ar", "international", "ko").map { group ->
        unique.filter { it.group == group }.shuffled(Random(seed xor group.hashCode().toLong()))
            .sortedWith(compareBy<ScreenPick> { it.id in previous }.thenBy { !it.freeHint }).toMutableList()
    }
    val result = mutableListOf<ScreenPick>()
    while (result.size < PICK_LIMIT && groups.any { it.isNotEmpty() }) {
        for (group in groups) {
            if (group.isNotEmpty() && result.size < PICK_LIMIT) result += group.removeAt(0)
        }
    }
    return result
}

internal data class WatchOptions(val free: List<String>, val paid: List<String>, val url: String)

internal object ScreenRecommendationRepository {
    private val lock = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    private val lastAttempts = mutableMapOf<String, Long>()

    fun tmdbToken(context: Context): String = runCatching {
        File(context.noBackupFilesDir, "tmdb_read_token").readText().trim()
    }.getOrDefault("").takeIf { it.matches(Regex("[A-Za-z0-9_.-]{16,1200}")) }.orEmpty()

    suspend fun load(context: Context, token: String, arabic: Boolean): ScreenPickBatch? = lock.withLock {
        withContext(Dispatchers.IO) {
            val mode = if (token.isBlank()) "tvmaze" else "tmdb-${if (arabic) "ar" else "en"}"
            val file = File(context.cacheDir, "screen-picks.json")
            val cached = runCatching { json.decodeFromString<ScreenPickBatch>(file.readText()) }.getOrNull()
            val now = System.currentTimeMillis()
            if (cached != null && cached.mode == mode && now - cached.fetchedAt in 0 until PICK_REFRESH_MS)
                return@withContext cached
            if (now - (lastAttempts[mode] ?: 0L) in 0 until 300_000L)
                return@withContext cached?.takeIf { it.mode == mode }
            lastAttempts[mode] = now
            val candidates = coroutineScope {
                listOf("ar", "international", "ko").map { group ->
                    async {
                        val found = mutableListOf<ScreenPick>()
                        if (token.isNotBlank()) {
                            for (kind in listOf("movie", "tv")) {
                                try {
                                    found += tmdbDiscover(token, group, kind, arabic, freeOnly = true)
                                    if (found.count { it.type == kind } < 4)
                                        found += tmdbDiscover(token, group, kind, arabic)
                                } catch (e: CancellationException) { throw e }
                                catch (e: Exception) { Log.w("MiraPicks", "TMDB source unavailable") }
                            }
                        }
                        // Wikimedia metadata and verified Commons imagery add films without a key.
                        if (found.none { it.type == "movie" } || found.size < 3) {
                            try { found += wikidata(group, arabic) }
                            catch (e: CancellationException) { throw e }
                            catch (e: Exception) { Log.w("MiraPicks", "Wikidata source unavailable") }
                        }
                        // TVmaze provides free series metadata without a key.
                        if (found.none { it.type == "tv" } || found.size < 4) {
                            try { found += tvmaze(group) }
                            catch (e: CancellationException) { throw e }
                            catch (e: Exception) { Log.w("MiraPicks", "TVmaze source unavailable") }
                        }
                        found
                    }
                }.awaitAll().flatten()
            }
            val picks = chooseScreenPicks(candidates, cached?.picks?.map { it.id }?.toSet().orEmpty(),
                now / PICK_REFRESH_MS)
            if (picks.isEmpty()) return@withContext cached?.takeIf { it.mode == mode }
            val batch = ScreenPickBatch(System.currentTimeMillis(), picks, mode)
            runCatching {
                val temp = File(context.cacheDir, "screen-picks.tmp")
                temp.writeText(json.encodeToString(batch))
                check(temp.renameTo(file))
            }.onFailure { Log.w("MiraPicks", "Could not cache recommendations") }
            batch
        }
    }

    private fun JSONObject.text(key: String): String =
        optString(key).takeUnless { it == "null" }.orEmpty().trim()

    private fun JSONArray?.items(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    private fun tmdbRequest(token: String, path: String): JSONObject {
        // Token is used only on the fixed official API host, never in URLs or logs.
        val connection = URL("https://api.themoviedb.org/3/$path").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 6500
            connection.readTimeout = 8000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $token")
            connection.setRequestProperty("Accept", "application/json")
            require(connection.responseCode in 200..299)
            val bytes = connection.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    require(out.size() + n <= 2_000_000)
                    out.write(buffer, 0, n)
                }
                out.toByteArray()
            }
            return JSONObject(bytes.toString(Charsets.UTF_8))
        } finally { connection.disconnect() }
    }

    private fun tmdbDiscover(token: String, group: String, kind: String, arabic: Boolean,
        freeOnly: Boolean = false): List<ScreenPick> {
        val lang = if (group == "international") "en" else group
        val dateKey = if (kind == "movie") "primary_release_date" else "first_air_date"
        val now = LocalDate.now()
        val response = tmdbRequest(token, "discover/$kind?with_original_language=$lang" +
            "&include_adult=false&sort_by=popularity.desc&language=${if (arabic) "ar" else "en-US"}" +
            "&$dateKey.gte=${now.minusMonths(8)}&$dateKey.lte=$now&page=1" +
            if (freeOnly) "&watch_region=IQ&with_watch_monetization_types=free%7Cads" else "")
        return response.optJSONArray("results").items().mapNotNull { item ->
            val id = item.optLong("id")
            val title = item.text(if (kind == "movie") "title" else "name").ifBlank {
                item.text(if (kind == "movie") "original_title" else "original_name")
            }
            val poster = item.text("poster_path")
            if (id <= 0 || title.isBlank() || !poster.startsWith("/")) return@mapNotNull null
            ScreenPick("tmdb-$kind-$id", title, group, kind,
                "https://image.tmdb.org/t/p/w342$poster",
                item.text(if (kind == "movie") "release_date" else "first_air_date"),
                item.optDouble("vote_average", 0.0).takeIf { it > 0 }?.let { String.format(java.util.Locale.US, "%.1f", it) }.orEmpty(),
                description = item.text("overview").take(300),
                sourcePage = "https://www.themoviedb.org/$kind/$id", source = "TMDB", freeHint = freeOnly)
        }
    }

    private fun tvmaze(group: String): List<ScreenPick> {
        val countries = when (group) {
            "ar" -> listOf("EG", "SA", "AE", "IQ", "JO", "LB")
                .shuffled(Random(System.currentTimeMillis() / PICK_REFRESH_MS)).take(3)
            "ko" -> listOf("KR")
            else -> listOf("US", "GB")
        }
        val result = mutableListOf<ScreenPick>()
        val date = LocalDate.now()
        for (country in countries) {
            // A single recent date per country keeps requests bounded; if sparse, try yesterday.
            for (day in listOf(date, date.minusDays(1))) {
                val url = "https://api.tvmaze.com/schedule?country=$country&date=$day"
                val array = runCatching { JSONArray(PublicHttp.bytes(url).toString(Charsets.UTF_8)) }.getOrNull()
                for (episode in array.items()) {
                    val show = episode.optJSONObject("show") ?: continue
                    val language = show.text("language")
                    if (group == "ar" && !language.equals("Arabic", true)) continue
                    if (group == "ko" && !language.equals("Korean", true)) continue
                    if (group == "international" && language.lowercase() in setOf("arabic", "korean")) continue
                    val id = show.optLong("id")
                    val title = show.text("name")
                    val poster = show.optJSONObject("image")?.text("medium").orEmpty()
                    val type = show.text("type")
                    if (id <= 0 || title.isBlank() || !poster.startsWith("https://") ||
                        type !in setOf("Scripted", "Animation")) continue
                    val genre = show.optJSONArray("genres")?.let { g ->
                        (0 until g.length()).map { g.optString(it) }.take(2).joinToString(" · ")
                    }.orEmpty()
                    result += ScreenPick("tvmaze-$id", title, group, "tv", poster,
                        show.text("premiered"), show.optJSONObject("rating")?.text("average").orEmpty(), genre,
                        Html.fromHtml(show.text("summary"), Html.FROM_HTML_MODE_LEGACY).toString().trim().take(300),
                        show.text("url").takeIf { it.startsWith("https://www.tvmaze.com/") }
                            ?: "https://www.tvmaze.com/shows/$id",
                        show.text("officialSite").takeIf { it.startsWith("https://") }.orEmpty(), "TVmaze")
                }
                if (result.distinctBy { it.id }.size >= 6) break
            }
            if (result.distinctBy { it.id }.size >= 6) break
        }
        return result.distinctBy { it.id }
    }

    private fun wikidata(group: String, arabic: Boolean): List<ScreenPick> {
        val language = when (group) { "ar" -> "Q13955"; "ko" -> "Q9176"; else -> "Q1860" }
        val date = LocalDate.now().minusMonths(18)
        val query = """
            SELECT DISTINCT ?work ?workLabel ?workDescription ?kind ?date ?image WHERE {
              VALUES ?kind { wd:Q11424 wd:Q5398426 }
              ?work wdt:P31 ?kind; wdt:P364 wd:$language; wdt:P18 ?image; wdt:P577 ?date.
              FILTER(?date >= "${date}T00:00:00Z"^^xsd:dateTime && ?date <= NOW())
              SERVICE wikibase:label { bd:serviceParam wikibase:language "${if (arabic) "ar,en" else "en,ar"}". }
            } ORDER BY DESC(?date) LIMIT 40
        """.trimIndent()
        val response = PublicHttp.json("https://query.wikidata.org/sparql?format=json&query=${PublicHttp.enc(query)}")
        val rows = response.optJSONObject("results")?.optJSONArray("bindings").items()
        fun value(row: JSONObject, key: String) = row.optJSONObject(key)?.text("value").orEmpty()
        val records = rows.distinctBy { value(it, "work") }.take(10)
        fun fileName(row: JSONObject): String = android.net.Uri.decode(value(row, "image").substringAfterLast('/'))
        val names = records.map { "File:" + fileName(it) }.filter { it.length < 250 && !it.contains('|') }
        if (names.isEmpty()) return emptyList()
        val commons = PublicHttp.json("https://commons.wikimedia.org/w/api.php?action=query&format=json&prop=imageinfo" +
            "&iiprop=url%7Cextmetadata&iiurlwidth=400&titles=${PublicHttp.enc(names.joinToString("|"))}")
        val pages = commons.optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        val infoByTitle = pages.keys().asSequence().mapNotNull { key ->
            val page = pages.optJSONObject(key) ?: return@mapNotNull null
            val info = page.optJSONArray("imageinfo").items().firstOrNull() ?: return@mapNotNull null
            page.text("title").replace('_', ' ') to info
        }.toMap()
        return records.mapNotNull { row ->
            val id = value(row, "work").substringAfterLast('/')
            val title = value(row, "workLabel")
            val image = infoByTitle["File:" + fileName(row).replace('_', ' ')] ?: return@mapNotNull null
            val meta = image.optJSONObject("extmetadata") ?: return@mapNotNull null
            fun field(name: String) = meta.optJSONObject(name)?.text("value").orEmpty()
            val license = field("LicenseShortName")
            val artist = Html.fromHtml(field("Artist"), Html.FROM_HTML_MODE_LEGACY).toString().trim().take(100)
            val open = license.startsWith("CC BY", true) && !license.contains("NC", true) &&
                !license.contains("ND", true) || license.startsWith("CC0", true) || license.contains("public domain", true)
            val poster = image.text("thumburl").ifBlank { image.text("url") }
            if (!open || !poster.startsWith("https://upload.wikimedia.org/") ||
                (license.startsWith("CC BY", true) && artist.isBlank()) ||
                !id.matches(Regex("Q[0-9]+")) || title.isBlank() || title == id) return@mapNotNull null
            ScreenPick("wikidata-$id", title, group,
                if (value(row, "kind").endsWith("Q11424")) "movie" else "tv", poster,
                value(row, "date").take(10), description = value(row, "workDescription").take(300),
                sourcePage = "https://www.wikidata.org/wiki/$id", source = "Wikidata",
                imageCredit = listOf(artist, license).filter { it.isNotBlank() }.joinToString(" · "),
                imageSource = image.text("descriptionurl").takeIf { it.startsWith("https://commons.wikimedia.org/") }.orEmpty())
        }
    }

    /** Availability is region-specific. Prefer legal free/ad-supported services before paid. */
    suspend fun watchOptions(pick: ScreenPick, token: String): WatchOptions? = withContext(Dispatchers.IO) {
        if (pick.source != "TMDB" || token.isBlank()) return@withContext null
        val id = pick.id.substringAfterLast('-').toLongOrNull() ?: return@withContext null
        if (pick.type !in setOf("movie", "tv")) return@withContext null
        try {
            val region = tmdbRequest(token, "${pick.type}/$id/watch/providers")
                .optJSONObject("results")?.optJSONObject("IQ") ?: return@withContext null
            fun names(key: String) = region.optJSONArray(key).items().map { it.text("provider_name") }.filter { it.isNotBlank() }
            WatchOptions((names("free") + names("ads")).distinct(),
                (names("flatrate") + names("rent") + names("buy")).distinct(),
                region.text("link").takeIf { it.startsWith("https://www.themoviedb.org/") } ?: pick.sourcePage)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Log.w("MiraPicks", "Watch availability unavailable"); null }
    }
}
