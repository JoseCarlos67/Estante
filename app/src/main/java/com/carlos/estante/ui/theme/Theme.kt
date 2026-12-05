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
        PalettePreviewColors(Color(0xFF8BB4F8), Color(0xFF5EE0DC), Color(0xFF0B0D12))
    } else {
        PalettePreviewColors(Color(0xFF1F4382), Color(0xFF1B7573), Color(0xFFEAEFF7))
    }
    AppColorPalette.EMERALD_OBSIDIAN -> if (isDark) {
        PalettePreviewColors(Color(0xFF5CE3C8), Color(0xFFF2B563), Color(0xFF090D0D))
    } else {
        PalettePreviewColors(Color(0xFF0A6B5C), Color(0xFFC47626), Color(0xFFE9F0EE))
    }
    AppColorPalette.AMETHYST_SLATE -> if (isDark) {
        PalettePreviewColors(Color(0xFFB9A3FF), Color(0xFF6CE0DB), Color(0xFF0B0A10))
    } else {
        PalettePreviewColors(Color(0xFF523999), Color(0xFF1E7A78), Color(0xFFECEAF5))
    }
    AppColorPalette.CARBON_AMBER -> if (isDark) {
        PalettePreviewColors(Color(0xFFFFB457), Color(0xFF66D6DC), Color(0xFF0A0A0C))
    } else {
        PalettePreviewColors(Color(0xFFB85412), Color(0xFF14727D), Color(0xFFEDEAE4))
    }
}

private data class PaletteBundle(
    val lightScheme: ColorScheme,
    val darkScheme: ColorScheme,
    val lightExtended: EstanteExtendedColors,
    val darkExtended: EstanteExtendedColors
)

private val IndigoInkBundle = PaletteBundle(
    lightScheme = lightColorScheme(
        primary = Color(0xFF1F4382),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD0E0FA),
        onPrimaryContainer = Color(0xFF0A1D40),
        secondary = Color(0xFF1B7573),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFC9F0EE),
        onSecondaryContainer = Color(0xFF083B3A),
        tertiary = Color(0xFFA66B1A),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFEAEFF7),
        onBackground = Color(0xFF0F141E),
        surface = Color(0xFFEAEFF7),
        onSurface = Color(0xFF0F141E),
        surfaceVariant = Color(0xFFDCE4F2),
        onSurfaceVariant = Color(0xFF424E63),
        outline = Color(0xFFB8C6DC)
    ),
    darkScheme = darkColorScheme(
        primary = Color(0xFF8BB4F8),
        onPrimary = Color(0xFF081A36),
        primaryContainer = Color(0xFF1F3B6E),
        onPrimaryContainer = Color(0xFFE3EDFF),
        secondary = Color(0xFF5EE0DC),
        onSecondary = Color(0xFF062625),
        secondaryContainer = Color(0xFF154442),
        onSecondaryContainer = Color(0xFFA6F5F2),
        tertiary = Color(0xFFF0BC68),
        onTertiary = Color(0xFF2B1A04),
        background = Color(0xFF0B0D12),
        onBackground = Color(0xFFF6F8FC),
        surface = Color(0xFF0B0D12),
        onSurface = Color(0xFFF6F8FC),
        surfaceVariant = Color(0xFF242C3D),
        onSurfaceVariant = Color(0xFFB8C3D6),
        outline = Color(0xFF3E4B66)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFC5D1E3),
        softSurface = Color(0xFFE1E8F4),
        mutedText = Color(0xFF4A5568),
        tealAccent = Color(0xFF167370),
        tealContainer = Color(0xFFC9F0EE),
        onTealContainer = Color(0xFF0D4E4C),
        readingBadgeContainer = Color(0xFFD4E2FA),
        onReadingBadgeContainer = Color(0xFF183973),
        neutralBadgeContainer = Color(0xFFDDE4F0),
        onNeutralBadgeContainer = Color(0xFF3B475C),
        abandonedBadgeContainer = Color(0xFFF7D6D6),
        onAbandonedBadgeContainer = Color(0xFF8C2626)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF181E2B),
        cardBorder = Color(0xFF39455E),
        softSurface = Color(0xFF242C3D),
        mutedText = Color(0xFFB8C3D6),
        tealAccent = Color(0xFF5EE0DC),
        tealContainer = Color(0xFF144240),
        onTealContainer = Color(0xFFA6F5F2),
        readingBadgeContainer = Color(0xFF213C6E),
        onReadingBadgeContainer = Color(0xFFC4DBFF),
        neutralBadgeContainer = Color(0xFF293245),
        onNeutralBadgeContainer = Color(0xFFD4DDEC),
        abandonedBadgeContainer = Color(0xFF4F2124),
        onAbandonedBadgeContainer = Color(0xFFFFB0B4)
    )
)

private val EmeraldObsidianBundle = PaletteBundle(
    lightScheme = lightColorScheme(
        primary = Color(0xFF0A6B5C),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFC2F0E6),
        onPrimaryContainer = Color(0xFF042E27),
        secondary = Color(0xFFC47626),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFCE2C5),
        onSecondaryContainer = Color(0xFF472404),
        tertiary = Color(0xFF3D646E),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFE9F0EE),
        onBackground = Color(0xFF0E1716),
        surface = Color(0xFFE9F0EE),
        onSurface = Color(0xFF0E1716),
        surfaceVariant = Color(0xFFD8E6E3),
        onSurfaceVariant = Color(0xFF3E5250),
        outline = Color(0xFFB4C9C5)
    ),
    darkScheme = darkColorScheme(
        primary = Color(0xFF5CE3C8),
        onPrimary = Color(0xFF042922),
        primaryContainer = Color(0xFF114D42),
        onPrimaryContainer = Color(0xFFD0FAF1),
        secondary = Color(0xFFF2B563),
        onSecondary = Color(0xFF2E1A03),
        secondaryContainer = Color(0xFF523510),
        onSecondaryContainer = Color(0xFFFFE6C7),
        tertiary = Color(0xFFA0C5CE),
        onTertiary = Color(0xFF0E2429),
        background = Color(0xFF090D0D),
        onBackground = Color(0xFFF2FAF8),
        surface = Color(0xFF090D0D),
        onSurface = Color(0xFFF2FAF8),
        surfaceVariant = Color(0xFF212E2E),
        onSurfaceVariant = Color(0xFFAECCC8),
        outline = Color(0xFF364D4B)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFBFCECB),
        softSurface = Color(0xFFDFEAE8),
        mutedText = Color(0xFF445956),
        tealAccent = Color(0xFF0A6B5C),
        tealContainer = Color(0xFFC2F0E6),
        onTealContainer = Color(0xFF074A40),
        readingBadgeContainer = Color(0xFFFCE2C5),
        onReadingBadgeContainer = Color(0xFF8F4F0E),
        neutralBadgeContainer = Color(0xFFDCE6E4),
        onNeutralBadgeContainer = Color(0xFF3B4F4C),
        abandonedBadgeContainer = Color(0xFFF7D6D6),
        onAbandonedBadgeContainer = Color(0xFF8C2626)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF162020),
        cardBorder = Color(0xFF324746),
        softSurface = Color(0xFF212E2E),
        mutedText = Color(0xFFAECCC8),
        tealAccent = Color(0xFF5CE3C8),
        tealContainer = Color(0xFF12453C),
        onTealContainer = Color(0xFFA0F5E4),
        readingBadgeContainer = Color(0xFF4D310F),
        onReadingBadgeContainer = Color(0xFFFFD094),
        neutralBadgeContainer = Color(0xFF243333),
        onNeutralBadgeContainer = Color(0xFFCDE0DD),
        abandonedBadgeContainer = Color(0xFF4F2124),
        onAbandonedBadgeContainer = Color(0xFFFFB0B4)
    )
)

private val AmethystSlateBundle = PaletteBundle(
    lightScheme = lightColorScheme(
        primary = Color(0xFF523999),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE2D8FC),
        onPrimaryContainer = Color(0xFF1E0E4A),
        secondary = Color(0xFF1E7A78),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFC8F0EE),
        onSecondaryContainer = Color(0xFF083D3B),
        tertiary = Color(0xFF8F5283),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFECEAF5),
        onBackground = Color(0xFF141120),
        surface = Color(0xFFECEAF5),
        onSurface = Color(0xFF141120),
        surfaceVariant = Color(0xFFDFDCF0),
        onSurfaceVariant = Color(0xFF4B4563),
        outline = Color(0xFFC2BCDB)
    ),
    darkScheme = darkColorScheme(
        primary = Color(0xFFB9A3FF),
        onPrimary = Color(0xFF1B0E47),
        primaryContainer = Color(0xFF3A2875),
        onPrimaryContainer = Color(0xFFECE5FF),
        secondary = Color(0xFF6CE0DB),
        onSecondary = Color(0xFF062927),
        secondaryContainer = Color(0xFF154745),
        onSecondaryContainer = Color(0xFFA8F5F1),
        tertiary = Color(0xFFE0ACE0),
        onTertiary = Color(0xFF301330),
        background = Color(0xFF0B0A10),
        onBackground = Color(0xFFF6F3FC),
        surface = Color(0xFF0B0A10),
        onSurface = Color(0xFFF6F3FC),
        surfaceVariant = Color(0xFF28243A),
        onSurfaceVariant = Color(0xFFBEB7D6),
        outline = Color(0xFF464063)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFCBC5DF),
        softSurface = Color(0xFFE3DFF0),
        mutedText = Color(0xFF504A66),
        tealAccent = Color(0xFF1E7A78),
        tealContainer = Color(0xFFC8F0EE),
        onTealContainer = Color(0xFF0E5452),
        readingBadgeContainer = Color(0xFFE2D8FC),
        onReadingBadgeContainer = Color(0xFF432A87),
        neutralBadgeContainer = Color(0xFFE0DCEE),
        onNeutralBadgeContainer = Color(0xFF46405C),
        abandonedBadgeContainer = Color(0xFFF7D6D6),
        onAbandonedBadgeContainer = Color(0xFF8C2626)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF1B1829),
        cardBorder = Color(0xFF423C5C),
        softSurface = Color(0xFF28243A),
        mutedText = Color(0xFFBEB7D6),
        tealAccent = Color(0xFF6CE0DB),
        tealContainer = Color(0xFF154745),
        onTealContainer = Color(0xFFA8F5F1),
        readingBadgeContainer = Color(0xFF36256B),
        onReadingBadgeContainer = Color(0xFFD8CAFF),
        neutralBadgeContainer = Color(0xFF2B273D),
        onNeutralBadgeContainer = Color(0xFFD8D3EC),
        abandonedBadgeContainer = Color(0xFF4F2124),
        onAbandonedBadgeContainer = Color(0xFFFFB0B4)
    )
)

private val CarbonAmberBundle = PaletteBundle(
    lightScheme = lightColorScheme(
        primary = Color(0xFFB85412),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFEDEC7),
        onPrimaryContainer = Color(0xFF401A02),
        secondary = Color(0xFF14727D),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFC8EEF2),
        onSecondaryContainer = Color(0xFF06383E),
        tertiary = Color(0xFF54504B),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFEDEAE4),
        onBackground = Color(0xFF141312),
        surface = Color(0xFFEDEAE4),
        onSurface = Color(0xFF141312),
        surfaceVariant = Color(0xFFE0DCD4),
        onSurfaceVariant = Color(0xFF4F4C46),
        outline = Color(0xFFC7C2B8)
    ),
    darkScheme = darkColorScheme(
        primary = Color(0xFFFFB457),
        onPrimary = Color(0xFF291400),
        primaryContainer = Color(0xFF593108),
        onPrimaryContainer = Color(0xFFFFE8CC),
        secondary = Color(0xFF66D6DC),
        onSecondary = Color(0xFF052729),
        secondaryContainer = Color(0xFF144548),
        onSecondaryContainer = Color(0xFFA8F2F6),
        tertiary = Color(0xFFC4BFB8),
        onTertiary = Color(0xFF211F1D),
        background = Color(0xFF0A0A0C),
        onBackground = Color(0xFFF7F5F0),
        surface = Color(0xFF0A0A0C),
        onSurface = Color(0xFFF7F5F0),
        surfaceVariant = Color(0xFF26262D),
        onSurfaceVariant = Color(0xFFC0BCB4),
        outline = Color(0xFF42424C)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFCFCAC0),
        softSurface = Color(0xFFE3DFD7),
        mutedText = Color(0xFF524E49),
        tealAccent = Color(0xFF14727D),
        tealContainer = Color(0xFFC8EEF2),
        onTealContainer = Color(0xFF0C5058),
        readingBadgeContainer = Color(0xFFFEDEC7),
        onReadingBadgeContainer = Color(0xFF96410A),
        neutralBadgeContainer = Color(0xFFE2DED7),
        onNeutralBadgeContainer = Color(0xFF47443F),
        abandonedBadgeContainer = Color(0xFFF7D6D6),
        onAbandonedBadgeContainer = Color(0xFF8C2626)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF19191E),
        cardBorder = Color(0xFF3E3E47),
        softSurface = Color(0xFF26262D),
        mutedText = Color(0xFFC0BCB4),
        tealAccent = Color(0xFF66D6DC),
        tealContainer = Color(0xFF144548),
        onTealContainer = Color(0xFFA8F2F6),
        readingBadgeContainer = Color(0xFF522E09),
        onReadingBadgeContainer = Color(0xFFFFD094),
        neutralBadgeContainer = Color(0xFF2A2A32),
        onNeutralBadgeContainer = Color(0xFFDAD7D0),
        abandonedBadgeContainer = Color(0xFF4F2124),
        onAbandonedBadgeContainer = Color(0xFFFFB0B4)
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
