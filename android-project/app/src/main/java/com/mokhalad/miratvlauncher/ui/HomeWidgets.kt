package com.mokhalad.miratvlauncher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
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
    HomeWidget.MATCHES -> if (ar) "مباريات اليوم" else "Today's matches"
    HomeWidget.PRAYER -> if (ar) "أوقات الصلاة" else "Prayer times"
    HomeWidget.NEWS -> if (ar) "الأخبار" else "News"
    HomeWidget.WEATHER -> if (ar) "الطقس" else "Weather"
    HomeWidget.DEVICE -> if (ar) "حالة التلفاز" else "TV status"
    HomeWidget.DATE -> if (ar) "التاريخ" else "Date"
}
private fun widgetIcon(id: HomeWidget): ImageVector = when (id) {
    HomeWidget.MATCHES -> Icons.Default.SportsSoccer
    HomeWidget.PRAYER -> Icons.Default.AccessTime
    HomeWidget.NEWS -> Icons.Default.Article
    HomeWidget.WEATHER -> Icons.Default.WbSunny
    HomeWidget.DEVICE -> Icons.Default.Tv
    HomeWidget.DATE -> Icons.Default.CalendarToday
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
                modifier: Modifier = Modifier, onConfigure: (HomeWidget) -> Unit) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) { while (true) { today = LocalDate.now(); delay(60_000) } }
    LazyColumn(modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)) {
        items(HomeWidget.entries.filter { it in settings.visibleWidgets }, key = { it.name }) { id ->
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
                    HomeWidget.MATCHES -> MatchesWidget(settings, today, ar, palette)
                    HomeWidget.PRAYER -> PrayerWidget(settings, today, ar, palette)
                    HomeWidget.NEWS -> NewsWidget(settings, ar, palette)
                    HomeWidget.WEATHER -> WeatherWidget(settings, ar, palette)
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
@Composable private fun MatchesWidget(settings: MiraSettings, today: LocalDate, ar: Boolean, palette: MiraPalette) {
    if (settings.favoriteTeams.isEmpty()) {
        Text(if (ar) "اختر فريقاً أو أكثر من إعدادات الودجت" else "Choose one or more favorite teams", color = palette.textSecondary, fontSize = 12.sp)
        return
    }
    val result = rememberFeed(settings.favoriteTeams to today, 30 * 60_000L) { DashboardFeeds.matches(settings.favoriteTeams, today) }
    Text(settings.favoriteTeams.joinToString(" · ") { it.name }, color = palette.primary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    FeedNotice(result, ar, palette)
    result.value?.let { fixtures ->
        if (fixtures.isEmpty()) Text(if (ar) "لا توجد مباريات مؤكدة من المصدر اليوم" else "No matches returned by the source today", color = palette.textSecondary, fontSize = 12.sp)
        fixtures.take(5).forEach { f ->
            Text("${f.home} – ${f.away}", color = palette.textPrimary, fontSize = 13.sp, maxLines = 2)
            Text("${f.time} · ${f.score.ifBlank { f.league }}", color = palette.primary, fontSize = 12.sp)
        }
    }
    Text(if (ar) "TheSportsDB · تغطية النسخة المجانية محدودة" else "TheSportsDB · limited free coverage", color = palette.textSecondary, fontSize = 10.sp)
}
@Composable private fun PrayerWidget(settings: MiraSettings, today: LocalDate, ar: Boolean, palette: MiraPalette) {
    val result = rememberFeed(listOf(settings.widgetCity,settings.widgetCountry,settings.prayerMethod,settings.prayerSchool,today), 60 * 60_000L) {
        DashboardFeeds.prayer(settings.widgetCity,settings.widgetCountry,settings.prayerMethod,settings.prayerSchool,today)
    }
    Text("${settings.widgetCity}, ${settings.widgetCountry}", color = palette.primary, fontSize = 12.sp)
    FeedNotice(result, ar, palette)
    val arabic = mapOf("Fajr" to "الفجر","Sunrise" to "الشروق","Dhuhr" to "الظهر","Asr" to "العصر","Maghrib" to "المغرب","Isha" to "العشاء")
    result.value.orEmpty().forEach { prayer ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if(ar) arabic[prayer.key] ?: prayer.key else prayer.key, color=palette.textPrimary, fontSize=13.sp)
            Text(prayer.time, color=palette.textPrimary, fontSize=13.sp)
        }
    }
    Text(if (ar) "AlAdhan · توقيت محسوب وقد يختلف محلياً" else "AlAdhan · calculated, may differ locally", color = palette.textSecondary, fontSize = 10.sp)
}
@Composable private fun NewsWidget(settings: MiraSettings, ar: Boolean, palette: MiraPalette) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    val result = rememberFeed(settings.newsSource, 20 * 60_000L) { DashboardFeeds.news(settings.newsSource) }
    FeedNotice(result, ar, palette)
    result.value.orEmpty().take(4).forEach { news ->
        Surface(onClick = { failed = !openWeb(context, news.link) }, colors = ClickableSurfaceDefaults.colors(containerColor = palette.surfaceElevated.copy(alpha=.38f), focusedContainerColor = palette.surfaceElevated),
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)), border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp,palette.focusBorder), shape=RoundedCornerShape(8.dp)))) {
            Text(news.title, color=palette.textPrimary, fontSize=12.sp, maxLines=3, overflow=TextOverflow.Ellipsis, modifier=Modifier.fillMaxWidth().padding(8.dp))
        }
    }
    if (failed) Text(if(ar) "لا يوجد متصفح لفتح الخبر" else "No browser available", color = palette.textSecondary, fontSize = 11.sp)
    Text(if(settings.newsSource == NewsSource.BBC_ARABIC) "BBC عربي · RSS" else "BBC World · RSS", color=palette.textSecondary,fontSize=10.sp)
}
@Composable private fun WeatherWidget(settings: MiraSettings, ar: Boolean, palette: MiraPalette) {
    val result = rememberFeed(settings.widgetCity to settings.widgetCountry, 30 * 60_000L) { DashboardFeeds.weather(settings.widgetCity,settings.widgetCountry) }
    FeedNotice(result, ar, palette)
    result.value?.let { data ->
        val label = when(data.descriptionCode) { 0 -> if(ar) "صحو" else "Clear"; in 1..3 -> if(ar) "غائم جزئياً" else "Cloudy"; in 45..48 -> if(ar) "ضباب" else "Fog"; in 51..67, in 80..82 -> if(ar) "أمطار" else "Rain"; in 71..77,85,86 -> if(ar) "ثلوج" else "Snow"; in 95..99 -> if(ar) "عواصف" else "Storm"; else -> if(ar) "غير محدد" else "Unknown" }
        Text("${data.city} · ${data.temperature}",color=palette.textPrimary,fontSize=19.sp)
        Text(label,color=palette.textSecondary,fontSize=12.sp)
    }
    Text("Open-Meteo.com",color=palette.textSecondary,fontSize=10.sp)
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
    var city by remember(settings.widgetCity) { mutableStateOf(settings.widgetCity) }
    var country by remember(settings.widgetCountry) { mutableStateOf(settings.widgetCountry) }
    fun search(q: String) {
        if (searching || q.trim().length < 2) return
        query = q; searching = true; error = false
        scope.launch {
            try { results = DashboardFeeds.searchTeams(q) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { error = true; results = emptyList() }
            finally { searching = false }
        }
    }
    FloatingMenu(widgetLabel(id,ar),palette,ar,onDismiss) {
        if (id == HomeWidget.MATCHES) {
            Text(l("الفرق المختارة", "Selected teams") + " (${settings.favoriteTeams.size})", color = palette.primary)
            settings.favoriteTeams.forEach { team ->
                Button(onClick = { viewModel.updateSettings { it.copy(favoriteTeams = it.favoriteTeams.filterNot { f -> f.id == team.id }) } }, modifier = Modifier.fillMaxWidth()) {
                    Text(team.name, Modifier.weight(1f)); Icon(Icons.Default.RemoveCircleOutline, l("إزالة","Remove"))
                }
            }
            OutlinedTextField(value=query,onValueChange={query=it.take(70)}, label={Text(l("اسم الفريق بالإنجليزية","Team name in English"))},singleLine=true,modifier=Modifier.fillMaxWidth())
            Button(onClick={search(query)},enabled=!searching && query.trim().length>=2) { Text(if(searching) l("جاري البحث…","Searching…") else l("بحث","Search")) }
            // Common teams are shortcuts to real provider search, not invented team IDs.
            listOf("Real Madrid","Barcelona","Liverpool","Manchester City","Arsenal","Al Nassr","Iraq").chunked(2).forEach { group ->
                Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) { group.forEach { name -> Button(onClick={search(name)},enabled=!searching){Text(name,fontSize=12.sp)} } }
            }
            if(error) Text(l("تعذر البحث لدى المصدر","Search provider unavailable"),color=palette.textSecondary)
            else if(!searching && query.isNotBlank() && results.isEmpty()) Text(l("لا نتائج معروضة","No results shown"),color=palette.textSecondary,fontSize=12.sp)
            results.forEach { team ->
                val chosen=settings.favoriteTeams.any{it.id==team.id}
                Button(onClick={viewModel.updateSettings { s -> s.copy(favoriteTeams=if(chosen) s.favoriteTeams.filterNot{it.id==team.id} else (s.favoriteTeams+team).take(12)) } }, modifier=Modifier.fillMaxWidth(), enabled=chosen||settings.favoriteTeams.size<12){
                    Text(team.name,Modifier.weight(1f)); Icon(if(chosen) Icons.Default.Check else Icons.Default.Add,null)
                }
            }
        }
        if(id==HomeWidget.PRAYER || id==HomeWidget.WEATHER){
            OutlinedTextField(value=city,onValueChange={city=it.take(60)},label={Text(l("المدينة","City"))},singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(value=country,onValueChange={country=it.take(60)},label={Text(l("الدولة","Country"))},singleLine=true,modifier=Modifier.fillMaxWidth())
            Button(onClick={viewModel.updateSettings{it.copy(widgetCity=city.trim(),widgetCountry=country.trim())}},enabled=city.isNotBlank()&&country.isNotBlank()){Text(l("حفظ المدينة","Save city"))}
        }
        if(id==HomeWidget.PRAYER){
            Text(l("طريقة الحساب","Calculation method"),color=palette.primary)
            listOf(0 to l("الجعفري","Jafari"),3 to l("رابطة العالم الإسلامي","Muslim World League"),4 to l("أم القرى","Umm al-Qura"),5 to l("الهيئة المصرية","Egyptian authority"),1 to l("كراتشي","Karachi"),7 to l("طهران","Tehran")).forEach{(method,label)->
                Button(onClick={viewModel.updateSettings{it.copy(prayerMethod=method)}}){Text((if(settings.prayerMethod==method)"✓ " else "")+label)}
            }
            Button(onClick={viewModel.updateSettings{it.copy(prayerSchool=1-it.prayerSchool)}}){Text(if(settings.prayerSchool==0) l("العصر: قياسي","Asr: standard") else l("العصر: حنفي","Asr: Hanafi"))}
        }
        if(id==HomeWidget.NEWS) NewsSource.entries.forEach { source ->
            Button(onClick={viewModel.updateSettings{it.copy(newsSource=source)}}){Text((if(settings.newsSource==source)"✓ " else "")+if(source==NewsSource.BBC_ARABIC)"BBC عربي" else "BBC World")}
        }
        Button(onClick={viewModel.updateSettings{it.copy(visibleWidgets=it.visibleWidgets-id)};onDismiss()}){Text(l("إخفاء هذه الودجت","Hide this widget"))}
    }
}
