package com.mokhalad.miratvlauncher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.Html
import android.util.Xml
import com.mokhalad.miratvlauncher.settings.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID

/** HTTPS only, bounded responses, no authentication/cookies, no precise location. */
internal object PublicHttp {
    fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")
    fun bytes(address: String, maxBytes: Int = 2 * 1024 * 1024): ByteArray {
        var current = URL(address)
        repeat(5) {
            require(current.protocol == "https" && current.userInfo == null) { "HTTPS required" }
            val c = current.openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 9000
                c.readTimeout = 12000
                c.instanceFollowRedirects = false
                c.setRequestProperty("User-Agent", "MIRA-TV-Launcher/1.3 (personal TV dashboard; github.com/mukheleda-rgb/miratvlauncher)")
                c.setRequestProperty("Accept", "*/*")
                val status = c.responseCode
                if (status in 300..399) {
                    current = URL(current, c.getHeaderField("Location") ?: error("Missing redirect"))
                } else {
                    require(status in 200..299) { "HTTP $status" }
                    require(c.contentLengthLong <= maxBytes) { "Response too large" }
                    return c.inputStream.use { input ->
                        val out = ByteArrayOutputStream()
                        val buffer = ByteArray(8192)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            require(out.size() + n <= maxBytes) { "Response too large" }
                            out.write(buffer, 0, n)
                        }
                        out.toByteArray()
                    }
                }
            } finally { c.disconnect() }
        }
        error("Too many redirects")
    }
    fun json(address: String) = JSONObject(bytes(address).toString(Charsets.UTF_8))
}

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
private fun JSONObject.clean(key: String): String = optString(key).takeUnless { it == "null" }.orEmpty()
private fun cleanHtml(text: String) = Html.fromHtml(text, Html.FROM_HTML_MODE_LEGACY).toString().trim().take(240)
private data class WallpaperCandidate(val url: String, val title: String, val creator: String, val license: String, val page: String)

class OnlineWallpaperRepository(private val context: Context) {
    private val folder = File(context.filesDir, "online-wallpapers")
    fun file(asset: OnlineWallpaper?): File? {
        val name = asset?.fileName ?: return null
        if (!name.matches(Regex("wall_[0-9a-f-]+\\.jpg"))) return null
        return File(folder, name).takeIf { it.isFile && it.length() > 0 }
    }
    suspend fun next(source: WallpaperSource, excludedTitle: String?): OnlineWallpaper = withContext(Dispatchers.IO) {
        val candidates = when (source) {
            WallpaperSource.COMMONS -> commons()
            WallpaperSource.OPENVERSE -> openverse()
            WallpaperSource.NASA_EPIC -> nasaEpic()
        }.filter { it.title != excludedTitle }.shuffled()
        require(candidates.isNotEmpty()) { "No new licensed images found" }
        var last: Exception? = null
        for (candidate in candidates.take(5)) {
            try {
                val raw = PublicHttp.bytes(candidate.url, 12 * 1024 * 1024)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(raw, 0, raw.size, bounds)
                require(bounds.outWidth > 0 && bounds.outHeight > 0)
                var sample = 1
                while (bounds.outWidth / sample > 2400 || bounds.outHeight / sample > 1600) sample *= 2
                val bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.size, BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: error("Invalid image")
                try {
                    folder.mkdirs()
                    val name = "wall_${UUID.randomUUID()}.jpg"
                    val dest = File(folder, name)
                    val temp = File(folder, "$name.tmp")
                    try {
                        temp.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
                        check(temp.renameTo(dest))
                    } finally { temp.delete() }
                    return@withContext OnlineWallpaper(name, candidate.title, candidate.creator, candidate.license, candidate.page, source, System.currentTimeMillis())
                } finally { bitmap.recycle() }
            } catch (e: Exception) { last = e }
        }
        throw last ?: IllegalStateException("No usable image")
    }
    fun cleanUnreferenced(keep: Set<String>) {
        // Called after settings have been committed; never remove explicitly saved images.
        folder.listFiles()?.filter { it.name.startsWith("wall_") && it.name !in keep && System.currentTimeMillis() - it.lastModified() > 60_000 }?.forEach { it.delete() }
    }
    private fun commons(): List<WallpaperCandidate> {
        // This real featured-landscape category is curated; unlike text search, it
        // does not rely on the filetype search syntax or relevance ranking.
        val category = "Category:Featured pictures of landscapes"
        val url = "https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=categorymembers&gcmtitle=${PublicHttp.enc(category)}&gcmtype=file&gcmlimit=30&prop=imageinfo&iiprop=url%7Csize%7Cmime%7Cextmetadata&iiextmetadatafilter=LicenseShortName%7CArtist&iiurlwidth=1920"
        val pages = PublicHttp.json(url).optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        return pages.keys().asSequence().mapNotNull { key ->
            val page = pages.optJSONObject(key) ?: return@mapNotNull null
            val info = page.optJSONArray("imageinfo")?.optJSONObject(0) ?: return@mapNotNull null
            val meta = info.optJSONObject("extmetadata") ?: return@mapNotNull null
            val license = meta.optJSONObject("LicenseShortName")?.clean("value").orEmpty()
            val creator = cleanHtml(meta.optJSONObject("Artist")?.clean("value").orEmpty())
            val allowed = license.startsWith("CC BY") && !license.contains("NC") && !license.contains("ND") ||
                license.startsWith("CC0") || license.contains("Public domain", true)
            val w = info.optInt("width"); val h = info.optInt("height")
            val thumb = info.clean("thumburl")
            if (!allowed || w < 1000 || h <= 0 || w.toFloat()/h < 1.2f ||
                !thumb.startsWith("https://upload.wikimedia.org/") || info.clean("mime") !in listOf("image/jpeg", "image/png", "image/webp")) return@mapNotNull null
            WallpaperCandidate(thumb, page.clean("title").removePrefix("File:").take(180), creator, license, info.clean("descriptionurl"))
        }.toList()
    }
    private fun nasaEpic(): List<WallpaperCandidate> {
        val raw = PublicHttp.bytes("https://epic.gsfc.nasa.gov/api/natural")
        return JSONArray(raw.toString(Charsets.UTF_8)).objects().mapNotNull { row ->
            val image = row.clean("image")
            val timestamp = row.clean("date")
            val day = timestamp.take(10)
            if (!image.matches(Regex("epic_[A-Za-z0-9_]+")) || !day.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}"))) return@mapNotNull null
            val path = day.replace('-', '/')
            WallpaperCandidate("https://epic.gsfc.nasa.gov/archive/natural/$path/jpg/$image.jpg",
                "Earth · ${timestamp.take(16)}", "NASA DSCOVR EPIC", "NASA media usage guidelines", "https://epic.gsfc.nasa.gov/")
        }
    }
    private fun openverse(): List<WallpaperCandidate> {
        val topic = listOf("landscape", "mountains", "desert", "forest", "ocean", "night sky").random()
        val url = "https://api.openverse.org/v1/images/?q=${PublicHttp.enc(topic)}&license=by,by-sa,cc0,pdm&aspect_ratio=wide&size=large&page_size=30"
        return PublicHttp.json(url).optJSONArray("results").objects().mapNotNull { row ->
            val id = row.clean("id")
            val license = row.clean("license").lowercase()
            if (!id.matches(Regex("[0-9a-fA-F-]{36}")) || license !in setOf("by","by-sa","cc0","pdm")) return@mapNotNull null
            // Openverse's image proxy provides a bounded thumbnail rather than arbitrary source URL.
            val thumb = row.clean("thumbnail").takeIf { it.startsWith("https://api.openverse.org/") }
                ?: "https://api.openverse.org/v1/images/$id/thumb/"
            WallpaperCandidate(thumb, row.clean("title").ifBlank { "Openverse image" }.take(180),
                row.clean("creator").take(180), "CC ${license.uppercase()} ${row.clean("license_version")}".trim(),
                row.clean("foreign_landing_url"))
        }
    }
}

data class Fixture(val id: String, val home: String, val away: String, val time: String, val league: String, val score: String)
data class PrayerTime(val key: String, val time: String)
data class NewsHeadline(val title: String, val link: String)
data class WeatherSnapshot(val temperature: String, val descriptionCode: Int, val city: String)

object DashboardFeeds {
    private const val sports = "https://www.thesportsdb.com/api/v1/json/123"
    suspend fun searchTeams(query: String): List<FavoriteTeam> = withContext(Dispatchers.IO) {
        if (query.trim().length < 2) return@withContext emptyList()
        PublicHttp.json("$sports/searchteams.php?t=${PublicHttp.enc(query.trim())}").optJSONArray("teams").objects()
            .filter { it.clean("strSport").equals("Soccer", true) }.take(25)
            .map { FavoriteTeam(it.clean("idTeam"), it.clean("strTeam"), it.clean("idLeague"), it.clean("strLeague")) }
            .filter { it.id.isNotBlank() && it.name.isNotBlank() }
    }
    suspend fun matches(teams: List<FavoriteTeam>, today: LocalDate): List<Fixture> = withContext(Dispatchers.IO) {
        if (teams.isEmpty()) return@withContext emptyList()
        val rows = mutableListOf<JSONObject>()
        val leagueIds = teams.map { it.leagueId }.filter { it.matches(Regex("[0-9]+")) }.distinct().take(12)
        // The free API is limited. Query each selected league instead of a global truncated list.
        val queries = if (leagueIds.isEmpty()) listOf("&s=Soccer") else leagueIds.map { "&l=$it" }
        for (q in queries) rows += PublicHttp.json("$sports/eventsday.php?d=$today$q").optJSONArray("events").objects()
        val selected = teams.map { it.id }.toSet()
        rows.filter { it.clean("idHomeTeam") in selected || it.clean("idAwayTeam") in selected }
            .distinctBy { it.clean("idEvent") }
            .map { row ->
                val raw = row.clean("strTimestamp")
                val time = runCatching {
                    java.time.LocalDateTime.parse(raw.removeSuffix("Z")).atZone(ZoneId.of("UTC")).withZoneSameInstant(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
                }.getOrElse { row.clean("strTime").take(5).let { if (it.isNotBlank()) "$it UTC" else "—" } }
                val h = row.clean("intHomeScore"); val a = row.clean("intAwayScore")
                Fixture(row.clean("idEvent"), row.clean("strHomeTeam"), row.clean("strAwayTeam"), time, row.clean("strLeague"),
                    if (h.isNotBlank() && a.isNotBlank()) "$h – $a" else "")
            }.sortedBy { it.time }
    }
    suspend fun prayer(city: String, country: String, method: Int, school: Int, today: LocalDate): List<PrayerTime> = withContext(Dispatchers.IO) {
        val date = today.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
        val url = "https://api.aladhan.com/v1/timingsByCity/$date?city=${PublicHttp.enc(city)}&country=${PublicHttp.enc(country)}&method=$method&school=$school"
        val times = PublicHttp.json(url).getJSONObject("data").getJSONObject("timings")
        listOf("Fajr","Sunrise","Dhuhr","Asr","Maghrib","Isha").map { PrayerTime(it, times.getString(it).take(5)) }
    }
    suspend fun news(source: NewsSource): List<NewsHeadline> = withContext(Dispatchers.IO) {
        val address = when (source) {
            NewsSource.BBC_ARABIC -> "https://feeds.bbci.co.uk/arabic/rss.xml"
            NewsSource.BBC_ENGLISH -> "https://feeds.bbci.co.uk/news/world/rss.xml"
        }
        val raw = PublicHttp.bytes(address)
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setInput(raw.inputStream(), "UTF-8")
        val result = mutableListOf<NewsHeadline>()
        var inItem = false; var title = ""; var link = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && result.size < 12) {
            if (event == XmlPullParser.START_TAG) when (parser.name) {
                "item" -> { inItem = true; title = ""; link = "" }
                "title" -> if (inItem) title = parser.nextText().take(250)
                "link" -> if (inItem) link = parser.nextText()
            }
            if (event == XmlPullParser.END_TAG && parser.name == "item") {
                if (title.isNotBlank() && link.startsWith("https://")) result += NewsHeadline(title, link)
                inItem = false
            }
            event = parser.next()
        }
        result
    }
    suspend fun weather(city: String, country: String): WeatherSnapshot = withContext(Dispatchers.IO) {
        val geo = PublicHttp.json("https://geocoding-api.open-meteo.com/v1/search?name=${PublicHttp.enc(city)}&count=15&language=en&format=json")
            .optJSONArray("results").objects()
        val place = geo.firstOrNull { it.clean("country").equals(country,true) || it.clean("country_code").equals(country,true) }
            ?: error("City not found in selected country")
        val lat = place.getDouble("latitude"); val lon = place.getDouble("longitude")
        val data = PublicHttp.json("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto").getJSONObject("current")
        WeatherSnapshot("${data.getDouble("temperature_2m")}°C", data.getInt("weather_code"), place.clean("name"))
    }
}
