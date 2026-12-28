package com.mokhalad.miratvlauncher.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.mokhalad.miratvlauncher.MainViewModel
import com.mokhalad.miratvlauncher.R
import com.mokhalad.miratvlauncher.apps.InstalledTvApp
import com.mokhalad.miratvlauncher.data.*
import com.mokhalad.miratvlauncher.device.ByteFormatter
import com.mokhalad.miratvlauncher.device.StorageSummary
import com.mokhalad.miratvlauncher.settings.*
import com.mokhalad.miratvlauncher.theme.MiraPalette
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import java.util.Locale

internal fun heroPinnedHeightDp(available: Float, info: HeroInfoPlacement): Float =
    (available * if (info != HeroInfoPlacement.NONE) .42f else .39f)
        .coerceIn(72f, if (info != HeroInfoPlacement.NONE) 156f else 146f)

internal fun heroCardWidthFraction(info: HeroInfoPlacement): Float =
    if (info == HeroInfoPlacement.NONE) .43f else .72f

internal fun heroShortcutSizeDp(available: Float): Float = ((available - 6f) / 2f).coerceIn(0f, 66f)

internal fun appStoragePercent(bytes: Long, total: Long): Double? =
    if (total <= 0L || bytes < 0L) null else bytes.toDouble() * 100.0 / total

@Composable
internal fun HeroFeaturedRow(
    app: InstalledTvApp, settings: MiraSettings, palette: MiraPalette, ar: Boolean,
    viewModel: MainViewModel, storage: StorageSummary?, heightDp: Float,
    onContext: (InstalledTvApp) -> Unit
) {
    val showInfo = settings.heroInfoPlacement != HeroInfoPlacement.NONE
    val cardHeight = (heightDp - 20f).coerceAtLeast(52f)
    BoxWithConstraints(Modifier.fillMaxWidth().height(heightDp.dp)) {
        val cardWidth = maxWidth * heroCardWidthFraction(settings.heroInfoPlacement)
        Column(Modifier.align(Alignment.TopCenter).width(cardWidth),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(if (ar) "التطبيق البارز" else "Featured app", color = palette.primary, fontSize = 11.sp)
            val details: (@Composable () -> Unit)? = if (showInfo) ({
                FeaturedAppInfo(app, storage, palette, ar, Modifier.fillMaxSize())
            }) else null
            TvAppCard(app, settings.copy(cardHeightDp = cardHeight, appTileStyle = AppTileStyle.CARD,
                showAppCardBackground = true), palette, viewModel, onContext, Modifier.fillMaxWidth(),
                detailsContent = details)
        }
    }
}

@Composable
private fun FeaturedAppInfo(app: InstalledTvApp, storage: StorageSummary?, palette: MiraPalette, ar: Boolean,
    modifier: Modifier) {
    val measured = storage?.allAppSizes?.get(app.packageName)
    val bytes = measured?.sizeBytes ?: app.estimatedApkSizeBytes
    val percent = appStoragePercent(bytes, storage?.totalBytes ?: 0L)
    val locale = if (ar) Locale("ar") else Locale.ENGLISH
    fun date(ms: Long, time: Boolean): String = if (ms <= 0) (if (ar) "غير مسجل" else "Unknown")
    else if (time) DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale).format(Date(ms))
    else DateFormat.getDateInstance(DateFormat.SHORT, locale).format(Date(ms))
    val lines = listOf(
        (if (ar) "الحجم" else "Size") to (ByteFormatter.format(bytes) + if (measured?.exact == true) "" else " ~"),
        (if (ar) "التثبيت" else "Installed") to date(app.firstInstallTime, false),
        (if (ar) "آخر فتح" else "Last opened") to date(app.lastUsedTime, true),
        (if (ar) "من التخزين" else "Of storage") to (percent?.let { String.format(locale, "%.2f%%", it) } ?: "—")
    )
    Column(modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        verticalArrangement = Arrangement.SpaceEvenly) {
        lines.forEach { (label, value) ->
            Text("$label: $value", color = palette.textPrimary, fontSize = 11.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (measured?.exact != true) Text(if (ar) "~ حجم APK تقريبي" else "~ Estimated APK size",
            color = palette.textSecondary, fontSize = 9.sp, maxLines = 1)
    }
}

@Composable
internal fun HeroSidebar(settings: MiraSettings, palette: MiraPalette, ar: Boolean,
    viewModel: MainViewModel, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxHeight().padding(6.dp)) {
        val shortcutSize = heroShortcutSizeDp(maxWidth.value).dp
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                HeroShortcut(Icons.Default.Shop, if (ar) "المتجر" else "Store", palette,
                    Modifier.size(shortcutSize), settings.cardOpacity) { viewModel.systemActions.openPlayStore() }
                HeroShortcut(Icons.Default.Settings, if (ar) "النظام" else "System", palette,
                    Modifier.size(shortcutSize), settings.cardOpacity) { viewModel.systemActions.openSystemSettings() }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                HeroShortcut(Icons.Default.Bluetooth, if (ar) "بلوتوث" else "Bluetooth", palette,
                    Modifier.size(shortcutSize), settings.cardOpacity) {
                    if (!viewModel.systemActions.openBluetoothSettings()) viewModel.systemActions.openSystemSettings()
                }
                HeroShortcut(Icons.Default.Wifi, if (ar) "واي فاي" else "Wi-Fi", palette,
                    Modifier.size(shortcutSize), settings.cardOpacity) {
                    if (!viewModel.systemActions.openWifiSettings()) viewModel.systemActions.openSystemSettings()
                }
            }
            if (settings.heroRecommendationsEnabled)
                ScreenRecommendationsWidget(palette, ar, Modifier.fillMaxWidth(), settings.cardOpacity)
        }
    }
}

@Composable
private fun HeroShortcut(icon: ImageVector, label: String, palette: MiraPalette, modifier: Modifier,
    opacity: Float, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Surface(onClick = onClick, modifier = modifier,
        colors = ClickableSurfaceDefaults.colors(containerColor = palette.surface.copy(alpha = opacity),
            focusedContainerColor = palette.surfaceElevated.copy(alpha = opacity)),
        border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = shape)),
        shape = ClickableSurfaceDefaults.shape(shape)) {
        Column(Modifier.fillMaxSize().padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Icon(icon, label, tint = palette.primary, modifier = Modifier.size(20.dp))
            Text(label, color = palette.textPrimary, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
internal fun HeroRecommendationsSettings(viewModel: MainViewModel, palette: MiraPalette, ar: Boolean) {
    val token by viewModel.tmdbToken.collectAsStateWithLifecycle()
    var input by remember(token) { mutableStateOf(token) }
    Text(if (ar) "ترشيحات مجانية من TVmaze وWikidata. رمز قراءة TMDB اختياري لإضافة بيانات الأفلام والمسلسلات وخيارات المشاهدة."
        else "Free metadata from TVmaze and Wikidata. An optional TMDB read token adds films, series and watch-provider availability.",
        color = palette.textSecondary, fontSize = 11.sp)
    OutlinedTextField(input, { input = it.take(1200) }, visualTransformation = PasswordVisualTransformation(),
        singleLine = true, label = { Text("TMDB API Read Access Token") }, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(onClick = { viewModel.setTmdbToken(input) }) { Text(if (ar) "حفظ الرمز" else "Save token") }
        Button(onClick = { input = ""; viewModel.setTmdbToken("") }) { Text(if (ar) "إزالة" else "Remove") }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Image(painterResource(R.drawable.tmdb_credit), "TMDB", Modifier.width(82.dp).height(14.dp))
        Text("TVmaze · CC BY-SA", color = palette.textSecondary, fontSize = 9.sp)
    }
    Text("This product uses the TMDB API but is not endorsed or certified by TMDB.",
        fontSize = 9.sp, color = palette.textSecondary)
}

@Composable
internal fun ScreenRecommendationsWidget(palette: MiraPalette, ar: Boolean, modifier: Modifier = Modifier,
    cardOpacity: Float = 1f) {
    val context = LocalContext.current
    var token by remember { mutableStateOf(ScreenRecommendationRepository.tmdbToken(context)) }
    LaunchedEffect(Unit) {
        while (true) {
            token = ScreenRecommendationRepository.tmdbToken(context)
            delay(60_000L)
        }
    }
    val batch by produceState<ScreenPickBatch?>(null, token, ar) {
        while (true) {
            value = ScreenRecommendationRepository.load(context.applicationContext, token, ar)
            delay(60_000L) // actual network refresh is gated by the persisted two-hour batch.
        }
    }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { now = System.currentTimeMillis(); delay(1_000L) }
    }
    val picks = batch?.picks.orEmpty()
    val index = currentPickIndex(now, batch?.fetchedAt ?: now, picks.size)
    val pick = picks.getOrNull(index)
    var selected by remember { mutableStateOf<ScreenPick?>(null) }
    val shape = RoundedCornerShape(12.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (ar) "ترشيحات المشاهدة" else "Watch picks", color = palette.primary, fontSize = 13.sp)
        if (pick == null) {
            Text(if (ar) "جاري جلب الترشيحات أو المصدر غير متاح" else "Loading picks or source unavailable",
                color = palette.textSecondary, fontSize = 11.sp)
        } else {
            val copy = {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("Title", pick.title))
                Toast.makeText(context, if (ar) "تم نسخ الاسم" else "Title copied", Toast.LENGTH_SHORT).show()
            }
            val open = { selected = pick }
            Surface(onClick = open, onLongClick = copy,
                modifier = Modifier.fillMaxWidth().remoteReleaseClick(open, copy),
                colors = ClickableSurfaceDefaults.colors(containerColor = palette.surface.copy(alpha = cardOpacity),
                    focusedContainerColor = palette.surfaceElevated.copy(alpha = cardOpacity)),
                border = ClickableSurfaceDefaults.border(focusedBorder = Border(BorderStroke(2.dp, palette.focusBorder), shape = shape)),
                shape = ClickableSurfaceDefaults.shape(shape)) {
                Column(Modifier.fillMaxWidth().padding(5.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    AsyncImage(pick.poster, pick.title, Modifier.fillMaxWidth().height(100.dp),
                        contentScale = ContentScale.Fit)
                    Text(pick.title, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val group = when (pick.group) {
                        "ar" -> if (ar) "عربي" else "Arabic"
                        "ko" -> if (ar) "كوري" else "Korean"
                        else -> if (ar) "أجنبي" else "International"
                    }
                    val kind = if (pick.type == "movie") (if (ar) "فيلم" else "Movie") else (if (ar) "مسلسل" else "Series")
                    Text(listOf(group, kind, pick.date.take(4), pick.rating.takeIf { it.isNotBlank() }?.let { "★ $it" }.orEmpty())
                        .filter { it.isNotBlank() }.joinToString(" · "), fontSize = 10.sp, color = palette.textSecondary)
                    if (pick.imageCredit.isNotBlank()) Text(pick.imageCredit, fontSize = 9.sp,
                        color = palette.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (pick.freeHint) Text(if (ar) "مجاني أو بإعلانات بحسب المصدر" else "Free or ad-supported per source",
                        fontSize = 9.sp, color = palette.primary)
                    if (pick.genre.isNotBlank()) Text(pick.genre, fontSize = 10.sp, color = palette.textSecondary)
                    if (pick.description.isNotBlank()) Text(pick.description, fontSize = 10.sp, color = palette.textPrimary,
                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                    Text("${index + 1}/${picks.size} · ${pick.source}", fontSize = 9.sp, color = palette.primary)
                    if (pick.source == "TMDB")
                        Image(painterResource(R.drawable.tmdb_credit), "TMDB", Modifier.width(54.dp).height(10.dp))
                }
            }

        }
    }
    selected?.let { item ->
        var options by remember(item.id) { mutableStateOf<WatchOptions?>(null) }
        LaunchedEffect(item.id) { options = ScreenRecommendationRepository.watchOptions(item, token) }
        FloatingMenu(if (ar) "فتح المتصفح؟" else "Open browser?", palette, ar, { selected = null }) {
            Text(item.title, color = palette.textPrimary, fontSize = 16.sp)
            Text(item.description, color = palette.textSecondary, fontSize = 12.sp)
            options?.let { providers ->
                if (providers.free.isNotEmpty()) Text((if (ar) "مجاني: " else "Free: ") + providers.free.joinToString(),
                    color = palette.primary)
                if (providers.paid.isNotEmpty()) Text((if (ar) "مدفوع: " else "Paid: ") + providers.paid.joinToString(),
                    color = palette.textSecondary)
                Button(onClick = { selected = null; openWeb(context, providers.url) }) {
                    Text(if (ar) "تأكيد وفتح خيارات المشاهدة" else "Confirm and open watch options")
                }
                Text("Watch provider data: JustWatch", color = palette.textSecondary, fontSize = 10.sp)
            }
            if (item.officialSite.isNotBlank()) Button(onClick = { selected = null; openWeb(context, item.officialSite) }) {
                Text(if (ar) "تأكيد وفتح الموقع الرسمي" else "Confirm and open official site")
            }
            Button(onClick = {
                selected = null
                openWeb(context, "https://www.google.com/search?q=" +
                    android.net.Uri.encode(item.title + " official free watch streaming"))
            }) { Text(if (ar) "بحث عن مشاهدة مجانية رسمية" else "Search official free viewing") }
            if (item.imageSource.isNotBlank()) Button(onClick = { selected = null; openWeb(context, item.imageSource) }) {
                Text(if (ar) "مصدر الصورة والترخيص" else "Image source & license")
            }
            Button(onClick = { selected = null; openWeb(context, item.sourcePage) }) {
                Text(if (ar) "تفاصيل العمل ومصدره" else "Title details & source")
            }
            Text(if (ar) "التوفر والأسعار حسب بلدك، ولا يضمن اللانشر توفر رابط مشاهدة."
                else "Availability and prices depend on country; playback is not guaranteed.",
                color = palette.textSecondary, fontSize = 11.sp)
            Button(onClick = { selected = null }) { Text(if (ar) "إلغاء" else "Cancel") }
        }
    }
}
