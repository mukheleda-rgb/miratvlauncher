package com.mokhalad.miratvlauncher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.text.Html
import android.util.Xml
import com.mokhalad.miratvlauncher.settings.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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
                c.setRequestProperty("User-Agent", "MIRA-TV-Launcher/1.6 (personal TV dashboard; github.com/mukheleda-rgb/miratvlauncher)")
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
internal data class WallpaperCandidate(val url: String, val title: String, val creator: String, val license: String, val page: String, val assetManifest: Boolean = false)

class OnlineWallpaperRepository(private val context: Context, screensaver: Boolean = false) {
    private val namespace = if (screensaver) "screensaver-online-wallpapers" else "online-wallpapers"
    private val folder = File(context.filesDir, namespace)
    fun file(asset: OnlineWallpaper?): File? {
        val name = asset?.fileName ?: return null
        if (!name.matches(Regex("wall_[0-9a-f-]+\\.jpg"))) return null
        return File(folder, name).takeIf { it.isFile && it.length() > 0 }
    }
    private fun displayName(uri: Uri, source: WallpaperSource): String {
        val raw = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull().orEmpty().trim()
        val cleaned = raw.substringBeforeLast('.').replace(Regex("\\s+"), " ").trim().take(80)
        return cleaned.ifBlank {
            if (source == WallpaperSource.GOOGLE_PHOTOS) "Google Photos" else "Imported photo"
        }
    }
    suspend fun importImage(uri: Uri, source: WallpaperSource): OnlineWallpaper = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.use { input ->
            val out=ByteArrayOutputStream(); val buffer=ByteArray(8192)
            while(true) { val n=input.read(buffer); if(n<0)break; require(out.size()+n<=24*1024*1024); out.write(buffer,0,n) }
            out.toByteArray()
        } ?: error("Image not available")
        val licenseLabel = if (source == WallpaperSource.GOOGLE_PHOTOS) "Google Photos · user library" else "User-selected image"
        storeImage(raw, WallpaperCandidate("", displayName(uri, source), "", licenseLabel, source.website()), source)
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
            WallpaperSource.BING -> bing()
            WallpaperSource.PICSUM -> picsum()
            else -> error("No supported direct image API")
        }.distinctBy { it.title }.let { images ->
            // Dated archives advance in order instead of repeating randomly.
            if(source==WallpaperSource.BING) {
                val start=images.indexOfFirst{it.title==excludedTitle}
                (images.drop(start+1)+images.take((start+1).coerceAtLeast(0))).filter{it.title!=excludedTitle}
            } else images.filter { it.title != excludedTitle }.shuffled()
        }
        require(candidates.isNotEmpty()) { "No new licensed images found" }
        var last: Exception? = null
        for (candidate in candidates.take(5)) {
            try {
                val imageUrl=if(candidate.assetManifest) {
                    val manifest=JSONArray(PublicHttp.bytes(candidate.url).toString(Charsets.UTF_8))
                    val urls=(0 until manifest.length()).map{manifest.optString(it).replaceFirst("http://","https://")}
                        .filter{it.startsWith("https://images-assets.nasa.gov/")}
                    urls.firstOrNull{it.endsWith("~medium.jpg",true)} ?: urls.firstOrNull{it.endsWith("~large.jpg",true)}
                    ?: error("No compatible NASA image")
                } else candidate.url
                val raw = PublicHttp.bytes(imageUrl, 12 * 1024 * 1024)
                return@withContext storeImage(raw,candidate,source)
            } catch (e: Exception) { last = e }
        }
        throw last ?: IllegalStateException("No usable image")
    }
    fun cleanUnreferenced(keep: Set<String>) {
        // Called after settings have been committed; never remove explicitly saved images.
        folder.listFiles()?.filter { it.name.startsWith("wall_") && it.name !in keep && System.currentTimeMillis() - it.lastModified() > 60_000 }?.forEach { it.delete() }
    }
    private fun stockMetadata(source: WallpaperSource, ttl:Long=24*60*60_000L, load: ()->JSONObject): JSONObject {
        val cache=File(context.cacheDir,"${if (namespace == "online-wallpapers") "wallpaper" else "screensaver_wallpaper"}_${source.name}.json")
        if(cache.isFile && System.currentTimeMillis()-cache.lastModified()<ttl) {
            runCatching { JSONObject(cache.readText()) }.getOrNull()?.let { return it }
        }
        return try{load().also { cache.writeText(it.toString()) }}
            catch(e:Exception){runCatching{JSONObject(cache.readText())}.getOrNull() ?: throw e}
    }
    private fun commons():List<WallpaperCandidate> = stockMetadata(WallpaperSource.COMMONS,6*60*60_000L){
        val query=listOf("mountain landscape","night sky","ocean landscape","forest landscape","abstract art").random()
        PublicHttp.json("https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=search&gsrnamespace=6&gsrlimit=30&gsrsearch=${PublicHttp.enc(query+" filetype:bitmap")}&prop=imageinfo&iiprop=url%7Csize%7Cmime%7Cextmetadata&iiurlwidth=1920")
    }.optJSONObject("query")?.optJSONObject("pages")?.let{pages->
        pages.keys().asSequence().mapNotNull{key->
            val page=pages.optJSONObject(key)?:return@mapNotNull null
            val info=page.optJSONArray("imageinfo").objects().firstOrNull()?:return@mapNotNull null
            val meta=info.optJSONObject("extmetadata")?:return@mapNotNull null
            fun field(name:String)=meta.optJSONObject(name)?.clean("value").orEmpty()
            val license=field("LicenseShortName")
            val url=info.clean("thumburl").ifBlank{info.clean("url")}
            val credit=cleanHtml(field("Artist"))
            if(!url.startsWith("https://upload.wikimedia.org/") || field("NonFree").equals("true",true) ||
                !openLicense(license) || info.optInt("width")<1000 || info.optInt("width")<info.optInt("height") ||
                (license.startsWith("CC BY",true)&&credit.isBlank()))return@mapNotNull null
            WallpaperCandidate(url,page.clean("title").removePrefix("File:"),credit,license,info.clean("descriptionurl"))
        }.toList()
    }.orEmpty()
    private fun openverse():List<WallpaperCandidate> = stockMetadata(WallpaperSource.OPENVERSE,6*60*60_000L){
        val query=listOf("mountain landscape","space nebula","abstract painting","forest landscape","ocean sunset").random()
        PublicHttp.json("https://api.openverse.org/v1/images/?q=${PublicHttp.enc(query)}&license=cc0,pdm,by,by-sa&mature=false&page_size=50")
    }.optJSONArray("results").objects().mapNotNull{row->
        val license=row.clean("license")
        val url=row.clean("url")
        val host=runCatching{URL(url).host}.getOrDefault("")
        // Only known public image CDNs, not arbitrary third-party links.
        if(!url.startsWith("https://") || host !in setOf("upload.wikimedia.org","live.staticflickr.com","images-assets.nasa.gov",
                "images.metmuseum.org","images.artic.edu") || license !in setOf("cc0","pdm","by","by-sa") ||
            row.optBoolean("mature") || row.optInt("width")<1000 || row.optInt("width")<row.optInt("height"))return@mapNotNull null
        val author=row.clean("creator")
        if(license.startsWith("by")&&author.isBlank())return@mapNotNull null
        WallpaperCandidate(url,row.clean("title").take(120)+" · "+row.clean("id").take(8),author,
            "CC "+license.uppercase()+" "+row.clean("license_version"),row.clean("foreign_landing_url"))
    }
    private fun artInstitute():List<WallpaperCandidate> = stockMetadata(WallpaperSource.ART_INSTITUTE,12*60*60_000L){
        PublicHttp.json("https://api.artic.edu/api/v1/artworks/search?q=landscape&query%5Bterm%5D%5Bis_public_domain%5D=true&limit=60&fields=id,title,image_id,artist_title,is_public_domain,thumbnail")
    }.optJSONArray("data").objects().mapNotNull{row->
        val id=row.clean("image_id")
        val thumb=row.optJSONObject("thumbnail")
        if(!row.optBoolean("is_public_domain")||!id.matches(Regex("[a-f0-9-]{20,64}"))||
            (thumb!=null&&thumb.optInt("width")<thumb.optInt("height")))return@mapNotNull null
        WallpaperCandidate("https://www.artic.edu/iiif/2/$id/full/1686,/0/default.jpg",row.clean("title")+" · "+row.clean("id"),
            row.clean("artist_title"),"Public domain · Art Institute of Chicago","https://www.artic.edu/artworks/${row.clean("id")}")
    }
    private fun metMuseum():List<WallpaperCandidate> {
        val ids=stockMetadata(WallpaperSource.MET_MUSEUM,24*60*60_000L){
            PublicHttp.json("https://collectionapi.metmuseum.org/public/collection/v1.1/search?hasImages=true&q=landscape&limit=100")
        }.optJSONArray("objectIDs") ?: return emptyList()
        return (0 until ids.length()).map{ids.optInt(it)}.filter{it>0}.shuffled().take(6).mapNotNull{id->
            runCatching{
                val row=PublicHttp.json("https://collectionapi.metmuseum.org/public/collection/v1/objects/$id")
                val url=row.clean("primaryImageSmall").ifBlank{row.clean("primaryImage")}
                if(!row.optBoolean("isPublicDomain") || !url.startsWith("https://images.metmuseum.org/"))return@runCatching null
                WallpaperCandidate(url,row.clean("title")+" · $id",row.clean("artistDisplayName"),"CC0 · The Metropolitan Museum of Art",row.clean("objectURL"))
            }.getOrNull()
        }
    }
    private fun bing(): List<WallpaperCandidate> = bingCandidates(
        stockMetadata(WallpaperSource.BING,60*60_000L) {
            PublicHttp.json("https://www.bing.com/HPImageArchive.aspx?format=js&idx=0&n=8&mkt=en-US")
        }
    )
    private fun nasaImages(): List<WallpaperCandidate> {
        // NASA's official public archive, without an API key. Restrict to NASA/GSFC/JPL
        // Earth and space subjects and avoid explicitly copyrighted third-party material.
        return stockMetadata(WallpaperSource.NASA_IMAGES,6*60*60_000L) {
            val query=listOf("Earth from space","nebula","galaxy","Saturn","Earth satellite").random()
            PublicHttp.json("https://images-api.nasa.gov/search?q=${PublicHttp.enc(query)}&media_type=image&page_size=50")
        }.optJSONObject("collection")?.optJSONArray("items").objects().mapNotNull { row ->
            val data=row.optJSONArray("data").objects().firstOrNull() ?: return@mapNotNull null
            val id=data.clean("nasa_id")
            val desc=data.clean("description")
            val credit=data.clean("photographer").ifBlank{data.clean("secondary_creator")}
            if(id.isBlank() || data.clean("center") !in setOf("GSFC","JPL","HQ","JSC","MSFC","LARC","ARC") ||
                listOf(desc,credit).any{it.contains("copyright",true)||it.contains("all rights reserved",true)||it.contains("©")})return@mapNotNull null
            val url=row.clean("href").replaceFirst("http://","https://").takeIf{it.startsWith("https://images-assets.nasa.gov/")} ?: return@mapNotNull null
            WallpaperCandidate(url,data.clean("title").take(110)+" · "+id,credit.ifBlank{"NASA"}, "NASA media usage guidelines",
                "https://images.nasa.gov/details/${PublicHttp.enc(id)}",true)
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
    private fun picsum(): List<WallpaperCandidate> = picsumCandidates(
        stockMetadata(WallpaperSource.PICSUM, 6 * 60 * 60_000L) {
            val page = (1..6).random()
            val arr = JSONArray(PublicHttp.bytes("https://picsum.photos/v2/list?page=$page&limit=60").toString(Charsets.UTF_8))
            JSONObject().put("items", arr)
        }
    )
    private fun clevelandArt(): List<WallpaperCandidate> = clevelandCandidates(
        stockMetadata(WallpaperSource.CLEVELAND_ART, 12 * 60 * 60_000L) {
            val query = listOf("landscape", "mountain", "ocean", "sunset", "forest").random()
            PublicHttp.json("https://openaccess-api.clevelandart.org/api/artworks/?q=${PublicHttp.enc(query)}&cc0=1&has_image=1&limit=40")
        }
    )
    private fun wikimediaPotd(): List<WallpaperCandidate> {
        val data = stockMetadata(WallpaperSource.WIKIMEDIA_POTD, 6 * 60 * 60_000L) {
            val today = LocalDate.now(ZoneId.of("UTC"))
            val titles = mutableListOf<String>()
            for (offset in 0L..6L) {
                val day = today.minusDays(offset).toString()
                val parsed = runCatching {
                    PublicHttp.json("https://commons.wikimedia.org/w/api.php?action=parse&format=json&page=Template:Potd/$day&prop=images")
                }.getOrNull() ?: continue
                val img = parsed.optJSONObject("parse")?.optJSONArray("images")?.optString(0).orEmpty()
                if (img.isNotBlank()) titles += "File:$img"
            }
            if (titles.isEmpty()) error("No Wikimedia POTD entries found")
            val joined = titles.distinct().joinToString("|")
            PublicHttp.json("https://commons.wikimedia.org/w/api.php?action=query&format=json&titles=${PublicHttp.enc(joined)}&prop=imageinfo&iiprop=url%7Csize%7Cmime%7Cextmetadata&iiurlwidth=1920")
        }
        return data.optJSONObject("query")?.optJSONObject("pages")?.let { pages ->
            pages.keys().asSequence().mapNotNull { key ->
                val page = pages.optJSONObject(key) ?: return@mapNotNull null
                val info = page.optJSONArray("imageinfo").objects().firstOrNull() ?: return@mapNotNull null
                val meta = info.optJSONObject("extmetadata") ?: return@mapNotNull null
                fun field(name: String) = meta.optJSONObject(name)?.clean("value").orEmpty()
                val license = field("LicenseShortName")
                val url = info.clean("thumburl").ifBlank { info.clean("url") }
                val credit = cleanHtml(field("Artist"))
                if (!url.startsWith("https://upload.wikimedia.org/") || field("NonFree").equals("true", true) ||
                    !openLicense(license) || info.optInt("width") < 1000 || info.optInt("width") < info.optInt("height") ||
                    (license.startsWith("CC BY", true) && credit.isBlank())) return@mapNotNull null
                WallpaperCandidate(url, page.clean("title").removePrefix("File:"), credit, license, info.clean("descriptionurl"))
            }.toList()
        }.orEmpty()
    }
    private fun locPhotos(): List<WallpaperCandidate> = locCandidates(
        stockMetadata(WallpaperSource.LOC_PHOTOS, 12 * 60 * 60_000L) {
            val query = listOf("landscape mountain", "national park", "ocean coast", "desert canyon", "forest river").random()
            PublicHttp.json("https://www.loc.gov/photos/?q=${PublicHttp.enc(query)}&fo=json&fa=online-format:image%7Caccess-restricted:false&c=40")
        }
    )

}

data class Fixture(
    val id: String, val home: String, val away: String, val time: String, val league: String,
    val score: String, val homeBadge: String = "", val awayBadge: String = "",
    val date: LocalDate? = null
) {
    fun displayTime(today: LocalDate): String =
        if (date == null || date == today) time else "${date.format(DateTimeFormatter.ofPattern("dd/MM"))} · $time"
}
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
enum class NewsCategory { GENERAL, SPORT, ECONOMY, TECHNOLOGY, HEALTH, CULTURE, WORLD }

data class NewsHeadline(
    val title: String,
    val link: String,
    val source: NewsSource = NewsSource.BBC_ARABIC,
    val category: NewsCategory = NewsCategory.GENERAL
)

fun NewsCategory.label(ar: Boolean): String = when (this) {
    NewsCategory.GENERAL -> if (ar) "عام" else "General"
    NewsCategory.SPORT -> if (ar) "رياضة" else "Sports"
    NewsCategory.ECONOMY -> if (ar) "اقتصاد" else "Economy"
    NewsCategory.TECHNOLOGY -> if (ar) "تقنية وعلوم" else "Tech & science"
    NewsCategory.HEALTH -> if (ar) "صحة" else "Health"
    NewsCategory.CULTURE -> if (ar) "ثقافة وفنون" else "Culture"
    NewsCategory.WORLD -> if (ar) "عالم وسياسة" else "World"
}

internal fun NewsSource.section(): NewsCategory? = when (this) {
    NewsSource.FRANCE24_SPORT_ARABIC, NewsSource.BBC_SPORT_ENGLISH,
    NewsSource.FRANCE24_SPORT_ENGLISH -> NewsCategory.SPORT
    NewsSource.FRANCE24_ECONOMY_ARABIC, NewsSource.BBC_BUSINESS_ENGLISH,
    NewsSource.FRANCE24_BUSINESS_ENGLISH -> NewsCategory.ECONOMY
    NewsSource.BBC_TECH_ENGLISH -> NewsCategory.TECHNOLOGY
    NewsSource.BBC_HEALTH_ENGLISH -> NewsCategory.HEALTH
    NewsSource.FRANCE24_CULTURE_ARABIC, NewsSource.BBC_CULTURE_ENGLISH -> NewsCategory.CULTURE
    NewsSource.BBC_ENGLISH -> NewsCategory.WORLD
    else -> null
}

/** Prefer a provider's actual section and RSS metadata; fall back to conservative title/path cues. */
internal fun newsCategory(source: NewsSource, metadata: String, title: String, url: String): NewsCategory {
    source.section()?.let { return it }
    val value = (metadata + " " + title + " " + runCatching { java.net.URI(url).path }.getOrDefault(""))
        .lowercase(java.util.Locale.ROOT)
    fun matches(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(value)
    return when {
        matches("رياض[ةي]|كرة القدم|كأس العالم|الدوري|مباراة|بطولة|\\b(sport|sports|football|soccer|tennis|olympics)\\b") -> NewsCategory.SPORT
        matches("اقتصاد|البورصة|الأسهم|النفط|التضخم|أسعار|\\b(business|economy|economic|finance|inflation|markets|stocks)\\b") -> NewsCategory.ECONOMY
        matches("تكنولوجيا|تقني[ةا]|الذكاء الاصطناعي|الفضاء|\\b(technology|tech|science|artificial intelligence|space)\\b") -> NewsCategory.TECHNOLOGY
        matches("الصحة|صحي[ةا]|مستشفى|لقاح|\\b(health|medicine|medical|vaccine)\\b") -> NewsCategory.HEALTH
        matches("ثقاف[ةي]|سينما|فنون|مهرجان|\\b(culture|arts|entertainment|cinema|film)\\b") -> NewsCategory.CULTURE
        matches("سياس[ةي]|انتخابات|دبلوماس|\\b(world|politics|election|diplomacy)\\b") -> NewsCategory.WORLD
        else -> NewsCategory.GENERAL
    }
}

/** Interleave sources so smaller feeds appear before the larger feed exhausts its headlines. */
internal fun mergeNewsFeeds(groups: List<List<NewsHeadline>>): List<NewsHeadline> {
    val links = mutableSetOf<String>()
    val titles = mutableSetOf<String>()
    return buildList {
        repeat(groups.maxOfOrNull { it.size } ?: 0) { index ->
            groups.forEach { group ->
                group.getOrNull(index)?.let { item ->
                    val normalized = item.title.trim().lowercase(java.util.Locale.ROOT)
                    if (links.add(item.link.substringBefore('#')) && titles.add(normalized)) add(item)
                }
            }
        }
    }
}

internal fun newsIndex(current: Int, count: Int, advance: Int = 1): Int =
    if (count <= 0) 0 else Math.floorMod(current + advance, count)


fun NewsSource.label(ar: Boolean): String = when (this) {
    NewsSource.BBC_ARABIC -> "BBC عربي"
    NewsSource.BBC_ENGLISH -> "BBC World"
    NewsSource.AL_JAZEERA_ARABIC -> if (ar) "الجزيرة" else "Al Jazeera Arabic"
    NewsSource.FRANCE24_ARABIC -> if (ar) "فرانس 24" else "France 24 Arabic"
    NewsSource.UN_ARABIC -> if (ar) "أخبار الأمم المتحدة" else "UN News Arabic"
    NewsSource.DW_ARABIC -> if (ar) "دويتشه فيله" else "DW Arabic"
    NewsSource.AL_JAZEERA_ENGLISH -> "Al Jazeera English"
    NewsSource.DW_ENGLISH -> "DW English"
    NewsSource.FRANCE24_SPORT_ARABIC -> if (ar) "فرانس 24 · الرياضة" else "France 24 Sports (AR)"
    NewsSource.FRANCE24_ECONOMY_ARABIC -> if (ar) "فرانس 24 · الاقتصاد" else "France 24 Economy (AR)"
    NewsSource.FRANCE24_CULTURE_ARABIC -> if (ar) "فرانس 24 · الثقافة" else "France 24 Culture (AR)"
    NewsSource.BBC_SPORT_ENGLISH -> "BBC Sport"
    NewsSource.BBC_BUSINESS_ENGLISH -> "BBC Business"
    NewsSource.BBC_TECH_ENGLISH -> "BBC Technology"
    NewsSource.BBC_HEALTH_ENGLISH -> "BBC Health"
    NewsSource.BBC_CULTURE_ENGLISH -> "BBC Culture"
    NewsSource.FRANCE24_SPORT_ENGLISH -> "France 24 Sport"
    NewsSource.FRANCE24_BUSINESS_ENGLISH -> "France 24 Business & Tech"
}

internal fun NewsSource.rssAddress(): String = when (this) {
    NewsSource.BBC_ARABIC -> "https://feeds.bbci.co.uk/arabic/rss.xml"
    NewsSource.BBC_ENGLISH -> "https://feeds.bbci.co.uk/news/world/rss.xml"
    NewsSource.AL_JAZEERA_ARABIC -> "https://www.aljazeera.net/aljazeerarss/ar.xml"
    NewsSource.FRANCE24_ARABIC -> "https://www.france24.com/ar/rss"
    NewsSource.UN_ARABIC -> "https://news.un.org/feed/subscribe/ar/news/all/rss.xml"
    NewsSource.DW_ARABIC -> "https://rss.dw.com/rdf/rss-ar-all"
    NewsSource.AL_JAZEERA_ENGLISH -> "https://www.aljazeera.com/xml/rss/all.xml"
    NewsSource.DW_ENGLISH -> "https://rss.dw.com/rdf/rss-en-all"
    NewsSource.FRANCE24_SPORT_ARABIC -> "https://www.france24.com/ar/%D8%B1%D9%8A%D8%A7%D8%B6%D8%A9/rss"
    NewsSource.FRANCE24_ECONOMY_ARABIC -> "https://www.france24.com/ar/%D8%A7%D9%82%D8%AA%D8%B5%D8%A7%D8%AF/rss"
    NewsSource.FRANCE24_CULTURE_ARABIC -> "https://www.france24.com/ar/%D8%AB%D9%82%D8%A7%D9%81%D8%A9/rss"
    NewsSource.BBC_SPORT_ENGLISH -> "https://feeds.bbci.co.uk/sport/rss.xml"
    NewsSource.BBC_BUSINESS_ENGLISH -> "https://feeds.bbci.co.uk/news/business/rss.xml"
    NewsSource.BBC_TECH_ENGLISH -> "https://feeds.bbci.co.uk/news/technology/rss.xml"
    NewsSource.BBC_HEALTH_ENGLISH -> "https://feeds.bbci.co.uk/news/health/rss.xml"
    NewsSource.BBC_CULTURE_ENGLISH -> "https://feeds.bbci.co.uk/news/entertainment_and_arts/rss.xml"
    NewsSource.FRANCE24_SPORT_ENGLISH -> "https://www.france24.com/en/sport/rss"
    NewsSource.FRANCE24_BUSINESS_ENGLISH -> "https://www.france24.com/en/business-tech/rss"
}

internal fun rssHeadline(
    title: String, link: String, source: NewsSource = NewsSource.BBC_ARABIC, metadata: String = ""
): NewsHeadline? {
    val heading = title.trim().take(250)
    val address = link.trim()
    val url = runCatching { URL(address) }.getOrNull() ?: return null
    return if (heading.isNotBlank() && url.protocol == "https" && url.userInfo == null && url.host.isNotBlank()) {
        NewsHeadline(heading, address, source, newsCategory(source, metadata, heading, address))
    } else null
}

/** Convert provider UTC timestamps to the TV's local calendar before filtering today's or upcoming matches. */
internal fun sportsFixtures(
    rows: List<JSONObject>, teams: List<FavoriteTeam>, today: LocalDate, through: LocalDate,
    zone: ZoneId = ZoneId.systemDefault()
): List<Fixture> {
    val ids = teams.map { it.id }.toSet()
    val names = teams.map { teamKey(it.name) }.filter { it.isNotBlank() }.toSet()
    return rows.mapNotNull { row ->
        val homeId = row.clean("idHomeTeam")
        val awayId = row.clean("idAwayTeam")
        val home = row.clean("strHomeTeam")
        val away = row.clean("strAwayTeam")
        if (home.isBlank() || away.isBlank() ||
            (homeId !in ids && awayId !in ids && teamKey(home) !in names && teamKey(away) !in names)
        ) return@mapNotNull null
        val timestamp = row.clean("strTimestamp")
        val local = runCatching {
            java.time.OffsetDateTime.parse(timestamp).atZoneSameInstant(zone)
        }.getOrNull() ?: runCatching {
            java.time.LocalDateTime.parse(timestamp).atZone(ZoneId.of("UTC")).withZoneSameInstant(zone)
        }.getOrNull() ?: runCatching {
            val date = LocalDate.parse(row.clean("dateEvent"))
            val time = java.time.LocalTime.parse(row.clean("strTime"))
            date.atTime(time).atZone(ZoneId.of("UTC")).withZoneSameInstant(zone)
        }.getOrNull()
        val date = local?.toLocalDate() ?: runCatching { LocalDate.parse(row.clean("dateEvent")) }.getOrNull()
            ?: return@mapNotNull null
        if (date < today || date > through) return@mapNotNull null
        val time = local?.format(DateTimeFormatter.ofPattern("HH:mm")) ?: "—"
        val h = row.clean("intHomeScore")
        val a = row.clean("intAwayScore")
        Fixture(
            row.clean("idEvent").ifBlank { "sports:$date:$home:$away" }, home, away, time,
            row.clean("strLeague"), if (h.isNotBlank() && a.isNotBlank()) "$h – $a" else "",
            row.clean("strHomeTeamBadge").ifBlank { teams.firstOrNull { it.id == homeId }?.badge.orEmpty() },
            row.clean("strAwayTeamBadge").ifBlank { teams.firstOrNull { it.id == awayId }?.badge.orEmpty() },
            date
        )
    }.distinctBy { it.id }
}

private fun String.validSportsBadge(): String = takeIf { it.startsWith("https://") }.orEmpty()

internal fun mergeSportsFixtures(fixtures: List<Fixture>): List<Fixture> =
    fixtures.groupBy { "${it.date}|${teamKey(it.home)}|${teamKey(it.away)}" }.values.map { group ->
        val first = group.first()
        first.copy(
            homeBadge = group.firstNotNullOfOrNull { it.homeBadge.validSportsBadge().takeIf { badge -> badge.isNotBlank() } }.orEmpty(),
            awayBadge = group.firstNotNullOfOrNull { it.awayBadge.validSportsBadge().takeIf { badge -> badge.isNotBlank() } }.orEmpty()
        )
    }.sortedWith(compareBy<Fixture> { it.date ?: LocalDate.MAX }.thenBy { it.time })

internal fun withFavoriteBadges(fixtures: List<Fixture>, teams: List<FavoriteTeam>): List<Fixture> {
    fun fallback(name: String): String {
        val key = teamKey(name)
        if (key.isBlank()) return ""
        return teams.filter { teamKey(it.name) == key }.map { it.badge.validSportsBadge() }
            .filter { it.isNotBlank() }.distinct().singleOrNull().orEmpty()
    }
    return fixtures.map { fixture ->
        fixture.copy(
            homeBadge = fixture.homeBadge.validSportsBadge().ifBlank { fallback(fixture.home) },
            awayBadge = fixture.awayBadge.validSportsBadge().ifBlank { fallback(fixture.away) }
        )
    }
}
data class WeatherSnapshot(val temperature: String, val descriptionCode: Int, val city: String)

object DashboardFeeds {
    private fun sports(key:String):String = "https://www.thesportsdb.com/api/v1/json/"+key.takeIf{it.matches(Regex("[A-Za-z0-9_-]{1,100}"))}.orEmpty().ifBlank{"123"}
    private fun team(row:JSONObject)=FavoriteTeam(row.clean("idTeam"),row.clean("strTeam"),row.clean("idLeague"),row.clean("strLeague"),row.clean("strBadge").ifBlank{row.clean("strTeamBadge")})
    private suspend fun <T> attempt(load:suspend()->T):T?=try{load()}catch(c:CancellationException){throw c}catch(_:Exception){null}
    suspend fun leagues(apiKey:String=""): List<SportsLeague> = withContext(Dispatchers.IO) {
        val base=attempt{
            PublicHttp.json("${sports(apiKey)}/all_leagues.php").optJSONArray("leagues").objects().filter{it.clean("strSport").equals("Soccer",true)}
                .map{SportsLeague(it.clean("idLeague"),it.clean("strLeague"),it.clean("strLeagueAlternate"))}
                .filter{it.id.matches(Regex("[0-9]+"))&&it.name.isNotBlank()}
        }.orEmpty()
        (base+openLeagues.filter{open->base.none{openLeagueFor(it.id,it.name)?.code==open.code}}.map{it.asLeague()}).distinctBy{it.id}.sortedBy{it.name}
    }
    data class TeamDirectory(val teams:List<FavoriteTeam>,val fullRoster:Boolean,val openData:Boolean)
    suspend fun leagueTeams(league: SportsLeague,apiKey:String=""):TeamDirectory = coroutineScope {
        val open=openLeagueFor(league.id,league.name)
        val remote=async(Dispatchers.IO){
            attempt {
                PublicHttp.json("${sports(apiKey)}/search_all_teams.php?l=${PublicHttp.enc(league.name)}").optJSONArray("teams").objects()
                    .map{team(it).copy(leagueId=league.id,league=league.name)}.filter{it.id.isNotBlank()&&it.name.isNotBlank()}.distinctBy{it.id}.sortedBy{it.name}
            }
        }
        val official=async{if(open!=null)attempt{OpenFootball.matches(open)}else null}
        val remoteTeams=remote.await()
        val data=official.await() ?: open?.let{cachedOpenRoster(it).takeIf{rows->rows.isNotEmpty()}}
        val roster=if(open!=null&&data!=null)rosterFromMatches(open,data,remoteTeams.orEmpty(),league.id)else emptyList()
        if(open!=null&&roster.size>=open.count)TeamDirectory(roster,true,true)
        else {
            if(remoteTeams==null&&data==null)error("No roster source available")
            // Preserve partial source data, but do not call it a complete roster.
            val merged=(roster+remoteTeams.orEmpty()).distinctBy{teamKey(it.name)}.sortedBy{it.name}
            TeamDirectory(merged,false,roster.isNotEmpty())
        }
    }
    suspend fun detectCity():DetectedCity = withContext(Dispatchers.IO) {
        val row=PublicHttp.json("https://ipapi.co/json/")
        val city=row.clean("city");val country=row.clean("country_name")
        require(city.isNotBlank()&&country.isNotBlank()){"City unavailable"}
        DetectedCity(city,country)
    }
    suspend fun searchTeams(query: String,apiKey:String=""): List<FavoriteTeam> = coroutineScope {
        if (query.trim().length < 2) return@coroutineScope emptyList()
        val key=teamKey(query)
        val remote=async(Dispatchers.IO){attempt{
            PublicHttp.json("${sports(apiKey)}/searchteams.php?t=${PublicHttp.enc(query.trim())}").optJSONArray("teams").objects()
                .filter { it.clean("strSport").equals("Soccer", true) }.map{team(it)}
                .filter { it.id.isNotBlank() && it.name.isNotBlank() }
        }}
        val open= openLeagues.map { competition -> async {
            attempt{rosterFromMatches(competition,OpenFootball.matches(competition),emptyList())} ?: rosterFromMatches(competition,cachedOpenRoster(competition),emptyList()).takeIf{it.isNotEmpty()}
        } }.awaitAll()
        val remoteRows=remote.await()
        if(remoteRows==null&&open.all{it==null})error("Search unavailable")
        val matches=open.filterNotNull().flatten().filter{it.name.contains(query.trim(),true)||(key.isNotBlank()&&teamKey(it.name).contains(key))}
        val result=mutableListOf<FavoriteTeam>()
        for(row in remoteRows.orEmpty()+matches){if(result.none{sameFavoriteTeam(it,row)})result+=row}
        result.sortedBy{it.name}.take(150)
    }
    private val favoriteBadgeCache = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, String>>()
    private val favoriteBadgeGate = Semaphore(4)

    private suspend fun resolveFavoriteBadge(selected: FavoriteTeam, apiKey: String): String =
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            favoriteBadgeCache[selected.id]?.let { (checked, badge) ->
                if (now - checked < (if (badge.isBlank()) 30 * 60_000L else 6 * 60 * 60_000L)) {
                    return@withContext badge
                }
            }
            val badge = favoriteBadgeGate.withPermit {
                val numeric = selected.id.matches(Regex("[0-9]+"))
                val endpoint = if (numeric) "lookupteam.php?id=${selected.id}"
                    else "searchteams.php?t=${PublicHttp.enc(selected.name)}"
                attempt {
                    PublicHttp.json("${sports(apiKey)}/$endpoint").optJSONArray("teams").objects()
                        .filter { it.clean("strSport").equals("Soccer", true) }
                        .map { team(it) }
                        .filter { sameFavoriteTeam(selected, it) }
                        .map { it.badge.validSportsBadge() }.filter { it.isNotBlank() }
                        .distinct().singleOrNull().orEmpty()
                }.orEmpty()
            }
            favoriteBadgeCache[selected.id] = now to badge
            badge
        }

    suspend fun matches(teams: List<FavoriteTeam>, today: LocalDate, apiKey: String = ""): List<Fixture> = coroutineScope {
        if (teams.isEmpty()) return@coroutineScope emptyList()
        val through = today.plusDays(7)
        val groups = teams.groupBy { openLeagueFor(it.leagueId, it.league) }
        val alternate = groups.filterKeys { it != null }.map { (open, selected) -> async {
            val competition = requireNotNull(open)
            attempt {
                val dates = listOf(today.minusDays(1), today, through, through.plusDays(1))
                    .distinctBy { competition.season(it) }
                val rows = dates.flatMap { day -> OpenFootball.matches(competition, day) }.distinct()
                OpenFootball.upcomingFixtures(competition, rows, selected, today, through)
            }
        } }
        val remote = async(Dispatchers.IO) {
            val leagueIds = teams.map { it.leagueId }.filter { it.matches(Regex("[0-9]+")) }.distinct().take(12)
            val numericIds = teams.map { it.id }.filter { it.matches(Regex("[0-9]+")) }.distinct()
            // Keep day searches for scores, but use team-specific requests for future fixtures.
            // Query adjacent UTC days too: a late-night match can occur on a different local date.
            val requests = numericIds.map { "eventsnext.php?id=$it" } +
                leagueIds.take(6).map { "eventsday.php?d=$today&l=$it" } +
                listOf(today.minusDays(1), today, today.plusDays(1)).map { "eventsday.php?d=$it&s=Soccer" }
            val limit = Semaphore(4)
            val responses = requests.distinct().map { request -> async(Dispatchers.IO) {
                limit.withPermit { attempt { PublicHttp.json("${sports(apiKey)}/$request") } }
            } }.awaitAll().filterNotNull()
            if (responses.isEmpty()) null
            else sportsFixtures(responses.flatMap { it.optJSONArray("events").objects() }, teams, today, through)
        }
        val open = alternate.awaitAll()
        val sportsRows = remote.await()
        if (sportsRows == null && open.all { it == null }) error("Fixtures unavailable")
        val fixtures = withFavoriteBadges(
            mergeSportsFixtures(sportsRows.orEmpty() + open.filterNotNull().flatten()), teams
        )
        val missing = fixtures.flatMap { fixture ->
            listOfNotNull(fixture.home.takeIf { fixture.homeBadge.isBlank() },
                fixture.away.takeIf { fixture.awayBadge.isBlank() })
        }.map(::teamKey).filter { it.isNotBlank() }.toSet()
        val enriched = teams.map { selected -> async {
            if (selected.badge.validSportsBadge().isBlank() && teamKey(selected.name) in missing) {
                selected.copy(badge = resolveFavoriteBadge(selected, apiKey))
            } else selected
        } }.awaitAll()
        withFavoriteBadges(fixtures, enriched)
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
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(PublicHttp.bytes(source.rssAddress()).inputStream(), null)
        val result = mutableListOf<NewsHeadline>()
        var itemDepth = -1
        var title = ""
        var link = ""
        var category = ""
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT && result.size < 12) {
            if (event == XmlPullParser.START_TAG) {
                if (parser.name == "item" && itemDepth == -1) {
                    itemDepth = parser.depth
                    title = ""
                    link = ""
                    category = ""
                } else if (itemDepth >= 0 && parser.depth == itemDepth + 1) {
                    when (parser.name) {
                        "title" -> title = parser.nextText()
                        "link" -> link = parser.nextText()
                        "category" -> category += " " + parser.nextText().take(200)
                    }
                }
            }
            if (event == XmlPullParser.END_TAG && parser.name == "item" && parser.depth == itemDepth) {
                rssHeadline(title, link, source, category)?.let { headline ->
                    if (result.none { it.link == headline.link }) result += headline
                }
                itemDepth = -1
            }
            event = parser.next()
        }
        require(result.isNotEmpty()) { "No headlines returned" }
        result
    }
    private val newsCache = mutableMapOf<NewsSource, Pair<Long, List<NewsHeadline>>>()
    private val newsGate = Semaphore(4)

    /** Independent providers: a failed feed never hides the other selected feeds. */
    suspend fun news(sources: Set<NewsSource>): List<NewsHeadline> = coroutineScope {
        val now = System.currentTimeMillis()
        val groups = sources.sortedBy { it.ordinal }.map { source ->
            async {
                val cached = synchronized(newsCache) { newsCache[source] }
                if (cached != null && now - cached.first < 20 * 60_000L) cached.second
                else newsGate.withPermit {
                    try {
                        news(source).also { items ->
                            synchronized(newsCache) { newsCache[source] = System.currentTimeMillis() to items }
                        }
                    } catch (c: CancellationException) { throw c }
                    catch (e: Exception) {
                        android.util.Log.w("MiraNews", "RSS unavailable: ${source.name}", e)
                        cached?.takeIf { now - it.first < 24 * 60 * 60_000L }?.second.orEmpty()
                    }
                }
            }
        }.awaitAll()
        mergeNewsFeeds(groups).also { require(it.isNotEmpty()) { "No selected news feeds available" } }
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
    WallpaperSource.NASA_IMAGES -> "https://images.nasa.gov/"
    WallpaperSource.COMMONS -> "https://commons.wikimedia.org/"
    WallpaperSource.OPENVERSE -> "https://openverse.org/"
    WallpaperSource.ART_INSTITUTE -> "https://www.artic.edu/"
    WallpaperSource.MET_MUSEUM -> "https://www.metmuseum.org/"
    WallpaperSource.PICSUM -> "https://picsum.photos/"
    WallpaperSource.CLEVELAND_ART -> "https://www.clevelandart.org/"
    WallpaperSource.WIKIMEDIA_POTD -> "https://commons.wikimedia.org/wiki/Commons:Picture_of_the_day"
    WallpaperSource.LOC_PHOTOS -> "https://www.loc.gov/photos/"
    else -> ""
}
fun WallpaperSource.displayName():String=when(this){
    WallpaperSource.BING->"Bing";WallpaperSource.GOOGLE_PHOTOS->"Google Photos";WallpaperSource.PIKWIZARD->"Pikwizard";WallpaperSource.PIXABAY->"Pixabay";WallpaperSource.PEXELS->"Pexels";WallpaperSource.LIFE_OF_PIX->"Life of Pix";WallpaperSource.NASA_EPIC->"NASA EPIC";WallpaperSource.NASA_IMAGES->"NASA Images";WallpaperSource.PICSUM->"Picsum Photos";WallpaperSource.WIKIMEDIA_POTD->"Wikimedia Picture of the Day";WallpaperSource.COMMONS->"Wikimedia Commons";WallpaperSource.OPENVERSE->"Openverse";WallpaperSource.ART_INSTITUTE->"Art Institute of Chicago";WallpaperSource.MET_MUSEUM->"The Met";WallpaperSource.CLEVELAND_ART->"Cleveland Museum of Art";WallpaperSource.LOC_PHOTOS->"Library of Congress";else->name
}
fun WallpaperSource.supportsAutomatic():Boolean=this in WallpaperSource.direct
internal fun openLicense(name:String):Boolean = name.equals("CC0",true)||name.startsWith("Public domain",true)||name.matches(Regex("CC BY(?:-SA)?(?: [0-9.]+)?",RegexOption.IGNORE_CASE))
internal fun bingCandidates(json:JSONObject):List<WallpaperCandidate> =
    json.optJSONArray("images").objects().mapNotNull { row ->
        // The feed's wp flag means the daily image can be used as wallpaper.
        // Skip entries without affirmative wallpaper permission; never redistribute.
        if(!row.optBoolean("wp",false))return@mapNotNull null
        val relative=row.clean("url")
        if(!relative.startsWith("/th?id=OHR.") || relative.contains("://"))return@mapNotNull null
        val credit=row.clean("copyright")
        if(credit.isBlank())return@mapNotNull null
        WallpaperCandidate("https://www.bing.com"+relative,
            row.clean("title").ifBlank{row.clean("enddate")}+" · "+row.clean("enddate"),
            credit,"Bing daily wallpaper · personal use","https://www.bing.com/")
    }

internal fun picsumCandidates(json: JSONObject): List<WallpaperCandidate> =
    json.optJSONArray("items").objects().mapNotNull { row ->
        val id = row.clean("id")
        val width = row.optInt("width")
        val height = row.optInt("height")
        val author = row.clean("author")
        val page = row.clean("url")
        if (!id.matches(Regex("[0-9]+")) || width < 1200 || width <= height || author.isBlank()) return@mapNotNull null
        WallpaperCandidate(
            url = "https://picsum.photos/id/$id/1920/1080",
            title = "Photo by $author · #$id",
            creator = author,
            license = "Unsplash License via Picsum Photos",
            page = page.takeIf { it.startsWith("https://") } ?: "https://picsum.photos/"
        )
    }

internal fun clevelandCandidates(json: JSONObject): List<WallpaperCandidate> =
    json.optJSONArray("data").objects().mapNotNull { row ->
        if (!row.clean("share_license_status").equals("CC0", true)) return@mapNotNull null
        val images = row.optJSONObject("images") ?: return@mapNotNull null
        val chosen = images.optJSONObject("print") ?: images.optJSONObject("web") ?: return@mapNotNull null
        val url = chosen.clean("url")
        val width = chosen.optString("width").toIntOrNull() ?: chosen.optInt("width")
        val height = chosen.optString("height").toIntOrNull() ?: chosen.optInt("height")
        if (!url.startsWith("https://openaccess-cdn.clevelandart.org/") || width < 800 || width < height) return@mapNotNull null
        val id = row.clean("id")
        val creator = row.optJSONArray("creators").objects().firstOrNull()?.clean("description").orEmpty()
        val title = row.clean("title").take(120).ifBlank { "Artwork #$id" }
        WallpaperCandidate(
            url = url,
            title = "$title · $id",
            creator = creator.ifBlank { "Cleveland Museum of Art" },
            license = "CC0 · Cleveland Museum of Art",
            page = row.clean("url").takeIf { it.startsWith("https://") } ?: "https://www.clevelandart.org/art/$id"
        )
    }

internal fun locCandidates(json: JSONObject): List<WallpaperCandidate> =
    json.optJSONArray("results").objects().mapNotNull { row ->
        val advisory = row.clean("rights_advisory")
        val rightsList = row.optJSONArray("rights")?.let { arr -> (0 until arr.length()).joinToString(" ") { arr.optString(it) } }.orEmpty()
        val combinedRights = "$advisory $rightsList"
        if (!combinedRights.contains("no known restrictions", true)) return@mapNotNull null
        val imageUrls = row.optJSONArray("image_url")?.let { arr ->
            (0 until arr.length()).map { arr.optString(it).replaceFirst("http://", "https://") }
        }.orEmpty()
        val bestUrl = imageUrls.lastOrNull {
            it.startsWith("https://tile.loc.gov/") && (it.endsWith(".jpg", true) || it.contains(".jpg?", true))
        } ?: return@mapNotNull null
        val title = row.clean("title").take(120).ifBlank { return@mapNotNull null }
        val creator = row.optJSONArray("contributor")?.optString(0).orEmpty().ifBlank { "Library of Congress" }
        val page = row.clean("url").replaceFirst("http://", "https://").takeIf { it.startsWith("https://www.loc.gov/") }
            ?: "https://www.loc.gov/photos/"
        WallpaperCandidate(
            url = bestUrl,
            title = "$title · LOC",
            creator = creator,
            license = "No known restrictions · Library of Congress",
            page = page
        )
    }


/** Interval is measured from the last successful download, including across process restarts. */
fun wallpaperDelayMs(minutes:Int,lastSuccess:Long,now:Long):Long {
    if(minutes<=0)return Long.MAX_VALUE
    val period=minutes.coerceAtMost(1440)*60_000L
    if(lastSuccess<=0)return 0L
    return (period-(now-lastSuccess).coerceAtLeast(0L)).coerceIn(0L,period)
}
