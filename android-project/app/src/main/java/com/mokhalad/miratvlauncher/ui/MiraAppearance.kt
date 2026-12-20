package com.mokhalad.miratvlauncher.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import androidx.tv.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.tv.material3.Text
import coil.compose.AsyncImage
import com.mokhalad.miratvlauncher.settings.MiraSettings
import com.mokhalad.miratvlauncher.settings.WallpaperMode
import com.mokhalad.miratvlauncher.theme.MiraPalette
import com.mokhalad.miratvlauncher.theme.TitleEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun MiraFontTheme(settings: MiraSettings, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val path = if (settings.languageCode.startsWith("ar")) settings.customArabicFontPath else settings.customEnglishFontPath
    val family = remember(path) {
        runCatching {
            val file = File(requireNotNull(path)).canonicalFile
            require(file.parentFile == context.filesDir.canonicalFile && file.exists())
            FontFamily(Font(file))
        }.getOrNull()
    }
    val type = MaterialTheme.typography
    val typography = if (family == null) type else type.copy(
        displayLarge = type.displayLarge.copy(fontFamily = family),
        displayMedium = type.displayMedium.copy(fontFamily = family),
        displaySmall = type.displaySmall.copy(fontFamily = family),
        headlineLarge = type.headlineLarge.copy(fontFamily = family),
        headlineMedium = type.headlineMedium.copy(fontFamily = family),
        headlineSmall = type.headlineSmall.copy(fontFamily = family),
        titleLarge = type.titleLarge.copy(fontFamily = family),
        titleMedium = type.titleMedium.copy(fontFamily = family),
        titleSmall = type.titleSmall.copy(fontFamily = family),
        bodyLarge = type.bodyLarge.copy(fontFamily = family),
        bodyMedium = type.bodyMedium.copy(fontFamily = family),
        bodySmall = type.bodySmall.copy(fontFamily = family),
        labelLarge = type.labelLarge.copy(fontFamily = family),
        labelMedium = type.labelMedium.copy(fontFamily = family),
        labelSmall = type.labelSmall.copy(fontFamily = family)
    )
    val p = com.mokhalad.miratvlauncher.theme.MiraThemeEngine.resolve(settings.themeId, settings.appearanceMode, isSystemInDarkTheme())
    val cs = if (settings.appearanceMode == com.mokhalad.miratvlauncher.theme.AppearanceMode.LIGHT ||
        (settings.appearanceMode == com.mokhalad.miratvlauncher.theme.AppearanceMode.SYSTEM && !isSystemInDarkTheme())) {
        lightColorScheme(primary = p.primary, surface = p.surface, background = p.background, onSurface = p.textPrimary, onBackground = p.textPrimary)
    } else {
        darkColorScheme(primary = p.primary, surface = p.surface, background = p.background, onSurface = p.textPrimary, onBackground = p.textPrimary)
    }
    MaterialTheme(colorScheme = cs, typography = typography, content = content)
}

@Composable
fun MiraTitle(settings: MiraSettings, palette: MiraPalette) {
    val effect = if (settings.disableAllEffects || settings.lowResourceMode) TitleEffect.NONE else settings.titleEffect
    val phase = if (effect == TitleEffect.GRADIENT_FLOW || effect == TitleEffect.SHIMMER_WAVE) {
        val transition = rememberInfiniteTransition(label = "title")
        val t by transition.animateFloat(
            initialValue = -100f, targetValue = 350f,
            animationSpec = infiniteRepeatable(tween((2500 / settings.animationSpeedFactor.coerceIn(0.5f, 2f)).toInt(), easing = LinearEasing), RepeatMode.Reverse),
            label = "gradient")
        t
    } else 0f
    val base = MaterialTheme.typography.headlineLarge
    val style = if (effect == TitleEffect.NONE) base.copy(color = palette.primary) else base.copy(
        brush = Brush.linearGradient(listOf(palette.gradientStart, if (effect == TitleEffect.SHIMMER_WAVE) Color.White else palette.gradientEnd, palette.gradientStart),
            start = Offset(phase, 0f), end = Offset(phase + 300f, 70f)),
        shadow = if (effect == TitleEffect.SOFT_GLOW) Shadow(palette.primary.copy(alpha = 0.6f), Offset.Zero, 15f) else null,
        letterSpacing = if (effect == TitleEffect.DOT_MATRIX) 4.sp else 0.sp
    )
    Text("MIRA TV", style = style.copy(fontSize = settings.titleFontSizeSp.coerceIn(24f, 52f).sp, fontWeight = FontWeight.Bold))
}

private fun acceptedUri(value: String?): Uri? = value?.let { runCatching { Uri.parse(it).takeIf { u -> u.scheme == "content" } }.getOrNull() }

@Composable
fun MiraWallpaper(settings: MiraSettings, destination: MiraNavDestination, palette: MiraPalette) {
    var rotationIndex by remember(settings.rotatingWallpapers) { mutableIntStateOf(0) }
    LaunchedEffect(settings.wallpaperMode, settings.rotatingWallpapers) {
        if (settings.wallpaperMode == WallpaperMode.ROTATING && settings.rotatingWallpapers.size > 1) {
            while (true) { delay(30 * 60 * 1000L); rotationIndex = (rotationIndex + 1) % settings.rotatingWallpapers.size }
        }
    }
    val raw = when (settings.wallpaperMode) {
        WallpaperMode.NONE, WallpaperMode.ONLINE -> null
        WallpaperMode.PER_SECTION -> settings.sectionWallpapers[destination.name] ?: settings.wallpaperUri
        WallpaperMode.ROTATING -> settings.rotatingWallpapers.getOrNull(rotationIndex) ?: settings.wallpaperUri
        else -> settings.wallpaperUri
    }
    val ctx = LocalContext.current
    val uri: Any = if (settings.wallpaperMode == WallpaperMode.ONLINE)
        com.mokhalad.miratvlauncher.data.OnlineWallpaperRepository(ctx).file(settings.onlineWallpaper) ?: return
        else acceptedUri(raw) ?: return
    val alignment = if (settings.wallpaperMode == WallpaperMode.PANORAMIC) {
        BiasAlignment(2f * destination.ordinal / (MiraNavDestination.entries.size - 1) - 1f, 0f)
    } else androidx.compose.ui.Alignment.Center
    Box(Modifier.fillMaxSize()) {
        val imageModifier = Modifier.fillMaxSize().let {
            if (!settings.lowResourceMode && !settings.disableAllEffects && settings.wallpaperBlurDp > 0f)
                it.blur(settings.wallpaperBlurDp.coerceIn(0f, 24f).dp)
            else it
        }
        AsyncImage(model = uri, contentDescription = null, modifier = imageModifier,
            contentScale = ContentScale.Crop, alignment = alignment)
        Box(Modifier.fillMaxSize().background(palette.background.copy(alpha = settings.wallpaperDimAlpha.coerceIn(0f, 0.9f))))
    }
}

@Composable
fun rememberWallpaperAccent(settings: MiraSettings, destination: MiraNavDestination): Color? {
    val context = LocalContext.current
    val raw = if (settings.wallpaperMode == WallpaperMode.PER_SECTION) settings.sectionWallpapers[destination.name] ?: settings.wallpaperUri else settings.wallpaperUri
    val onlineFile = if (settings.wallpaperMode == WallpaperMode.ONLINE) com.mokhalad.miratvlauncher.data.OnlineWallpaperRepository(context).file(settings.onlineWallpaper) else null
    val accent by produceState<Color?>(null, raw, onlineFile?.name, settings.extractPaletteFromWallpaper, settings.wallpaperMode) {
        value = if (!settings.extractPaletteFromWallpaper || settings.wallpaperMode == WallpaperMode.NONE) null else withContext(Dispatchers.IO) {
            val uri = onlineFile?.let { Uri.fromFile(it) } ?: acceptedUri(raw) ?: return@withContext null
            runCatching {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                var sample = 1
                while (options.outWidth / sample > 512 || options.outHeight / sample > 512) sample *= 2
                options.inJustDecodeBounds = false
                options.inSampleSize = sample
                val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                    ?: return@runCatching null
                try {
                    val color = androidx.palette.graphics.Palette.from(bitmap).maximumColorCount(12).generate().vibrantSwatch?.rgb
                    color?.let { Color(it) }
                } finally { bitmap.recycle() }
            }.getOrNull()
        }
    }
    return accent
}
