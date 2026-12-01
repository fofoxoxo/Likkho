package com.likkho.diary.nativeapp.ui.theme

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.likkho.diary.R
import java.util.Calendar

enum class AppThemeCategory(val title: String) {
    CORE("CORE & ADAPTIVE"),
    PAPER("READING & PAPER"),
    MOOD("MOOD & PALETTE"),
    SURFACE_ACCESSIBILITY("STYLE & ACCESSIBILITY")
}

enum class AppThemeMode(
    val storageKey: String,
    val displayName: String,
    val subtitle: String,
    val category: AppThemeCategory
) {
    LIGHT(
        storageKey = "light",
        displayName = "Light Theme",
        subtitle = "Crisp editorial daylight white & slate",
        category = AppThemeCategory.CORE
    ),
    DARK(
        storageKey = "dark",
        displayName = "Dark Theme (Standard / Charcoal)",
        subtitle = "Low-glare editorial charcoal dark mode",
        category = AppThemeCategory.CORE
    ),
    AMOLED(
        storageKey = "amoled",
        displayName = "AMOLED / Pitch Black Theme",
        subtitle = "True #000000 pure black for OLED displays",
        category = AppThemeCategory.CORE
    ),
    SYSTEM(
        storageKey = "system",
        displayName = "System / Auto Theme",
        subtitle = "Follows your device Light or Dark mode",
        category = AppThemeCategory.CORE
    ),
    TIME_OF_DAY(
        storageKey = "time_of_day",
        displayName = "Time-of-Day / Spectrum Theme",
        subtitle = "Adapts across Dawn, Day, Dusk & Night hours",
        category = AppThemeCategory.CORE
    ),
    DYNAMIC(
        storageKey = "dynamic",
        displayName = "Dynamic Color (Material You)",
        subtitle = "Wallpaper palette on Android 12+ with Light/Dark sync",
        category = AppThemeCategory.CORE
    ),
    SEPIA(
        storageKey = "sepia",
        displayName = "Sepia / Warm Paper Theme",
        subtitle = "Soft warm parchment with rich ink",
        category = AppThemeCategory.PAPER
    ),
    NIGHT_SEPIA(
        storageKey = "night_sepia",
        displayName = "Night Sepia / Warm Dark Theme",
        subtitle = "Low-blue warm amber dark paper for late reading",
        category = AppThemeCategory.PAPER
    ),
    E_INK(
        storageKey = "e_ink",
        displayName = "E-Ink / High-Contrast Monochrome",
        subtitle = "Pure monochrome black ink on crisp paper",
        category = AppThemeCategory.PAPER
    ),
    RETRO_PRINT(
        storageKey = "retro_print",
        displayName = "Retro / Editorial / Print Theme",
        subtitle = "Classic newsprint stock & archival oxblood ink",
        category = AppThemeCategory.PAPER
    ),
    BRAND_SIGNATURE(
        storageKey = "brand_signature",
        displayName = "Brand / Signature Color Theme",
        subtitle = "Likkho signature royal cobalt & archival linen",
        category = AppThemeCategory.MOOD
    ),
    MOOD_FOREST(
        storageKey = "mood_forest",
        displayName = "Forest / Botanical Theme",
        subtitle = "Serene sage paper & deep botanical emerald",
        category = AppThemeCategory.MOOD
    ),
    MOOD_OCEAN(
        storageKey = "mood_ocean",
        displayName = "Ocean / Slate Theme",
        subtitle = "Deep marine twilight & coastal blue",
        category = AppThemeCategory.MOOD
    ),
    MOOD_SUNSET(
        storageKey = "mood_sunset",
        displayName = "Sunset / Warm Theme",
        subtitle = "Soft dusk apricot & warm burnt terracotta",
        category = AppThemeCategory.MOOD
    ),
    MOOD_NEUTRAL(
        storageKey = "mood_neutral",
        displayName = "Minimalist Neutral Theme",
        subtitle = "Quiet warm stone & balanced graphite",
        category = AppThemeCategory.MOOD
    ),
    FLAT_MINIMAL(
        storageKey = "flat_minimal",
        displayName = "Flat / Minimal Theme",
        subtitle = "Ultra-clean quiet surfaces & subtle seams",
        category = AppThemeCategory.SURFACE_ACCESSIBILITY
    ),
    ELEVATED_CARD(
        storageKey = "elevated_card",
        displayName = "Elevated / Card-Based Theme",
        subtitle = "Tinted canvas with crisp white cards",
        category = AppThemeCategory.SURFACE_ACCESSIBILITY
    ),
    GLASS_TRANSLUCENT(
        storageKey = "glass_translucent",
        displayName = "Glass / Translucent Theme",
        subtitle = "Frosted midnight panels & luminous glass edges",
        category = AppThemeCategory.SURFACE_ACCESSIBILITY
    ),
    HIGH_CONTRAST(
        storageKey = "high_contrast",
        displayName = "High-Contrast Theme",
        subtitle = "Maximum legibility pure black, white & sharp edges",
        category = AppThemeCategory.SURFACE_ACCESSIBILITY
    );

    companion object {
        fun fromStorageKey(key: String?): AppThemeMode? {
            if (key.isNullOrBlank()) return null
            return entries.firstOrNull { it.storageKey.equals(key.trim(), ignoreCase = true) }
        }
    }
}

/**
 * Editorial Design Tokens for Likkho Native UI.
 * Crisp square rectangular borders (`RoundedCornerShape(0.dp)`).
 */
@Immutable
data class LikkhoColors(
    val bg: Color,
    val surface: Color,
    val border: Color,
    val hairline: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val accentHover: Color,
    val link: Color,
    val crimson: Color,
    val crimsonHover: Color,
    val emerald: Color,
    val scrim: Color,
    val isDark: Boolean
)

val LightLikkhoColors = LikkhoColors(
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF8F9FA),
    border = Color(0xFFA2A9B1),
    hairline = Color(0xFFEAECF0),
    text = Color(0xFF202122),
    muted = Color(0xFF54595D),
    accent = Color(0xFF3366CC),
    accentHover = Color(0xFF2A56B0),
    link = Color(0xFF3366CC),
    crimson = Color(0xFFB32424),
    crimsonHover = Color(0xFF941D1D),
    emerald = Color(0xFF14866D),
    scrim = Color(0xB3000000),
    isDark = false
)

val DarkLikkhoColors = LikkhoColors(
    bg = Color(0xFF101418),
    surface = Color(0xFF1A1F24),
    border = Color(0xFF3A4047),
    hairline = Color(0xFF272D34),
    text = Color(0xFFEAECF0),
    muted = Color(0xFF9AA0A6),
    accent = Color(0xFF3366CC),
    accentHover = Color(0xFF2A56B0),
    link = Color(0xFF6699FF),
    crimson = Color(0xFFB32424),
    crimsonHover = Color(0xFF941D1D),
    emerald = Color(0xFF14866D),
    scrim = Color(0xCC000000),
    isDark = true
)

val AmoledLikkhoColors = LikkhoColors(
    bg = Color(0xFF000000),
    surface = Color(0xFF0B0C0E),
    border = Color(0xFF2B2F36),
    hairline = Color(0xFF181A1F),
    text = Color(0xFFFFFFFF),
    muted = Color(0xFF9AA0A6),
    accent = Color(0xFF2E6CE6),
    accentHover = Color(0xFF2256BD),
    link = Color(0xFF70A4FF),
    crimson = Color(0xFFC93030),
    crimsonHover = Color(0xFFA62222),
    emerald = Color(0xFF16997C),
    scrim = Color(0xDD000000),
    isDark = true
)

val SepiaLikkhoColors = LikkhoColors(
    bg = Color(0xFFF6EEDB),
    surface = Color(0xFFEDE0C6),
    border = Color(0xFFB5A17E),
    hairline = Color(0xFFDECFAF),
    text = Color(0xFF3A2A1B),
    muted = Color(0xFF6E5942),
    accent = Color(0xFF964B22),
    accentHover = Color(0xFF7A3B19),
    link = Color(0xFF8A431D),
    crimson = Color(0xFFA82924),
    crimsonHover = Color(0xFF871E1A),
    emerald = Color(0xFF2D7356),
    scrim = Color(0xB31E150B),
    isDark = false
)

val NightSepiaLikkhoColors = LikkhoColors(
    bg = Color(0xFF19140F),
    surface = Color(0xFF231C15),
    border = Color(0xFF4C3D2F),
    hairline = Color(0xFF32281F),
    text = Color(0xFFEBDDC8),
    muted = Color(0xFFA8967F),
    accent = Color(0xFFB56A2E),
    accentHover = Color(0xFF945421),
    link = Color(0xFFE09E5E),
    crimson = Color(0xFFC24238),
    crimsonHover = Color(0xFF9E3128),
    emerald = Color(0xFF3E8C6C),
    scrim = Color(0xCC0D0A07),
    isDark = true
)

val EInkLikkhoColors = LikkhoColors(
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF5F5F5),
    border = Color(0xFF000000),
    hairline = Color(0xFFC7C7C7),
    text = Color(0xFF000000),
    muted = Color(0xFF2B2B2B),
    accent = Color(0xFF111111),
    accentHover = Color(0xFF000000),
    link = Color(0xFF000000),
    crimson = Color(0xFF262626),
    crimsonHover = Color(0xFF000000),
    emerald = Color(0xFF1F1F1F),
    scrim = Color(0xCC000000),
    isDark = false
)

val BrandSignatureLikkhoColors = LikkhoColors(
    bg = Color(0xFFF8F7F3),
    surface = Color(0xFFEEF0F7),
    border = Color(0xFF8E98BF),
    hairline = Color(0xFFDCDFF0),
    text = Color(0xFF161C33),
    muted = Color(0xFF4D5575),
    accent = Color(0xFF2642B8),
    accentHover = Color(0xFF1C3396),
    link = Color(0xFF2642B8),
    crimson = Color(0xFFB0252E),
    crimsonHover = Color(0xFF8E1B23),
    emerald = Color(0xFF127D65),
    scrim = Color(0xB30E1222),
    isDark = false
)

val ForestMoodLikkhoColors = LikkhoColors(
    bg = Color(0xFFF1F6F1),
    surface = Color(0xFFE5EFE6),
    border = Color(0xFF85A68C),
    hairline = Color(0xFFCFE0D2),
    text = Color(0xFF172B1C),
    muted = Color(0xFF46664E),
    accent = Color(0xFF1E6E44),
    accentHover = Color(0xFF155433),
    link = Color(0xFF1E6E44),
    crimson = Color(0xFFA8322E),
    crimsonHover = Color(0xFF872421),
    emerald = Color(0xFF147D55),
    scrim = Color(0xB30E1A11),
    isDark = false
)

val OceanMoodLikkhoColors = LikkhoColors(
    bg = Color(0xFF0D1722),
    surface = Color(0xFF142231),
    border = Color(0xFF2C4661),
    hairline = Color(0xFF1E3247),
    text = Color(0xFFE4EEF8),
    muted = Color(0xFF8CA5BF),
    accent = Color(0xFF1E78C8),
    accentHover = Color(0xFF175FA1),
    link = Color(0xFF69B4F5),
    crimson = Color(0xFFC23C3C),
    crimsonHover = Color(0xFF9E2C2C),
    emerald = Color(0xFF1B8F78),
    scrim = Color(0xCC060B11),
    isDark = true
)

val SunsetMoodLikkhoColors = LikkhoColors(
    bg = Color(0xFFFDF3EC),
    surface = Color(0xFFF8E7DC),
    border = Color(0xFFCC9E86),
    hairline = Color(0xFFEED6C6),
    text = Color(0xFF331B13),
    muted = Color(0xFF785142),
    accent = Color(0xFFC44B27),
    accentHover = Color(0xFFA13A1C),
    link = Color(0xFFB5411F),
    crimson = Color(0xFFA82424),
    crimsonHover = Color(0xFF851A1A),
    emerald = Color(0xFF24755E),
    scrim = Color(0xB321100A),
    isDark = false
)

val NeutralMoodLikkhoColors = LikkhoColors(
    bg = Color(0xFFF3F2EE),
    surface = Color(0xFFE8E6E0),
    border = Color(0xFFAEAAA1),
    hairline = Color(0xFFDDDAD3),
    text = Color(0xFF242320),
    muted = Color(0xFF636058),
    accent = Color(0xFF4F4D46),
    accentHover = Color(0xFF3B3934),
    link = Color(0xFF4A4842),
    crimson = Color(0xFFA63030),
    crimsonHover = Color(0xFF852222),
    emerald = Color(0xFF2F735D),
    scrim = Color(0xB3191815),
    isDark = false
)

val FlatMinimalLikkhoColors = LikkhoColors(
    bg = Color(0xFFFAFAFA),
    surface = Color(0xFFF3F3F3),
    border = Color(0xFFE0E0E0),
    hairline = Color(0xFFEEEEEE),
    text = Color(0xFF1F1F1F),
    muted = Color(0xFF6E6E6E),
    accent = Color(0xFF3B4D63),
    accentHover = Color(0xFF2C3A4C),
    link = Color(0xFF3B4D63),
    crimson = Color(0xFFB53333),
    crimsonHover = Color(0xFF912525),
    emerald = Color(0xFF1F7A63),
    scrim = Color(0x99000000),
    isDark = false
)

val ElevatedCardLikkhoColors = LikkhoColors(
    bg = Color(0xFFE7ECF2),
    surface = Color(0xFFFFFFFF),
    border = Color(0xFFC3CDD9),
    hairline = Color(0xFFDDE3EC),
    text = Color(0xFF18202C),
    muted = Color(0xFF526073),
    accent = Color(0xFF2B5FC2),
    accentHover = Color(0xFF204B9E),
    link = Color(0xFF2B5FC2),
    crimson = Color(0xFFB32424),
    crimsonHover = Color(0xFF8E1C1C),
    emerald = Color(0xFF148068),
    scrim = Color(0xB30F1622),
    isDark = false
)

val RetroPrintLikkhoColors = LikkhoColors(
    bg = Color(0xFFF3ECE0),
    surface = Color(0xFFE8DEC9),
    border = Color(0xFF6B6254),
    hairline = Color(0xFFD1C6B2),
    text = Color(0xFF1C1814),
    muted = Color(0xFF574F43),
    accent = Color(0xFF87251C),
    accentHover = Color(0xFF6B1B14),
    link = Color(0xFF87251C),
    crimson = Color(0xFF9C1F1F),
    crimsonHover = Color(0xFF7A1515),
    emerald = Color(0xFF236148),
    scrim = Color(0xB317130E),
    isDark = false
)

val GlassTranslucentLikkhoColors = LikkhoColors(
    bg = Color(0xFF0C1422),
    surface = Color(0xC2192840),
    border = Color(0x9979A2D9),
    hairline = Color(0x4D587CAD),
    text = Color(0xFFF0F6FF),
    muted = Color(0xFFA0B6D4),
    accent = Color(0xFF2D6FD6),
    accentHover = Color(0xFF2158B0),
    link = Color(0xFF7AB8FF),
    crimson = Color(0xFFC43D4B),
    crimsonHover = Color(0xFF9E2C38),
    emerald = Color(0xFF1D947E),
    scrim = Color(0xCC060B14),
    isDark = true
)

val HighContrastLikkhoColors = LikkhoColors(
    bg = Color(0xFF000000),
    surface = Color(0xFF121212),
    border = Color(0xFFFFFFFF),
    hairline = Color(0xFF9E9E9E),
    text = Color(0xFFFFFFFF),
    muted = Color(0xFFE6E6E6),
    accent = Color(0xFF0057CC),
    accentHover = Color(0xFF00439E),
    link = Color(0xFF7CC0FF),
    crimson = Color(0xFFC91D1D),
    crimsonHover = Color(0xFF9E1212),
    emerald = Color(0xFF0F8259),
    scrim = Color(0xE6000000),
    isDark = true
)

private val DawnSpectrumColors = LikkhoColors(
    bg = Color(0xFFFAF3EE),
    surface = Color(0xFFF3E6DD),
    border = Color(0xFFC8A695),
    hairline = Color(0xFFEAD7CC),
    text = Color(0xFF2E1E19),
    muted = Color(0xFF6E5349),
    accent = Color(0xFFB54D3B),
    accentHover = Color(0xFF943C2D),
    link = Color(0xFFA84231),
    crimson = Color(0xFFB02727),
    crimsonHover = Color(0xFF8C1C1C),
    emerald = Color(0xFF25755C),
    scrim = Color(0xB31F120E),
    isDark = false
)

private val DuskSpectrumColors = LikkhoColors(
    bg = Color(0xFFF6EFE7),
    surface = Color(0xFFECE0D3),
    border = Color(0xFFB89B82),
    hairline = Color(0xFFE0CEBC),
    text = Color(0xFF30221A),
    muted = Color(0xFF6C5546),
    accent = Color(0xFF9E4B28),
    accentHover = Color(0xFF7D391C),
    link = Color(0xFF944423),
    crimson = Color(0xFFAD2828),
    crimsonHover = Color(0xFF8A1D1D),
    emerald = Color(0xFF277059),
    scrim = Color(0xB31C120B),
    isDark = false
)

private fun ensureAccentContrastForWhiteText(candidate: Color): Color {
    var result = candidate.copy(alpha = 1f)
    if (result.luminance() > 0.28f) {
        result = lerp(result, Color(0xFF0F172A), 0.42f)
    }
    return result
}

private fun buildDynamicLikkhoColors(
    scheme: ColorScheme,
    isDark: Boolean
): LikkhoColors {
    val accentColor = ensureAccentContrastForWhiteText(scheme.primary)
    return LikkhoColors(
        bg = scheme.background,
        surface = lerp(scheme.background, scheme.surfaceVariant, if (isDark) 0.55f else 0.45f),
        border = scheme.outline,
        hairline = scheme.outlineVariant,
        text = scheme.onBackground,
        muted = scheme.onSurfaceVariant,
        accent = accentColor,
        accentHover = lerp(accentColor, Color.Black, 0.2f),
        link = if (isDark) lerp(scheme.primary, Color.White, 0.2f) else accentColor,
        crimson = ensureAccentContrastForWhiteText(scheme.error),
        crimsonHover = lerp(ensureAccentContrastForWhiteText(scheme.error), Color.Black, 0.2f),
        emerald = if (isDark) Color(0xFF1B8F78) else Color(0xFF14866D),
        scrim = if (isDark) Color(0xCC000000) else Color(0xB3000000),
        isDark = isDark
    )
}

fun isSystemDarkConfiguration(context: Context): Boolean {
    val mask = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
    return mask == Configuration.UI_MODE_NIGHT_YES
}

fun resolveLikkhoPalette(
    context: Context,
    themeMode: AppThemeMode,
    isSystemDark: Boolean = isSystemDarkConfiguration(context),
    hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
): LikkhoColors {
    return when (themeMode) {
        AppThemeMode.LIGHT -> LightLikkhoColors
        AppThemeMode.DARK -> DarkLikkhoColors
        AppThemeMode.AMOLED -> AmoledLikkhoColors
        AppThemeMode.SYSTEM -> if (isSystemDark) DarkLikkhoColors else LightLikkhoColors
        AppThemeMode.TIME_OF_DAY -> when (hourOfDay) {
            in 5..8 -> DawnSpectrumColors
            in 9..16 -> LightLikkhoColors
            in 17..19 -> DuskSpectrumColors
            else -> OceanMoodLikkhoColors
        }
        AppThemeMode.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val scheme = if (isSystemDark) {
                    dynamicDarkColorScheme(context)
                } else {
                    dynamicLightColorScheme(context)
                }
                buildDynamicLikkhoColors(scheme, isSystemDark)
            } else {
                if (isSystemDark) DarkLikkhoColors else BrandSignatureLikkhoColors
            }
        }
        AppThemeMode.SEPIA -> SepiaLikkhoColors
        AppThemeMode.NIGHT_SEPIA -> NightSepiaLikkhoColors
        AppThemeMode.E_INK -> EInkLikkhoColors
        AppThemeMode.RETRO_PRINT -> RetroPrintLikkhoColors
        AppThemeMode.BRAND_SIGNATURE -> BrandSignatureLikkhoColors
        AppThemeMode.MOOD_FOREST -> ForestMoodLikkhoColors
        AppThemeMode.MOOD_OCEAN -> OceanMoodLikkhoColors
        AppThemeMode.MOOD_SUNSET -> SunsetMoodLikkhoColors
        AppThemeMode.MOOD_NEUTRAL -> NeutralMoodLikkhoColors
        AppThemeMode.FLAT_MINIMAL -> FlatMinimalLikkhoColors
        AppThemeMode.ELEVATED_CARD -> ElevatedCardLikkhoColors
        AppThemeMode.GLASS_TRANSLUCENT -> GlassTranslucentLikkhoColors
        AppThemeMode.HIGH_CONTRAST -> HighContrastLikkhoColors
    }
}

val LocalLikkhoColors = staticCompositionLocalOf { LightLikkhoColors }

val CormorantGaramondFontFamily: FontFamily = FontFamily(
    Font(R.font.cormorant_garamond_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.cormorant_garamond_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.cormorant_garamond_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.cormorant_garamond_bold, FontWeight.Bold, FontStyle.Normal),
    Font(R.font.cormorant_garamond_italic, FontWeight.Normal, FontStyle.Italic)
)

val SixtyfourFontFamily: FontFamily = FontFamily(
    Font(R.font.sixtyfour_regular, FontWeight.Normal, FontStyle.Normal)
)

val Vt323FontFamily: FontFamily = FontFamily(
    Font(R.font.vt323_regular, FontWeight.Normal, FontStyle.Normal)
)

val SilkscreenFontFamily: FontFamily = FontFamily(
    Font(R.font.silkscreen_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.silkscreen_bold, FontWeight.Bold, FontStyle.Normal)
)

val SyneMonoFontFamily: FontFamily = FontFamily(
    Font(R.font.syne_mono_regular, FontWeight.Normal, FontStyle.Normal)
)

val ShareTechMonoFontFamily: FontFamily = FontFamily(
    Font(R.font.share_tech_mono_regular, FontWeight.Normal, FontStyle.Normal)
)

val JetBrainsMonoFontFamily: FontFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal, FontStyle.Normal)
)

val SpaceMonoFontFamily: FontFamily = FontFamily(
    Font(R.font.space_mono_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.space_mono_bold, FontWeight.Bold, FontStyle.Normal)
)

val IbmPlexMonoFontFamily: FontFamily = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.ibm_plex_mono_bold, FontWeight.Bold, FontStyle.Normal)
)

val FiraCodeFontFamily: FontFamily = FontFamily(
    Font(R.font.fira_code_regular, FontWeight.Normal, FontStyle.Normal)
)

enum class AppDateTimeFont(
    val storageKey: String,
    val displayName: String,
    val badge: String,
    val sampleTag: String,
    val isUniqueTemplate: Boolean = false
) {
    MONO_DEFAULT(
        storageKey = "mono_default",
        displayName = "Monospace (Default)",
        badge = "DEFAULT · MONO",
        sampleTag = "Crisp system fixed-width",
        isUniqueTemplate = false
    ),
    SIXTYFOUR(
        storageKey = "sixtyfour",
        displayName = "Sixtyfour",
        badge = "UNIQUE · PIXEL",
        sampleTag = "Suggested retro 64-bit display",
        isUniqueTemplate = true
    ),
    VT323(
        storageKey = "vt323",
        displayName = "VT323",
        badge = "UNIQUE · CRT",
        sampleTag = "Classic terminal phosphor",
        isUniqueTemplate = true
    ),
    SILKSCREEN(
        storageKey = "silkscreen",
        displayName = "Silkscreen",
        badge = "UNIQUE · 8-BIT",
        sampleTag = "Sharp pixel grid numerals",
        isUniqueTemplate = true
    ),
    SYNE_MONO(
        storageKey = "syne_mono",
        displayName = "Syne Mono",
        badge = "UNIQUE · EDITORIAL",
        sampleTag = "Avant-garde studio mono",
        isUniqueTemplate = true
    ),
    SHARE_TECH_MONO(
        storageKey = "share_tech_mono",
        displayName = "Share Tech Mono",
        badge = "UNIQUE · DIGITAL",
        sampleTag = "Instrument panel readout",
        isUniqueTemplate = true
    ),
    JETBRAINS_MONO(
        storageKey = "jetbrains_mono",
        displayName = "JetBrains Mono",
        badge = "POPULAR · CODE",
        sampleTag = "Clean modern monospace",
        isUniqueTemplate = false
    ),
    SPACE_MONO(
        storageKey = "space_mono",
        displayName = "Space Mono",
        badge = "POPULAR · GEOMETRIC",
        sampleTag = "Editorial geometric typewriter",
        isUniqueTemplate = false
    ),
    IBM_PLEX_MONO(
        storageKey = "ibm_plex_mono",
        displayName = "IBM Plex Mono",
        badge = "POPULAR · CLEAN",
        sampleTag = "Balanced technical grotesque",
        isUniqueTemplate = false
    ),
    FIRA_CODE(
        storageKey = "fira_code",
        displayName = "Fira Code",
        badge = "POPULAR · DEV",
        sampleTag = "High-legibility developer mono",
        isUniqueTemplate = false
    ),
    SERIF_EDITORIAL(
        storageKey = "serif_editorial",
        displayName = "Cormorant Serif",
        badge = "POPULAR · SERIF",
        sampleTag = "Classic editorial print serif",
        isUniqueTemplate = false
    ),
    SANS_CLEAN(
        storageKey = "sans_clean",
        displayName = "Clean Sans",
        badge = "POPULAR · SANS",
        sampleTag = "Minimalist system sans",
        isUniqueTemplate = false
    );

    fun resolveFontFamily(): FontFamily = when (this) {
        MONO_DEFAULT -> FontFamily.Monospace
        SIXTYFOUR -> SixtyfourFontFamily
        VT323 -> Vt323FontFamily
        SILKSCREEN -> SilkscreenFontFamily
        SYNE_MONO -> SyneMonoFontFamily
        SHARE_TECH_MONO -> ShareTechMonoFontFamily
        JETBRAINS_MONO -> JetBrainsMonoFontFamily
        SPACE_MONO -> SpaceMonoFontFamily
        IBM_PLEX_MONO -> IbmPlexMonoFontFamily
        FIRA_CODE -> FiraCodeFontFamily
        SERIF_EDITORIAL -> CormorantGaramondFontFamily
        SANS_CLEAN -> FontFamily.SansSerif
    }

    companion object {
        fun fromStorageKey(key: String?): AppDateTimeFont {
            val clean = key?.trim().orEmpty()
            return entries.firstOrNull { it.storageKey == clean } ?: SPACE_MONO
        }
    }
}

val LocalLikkhoDateTimeFont = staticCompositionLocalOf<FontFamily> { SpaceMonoFontFamily }
val LocalLikkhoDateTimeFontMode = staticCompositionLocalOf { AppDateTimeFont.SPACE_MONO }

object LikkhoFontFamilies {
    val Serif: FontFamily = CormorantGaramondFontFamily
    val Cormorant: FontFamily = CormorantGaramondFontFamily
    val Prose: FontFamily = CormorantGaramondFontFamily
    val Sans: FontFamily = FontFamily.SansSerif
    val Mono: FontFamily = FontFamily.Monospace
}

val LikkhoShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

val LikkhoTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = LikkhoFontFamilies.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = LikkhoFontFamilies.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = LikkhoFontFamilies.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleLarge = TextStyle(
        fontFamily = LikkhoFontFamilies.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp
    ),
    titleMedium = TextStyle(
        fontFamily = LikkhoFontFamilies.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = LikkhoFontFamilies.Sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = LikkhoFontFamilies.Prose,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 25.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = LikkhoFontFamilies.Sans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = LikkhoFontFamilies.Sans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = LikkhoFontFamilies.Sans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = LikkhoFontFamilies.Sans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = LikkhoFontFamilies.Mono,
        fontWeight = FontWeight.Normal,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        fontFeatureSettings = "tnum"
    )
)

object LikkhoTheme {
    val colors: LikkhoColors
        @Composable
        @ReadOnlyComposable
        get() = LocalLikkhoColors.current

    val dateTimeFont: FontFamily
        @Composable
        @ReadOnlyComposable
        get() = LocalLikkhoDateTimeFont.current

    val dateTimeFontMode: AppDateTimeFont
        @Composable
        @ReadOnlyComposable
        get() = LocalLikkhoDateTimeFontMode.current
}

@Composable
fun LikkhoTheme(
    themeMode: AppThemeMode = AppThemeMode.LIGHT,
    dateTimeFont: AppDateTimeFont = AppDateTimeFont.SPACE_MONO,
    darkTheme: Boolean = false,
    currentHourOfDay: Int? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val effectiveMode = if (themeMode == AppThemeMode.LIGHT && darkTheme) AppThemeMode.DARK else themeMode
    val hour = currentHourOfDay ?: Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val palette = resolveLikkhoPalette(
        context = context,
        themeMode = effectiveMode,
        isSystemDark = systemDark,
        hourOfDay = hour
    )

    val materialScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.link,
            onSecondary = Color.White,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.muted,
            outline = palette.border,
            outlineVariant = palette.hairline,
            error = palette.crimson,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.link,
            onSecondary = Color.White,
            background = palette.bg,
            onBackground = palette.text,
            surface = palette.surface,
            onSurface = palette.text,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.muted,
            outline = palette.border,
            outlineVariant = palette.hairline,
            error = palette.crimson,
            onError = Color.White
        )
    }

    val resolvedDateTimeFamily = remember(dateTimeFont) {
        dateTimeFont.resolveFontFamily()
    }

    val textSelectionColors = remember(palette) {
        TextSelectionColors(
            handleColor = palette.accent,
            backgroundColor = if (palette.isDark) {
                palette.link.copy(alpha = 0.30f)
            } else {
                palette.accent.copy(alpha = 0.24f)
            }
        )
    }

    CompositionLocalProvider(
        LocalLikkhoColors provides palette,
        LocalLikkhoDateTimeFont provides resolvedDateTimeFamily,
        LocalLikkhoDateTimeFontMode provides dateTimeFont
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            shapes = LikkhoShapes,
            typography = LikkhoTypography
        ) {
            CompositionLocalProvider(
                LocalTextSelectionColors provides textSelectionColors,
                content = content
            )
        }
    }
}
