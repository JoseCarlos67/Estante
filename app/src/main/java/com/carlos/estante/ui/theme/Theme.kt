package com.carlos.estante.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.carlos.estante.data.local.AppColorPalette
import com.carlos.estante.data.local.AppThemeMode

@Immutable
data class EstanteExtendedColors(
    val cardBackground: Color,
    val cardBorder: Color,
    val softSurface: Color,
    val mutedText: Color,
    val tealAccent: Color,
    val tealContainer: Color,
    val onTealContainer: Color,
    val readingBadgeContainer: Color,
    val onReadingBadgeContainer: Color,
    val neutralBadgeContainer: Color,
    val onNeutralBadgeContainer: Color,
    val abandonedBadgeContainer: Color,
    val onAbandonedBadgeContainer: Color
)

data class PalettePreviewColors(
    val primary: Color,
    val secondary: Color,
    val background: Color
)

fun AppColorPalette.previewColors(isDark: Boolean): PalettePreviewColors = when (this) {
    AppColorPalette.INDIGO_INK -> if (isDark) {
        PalettePreviewColors(Color(0xFFDF9243), Color(0xFF6BB3A0), Color(0xFF14100E))
    } else {
        PalettePreviewColors(Color(0xFF9E3B20), Color(0xFF345941), Color(0xFFF6F1E7))
    }
    AppColorPalette.EMERALD_OBSIDIAN -> if (isDark) {
        PalettePreviewColors(Color(0xFF2DD4A3), Color(0xFF60B4D8), Color(0xFF121716))
    } else {
        PalettePreviewColors(Color(0xFF0B7A5E), Color(0xFF2B5C78), Color(0xFFF6FAF8))
    }
    AppColorPalette.AMETHYST_SLATE -> if (isDark) {
        PalettePreviewColors(Color(0xFFA78BFA), Color(0xFF4FD1C5), Color(0xFF14151C))
    } else {
        PalettePreviewColors(Color(0xFF6B46C1), Color(0xFF2C7A7B), Color(0xFFF8F7FC))
    }
    AppColorPalette.CARBON_AMBER -> if (isDark) {
        PalettePreviewColors(Color(0xFFEAEAE6), Color(0xFFA3A39E), Color(0xFF0D0D0D))
    } else {
        PalettePreviewColors(Color(0xFF1A1A1A), Color(0xFF5C5C58), Color(0xFFF4F4F1))
    }
}

private data class PaletteBundle(
    val lightScheme: ColorScheme,
    val darkScheme: ColorScheme,
    val lightExtended: EstanteExtendedColors,
    val darkExtended: EstanteExtendedColors
)

private val IndigoInkBundle = PaletteBundle(
    // Stitch Editorial Warm Paper & Terracotta (Light)
    lightScheme = lightColorScheme(
        primary = Color(0xFF9E3B20),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFF5DFD7),
        onPrimaryContainer = Color(0xFF4A180B),
        secondary = Color(0xFF345941),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFDCE8DF),
        onSecondaryContainer = Color(0xFF122E1D),
        tertiary = Color(0xFF8A5A19),
        onTertiary = Color(0xFFFFFFFF),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF410E0B),
        background = Color(0xFFF6F1E7),
        onBackground = Color(0xFF211D18),
        surface = Color(0xFFF6F1E7),
        onSurface = Color(0xFF211D18),
        surfaceVariant = Color(0xFFECE4D5),
        onSurfaceVariant = Color(0xFF5E554B),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF6F1E7),
        surfaceContainer = Color(0xFFFCF9F2),
        surfaceContainerHigh = Color(0xFFFCF9F2),
        surfaceContainerHighest = Color(0xFFECE4D5),
        outline = Color(0xFFDDD3C2),
        outlineVariant = Color(0xFFDDD3C2)
    ),
    // Stitch Editorial Warm Espresso & Amber-Gold (Dark)
    darkScheme = darkColorScheme(
        primary = Color(0xFFDF9243),
        onPrimary = Color(0xFF14100E),
        primaryContainer = Color(0xFF4A2E14),
        onPrimaryContainer = Color(0xFFFDE2C4),
        secondary = Color(0xFF6BB3A0),
        onSecondary = Color(0xFF0B241D),
        secondaryContainer = Color(0xFF1B3B32),
        onSecondaryContainer = Color(0xFFC4ECE0),
        tertiary = Color(0xFFE5B567),
        onTertiary = Color(0xFF261904),
        error = Color(0xFFF2B8B5),
        onError = Color(0xFF601410),
        errorContainer = Color(0xFF8C1D18),
        onErrorContainer = Color(0xFFF9DEDC),
        background = Color(0xFF14100E),
        onBackground = Color(0xFFF3EDE2),
        surface = Color(0xFF14100E),
        onSurface = Color(0xFFF3EDE2),
        surfaceVariant = Color(0xFF2A221E),
        onSurfaceVariant = Color(0xFFBFB5A6),
        surfaceContainerLowest = Color(0xFF0E0B0A),
        surfaceContainerLow = Color(0xFF14100E),
        surfaceContainer = Color(0xFF1F1916),
        surfaceContainerHigh = Color(0xFF1F1916),
        surfaceContainerHighest = Color(0xFF2A221E),
        outline = Color(0xFF382E29),
        outlineVariant = Color(0xFF382E29)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFCF9F2),
        cardBorder = Color(0xFFDDD3C2),
        softSurface = Color(0xFFECE4D5),
        mutedText = Color(0xFF5E554B),
        tealAccent = Color(0xFF345941),
        tealContainer = Color(0xFFDCE8DF),
        onTealContainer = Color(0xFF122E1D),
        readingBadgeContainer = Color(0xFFF5DFD7),
        onReadingBadgeContainer = Color(0xFF4A180B),
        neutralBadgeContainer = Color(0xFFECE4D5),
        onNeutralBadgeContainer = Color(0xFF5E554B),
        abandonedBadgeContainer = Color(0xFFF9DEDC),
        onAbandonedBadgeContainer = Color(0xFF410E0B)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF1F1916),
        cardBorder = Color(0xFF382E29),
        softSurface = Color(0xFF2A221E),
        mutedText = Color(0xFFBFB5A6),
        tealAccent = Color(0xFF6BB3A0),
        tealContainer = Color(0xFF1B3B32),
        onTealContainer = Color(0xFFC4ECE0),
        readingBadgeContainer = Color(0xFF4A2E14),
        onReadingBadgeContainer = Color(0xFFFDE2C4),
        neutralBadgeContainer = Color(0xFF2A221E),
        onNeutralBadgeContainer = Color(0xFFF3EDE2),
        abandonedBadgeContainer = Color(0xFF8C1D18),
        onAbandonedBadgeContainer = Color(0xFFF9DEDC)
    )
)

private val EmeraldObsidianBundle = PaletteBundle(
    // Neutro Editorial: Branco frio sutil + Esmeralda profundo (Claro)
    lightScheme = lightColorScheme(
        primary = Color(0xFF0B7A5E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD5F2E8),
        onPrimaryContainer = Color(0xFF032D22),
        secondary = Color(0xFF2B5C78),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD9EAF5),
        onSecondaryContainer = Color(0xFF0D2838),
        tertiary = Color(0xFFB37417),
        onTertiary = Color(0xFFFFFFFF),
        error = Color(0xFFC62828),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFDE2E1),
        onErrorContainer = Color(0xFF4F0B0B),
        background = Color(0xFFF6FAF8),
        onBackground = Color(0xFF151C19),
        surface = Color(0xFFF6FAF8),
        onSurface = Color(0xFF151C19),
        surfaceVariant = Color(0xFFE9F2EE),
        onSurfaceVariant = Color(0xFF4F615A),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF6FAF8),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF),
        surfaceContainerHighest = Color(0xFFE9F2EE),
        outline = Color(0xFFD5E3DC),
        outlineVariant = Color(0xFFD5E3DC)
    ),
    // Neutro Editorial: Obsidiana fria + Esmeralda vivo (Escuro)
    darkScheme = darkColorScheme(
        primary = Color(0xFF2DD4A3),
        onPrimary = Color(0xFF03261C),
        primaryContainer = Color(0xFF113C30),
        onPrimaryContainer = Color(0xFFC2F7E6),
        secondary = Color(0xFF60B4D8),
        onSecondary = Color(0xFF08222E),
        secondaryContainer = Color(0xFF163544),
        onSecondaryContainer = Color(0xFFCDEAF7),
        tertiary = Color(0xFFF0B85A),
        onTertiary = Color(0xFF291902),
        error = Color(0xFFF2B8B5),
        onError = Color(0xFF601410),
        errorContainer = Color(0xFF7D1F1A),
        onErrorContainer = Color(0xFFFDE2E1),
        background = Color(0xFF121716),
        onBackground = Color(0xFFECF3F0),
        surface = Color(0xFF121716),
        onSurface = Color(0xFFECF3F0),
        surfaceVariant = Color(0xFF242E2B),
        onSurfaceVariant = Color(0xFF9EB0A9),
        surfaceContainerLowest = Color(0xFF0C100F),
        surfaceContainerLow = Color(0xFF121716),
        surfaceContainer = Color(0xFF1B2220),
        surfaceContainerHigh = Color(0xFF1B2220),
        surfaceContainerHighest = Color(0xFF242E2B),
        outline = Color(0xFF32403C),
        outlineVariant = Color(0xFF32403C)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFD5E3DC),
        softSurface = Color(0xFFE9F2EE),
        mutedText = Color(0xFF4F615A),
        tealAccent = Color(0xFF0B7A5E),
        tealContainer = Color(0xFFD5F2E8),
        onTealContainer = Color(0xFF032D22),
        readingBadgeContainer = Color(0xFFD5F2E8),
        onReadingBadgeContainer = Color(0xFF032D22),
        neutralBadgeContainer = Color(0xFFE9F2EE),
        onNeutralBadgeContainer = Color(0xFF4F615A),
        abandonedBadgeContainer = Color(0xFFFDE2E1),
        onAbandonedBadgeContainer = Color(0xFF4F0B0B)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF1B2220),
        cardBorder = Color(0xFF32403C),
        softSurface = Color(0xFF242E2B),
        mutedText = Color(0xFF9EB0A9),
        tealAccent = Color(0xFF2DD4A3),
        tealContainer = Color(0xFF113C30),
        onTealContainer = Color(0xFFC2F7E6),
        readingBadgeContainer = Color(0xFF113C30),
        onReadingBadgeContainer = Color(0xFFC2F7E6),
        neutralBadgeContainer = Color(0xFF242E2B),
        onNeutralBadgeContainer = Color(0xFFDCE8E3),
        abandonedBadgeContainer = Color(0xFF7D1F1A),
        onAbandonedBadgeContainer = Color(0xFFFDE2E1)
    )
)

private val AmethystSlateBundle = PaletteBundle(
    // Neutro Editorial: Branco-ardósia + Ametista rico (Claro)
    lightScheme = lightColorScheme(
        primary = Color(0xFF6B46C1),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFEDE6FA),
        onPrimaryContainer = Color(0xFF241052),
        secondary = Color(0xFF2C7A7B),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD7F0F0),
        onSecondaryContainer = Color(0xFF0C2E2E),
        tertiary = Color(0xFFB76E22),
        onTertiary = Color(0xFFFFFFFF),
        error = Color(0xFFC62828),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFDE2E1),
        onErrorContainer = Color(0xFF4F0B0B),
        background = Color(0xFFF8F7FC),
        onBackground = Color(0xFF191821),
        surface = Color(0xFFF8F7FC),
        onSurface = Color(0xFF191821),
        surfaceVariant = Color(0xFFEEECF7),
        onSurfaceVariant = Color(0xFF5B586B),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF8F7FC),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF),
        surfaceContainerHighest = Color(0xFFEEECF7),
        outline = Color(0xFFDDD9EC),
        outlineVariant = Color(0xFFDDD9EC)
    ),
    // Neutro Editorial: Azul-grafite profundo + Ametista luminoso (Escuro)
    darkScheme = darkColorScheme(
        primary = Color(0xFFA78BFA),
        onPrimary = Color(0xFF1B0D3E),
        primaryContainer = Color(0xFF332459),
        onPrimaryContainer = Color(0xFFEBE4FF),
        secondary = Color(0xFF4FD1C5),
        onSecondary = Color(0xFF062624),
        secondaryContainer = Color(0xFF143836),
        onSecondaryContainer = Color(0xFFC4F5F0),
        tertiary = Color(0xFFF6AD55),
        onTertiary = Color(0xFF2B1702),
        error = Color(0xFFF2B8B5),
        onError = Color(0xFF601410),
        errorContainer = Color(0xFF7D1F1A),
        onErrorContainer = Color(0xFFFDE2E1),
        background = Color(0xFF14151C),
        onBackground = Color(0xFFF0EFF7),
        surface = Color(0xFF14151C),
        onSurface = Color(0xFFF0EFF7),
        surfaceVariant = Color(0xFF272A38),
        onSurfaceVariant = Color(0xFFA3A6BA),
        surfaceContainerLowest = Color(0xFF0E0F14),
        surfaceContainerLow = Color(0xFF14151C),
        surfaceContainer = Color(0xFF1D1F2A),
        surfaceContainerHigh = Color(0xFF1D1F2A),
        surfaceContainerHighest = Color(0xFF272A38),
        outline = Color(0xFF363A4D),
        outlineVariant = Color(0xFF363A4D)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFDDD9EC),
        softSurface = Color(0xFFEEECF7),
        mutedText = Color(0xFF5B586B),
        tealAccent = Color(0xFF2C7A7B),
        tealContainer = Color(0xFFD7F0F0),
        onTealContainer = Color(0xFF0C2E2E),
        readingBadgeContainer = Color(0xFFEDE6FA),
        onReadingBadgeContainer = Color(0xFF241052),
        neutralBadgeContainer = Color(0xFFEEECF7),
        onNeutralBadgeContainer = Color(0xFF5B586B),
        abandonedBadgeContainer = Color(0xFFFDE2E1),
        onAbandonedBadgeContainer = Color(0xFF4F0B0B)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF1D1F2A),
        cardBorder = Color(0xFF363A4D),
        softSurface = Color(0xFF272A38),
        mutedText = Color(0xFFA3A6BA),
        tealAccent = Color(0xFF4FD1C5),
        tealContainer = Color(0xFF143836),
        onTealContainer = Color(0xFFC4F5F0),
        readingBadgeContainer = Color(0xFF332459),
        onReadingBadgeContainer = Color(0xFFEBE4FF),
        neutralBadgeContainer = Color(0xFF272A38),
        onNeutralBadgeContainer = Color(0xFFE2E0F0),
        abandonedBadgeContainer = Color(0xFF7D1F1A),
        onAbandonedBadgeContainer = Color(0xFFFDE2E1)
    )
)

private val CarbonAmberBundle = PaletteBundle(
    // E-Ink: Papel eletrônico monocromático de alto contraste (Claro)
    lightScheme = lightColorScheme(
        primary = Color(0xFF1A1A1A),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE2E2DC),
        onPrimaryContainer = Color(0xFF111111),
        secondary = Color(0xFF424240),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFE8E8E3),
        onSecondaryContainer = Color(0xFF1A1A18),
        tertiary = Color(0xFF5C5C58),
        onTertiary = Color(0xFFFFFFFF),
        error = Color(0xFF8C1D18),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFEDEDEA),
        onErrorContainer = Color(0xFF1A1A1A),
        background = Color(0xFFF4F4F1),
        onBackground = Color(0xFF111111),
        surface = Color(0xFFF4F4F1),
        onSurface = Color(0xFF111111),
        surfaceVariant = Color(0xFFE8E8E3),
        onSurfaceVariant = Color(0xFF4E4E4B),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF4F4F1),
        surfaceContainer = Color(0xFFFFFFFF),
        surfaceContainerHigh = Color(0xFFFFFFFF),
        surfaceContainerHighest = Color(0xFFE8E8E3),
        outline = Color(0xFFC6C6C1),
        outlineVariant = Color(0xFFC6C6C1)
    ),
    // E-Ink Noturno: Preto-tinta profundo + Papel luminoso (Escuro)
    darkScheme = darkColorScheme(
        primary = Color(0xFFEAEAE6),
        onPrimary = Color(0xFF111111),
        primaryContainer = Color(0xFF2D2D2B),
        onPrimaryContainer = Color(0xFFF2F2EE),
        secondary = Color(0xFFC2C2BC),
        onSecondary = Color(0xFF111111),
        secondaryContainer = Color(0xFF262624),
        onSecondaryContainer = Color(0xFFEAEAE6),
        tertiary = Color(0xFFB0B0AA),
        onTertiary = Color(0xFF141414),
        error = Color(0xFFE0B4B0),
        onError = Color(0xFF2B0B09),
        errorContainer = Color(0xFF3A2322),
        onErrorContainer = Color(0xFFF2F2EE),
        background = Color(0xFF0D0D0D),
        onBackground = Color(0xFFF2F2EE),
        surface = Color(0xFF0D0D0D),
        onSurface = Color(0xFFF2F2EE),
        surfaceVariant = Color(0xFF232323),
        onSurfaceVariant = Color(0xFFA3A39E),
        surfaceContainerLowest = Color(0xFF080808),
        surfaceContainerLow = Color(0xFF0D0D0D),
        surfaceContainer = Color(0xFF181818),
        surfaceContainerHigh = Color(0xFF181818),
        surfaceContainerHighest = Color(0xFF232323),
        outline = Color(0xFF363636),
        outlineVariant = Color(0xFF363636)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFC6C6C1),
        softSurface = Color(0xFFE8E8E3),
        mutedText = Color(0xFF4E4E4B),
        tealAccent = Color(0xFF333330),
        tealContainer = Color(0xFFE2E2DC),
        onTealContainer = Color(0xFF111111),
        readingBadgeContainer = Color(0xFFE2E2DC),
        onReadingBadgeContainer = Color(0xFF111111),
        neutralBadgeContainer = Color(0xFFE8E8E3),
        onNeutralBadgeContainer = Color(0xFF4E4E4B),
        abandonedBadgeContainer = Color(0xFFEDEDEA),
        onAbandonedBadgeContainer = Color(0xFF1A1A1A)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF181818),
        cardBorder = Color(0xFF363636),
        softSurface = Color(0xFF232323),
        mutedText = Color(0xFFA3A39E),
        tealAccent = Color(0xFFC2C2BC),
        tealContainer = Color(0xFF262624),
        onTealContainer = Color(0xFFEAEAE6),
        readingBadgeContainer = Color(0xFF2D2D2B),
        onReadingBadgeContainer = Color(0xFFF2F2EE),
        neutralBadgeContainer = Color(0xFF232323),
        onNeutralBadgeContainer = Color(0xFFE2E2DE),
        abandonedBadgeContainer = Color(0xFF3A2322),
        onAbandonedBadgeContainer = Color(0xFFF2F2EE)
    )
)

val LocalEstanteColors = staticCompositionLocalOf { IndigoInkBundle.lightExtended }

private val EstanteTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 31.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 21.sp,
        lineHeight = 27.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

object EstanteThemeColors {
    val extended: EstanteExtendedColors
        @Composable
        get() = LocalEstanteColors.current
}

@Composable
fun EstanteTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    colorPalette: AppColorPalette = AppColorPalette.INDIGO_INK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val bundle = when (colorPalette) {
        AppColorPalette.INDIGO_INK -> IndigoInkBundle
        AppColorPalette.EMERALD_OBSIDIAN -> EmeraldObsidianBundle
        AppColorPalette.AMETHYST_SLATE -> AmethystSlateBundle
        AppColorPalette.CARBON_AMBER -> CarbonAmberBundle
    }

    val colorScheme = if (isDark) bundle.darkScheme else bundle.lightScheme
    val extendedColors = if (isDark) bundle.darkExtended else bundle.lightExtended

    CompositionLocalProvider(LocalEstanteColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EstanteTypography,
            content = content
        )
    }
}
