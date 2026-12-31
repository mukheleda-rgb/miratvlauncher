package com.mokhalad.miratvlauncher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.LinearProgressIndicator
import coil.compose.AsyncImage
import java.time.ZonedDateTime
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.mokhalad.miratvlauncher.MainViewModel
import com.mokhalad.miratvlauncher.data.*
import com.mokhalad.miratvlauncher.device.ByteFormatter
import com.mokhalad.miratvlauncher.device.DeviceInfoSnapshot
import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.theme.MiraPalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

fun widgetLabel(id: HomeWidget, ar: Boolean): String = when (id) {
    HomeWidget.MATCHES -> if (ar) "مباريات الفرق المفضلة" else "Favorite team matches"
    HomeWidget.PRAYER -> if (ar) "أوقات الصلاة" else "Prayer times"
    HomeWidget.NEWS -> if (ar) "الأخبار" else "News"
    HomeWidget.WEATHER -> if (ar) "الطقس" else "Weather"
    HomeWidget.DEVICE -> if (ar) "حالة التلفاز" else "TV status"
    HomeWidget.DATE -> if (ar) "التاريخ" else "Date"
    HomeWidget.MEDIA -> if (ar) "التحكم بالوسائط" else "Media controls"
    HomeWidget.RECOMMENDATIONS -> if (ar) "ترشيحات الأفلام والمسلسلات" else "Movie and series picks"
}
private fun widgetIcon(id: HomeWidget): ImageVector = when (id) {
    HomeWidget.MATCHES -> Icons.Default.SportsSoccer
    HomeWidget.PRAYER -> Icons.Default.AccessTime
    HomeWidget.NEWS -> Icons.Default.Article
    HomeWidget.WEATHER -> Icons.Default.WbSunny
    HomeWidget.DEVICE -> Icons.Default.Tv
    HomeWidget.DATE -> Icons.Default.CalendarToday
    HomeWidget.MEDIA -> Icons.Default.PlayCircle
    HomeWidget.RECOMMENDATIONS -> Icons.Default.Movie
}

private data class FeedState<T>(val value: T? = null, val loading: Boolean = true, val error: Boolean = false, val updatedAt: Long = 0L)
@Composable
private fun <T> rememberFeed(key: Any, interval: Long, fetch: suspend () -> T): FeedState<T> {
    val latest by rememberUpdatedState(fetch)
    var result by remember(key) { mutableStateOf(FeedState<T>()) }
    LaunchedEffect(key) {
        while (true) {
            result = result.copy(loading = true)
            try { result = FeedState(latest(), false, false, System.currentTimeMillis()) }
            catch (c: CancellationException) { throw c }
            catch (_: Exception) { result = result.copy(loading = false, error = true) }
            delay(if (result.error) minOf(interval, 3 * 60_000L) else interval)
        }
    }
    return result
}

@Composable
fun HomeWidgets(settings: MiraSettings, palette: MiraPalette, ar: Boolean, info: DeviceInfoSnapshot,
                modifier: Modifier = Modifier, sportsKey:String="", onConfigure: (HomeWidget) -> Unit) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) { while (true) { today = LocalDate.now(); delay(60_000) } }
    LazyColumn(modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)) {
        items(HomeWidget.entries.filter { it in settings.visibleWidgets && it != HomeWidget.WEATHER }, key = { it.name }) { id ->
            Column(Modifier.fillMaxWidth().background(palette.surface.copy(alpha = settings.widgetOpacity), RoundedCornerShape(18.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(onClick = { onConfigure(id) }, onLongClick = { onConfigure(id) },
                    modifier = Modifier.fillMaxWidth().remoteReleaseClick({ onConfigure(id) }, { onConfigure(id) }),
                    colors = ClickableSurfaceDefaults.colors(containerColor = palette.surfaceElevated.copy(alpha = .5f), focusedContainerColor = palette.surfaceElevated),
                    border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = RoundedCornerShape(12.dp))),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp))) {
                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(widgetIcon(id), null, tint = palette.primary, modifier = Modifier.size(22.dp))
                        Text(widgetLabel(id, ar), color = palette.textPrimary, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.Settings, if (ar) "إعدادات الودجت" else "Widget settings", tint = palette.textSecondary, modifier = Modifier.size(17.dp))
                    }
                }
                when (id) {
                    HomeWidget.MATCHES -> MatchesWidget(settings, today, ar, palette,sportsKey)
                    HomeWidget.PRAYER -> PrayerWidget(settings, today, ar, palette)
                    HomeWidget.NEWS -> NewsWidget(settings, ar, palette)
                    HomeWidget.WEATHER -> Unit
                    HomeWidget.MEDIA -> MediaPlaybackWidget(palette, ar, showArtwork = true)
                    HomeWidget.RECOMMENDATIONS -> ScreenRecommendationsWidget(palette, ar)
                    HomeWidget.DEVICE -> {
                        Text(if (ar) "المساحة المتاحة" else "Free storage", color = palette.textSecondary, fontSize = 12.sp)
                        Text("${ByteFormatter.format(info.storageAvailableBytes)} / ${ByteFormatter.format(info.storageTotalBytes)}", color = palette.textPrimary, fontSize = 15.sp)
                        Text(if (ar) "الذاكرة المتاحة" else "Free RAM", color = palette.textSecondary, fontSize = 12.sp)
                        Text(ByteFormatter.format(info.ramAvailableBytes), color = palette.textPrimary, fontSize = 15.sp)
                    }
                    HomeWidget.DATE -> Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", if (ar) Locale("ar") else Locale.ENGLISH)), color = palette.textPrimary, fontSize = 18.sp)
                }
            }
        }
    }
}

@Composable private fun <T> FeedNotice(result: FeedState<T>, ar: Boolean, palette: MiraPalette) {
    if (result.loading && result.value == null) Text(if (ar) "جاري التحميل…" else "Loading…", color = palette.textSecondary, fontSize = 12.sp)
    if (result.error) Text(if (ar) "تعذر تحديث البيانات" else "Couldn't update data", color = palette.textSecondary, fontSize = 12.sp)
}
@Composable private fun MatchesWidget(
    settings: MiraSettings, today: LocalDate, ar: Boolean, palette: MiraPalette,
    sportsKey: String, compact: Boolean = false
) {
    if (settings.favoriteTeams.isEmpty()) {
        Text(if (ar) "اختر فريقاً أو أكثر من إعدادات الودجت" else "Choose one or more favorite teams",
            color = palette.textSecondary, fontSize = 12.sp)
        return
    }
    val result = rememberFeed(Triple(settings.favoriteTeams, today, sportsKey), 30 * 60_000L) {
        DashboardFeeds.matches(settings.favoriteTeams, today, sportsKey)
    }
    FeedNotice(result, ar, palette)
    val fixtures = result.value.orEmpty()
    val index = rotatingMatchIndex(fixtures)
    val fixture = fixtures.getOrNull(index)
    if (fixture != null) {
        Column(
            Modifier.fillMaxWidth().testTag("matches-rotating-card"),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (settings.showTeamBadges) MatchTeamBadge(fixture.homeBadge, fixture.home, palette.primary,
                    if (compact) 22.dp else 30.dp)
                Text("${fixture.home} – ${fixture.away}", color = palette.textPrimary,
                    fontSize = if (compact) 12.sp else 15.sp, maxLines = 2,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).testTag("matches-current-fixture"))
                if (settings.showTeamBadges) MatchTeamBadge(fixture.awayBadge, fixture.away, palette.primary,
                    if (compact) 22.dp else 30.dp)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${fixture.displayTime(today)} · ${fixture.score.ifBlank { fixture.league }}",
                    color = palette.primary, fontSize = if (compact) 10.sp else 12.sp,
                    maxLines = if (compact) 2 else 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f))
                Text("${index + 1}/${fixtures.size}", color = palette.textSecondary,
                    fontSize = 10.sp, maxLines = 1, modifier = Modifier.testTag("matches-page"))
            }
            if (fixtures.size > 1) LinearProgressIndicator(
                progress = { (index + 1).toFloat() / fixtures.size },
                color = palette.primary, trackColor = palette.surfaceElevated,
                modifier = Modifier.fillMaxWidth().height(2.dp)
            )
        }
    } else if (result.value != null) {
        Text(if (ar) "لا توجد مباريات مؤكدة خلال 7 أيام" else "No confirmed matches in the next 7 days",
            color = palette.textSecondary, fontSize = 12.sp)
    }
    if (!compact) Text(
        if (ar) "OpenFootball + TheSportsDB · تختلف التغطية حسب الدوري"
        else "OpenFootball + TheSportsDB · coverage varies by league",
        color = palette.textSecondary, fontSize = 10.sp
    )
}
@Composable private fun PrayerWidget(settings: MiraSettings, today: LocalDate, ar: Boolean, palette: MiraPalette) {
    val result = rememberFeed(listOf(settings.widgetCity,settings.widgetCountry,settings.prayerMethod,settings.prayerSchool,today), 60 * 60_000L) {
        DashboardFeeds.prayer(settings.widgetCity,settings.widgetCountry,settings.prayerMethod,settings.prayerSchool,today)
    }
    Text("${settings.widgetCity}, ${settings.widgetCountry}", color = palette.primary, fontSize = 12.sp)
    FeedNotice(result, ar, palette)
    val arabic = mapOf("Fajr" to "الفجر","Sunrise" to "الشروق","Dhuhr" to "الظهر","Asr" to "العصر","Maghrib" to "المغرب","Isha" to "العشاء")
    result.value?.today.orEmpty().forEach { prayer ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if(ar) arabic[prayer.key] ?: prayer.key else prayer.key, color=palette.textPrimary, fontSize=13.sp)
            Text(prayer.time, color=palette.textPrimary, fontSize=13.sp)
        }
    }
    var now by remember{mutableStateOf(ZonedDateTime.now())}
    LaunchedEffect(Unit){while(true){now=ZonedDateTime.now();delay(1000L)}}
    result.value?.let{schedule->prayerCountdown(schedule.prayers,now)?.let{countdown->
        val h=countdown.seconds/3600;val m=countdown.seconds%3600/60;val sec=countdown.seconds%60
        Text((if(ar)"الصلاة القادمة: " else "Next prayer: ")+(if(ar)arabic[countdown.next.key]?:countdown.next.key else countdown.next.key),color=palette.primary,fontSize=13.sp)
        Text(String.format(Locale.US,"%02d:%02d:%02d",h,m,sec),color=palette.textPrimary,fontSize=17.sp)
        LinearProgressIndicator(progress={countdown.progress},modifier=Modifier.fillMaxWidth(),color=palette.primary,trackColor=palette.surfaceElevated)
    }}
    Text(if (ar) "AlAdhan · توقيت محسوب وقد يختلف محلياً" else "AlAdhan · calculated, may differ locally", color = palette.textSecondary, fontSize = 10.sp)
}
/** Stable, readable category colors in both appearance modes. */
internal fun newsCategoryColor(category: NewsCategory, dark: Boolean): Color = when (category) {
    NewsCategory.SPORT -> if (dark) Color(0xFF86E5A0) else Color(0xFF176637)
    NewsCategory.ECONOMY -> if (dark) Color(0xFFFFD16C) else Color(0xFF805100)
    NewsCategory.TECHNOLOGY -> if (dark) Color(0xFF82CCFF) else Color(0xFF155D90)
    NewsCategory.HEALTH -> if (dark) Color(0xFFFFA4B3) else Color(0xFFA12746)
    NewsCategory.CULTURE -> if (dark) Color(0xFFD3B7FF) else Color(0xFF6C3EAA)
    NewsCategory.WORLD -> if (dark) Color(0xFFFFAC85) else Color(0xFF9A3A17)
    NewsCategory.GENERAL -> if (dark) Color(0xFFADE1DF) else Color(0xFF275E60)
}

@Composable
internal fun rotatingNewsIndex(headlines: List<NewsHeadline>, seconds: Int): Int {
    // Keep the current position across transient refreshes; reset only when the queue changes.
    var index by remember(headlines) { mutableIntStateOf(0) }
    LaunchedEffect(headlines, seconds) {
        if (headlines.size < 2) return@LaunchedEffect
        while (true) {
            delay(seconds.coerceIn(5, 60) * 1000L)
            index = newsIndex(index, headlines.size)
        }
    }
    return index
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun NewsWidget(settings: MiraSettings, ar: Boolean, palette: MiraPalette, compact: Boolean = false) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    val sources = settings.effectiveNewsSources()
    val result = rememberFeed(sources, 20 * 60_000L) { DashboardFeeds.news(sources) }
    FeedNotice(result, ar, palette)
    val headlines = result.value.orEmpty()
    val index = rotatingNewsIndex(headlines, settings.newsRotationSeconds)
    val news = headlines.getOrNull(index)
    if (news != null) {
        val accent = newsCategoryColor(news.category, palette.isDark)
        val ticker = settings.newsDisplayMode == NewsDisplayMode.TICKER
        Surface(
            onClick = { failed = !openWeb(context, news.link) },
            modifier = Modifier.fillMaxWidth().testTag("news-rotating-card")
                .semantics { contentDescription = "${news.source.label(ar)}: ${news.title}" },
            colors = ClickableSurfaceDefaults.colors(
                containerColor = palette.surfaceElevated.copy(alpha = .38f),
                focusedContainerColor = palette.surfaceElevated
            ),
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
            border = ClickableSurfaceDefaults.border(
                focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = RoundedCornerShape(8.dp))
            )
        ) {
            Column(Modifier.fillMaxWidth().padding(if (compact) 5.dp else 9.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(7.dp).background(accent, RoundedCornerShape(8.dp)))
                    Text(news.category.label(ar), color = accent, fontSize = 10.sp, maxLines = 1)
                    Text(news.source.label(ar), color = palette.textSecondary,
                        fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    if (!compact) Text("${index + 1}/${headlines.size}", color = palette.textSecondary, fontSize = 10.sp)
                }
                Text(news.title, color = accent,
                    fontSize = if (compact) 12.sp else 14.sp,
                    maxLines = if (ticker) 1 else if (compact) 2 else 3,
                    overflow = if (ticker) TextOverflow.Clip else TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().testTag("news-current-headline")
                        .then(if (ticker) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier))
                if (!compact) {
                    LinearProgressIndicator(
                        progress = { (index + 1).toFloat() / headlines.size },
                        color = accent, trackColor = palette.surfaceElevated,
                        modifier = Modifier.fillMaxWidth().height(2.dp)
                    )
                }
            }
        }
    }
    if (failed) Text(if (ar) "لا يوجد متصفح لفتح الخبر" else "No browser available",
        color = palette.textSecondary, fontSize = 11.sp)
}
@Composable
private fun TeamBadge(url:String){
    if(url.startsWith("https://")) AsyncImage(model=url,contentDescription=null,modifier=Modifier.size(26.dp))
}
@Composable
fun HeaderWeather(settings:MiraSettings,ar:Boolean,palette:MiraPalette,onConfigure:()->Unit){
    val result=rememberFeed(listOf(settings.weatherCity,settings.weatherCountry,settings.weatherFahrenheit),30*60_000L){
        DashboardFeeds.weather(settings.weatherCity,settings.weatherCountry,settings.weatherFahrenheit)
    }
    val weather=result.value
    val icon=when(weather?.descriptionCode ?: -1){0->Icons.Default.WbSunny;in 51..99->Icons.Default.Grain;else->Icons.Default.Cloud}
    Surface(onClick=onConfigure,onLongClick=onConfigure,modifier=Modifier.testTag("mira-weather").remoteReleaseClick(onConfigure,onConfigure),
        colors=ClickableSurfaceDefaults.colors(containerColor=androidx.compose.ui.graphics.Color.Transparent,focusedContainerColor=palette.surfaceElevated.copy(alpha=LocalButtonOpacity.current)),
        border=ClickableSurfaceDefaults.border(focusedBorder=Border(BorderStroke(2.dp,palette.focusBorder),shape=RoundedCornerShape(12.dp))),
        shape=ClickableSurfaceDefaults.shape(RoundedCornerShape(12.dp))){
        Row(Modifier.padding(horizontal=6.dp,vertical=3.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
            Icon(icon,if(ar)"الطقس" else "Weather",tint=palette.primary,modifier=Modifier.size(22.dp))
            Column(horizontalAlignment=Alignment.End){
                Text(weather?.temperature ?: "—",color=palette.textPrimary,fontSize=20.sp)
                Text(weather?.city ?: if(result.error) (if(ar)"غير متاح" else "Unavailable") else settings.weatherCity,color=palette.textSecondary,fontSize=10.sp,maxLines=1)
            }
        }
    }
}

@Composable
fun WidgetSettingsPanel(id: HomeWidget, settings: MiraSettings, palette: MiraPalette, ar: Boolean,
                        viewModel: MainViewModel, onDismiss: () -> Unit) {
    fun l(a: String, e: String) = if(ar) a else e
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<FavoriteTeam>>(emptyList()) }
    var error by remember { mutableStateOf(false) }
    val storedCity=if(id==HomeWidget.WEATHER)settings.weatherCity else settings.widgetCity
    val storedCountry=if(id==HomeWidget.WEATHER)settings.weatherCountry else settings.widgetCountry
    var city by remember(storedCity){mutableStateOf(storedCity)}
    var country by remember(storedCountry){mutableStateOf(storedCountry)}
    var detecting by remember{mutableStateOf(false)}
    var detectError by remember{mutableStateOf(false)}
    fun saveCity(c:String,k:String) { viewModel.updateSettings{if(id==HomeWidget.WEATHER)it.copy(weatherCity=c,weatherCountry=k) else it.copy(widgetCity=c,widgetCountry=k)} }
    var leagues by remember{mutableStateOf<List<SportsLeague>>(emptyList())}
    var league by remember{mutableStateOf<SportsLeague?>(null)}
    var leagueFilter by remember{mutableStateOf("")}
    var leaguePage by remember{mutableIntStateOf(0)}
    var teamPage by remember{mutableIntStateOf(0)}
    var teamFilter by remember{mutableStateOf("")}
    var directory by remember{mutableStateOf<DashboardFeeds.TeamDirectory?>(null)}
    val sportsKey by viewModel.sportsKey.collectAsStateWithLifecycle()
    var keyInput by remember(sportsKey){mutableStateOf(sportsKey)}
    var loadingLeagues by remember{mutableStateOf(false)}
    var leagueError by remember{mutableStateOf(false)}
    fun loadLeagues(){
        if(loadingLeagues)return
        loadingLeagues=true;leagueError=false
        scope.launch{try{leagues=DashboardFeeds.leagues(sportsKey)}catch(c:CancellationException){throw c}catch(_:Exception){leagueError=true}finally{loadingLeagues=false}}
    }
    LaunchedEffect(id,sportsKey){if(id==HomeWidget.MATCHES)loadLeagues()}
    fun openLeague(selected:SportsLeague){
        if(searching)return
        league=selected;searching=true;error=false;results=emptyList();teamPage=0;teamFilter="";directory=null
        scope.launch{try{directory=DashboardFeeds.leagueTeams(selected,sportsKey);results=directory?.teams.orEmpty()}catch(c:CancellationException){throw c}catch(_:Exception){error=true}finally{searching=false}}
    }
    fun search(q: String) {
        if (searching || q.trim().length < 2) return
        query = q; league=null; teamPage=0; teamFilter="";directory=null; searching = true; error = false;results=emptyList()
        scope.launch {
            try { results = DashboardFeeds.searchTeams(q,sportsKey) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = true; results = emptyList() }
            finally { searching = false }
        }
    }
    FloatingMenu(widgetLabel(id,ar),palette,ar,onDismiss) {
        if (id == HomeWidget.MEDIA) MediaAccessSettings(palette, ar)
        if (id == HomeWidget.RECOMMENDATIONS) HeroRecommendationsSettings(viewModel, palette, ar)

        if (id == HomeWidget.MATCHES) {
            Text(l("الفرق المختارة", "Selected teams") + " (${settings.favoriteTeams.size})", color = palette.primary)
            settings.favoriteTeams.forEach { team ->
                Button(onClick = { viewModel.updateSettings { it.copy(favoriteTeams = it.favoriteTeams.filterNot { f -> f.id == team.id }) } }, modifier = Modifier.fillMaxWidth()) {
                    if(settings.showTeamBadges) TeamBadge(team.badge); Text(team.name, Modifier.weight(1f)); Icon(Icons.Default.RemoveCircleOutline, l("إزالة","Remove"))
                }
            }
            ExpandableSearchField(query,{query=it.take(70)},l("اسم الفريق بالإنجليزية","Team name in English"),palette,Modifier.fillMaxWidth(),ar)
            if(query.isNotBlank()) Button(onClick={search(query)},enabled=!searching && query.trim().length>=2) { Text(if(searching) l("جاري البحث…","Searching…") else l("بحث","Search")) }
            Button(onClick={viewModel.updateSettings{it.copy(showTeamBadges=!it.showTeamBadges)}}){Text((if(settings.showTeamBadges)"✓ " else "")+l("شعارات الفرق والمنتخبات","Team and national badges"))}
            Text(l("الدوريات والبطولات","Leagues & competitions"),color=palette.primary)
            if(league!=null){
                Button(onClick={league=null;results=emptyList();teamPage=0;teamFilter="";directory=null},enabled=!searching){Text(l("رجوع للدوريات","Back to leagues"))}
                Text(league?.name.orEmpty(),color=palette.primary)
                if(searching)Text(l("تحميل فرق الموسم الحالي…","Loading current-season teams…"),color=palette.textSecondary)
                else if(directory!=null){
                    Text(l("عدد الفرق المتاحة: ${results.size}","Available teams: ${results.size}"),color=palette.primary)
                    if(directory?.fullRoster==true)Text(l("قائمة الموسم الحالي · OpenFootball","Current-season roster · OpenFootball"),fontSize=12.sp,color=palette.textSecondary)
                    else Text(l("قد تكون القائمة جزئية؛ التغطية تختلف حسب الدوري.","Roster may be partial; coverage varies by competition."),fontSize=12.sp,color=palette.textSecondary)
                    ExpandableSearchField(teamFilter,{teamFilter=it;teamPage=0},l("بحث ضمن فرق الدوري","Filter this league"),palette,Modifier.fillMaxWidth(),ar)
                }
            }else{
                ExpandableSearchField(leagueFilter,{leagueFilter=it.take(70);leaguePage=0},l("بحث عن دوري أو بطولة","Find league or competition"),palette,Modifier.fillMaxWidth(),ar)
                if(loadingLeagues)Text(l("تحميل الدوريات…","Loading leagues…"),color=palette.textSecondary)
                if(leagueError)Button(onClick={loadLeagues()}){Text(l("تعذر التحميل؛ إعادة المحاولة","Retry leagues"))}
                val filtered=leagues.filter{it.name.contains(leagueFilter,true)||it.alternate.contains(leagueFilter,true)}
                filtered.drop(leaguePage*15).take(15).forEach{entry->Button(onClick={openLeague(entry)},enabled=!searching,modifier=Modifier.fillMaxWidth()){Text(entry.name)}}
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    Button(onClick={leaguePage--},enabled=leaguePage>0){Text(l("السابق","Previous"))}
                    Button(onClick={leaguePage++},enabled=(leaguePage+1)*15<filtered.size){Text(l("التالي","Next"))}
                }
                Text(l("OpenFootball يغطي الدوريات الرئيسية؛ تغطية الفرق الأخرى والمنتخبات تعتمد على TheSportsDB.","OpenFootball covers major leagues; other clubs and national teams depend on TheSportsDB."),fontSize=12.sp,color=palette.textSecondary)
                Text(l("مفتاح رياضي اختياري للدوريات غير المغطاة","Optional sports key for other leagues"),fontSize=12.sp,color=palette.textSecondary)
                OutlinedTextField(keyInput,{keyInput=it.take(100)},label={Text("TheSportsDB API key")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
                Button(onClick={viewModel.setSportsKey(keyInput);results=emptyList();teamPage=0;teamFilter=""},enabled=!searching){Text(l("حفظ / إزالة المفتاح الرياضي","Save / clear sports key"))}
            }
            if(error) Text(l("تعذر البحث لدى المصدر","Search provider unavailable"),color=palette.textSecondary)
            else if(!searching && (query.isNotBlank() || league!=null) && results.isEmpty()) Text(l("لا نتائج معروضة","No results shown"),color=palette.textSecondary,fontSize=12.sp)
            val filteredTeams=results.filter{it.name.contains(teamFilter,true)}
            val pageSize=24
            filteredTeams.drop(teamPage*pageSize).take(pageSize).forEach { team ->
                val chosen=settings.favoriteTeams.any{sameFavoriteTeam(it,team)}
                Button(onClick={viewModel.updateSettings { s -> s.copy(favoriteTeams=if(chosen) s.favoriteTeams.filterNot{sameFavoriteTeam(it,team)} else (s.favoriteTeams+team).take(12)) } }, modifier=Modifier.fillMaxWidth(), enabled=chosen||settings.favoriteTeams.size<12){
                    if(settings.showTeamBadges) TeamBadge(team.badge); Text(team.name,Modifier.weight(1f)); Icon(if(chosen) Icons.Default.Check else Icons.Default.Add,null)
                }
            }
            if(filteredTeams.size>pageSize)Row(horizontalArrangement=Arrangement.spacedBy(5.dp),verticalAlignment=Alignment.CenterVertically){
                Button(onClick={teamPage--},enabled=teamPage>0){Text(l("السابق","Previous"))}
                Text("${teamPage+1}/${(filteredTeams.size+pageSize-1)/pageSize}",color=palette.textSecondary)
                Button(onClick={teamPage++},enabled=(teamPage+1)*pageSize<filteredTeams.size){Text(l("التالي","Next"))}
            }
        }
        if(id==HomeWidget.PRAYER || id==HomeWidget.WEATHER){
            OutlinedTextField(value=city,onValueChange={city=it.take(60)},label={Text(l("المدينة","City"))},singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(value=country,onValueChange={country=it.take(60)},label={Text(l("الدولة","Country"))},singleLine=true,modifier=Modifier.fillMaxWidth())
            Button(onClick={saveCity(city.trim(),country.trim())},enabled=city.isNotBlank()&&country.isNotBlank()){Text(l("حفظ المدينة","Save city"))}
            Text(l("الكشف التقريبي يرسل عنوان IP لمزوّد تحديد المدينة؛ يمكنك الكتابة بدلاً منه.","Approximate detection uses an IP geolocation provider; manual entry is available."),fontSize=11.sp,color=palette.textSecondary)
            Button(onClick={detecting=true;detectError=false;scope.launch{
                try{val place=DashboardFeeds.detectCity();city=place.city;country=place.country;saveCity(city,country)}
                catch(c:CancellationException){throw c}catch(_:Exception){detectError=true}finally{detecting=false}
            }},enabled=!detecting){Text(if(detecting)l("جاري الكشف…","Detecting…")else l("اكتشاف المدينة تلقائياً","Detect city automatically"))}
            if(detectError)Text(l("تعذر الكشف؛ أدخل المدينة يدوياً","Detection failed; enter city manually"),color=palette.textSecondary)
            if(id==HomeWidget.WEATHER)Button(onClick={viewModel.updateSettings{it.copy(weatherFahrenheit=!it.weatherFahrenheit)}}){Text(if(settings.weatherFahrenheit)"°F · Fahrenheit" else "°C · Celsius")}

        }
        if(id==HomeWidget.PRAYER){
            Text(l("طريقة الحساب","Calculation method"),color=palette.primary)
            listOf(0 to l("الجعفري","Jafari"),3 to l("رابطة العالم الإسلامي","Muslim World League"),4 to l("أم القرى","Umm al-Qura"),5 to l("الهيئة المصرية","Egyptian authority"),1 to l("كراتشي","Karachi"),7 to l("طهران","Tehran")).forEach{(method,label)->
                Button(onClick={viewModel.updateSettings{it.copy(prayerMethod=method)}}){Text((if(settings.prayerMethod==method)"✓ " else "")+label)}
            }
            Button(onClick={viewModel.updateSettings{it.copy(prayerSchool=1-it.prayerSchool)}}){Text(if(settings.prayerSchool==0) l("العصر: قياسي","Asr: standard") else l("العصر: حنفي","Asr: Hanafi"))}
        }
        if (id == HomeWidget.NEWS) {
            Text(l("طريقة عرض الأخبار", "News display"), color = palette.primary)
            Choices(NewsDisplayMode.entries, settings.newsDisplayMode, { mode ->
                if (mode == NewsDisplayMode.CARDS) l("بطاقات متغيرة", "Rotating cards")
                else l("شريط متحرك", "Scrolling ticker")
            }) { mode -> viewModel.updateSettings { it.copy(newsDisplayMode = mode) } }
            NumberControl(l("مدة عرض الخبر بالثواني", "Seconds per headline"),
                settings.newsRotationSeconds, 5..60, 5) { seconds ->
                viewModel.updateSettings { it.copy(newsRotationSeconds = seconds) }
            }
            val selected = settings.effectiveNewsSources()
            Text(l("مصادر الأخبار (اختيار متعدد)", "News sources (multiple selection)") +
                " (${selected.size})", color = palette.primary)
            NewsSource.entries.sortedWith(compareBy<NewsSource> { it.name.endsWith("ENGLISH") }
                .thenBy { it.ordinal }).forEach { source ->
                val chosen = source in selected
                Button(onClick = {
                    viewModel.updateSettings { current ->
                        val active = current.effectiveNewsSources()
                        val updated = if (source in active) active - source else active + source
                        if (updated.isEmpty()) current else current.copy(newsSources = updated)
                    }
                }, enabled = !chosen || selected.size > 1, modifier = Modifier.fillMaxWidth()) {
                    Text(source.label(ar), Modifier.weight(1f))
                    Icon(if (chosen) Icons.Default.Check else Icons.Default.Add,
                        if (chosen) l("محدد", "Selected") else l("إضافة", "Add"))
                }
            }
        }
        Button(onClick={viewModel.updateSettings{if(id==HomeWidget.WEATHER)it.copy(showWeatherCard=false)else it.copy(visibleWidgets=it.visibleWidgets-id)};onDismiss()}){Text(if(id==HomeWidget.WEATHER)l("إخفاء الطقس","Hide weather")else l("إخفاء هذه الودجت","Hide this widget"))}
    }
}

/** Compact variants use the same live providers and settings as the classic dashboard. */
@Composable
internal fun DesignWidgetBody(
    id: HomeWidget, settings: MiraSettings, palette: MiraPalette, ar: Boolean,
    info: DeviceInfoSnapshot, sportsKey: String
) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            delay(60_000L)
        }
    }
    when (id) {
        HomeWidget.MATCHES -> MatchesWidget(settings, today, ar, palette, sportsKey, compact = true)
        HomeWidget.PRAYER -> DesignPrayer(settings, palette, ar, timeline = false)
        HomeWidget.NEWS -> NewsWidget(settings, ar, palette, compact = true)
        HomeWidget.DEVICE -> Text(
            ByteFormatter.format(info.storageAvailableBytes),
            fontSize = 18.sp, color = palette.textPrimary
        )
        HomeWidget.DATE -> Text(
            today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", if (ar) Locale("ar") else Locale.ENGLISH)),
            fontSize = 16.sp, color = palette.textPrimary
        )
        HomeWidget.WEATHER -> Unit
        HomeWidget.MEDIA -> MediaPlaybackWidget(palette, ar, showArtwork = true)
        HomeWidget.RECOMMENDATIONS -> ScreenRecommendationsWidget(palette, ar)
    }
}

@Composable
internal fun DesignPrayer(settings: MiraSettings, palette: MiraPalette, ar: Boolean, timeline: Boolean) {
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now()
            delay(1_000L)
        }
    }
    val today = now.toLocalDate()
    val result = rememberFeed(
        listOf(settings.widgetCity, settings.widgetCountry, settings.prayerMethod, settings.prayerSchool, today),
        60 * 60_000L
    ) {
        DashboardFeeds.prayer(settings.widgetCity, settings.widgetCountry,
            settings.prayerMethod, settings.prayerSchool, today)
    }
    val labels = mapOf("Fajr" to "الفجر", "Dhuhr" to "الظهر", "Asr" to "العصر",
        "Maghrib" to "المغرب", "Isha" to "العشاء")
    fun label(key: String) = if (ar) labels[key] ?: key else key
    val schedule = result.value
    val countdown = schedule?.let { prayerCountdown(it.prayers, now) }
    FeedNotice(result, ar, palette)
    if (timeline && schedule != null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            schedule.today.filter { it.key != "Sunrise" }.forEach { prayer ->
                val active = countdown?.next?.key == prayer.key
                Column(
                    Modifier.weight(1f).background(
                        if (active) palette.primary.copy(alpha = .22f) else palette.surfaceElevated.copy(alpha = .35f),
                        RoundedCornerShape(9.dp)
                    ).padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(label(prayer.key), color = if (active) palette.primary else palette.textSecondary,
                        fontSize = 12.sp, maxLines = 1)
                    Text(prayer.time, color = palette.textPrimary, fontSize = 16.sp, maxLines = 1)
                }
            }
        }
    }
    countdown?.let {
        val remaining = String.format(Locale.US, "%02d:%02d:%02d",
            it.seconds / 3600, it.seconds % 3600 / 60, it.seconds % 60)
        Text(label(it.next.key) + " · " + remaining, color = palette.primary,
            fontSize = if (timeline) 12.sp else 18.sp, maxLines = 1)
        LinearProgressIndicator(progress = { it.progress }, modifier = Modifier.fillMaxWidth(),
            color = palette.primary, trackColor = palette.surfaceElevated)
    }
    if (schedule == null && !result.loading && !result.error) {
        Text(if(ar) "لا توجد بيانات" else "No data", color = palette.textSecondary, fontSize = 12.sp)
    }
    Text(if (ar) "AlAdhan · توقيت محسوب" else "AlAdhan · calculated", color = palette.textSecondary, fontSize = 10.sp)
}
