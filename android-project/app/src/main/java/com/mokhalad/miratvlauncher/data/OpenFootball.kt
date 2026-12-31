package com.mokhalad.miratvlauncher.data

import com.mokhalad.miratvlauncher.settings.FavoriteTeam
import org.json.JSONObject
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** CC0 fixtures published by openfootball. Only competitions with a current-season
 * dataset are exposed; no stale prior-season rosters are presented as current. */
internal data class OpenLeague(val code:String,val name:String,val alternate:String,val zone:String,val count:Int,val calendarYear:Boolean=false) {
    fun season(day:LocalDate):String {
        if(calendarYear)return day.year.toString()
        val year=if(day.monthValue>=7)day.year else day.year-1
        return "$year-${((year+1)%100).toString().padStart(2,'0')}"
    }
    fun asLeague()=SportsLeague("of:$code",name,alternate)
}
internal val openLeagues=listOf(
    OpenLeague("en.1","English Premier League","Premier League","Europe/London",20),
    OpenLeague("en.2","English League Championship","EFL Championship","Europe/London",24),
    OpenLeague("es.1","Spanish La Liga","La Liga Primera División","Europe/Madrid",20),
    OpenLeague("de.1","German Bundesliga","Bundesliga","Europe/Berlin",18),
    OpenLeague("fr.1","French Ligue 1","Ligue 1","Europe/Paris",18),
    OpenLeague("it.1","Italian Serie A","Serie A Italy","Europe/Rome",20),
    OpenLeague("nl.1","Dutch Eredivisie","Eredivisie","Europe/Amsterdam",18),
    OpenLeague("pt.1","Portuguese Primeira Liga","Primeira Liga","Europe/Lisbon",18),
    OpenLeague("br.1","Brazilian Serie A","Brasileirão","America/Sao_Paulo",20,true)
)
internal fun openLeagueFor(id:String,name:String):OpenLeague? {
    if(id.startsWith("of:"))return openLeagues.firstOrNull{it.code==id.removePrefix("of:")}
    val title=Normalizer.normalize(name.lowercase(Locale.ROOT),Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
    return openLeagues.firstOrNull { candidate ->
        val aliases=when(candidate.code){
            "en.1"->listOf("english premier league","premier league")
            "en.2"->listOf("english league championship","english championship","efl championship")
            "es.1"->listOf("spanish la liga","la liga","spanish primera division")
            "de.1"->listOf("german bundesliga","bundesliga")
            "fr.1"->listOf("french ligue 1","ligue 1")
            "it.1"->listOf("italian serie a","serie a italy")
            "nl.1"->listOf("dutch eredivisie","eredivisie")
            "pt.1"->listOf("portuguese primeira liga","primeira liga")
            else->listOf("brazilian serie a","brazilian campeonato brasileiro serie a","brasileirao")
        }
        title.trim() in aliases
    }
}
private val teamAliases=mapOf(
    "brighton hove albion" to "brighton", "wolverhampton wanderers" to "wolves", "tottenham hotspur" to "tottenham",
    "queens park rangers" to "qpr", "west bromwich albion" to "west brom",
    "club atletico de madrid" to "atletico madrid", "atletico de madrid" to "atletico madrid",
    "real sociedad de futbol" to "real sociedad","real betis balompie" to "real betis","rc celta de vigo" to "celta vigo",
    "rc deportivo la coruna" to "deportivo la coruna","rcd espanyol de barcelona" to "espanyol","rayo vallecano de madrid" to "rayo vallecano",
    "real racing club de santander" to "racing santander","athletic club" to "athletic bilbao",
    "bayern munchen" to "bayern munich","borussia monchengladbach" to "monchengladbach","bayer 04 leverkusen" to "bayer leverkusen",
    "1 koln" to "koln","cologne" to "koln","1 union berlin" to "union berlin","1 fsv mainz 05" to "mainz",
    "hamburger sv" to "hamburg","sv werder bremen" to "werder bremen","tsg 1899 hoffenheim" to "hoffenheim",
    "paris saint germain" to "psg","olympique lyonnais" to "lyon","olympique de marseille" to "marseille",
    "lille osc" to "lille","ogc nice" to "nice","as monaco" to "monaco","stade rennais 1901" to "rennes",
    "stade brestois 29" to "brest","racing club de lens" to "lens","rc strasbourg alsace" to "strasbourg",
    "fc internazionale milano" to "inter milan","internazionale milano" to "inter milan","internazionale" to "inter milan",
    "acf fiorentina" to "fiorentina","atalanta bc" to "atalanta","bologna 1909" to "bologna","cagliari calcio" to "cagliari",
    "ss lazio" to "lazio","ssc napoli" to "napoli","us lecce" to "lecce","us sassuolo calcio" to "sassuolo",
    "udinese calcio" to "udinese","genoa cfc" to "genoa","frosinone calcio" to "frosinone","parma calcio 1913" to "parma",
    "sport lisboa e benfica" to "benfica","sporting clube de portugal" to "sporting cp","sporting clube de braga" to "braga",
    "vitoria guimaraes" to "vitoria guimaraes","feyenoord rotterdam" to "feyenoord","nec" to "nec nijmegen"
)
internal fun teamKey(name:String):String {
    val words=Normalizer.normalize(name.lowercase(Locale.ROOT),Normalizer.Form.NFD).replace(Regex("\\p{M}+"),"")
        .replace("&"," ").replace(Regex("[^a-z0-9]+")," ").trim().split(" ").filterNot{it in setOf("fc","afc","cf","ac","sc","ca","as","ud","sv","fk","and")}
    val normalized=words.joinToString(" ")
    return teamAliases[normalized]?:normalized
}
fun sameFavoriteTeam(a:FavoriteTeam,b:FavoriteTeam):Boolean =
    a.id==b.id || (teamKey(a.name).isNotBlank() && teamKey(a.name)==teamKey(b.name) &&
        (a.leagueId==b.leagueId || a.league.equals(b.league,true) ||
            (openLeagueFor(a.leagueId,a.league)?.code?.let{it==openLeagueFor(b.leagueId,b.league)?.code}==true)))
internal fun openTeamId(code:String,name:String)="of:$code:${teamKey(name).replace(' ','-').take(100)}"
internal data class OpenMatch(val date:LocalDate,val time:String,val home:String,val away:String,val score:String)
internal fun rosterFromMatches(league:OpenLeague, matches:List<OpenMatch>, sportsTeams:List<FavoriteTeam>, leagueId:String=league.asLeague().id):List<FavoriteTeam>{
    val names=matches.flatMap{listOf(it.home,it.away)}.filter{teamKey(it).isNotBlank()}.distinctBy(::teamKey)
    return names.map{name->
        val known=sportsTeams.firstOrNull{teamKey(it.name)==teamKey(name)}
        // Stable openfootball IDs keep newly selected teams valid even if an artwork source is offline.
        FavoriteTeam(openTeamId(league.code,name),name,leagueId,league.name,known?.badge.orEmpty())
    }.sortedBy{it.name}
}

internal object OpenFootball {
    private data class Cached(val time:Long,val matches:List<OpenMatch>)
    private val cache=ConcurrentHashMap<String,Cached>()
    suspend fun matches(league:OpenLeague, day:LocalDate=LocalDate.now()):List<OpenMatch> = withContext(Dispatchers.IO) {
        val key="${league.season(day)}/${league.code}"
        cache[key]?.takeIf{System.currentTimeMillis()-it.time<60*60_000L}?.let{return@withContext it.matches}
        try{
            val json=PublicHttp.json("https://raw.githubusercontent.com/openfootball/football.json/master/$key.json")
            val rows=json.getJSONArray("matches")
            val matches=(0 until rows.length()).mapNotNull{i->
                val row=rows.optJSONObject(i)?:return@mapNotNull null
                val date=runCatching{LocalDate.parse(row.optString("date"))}.getOrNull()?:return@mapNotNull null
                val home=row.optString("team1");val away=row.optString("team2")
                if(home.isBlank()||away.isBlank())return@mapNotNull null
                val score=row.optJSONObject("score")?.optJSONArray("ft")?.takeIf{it.length()==2}?.let{"${it.optInt(0)} – ${it.optInt(1)}"}.orEmpty()
                OpenMatch(date,row.optString("time"),home,away,score)
            }
            require(matches.isNotEmpty()){"No current-season fixtures"}
            cache[key]=Cached(System.currentTimeMillis(),matches)
            matches
        }catch(c:kotlinx.coroutines.CancellationException){throw c}catch(e:Exception){
            cache[key]?.matches ?: throw e
        }
    }
    fun todaysFixtures(league: OpenLeague, matches: List<OpenMatch>, teams: List<FavoriteTeam>,
                       today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<Fixture> =
        upcomingFixtures(league, matches, teams, today, today, zone)

    fun upcomingFixtures(league: OpenLeague, matches: List<OpenMatch>, teams: List<FavoriteTeam>,
                         today: LocalDate, through: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<Fixture> {
        val selected=teams.map{teamKey(it.name)}.toSet()
        return matches.mapNotNull { m->
            val home=teamKey(m.home);val away=teamKey(m.away)
            if(home !in selected && away !in selected)return@mapNotNull null
            val local=runCatching { m.date.atTime(LocalTime.parse(m.time)).atZone(ZoneId.of(league.zone)).withZoneSameInstant(zone) }.getOrNull()
            val date = local?.toLocalDate() ?: m.date
            if (date < today || date > through) return@mapNotNull null
            Fixture("of:${league.code}:${m.date}:$home:$away",m.home,m.away,local?.format(DateTimeFormatter.ofPattern("HH:mm"))?:"—",
                league.name,m.score,teams.firstOrNull{teamKey(it.name)==home}?.badge.orEmpty(),teams.firstOrNull{teamKey(it.name)==away}?.badge.orEmpty(), date)
        }
    }
}
