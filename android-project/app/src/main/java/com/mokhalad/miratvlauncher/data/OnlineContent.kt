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
    fun bytes(address: String, maxBytes: Int = 2 * 1024 * 1024, authorization: String? = null): ByteArray {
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
                if (authorization != null && current.host == "api.pexels.com") c.setRequestProperty("Authorization", authorization)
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
    private fun credentialFile(source: WallpaperSource) = File(context.noBackupFilesDir,"wallpaper_key_${source.name}")
    fun apiKey(source: WallpaperSource):String = runCatching{credentialFile(source).readText()}.getOrDefault("")
    fun setApiKey(source: WallpaperSource,key:String) {
        val value=key.trim()
        if(value!=apiKey(source)){
            credentialFile(source).writeText(value)
            File(context.cacheDir,"wallpaper_${source.name}.json").delete()
        }
    }
    suspend fun importImage(uri: Uri, source: WallpaperSource): OnlineWallpaper = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
            val out=ByteArrayOutputStream(); val buffer=ByteArray(8192)
            while(true) { val n=input.read(buffer); if(n<0)break; require(out.size()+n<=24*1024*1024); out.write(buffer,0,n) }
            out.toByteArray()
        } ?: error("Image not available")
        storeImage(raw, WallpaperCandidate("", "Imported photo", "", "User-selected image", source.website()), source)
    }
    private fun storeImage(raw: ByteArray, candidate: WallpaperCandidate, source: WallpaperSource): OnlineWallpaper {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(raw,0,raw.size,bounds)
        require(bounds.outWidth>0 && bounds.outHeight>0)
        var sample=1
        while(bounds.outWidth/sample>2400 || bounds.outHeight/sample>1600)sample*=2
        val bitmap=BitmapFactory.decodeByteArray(raw,0,raw.size,BitmapFactory.Options().apply{inSampleSize=sample}) ?: error("Invalid image")
        try {
            folder.mkdirs()
            val name="wall_${UUID.randomUUID()}.jpg"; val dest=File(folder,name); val temp=File(folder,"$name.tmp")
            try { temp.outputStream().use{check(bitmap.compress(Bitmap.CompressFormat.JPEG,88,it))}; check(temp.renameTo(dest)) }
            finally{temp.delete()}
            return OnlineWallpaper(name,candidate.title,candidate.creator,candidate.license,candidate.page,source,System.currentTimeMillis())
        } finally { bitmap.recycle() }
    }
    suspend fun next(source: WallpaperSource, excludedTitle: String?): OnlineWallpaper = withContext(Dispatchers.IO) {
        val candidates = when (source) {
            WallpaperSource.NASA_EPIC -> nasaEpic()
            WallpaperSource.PIXABAY -> pixabay()
            WallpaperSource.PEXELS -> pexels()
            else -> error("Choose or import an image from this source")
        }.filter { it.title != excludedTitle }.shuffled()
        require(candidates.isNotEmpty()) { "No new licensed images found" }
        var last: Exception? = null
        for (candidate in candidates.take(5)) {
            try {
                val raw = PublicHttp.bytes(candidate.url, 12 * 1024 * 1024)
                return@withContext storeImage(raw,candidate,source)
            } catch (e: Exception) { last = e }
        }
        throw last ?: IllegalStateException("No usable image")
    }
    fun cleanUnreferenced(keep: Set<String>) {
        // Called after settings have been committed; never remove explicitly saved images.
        folder.listFiles()?.filter { it.name.startsWith("wall_") && it.name !in keep && System.currentTimeMillis() - it.lastModified() > 60_000 }?.forEach { it.delete() }
    }
    private fun stockMetadata(source: WallpaperSource, load: ()->JSONObject): JSONObject {
        val cache=File(context.cacheDir,"wallpaper_${source.name}.json")
        if(cache.isFile && System.currentTimeMillis()-cache.lastModified()<24*60*60_000L) {
            runCatching { JSONObject(cache.readText()) }.getOrNull()?.let { return it }
        }
        return load().also { cache.writeText(it.toString()) }
    }
    private fun pixabay(): List<WallpaperCandidate> {
        val key=apiKey(WallpaperSource.PIXABAY); require(key.isNotBlank()) {"Pixabay API key required"}
        return stockMetadata(WallpaperSource.PIXABAY) {
            PublicHttp.json("https://pixabay.com/api/?key=${PublicHttp.enc(key)}&q=landscape&image_type=photo&orientation=horizontal&safesearch=true&min_width=1200&per_page=60")
        }.optJSONArray("hits").objects().mapNotNull { row ->
            val url=row.clean("largeImageURL").takeIf{it.startsWith("https://pixabay.com/")||it.startsWith("https://cdn.pixabay.com/")} ?: return@mapNotNull null
            WallpaperCandidate(url,row.clean("tags").take(100)+" · "+row.clean("id"),row.clean("user"),"Pixabay Content License",row.clean("pageURL"))
        }
    }
    private fun pexels(): List<WallpaperCandidate> {
        val key=apiKey(WallpaperSource.PEXELS); require(key.isNotBlank()) {"Pexels API key required"}
        return stockMetadata(WallpaperSource.PEXELS) {
            JSONObject(PublicHttp.bytes("https://api.pexels.com/v1/search?query=landscape&orientation=landscape&per_page=60",authorization=key).toString(Charsets.UTF_8))
        }.optJSONArray("photos").objects().mapNotNull { row ->
            val url=row.optJSONObject("src")?.clean("large2x")?.takeIf{it.startsWith("https://images.pexels.com/")} ?: return@mapNotNull null
            WallpaperCandidate(url,row.clean("alt").take(100)+" · "+row.clean("id"),row.clean("photographer"),"Pexels License",row.clean("url"))
        }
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

}

data class Fixture(val id: String, val home: String, val away: String, val time: String, val league: String, val score: String, val homeBadge: String = "", val awayBadge: String = "")
data class PrayerTime(val key: String, val time: String)
data class ScheduledPrayer(val key: String, val at: ZonedDateTime)
data class PrayerSchedule(val today: List<PrayerTime>, val prayers: List<ScheduledPrayer>)
data class PrayerCountdown(val next: ScheduledPrayer, val seconds: Long, val progress: Float)
fun prayerCountdown(schedule: List<ScheduledPrayer>, now: ZonedDateTime): PrayerCountdown? {
    val sorted=schedule.filter{it.key!="Sunrise"}.sortedBy{it.at.toInstant()}
    val next=sorted.firstOrNull{it.at.isAfter(now)} ?: return null
    val prev=sorted.lastOrNull{!it.at.isAfter(now)}
    val remaining=java.time.Duration.between(now,next.at).seconds.coerceAtLeast(0)
    val total=prev?.let{java.time.Duration.between(it.at,next.at).seconds.coerceAtLeast(1)}
    return PrayerCountdown(next,remaining,if(total==null)0f else (1f-remaining.toFloat()/total).coerceIn(0f,1f))
}
data class SportsLeague(val id:String,val name:String,val alternate:String="")
data class DetectedCity(val city:String,val country:String)
data class NewsHeadline(val title: String, val link: String)
data class WeatherSnapshot(val temperature: String, val descriptionCode: Int, val city: String)

object DashboardFeeds {
    private const val sports = "https://www.thesportsdb.com/api/v1/json/123"
    private fun team(row:JSONObject)=FavoriteTeam(row.clean("idTeam"),row.clean("strTeam"),row.clean("idLeague"),row.clean("strLeague"),row.clean("strBadge").ifBlank{row.clean("strTeamBadge")})
    suspend fun leagues(): List<SportsLeague> = withContext(Dispatchers.IO) {
        PublicHttp.json("$sports/all_leagues.php").optJSONArray("leagues").objects().filter{it.clean("strSport").equals("Soccer",true)}
            .map{SportsLeague(it.clean("idLeague"),it.clean("strLeague"),it.clean("strLeagueAlternate"))}.filter{it.id.matches(Regex("[0-9]+"))&&it.name.isNotBlank()}.sortedBy{it.name}
    }
    suspend fun leagueTeams(league: SportsLeague):List<FavoriteTeam> = withContext(Dispatchers.IO) {
        PublicHttp.json("$sports/search_all_teams.php?l=${PublicHttp.enc(league.name)}").optJSONArray("teams").objects()
            .map{team(it).copy(leagueId=league.id,league=league.name)}.filter{it.id.isNotBlank()&&it.name.isNotBlank()}.sortedBy{it.name}
    }
    suspend fun detectCity():DetectedCity = withContext(Dispatchers.IO) {
        val row=PublicHttp.json("https://ipapi.co/json/")
        val city=row.clean("city");val country=row.clean("country_name")
        require(city.isNotBlank()&&country.isNotBlank()){"City unavailable"}
        DetectedCity(city,country)
    }
    suspend fun searchTeams(query: String): List<FavoriteTeam> = withContext(Dispatchers.IO) {
        if (query.trim().length < 2) return@withContext emptyList()
        PublicHttp.json("$sports/searchteams.php?t=${PublicHttp.enc(query.trim())}").optJSONArray("teams").objects()
            .filter { it.clean("strSport").equals("Soccer", true) }.take(25)
            .map { team(it) }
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
                    if (h.isNotBlank() && a.isNotBlank()) "$h – $a" else "", row.clean("strHomeTeamBadge").ifBlank{teams.firstOrNull{it.id==row.clean("idHomeTeam")}?.badge.orEmpty()},row.clean("strAwayTeamBadge").ifBlank{teams.firstOrNull{it.id==row.clean("idAwayTeam")}?.badge.orEmpty()})
            }.sortedBy { it.time }
    }
    suspend fun prayer(city: String, country: String, method: Int, school: Int, today: LocalDate): PrayerSchedule = withContext(Dispatchers.IO) {
        fun fetch(day:LocalDate):Pair<List<PrayerTime>,ZoneId> {
            val date=day.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
            val url="https://api.aladhan.com/v1/timingsByCity/$date?city=${PublicHttp.enc(city)}&country=${PublicHttp.enc(country)}&method=$method&school=$school"
            val data=PublicHttp.json(url).getJSONObject("data")
            val times=data.getJSONObject("timings")
            return listOf("Fajr","Sunrise","Dhuhr","Asr","Maghrib","Isha").map{PrayerTime(it,times.getString(it).take(5))} to ZoneId.of(data.getJSONObject("meta").getString("timezone"))
        }
        var current=fetch(today)
        val localToday=LocalDate.now(current.second)
        if(localToday!=today)current=fetch(localToday)
        val schedule=listOf(localToday.minusDays(1) to fetch(localToday.minusDays(1)),localToday to current,localToday.plusDays(1) to fetch(localToday.plusDays(1)))
            .flatMap{(day,pair)->pair.first.mapNotNull{ t->runCatching{ScheduledPrayer(t.key,day.atTime(java.time.LocalTime.parse(t.time)).atZone(pair.second))}.getOrNull()}}
        PrayerSchedule(current.first,schedule)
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
    suspend fun weather(city: String, country: String, fahrenheit:Boolean=false): WeatherSnapshot = withContext(Dispatchers.IO) {
        val geo = PublicHttp.json("https://geocoding-api.open-meteo.com/v1/search?name=${PublicHttp.enc(city)}&count=15&language=en&format=json")
            .optJSONArray("results").objects()
        val place = geo.firstOrNull { it.clean("country").equals(country,true) || it.clean("country_code").equals(country,true) }
            ?: error("City not found in selected country")
        val lat = place.getDouble("latitude"); val lon = place.getDouble("longitude")
        val data = PublicHttp.json("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code&timezone=auto&temperature_unit=${if(fahrenheit) "fahrenheit" else "celsius"}").getJSONObject("current")
        WeatherSnapshot("${data.getDouble("temperature_2m").let{kotlin.math.round(it).toInt()}}°${if(fahrenheit)"F" else "C"}", data.getInt("weather_code"), place.clean("name"))
    }
}

fun WallpaperSource.website():String = when(this){
    WallpaperSource.BING -> "https://www.bing.com/"
    WallpaperSource.GOOGLE_PHOTOS -> "https://photos.google.com/"
    WallpaperSource.PIKWIZARD -> "https://pikwizard.com/"
    WallpaperSource.PIXABAY -> "https://pixabay.com/"
    WallpaperSource.PEXELS -> "https://www.pexels.com/"
    WallpaperSource.LIFE_OF_PIX -> "https://www.lifeofpix.com/"
    WallpaperSource.NASA_EPIC -> "https://epic.gsfc.nasa.gov/"
    else -> ""
}
fun WallpaperSource.displayName():String=when(this){
    WallpaperSource.BING->"Bing";WallpaperSource.GOOGLE_PHOTOS->"Google Photos";WallpaperSource.PIKWIZARD->"Pikwizard";WallpaperSource.PIXABAY->"Pixabay";WallpaperSource.PEXELS->"Pexels";WallpaperSource.LIFE_OF_PIX->"Life of Pix";WallpaperSource.NASA_EPIC->"NASA EPIC";else->name
}
fun WallpaperSource.supportsAutomatic():Boolean=this in setOf(WallpaperSource.NASA_EPIC,WallpaperSource.PIXABAY,WallpaperSource.PEXELS)
