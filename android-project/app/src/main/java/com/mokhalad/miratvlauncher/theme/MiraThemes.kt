package com.mokhalad.miratvlauncher.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import kotlinx.serialization.Serializable

fun Color.isDarkSurface(): Boolean = luminance() < 0.45f

fun contrastTextFor(
    background: Color,
    lightText: Color = Color(0xFFF1F5F9),
    darkText: Color = Color(0xFF0F172A)
): Color = if (background.luminance() < 0.45f) lightText else darkText

fun secondaryContrastTextFor(background: Color): Color =
    if (background.luminance() < 0.45f) Color(0xFFCBD5E1) else Color(0xFF475569)

@Serializable
enum class MiraThemeId(val displayName: String, val displayNameAr: String) {
    OCEAN_BLUE("Ocean Blue", "الأزرق المحيطي"),
    MIDNIGHT_MINT("Midnight Mint", "نعناع منتصف الليل"),
    ROYAL_PURPLE("Royal Purple", "البنفسجي الملكي"),
    SUNSET("Sunset", "الغروب"),
    EMERALD("Emerald", "الزمردي"),
    ROSE("Rose", "الوردي"),
    GRAPHITE("Graphite", "الجرافيت"),
    AMBER("Amber", "الكهرماني"),
    ARCTIC("Arctic", "القطبي"),
    NEON("Neon", "النيون"),
    GOLDEN_LUXURY("Golden Luxury", "الذهبي الفاخر"),
    AMOLED_BLACK("AMOLED Black", "الأسود AMOLED")
}

@Serializable
enum class AppearanceMode { DARK, LIGHT, SYSTEM }

@Serializable
enum class TitleEffect { NONE, GRADIENT_FLOW, SOFT_GLOW, SHIMMER_WAVE, DOT_MATRIX }

data class MiraPalette(
    val id: MiraThemeId,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val primary: Color,
    val secondary: Color,
    val focusBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val gradientStart: Color,
    val gradientEnd: Color
) {
    val isDark: Boolean get() = background.isDarkSurface()
    val onPrimary: Color get() = contrastTextFor(primary, lightText = Color(0xFFFFFFFF), darkText = Color(0xFF0B1220))
    val onSecondary: Color get() = contrastTextFor(secondary, lightText = Color(0xFFFFFFFF), darkText = Color(0xFF0B1220))
    val onSurfaceVariant: Color get() = contrastTextFor(surfaceElevated, lightText = Color(0xFFE2E8F0), darkText = Color(0xFF1E293B))
}

object MiraThemeEngine {
    private val darkPalettes: Map<MiraThemeId, MiraPalette> = mapOf(
        MiraThemeId.OCEAN_BLUE to MiraPalette(
            MiraThemeId.OCEAN_BLUE,
            background = Color(0xFF060C16),
            surface = Color(0xFF0D1829),
            surfaceElevated = Color(0xFF14243D),
            primary = Color(0xFF38BDF8),
            secondary = Color(0xFF0EA5E9),
            focusBorder = Color(0xFF7DD3FC),
            textPrimary = Color(0xFFF1F5F9),
            textSecondary = Color(0xFFCBD5E1),
            gradientStart = Color(0xFF38BDF8),
            gradientEnd = Color(0xFF2563EB)
        ),
        MiraThemeId.MIDNIGHT_MINT to MiraPalette(
            MiraThemeId.MIDNIGHT_MINT,
            Color(0xFF061111), Color(0xFF0D1F1F), Color(0xFF153131),
            Color(0xFF2DD4BF), Color(0xFF14B8A6), Color(0xFF5EEAD4),
            Color(0xFFF0FDFA), Color(0xFFB7D3CE), Color(0xFF2DD4BF), Color(0xFF0F766E)
        ),
        MiraThemeId.ROYAL_PURPLE to MiraPalette(
            MiraThemeId.ROYAL_PURPLE,
            Color(0xFF0D0818), Color(0xFF18102C), Color(0xFF241842),
            Color(0xFFA78BFA), Color(0xFF7C3AED), Color(0xFFC4B5FD),
            Color(0xFFF5F3FF), Color(0xFFC9C2E3), Color(0xFFC084FC), Color(0xFF6D28D9)
        ),
        MiraThemeId.SUNSET to MiraPalette(
            MiraThemeId.SUNSET,
            Color(0xFF140A0B), Color(0xFF241315), Color(0xFF361D20),
            Color(0xFFFB7185), Color(0xFFF97316), Color(0xFFFDBA74),
            Color(0xFFFFF1F2), Color(0xFFDCC3C6), Color(0xFFFB7185), Color(0xFFF59E0B)
        ),
        MiraThemeId.EMERALD to MiraPalette(
            MiraThemeId.EMERALD,
            Color(0xFF06110C), Color(0xFF0D2118), Color(0xFF153325),
            Color(0xFF34D399), Color(0xFF10B981), Color(0xFF6EE7B7),
            Color(0xFFECFDF5), Color(0xFFB5D4C5), Color(0xFF34D399), Color(0xFF047857)
        ),
        MiraThemeId.ROSE to MiraPalette(
            MiraThemeId.ROSE,
            Color(0xFF14090F), Color(0xFF24111B), Color(0xFF361A29),
            Color(0xFFF472B6), Color(0xFFEC4899), Color(0xFFF9A8D4),
            Color(0xFFFDF2F8), Color(0xFFD9C0CD), Color(0xFFF472B6), Color(0xFFBE185D)
        ),
        MiraThemeId.GRAPHITE to MiraPalette(
            MiraThemeId.GRAPHITE,
            Color(0xFF0B0D10), Color(0xFF15191F), Color(0xFF20262E),
            Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFFF1F5F9),
            Color(0xFFF8FAFC), Color(0xFFCBD5E1), Color(0xFFE2E8F0), Color(0xFF64748B)
        ),
        MiraThemeId.AMBER to MiraPalette(
            MiraThemeId.AMBER,
            Color(0xFF120E06), Color(0xFF21190B), Color(0xFF332612),
            Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFFFDE68A),
            Color(0xFFFFFBEB), Color(0xFFD9CCA9), Color(0xFFFBBF24), Color(0xFFEA580C)
        ),
        MiraThemeId.ARCTIC to MiraPalette(
            MiraThemeId.ARCTIC,
            Color(0xFF071018), Color(0xFF10202E), Color(0xFF183146),
            Color(0xFF7DD3FC), Color(0xFF38BDF8), Color(0xFFBAE6FD),
            Color(0xFFF0F9FF), Color(0xFFBBD4E6), Color(0xFFBAE6FD), Color(0xFF0284C7)
        ),
        MiraThemeId.NEON to MiraPalette(
            MiraThemeId.NEON,
            Color(0xFF05060C), Color(0xFF0D101D), Color(0xFF171D34),
            Color(0xFF22D3EE), Color(0xFFA855F7), Color(0xFF67E8F9),
            Color(0xFFECFEFF), Color(0xFFB6C2DA), Color(0xFF22D3EE), Color(0xFFC026D3)
        ),
        MiraThemeId.GOLDEN_LUXURY to MiraPalette(
            MiraThemeId.GOLDEN_LUXURY,
            Color(0xFF0D0B07), Color(0xFF1A160D), Color(0xFF2A2315),
            Color(0xFFEAB308), Color(0xFFCA8A04), Color(0xFFFEF08A),
            Color(0xFFFEFCE8), Color(0xFFD4CBAA), Color(0xFFFDE047), Color(0xFFB45309)
        ),
        MiraThemeId.AMOLED_BLACK to MiraPalette(
            MiraThemeId.AMOLED_BLACK,
            Color(0xFF000000), Color(0xFF0A0A0D), Color(0xFF141419),
            Color(0xFF38BDF8), Color(0xFF64748B), Color(0xFFE2E8F0),
            Color(0xFFFFFFFF), Color(0xFFCBD5E1), Color(0xFF38BDF8), Color(0xFF94A3B8)
        )
    )

    // Keep light mode genuinely light, without a full-white TV screen.
    private val lightBackground = Color(0xFFCCD5DF)
    private val lightSurface = Color(0xFFDBE2EA)
    private val lightElevated = Color(0xFFC4CFDB)
    private val lightInk = Color(0xFF19283B)

    private fun lightAccent(color: Color): Color {
        var result = color
        // Retain the theme hue but avoid bright text against the softened light surfaces.
        repeat(12) {
            val l1 = result.luminance()
            val l2 = lightElevated.luminance()
            val contrast = (maxOf(l1, l2) + .05f) / (minOf(l1, l2) + .05f)
            if (contrast >= 4.5f && l1 < l2) return result
            result = lerp(result, lightInk, .18f)
        }
        return lightInk
    }

    fun resolve(themeId: MiraThemeId, mode: AppearanceMode, systemDark: Boolean): MiraPalette {
        val base = darkPalettes[themeId] ?: darkPalettes.getValue(MiraThemeId.OCEAN_BLUE)
        val useLight = mode == AppearanceMode.LIGHT || (mode == AppearanceMode.SYSTEM && !systemDark)
        val candidate = if (!useLight) {
            base
        } else {
            base.copy(
                background = lightBackground,
                surface = lightSurface,
                surfaceElevated = lightElevated,
                primary = lightAccent(base.primary),
                secondary = lightAccent(base.secondary),
                textPrimary = lightInk,
                textSecondary = Color(0xFF35475D),
                focusBorder = lightAccent(base.secondary),
                gradientStart = lightAccent(base.gradientStart),
                gradientEnd = lightAccent(base.gradientEnd)
            )
        }
        // Always guarantee text polarity opposes the background luminance.
        val bgIsDark = candidate.background.isDarkSurface()
        val fixedPrimary = if (bgIsDark && candidate.textPrimary.isDarkSurface()) Color(0xFFF1F5F9)
            else if (!bgIsDark && !candidate.textPrimary.isDarkSurface()) Color(0xFF0F172A)
            else candidate.textPrimary
        val fixedSecondary = if (bgIsDark && candidate.textSecondary.isDarkSurface()) Color(0xFFCBD5E1)
            else if (!bgIsDark && !candidate.textSecondary.isDarkSurface()) Color(0xFF475569)
            else candidate.textSecondary
        return candidate.copy(textPrimary = fixedPrimary, textSecondary = fixedSecondary)
    }
}
