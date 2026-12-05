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
        PalettePreviewColors(Color(0xFF7FA3E0), Color(0xFF5CB8B6), Color(0xFF11141B))
    } else {
        PalettePreviewColors(Color(0xFF2C4A7E), Color(0xFF2A6E6D), Color(0xFFF6F8FB))
    }
    AppColorPalette.EMERALD_OBSIDIAN -> if (isDark) {
        PalettePreviewColors(Color(0xFF4FD1B8), Color(0xFFE5A95E), Color(0xFF0F1414))
    } else {
        PalettePreviewColors(Color(0xFF0F6B5E), Color(0xFFC27D38), Color(0xFFF5F8F7))
    }
    AppColorPalette.AMETHYST_SLATE -> if (isDark) {
        PalettePreviewColors(Color(0xFFA994F0), Color(0xFF64C5C1), Color(0xFF121118))
    } else {
        PalettePreviewColors(Color(0xFF5A4596), Color(0xFF2B7A78), Color(0xFFF7F6FA))
    }
    AppColorPalette.CARBON_AMBER -> if (isDark) {
        PalettePreviewColors(Color(0xFFF0A44B), Color(0xFF5CC2C8), Color(0xFF111113))
    } else {
        PalettePreviewColors(Color(0xFFB35C1E), Color(0xFF1E6F78), Color(0xFFF8F7F4))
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
        primary = Color(0xFF2C4A7E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD8E4F8),
        onPrimaryContainer = Color(0xFF102242),
        secondary = Color(0xFF2A6E6D),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD7F0EE),
        onSecondaryContainer = Color(0xFF113F3E),
        tertiary = Color(0xFFA87428),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFF6F8FB),
        onBackground = Color(0xFF191E28),
        surface = Color(0xFFF6F8FB),
        onSurface = Color(0xFF191E28),
        surfaceVariant = Color(0xFFEAEEF5),
        onSurfaceVariant = Color(0xFF5A6373),
        outline = Color(0xFFD4DCE8)
    ),
    darkScheme = darkColorScheme(
        primary = Color(0xFF7FA3E0),
        onPrimary = Color(0xFF0D1E3B),
        primaryContainer = Color(0xFF1E355E),
        onPrimaryContainer = Color(0xFFD8E4F8),
        secondary = Color(0xFF5CB8B6),
        onSecondary = Color(0xFF0A2726),
        secondaryContainer = Color(0xFF173837),
        onSecondaryContainer = Color(0xFF95E0DE),
        tertiary = Color(0xFFD8A85B),
        onTertiary = Color(0xFF2D1E07),
        background = Color(0xFF11141B),
        onBackground = Color(0xFFEAEFF7),
        surface = Color(0xFF11141B),
        onSurface = Color(0xFFEAEFF7),
        surfaceVariant = Color(0xFF1D222D),
        onSurfaceVariant = Color(0xFF9AA4B6),
        outline = Color(0xFF2F3748)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFDCE2EE),
        softSurface = Color(0xFFEAEEF5),
        mutedText = Color(0xFF60697A),
        tealAccent = Color(0xFF2A6E6D),
        tealContainer = Color(0xFFD7F0EE),
        onTealContainer = Color(0xFF175554),
        readingBadgeContainer = Color(0xFFDEE7F8),
        onReadingBadgeContainer = Color(0xFF24437A),
        neutralBadgeContainer = Color(0xFFE6EBF3),
        onNeutralBadgeContainer = Color(0xFF4F596A),
        abandonedBadgeContainer = Color(0xFFF5DFDF),
        onAbandonedBadgeContainer = Color(0xFF8E3B3B)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF181C26),
        cardBorder = Color(0xFF2A3142),
        softSurface = Color(0xFF212735),
        mutedText = Color(0xFF9AA4B6),
        tealAccent = Color(0xFF5CB8B6),
        tealContainer = Color(0xFF173837),
        onTealContainer = Color(0xFF95E0DE),
        readingBadgeContainer = Color(0xFF1D3257),
        onReadingBadgeContainer = Color(0xFFACC6F2),
        neutralBadgeContainer = Color(0xFF242B3A),
        onNeutralBadgeContainer = Color(0xFFBFC8D9),
        abandonedBadgeContainer = Color(0xFF3D2222),
        onAbandonedBadgeContainer = Color(0xFFE89E9E)
    )
)

private val EmeraldObsidianBundle = PaletteBundle(
    lightScheme = lightColorScheme(
        primary = Color(0xFF0F6B5E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFCFF0E9),
        onPrimaryContainer = Color(0xFF06312A),
        secondary = Color(0xFFC27D38),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFFAE7D2),
        onSecondaryContainer = Color(0xFF472808),
        tertiary = Color(0xFF4B6B73),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFF5F8F7),
        onBackground = Color(0xFF151E1D),
        surface = Color(0xFFF5F8F7),
        onSurface = Color(0xFF151E1D),
        surfaceVariant = Color(0xFFE8EFEF),
        onSurfaceVariant = Color(0xFF526361),
        outline = Color(0xFFD0DEDB)
    ),
    darkScheme = darkColorScheme(
        primary = Color(0xFF4FD1B8),
        onPrimary = Color(0xFF062A24),
        primaryContainer = Color(0xFF12453C),
        onPrimaryContainer = Color(0xFFC4F5EB),
        secondary = Color(0xFFE5A95E),
        onSecondary = Color(0xFF2F1C05),
        secondaryContainer = Color(0xFF473014),
        onSecondaryContainer = Color(0xFFFCE2C2),
        tertiary = Color(0xFF94B5BC),
        onTertiary = Color(0xFF13262A),
        background = Color(0xFF0F1414),
        onBackground = Color(0xFFE8F1F0),
        surface = Color(0xFF0F1414),
        onSurface = Color(0xFFE8F1F0),
        surfaceVariant = Color(0xFF192222),
        onSurfaceVariant = Color(0xFF94A8A6),
        outline = Color(0xFF2A3837)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFD8E4E2),
        softSurface = Color(0xFFE8EFEF),
        mutedText = Color(0xFF5A6B69),
        tealAccent = Color(0xFF0F6B5E),
        tealContainer = Color(0xFFCFF0E9),
        onTealContainer = Color(0xFF0B5248),
        readingBadgeContainer = Color(0xFFFAE7D2),
        onReadingBadgeContainer = Color(0xFF9C5E1F),
        neutralBadgeContainer = Color(0xFFE5ECEB),
        onNeutralBadgeContainer = Color(0xFF4B5C5A),
        abandonedBadgeContainer = Color(0xFFF5DFDF),
        onAbandonedBadgeContainer = Color(0xFF8E3B3B)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF171F1F),
        cardBorder = Color(0xFF263434),
        softSurface = Color(0xFF1F2A2A),
        mutedText = Color(0xFF94A8A6),
        tealAccent = Color(0xFF4FD1B8),
        tealContainer = Color(0xFF133A33),
        onTealContainer = Color(0xFF8EEBD9),
        readingBadgeContainer = Color(0xFF402B13),
        onReadingBadgeContainer = Color(0xFFF5C384),
        neutralBadgeContainer = Color(0xFF222E2E),
        onNeutralBadgeContainer = Color(0xFFB8CAC8),
        abandonedBadgeContainer = Color(0xFF3D2222),
        onAbandonedBadgeContainer = Color(0xFFE89E9E)
    )
)

private val AmethystSlateBundle = PaletteBundle(
    lightScheme = lightColorScheme(
        primary = Color(0xFF5A4596),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFE7E0FA),
        onPrimaryContainer = Color(0xFF23144D),
        secondary = Color(0xFF2B7A78),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD6F0EE),
        onSecondaryContainer = Color(0xFF0D3E3C),
        tertiary = Color(0xFF8E5E84),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFF7F6FA),
        onBackground = Color(0xFF1C1926),
        surface = Color(0xFFF7F6FA),
        onSurface = Color(0xFF1C1926),
        surfaceVariant = Color(0xFFECEAF3),
        onSurfaceVariant = Color(0xFF605B72),
        outline = Color(0xFFD9D5E6)
    ),
    darkScheme = darkColorScheme(
        primary = Color(0xFFA994F0),
        onPrimary = Color(0xFF1E1245),
        primaryContainer = Color(0xFF352666),
        onPrimaryContainer = Color(0xFFE7E0FA),
        secondary = Color(0xFF64C5C1),
        onSecondary = Color(0xFF092A29),
        secondaryContainer = Color(0xFF173D3B),
        onSecondaryContainer = Color(0xFFA0E8E5),
        tertiary = Color(0xFFD2A4C8),
        onTertiary = Color(0xFF2E1729),
        background = Color(0xFF121118),
        onBackground = Color(0xFFEEEBF7),
        surface = Color(0xFF121118),
        onSurface = Color(0xFFEEEBF7),
        surfaceVariant = Color(0xFF1E1C28),
        onSurfaceVariant = Color(0xFFA39DB8),
        outline = Color(0xFF332F44)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFE0DCEB),
        softSurface = Color(0xFFECEAF3),
        mutedText = Color(0xFF645F76),
        tealAccent = Color(0xFF2B7A78),
        tealContainer = Color(0xFFD6F0EE),
        onTealContainer = Color(0xFF165B59),
        readingBadgeContainer = Color(0xFFE7E0FA),
        onReadingBadgeContainer = Color(0xFF4C3688),
        neutralBadgeContainer = Color(0xFFE9E7F1),
        onNeutralBadgeContainer = Color(0xFF565166),
        abandonedBadgeContainer = Color(0xFFF5DFDF),
        onAbandonedBadgeContainer = Color(0xFF8E3B3B)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF1B1924),
        cardBorder = Color(0xFF2E2B3E),
        softSurface = Color(0xFF242131),
        mutedText = Color(0xFFA39DB8),
        tealAccent = Color(0xFF64C5C1),
        tealContainer = Color(0xFF173D3B),
        onTealContainer = Color(0xFFA0E8E5),
        readingBadgeContainer = Color(0xFF30235B),
        onReadingBadgeContainer = Color(0xFFC8B9F8),
        neutralBadgeContainer = Color(0xFF262333),
        onNeutralBadgeContainer = Color(0xFFC6C1D9),
        abandonedBadgeContainer = Color(0xFF3D2222),
        onAbandonedBadgeContainer = Color(0xFFE89E9E)
    )
)

private val CarbonAmberBundle = PaletteBundle(
    lightScheme = lightColorScheme(
        primary = Color(0xFFB35C1E),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFFCE4D2),
        onPrimaryContainer = Color(0xFF421E05),
        secondary = Color(0xFF1E6F78),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD4EEF1),
        onSecondaryContainer = Color(0xFF0A3A40),
        tertiary = Color(0xFF5C5854),
        onTertiary = Color(0xFFFFFFFF),
        background = Color(0xFFF8F7F4),
        onBackground = Color(0xFF1A1918),
        surface = Color(0xFFF8F7F4),
        onSurface = Color(0xFF1A1918),
        surfaceVariant = Color(0xFFEFEDE8),
        onSurfaceVariant = Color(0xFF63605B),
        outline = Color(0xFFDFDCD5)
    ),
    darkScheme = darkColorScheme(
        primary = Color(0xFFF0A44B),
        onPrimary = Color(0xFF2B1602),
        primaryContainer = Color(0xFF4C2C0A),
        onPrimaryContainer = Color(0xFFFFE3C2),
        secondary = Color(0xFF5CC2C8),
        onSecondary = Color(0xFF07292B),
        secondaryContainer = Color(0xFF153B3E),
        onSecondaryContainer = Color(0xFF9EE6EA),
        tertiary = Color(0xFFB5B0AA),
        onTertiary = Color(0xFF242220),
        background = Color(0xFF111113),
        onBackground = Color(0xFFF2F0EC),
        surface = Color(0xFF111113),
        onSurface = Color(0xFFF2F0EC),
        surfaceVariant = Color(0xFF1E1E22),
        onSurfaceVariant = Color(0xFFA3A09A),
        outline = Color(0xFF323238)
    ),
    lightExtended = EstanteExtendedColors(
        cardBackground = Color(0xFFFFFFFF),
        cardBorder = Color(0xFFE4E1DA),
        softSurface = Color(0xFFEFEDE8),
        mutedText = Color(0xFF696560),
        tealAccent = Color(0xFF1E6F78),
        tealContainer = Color(0xFFD4EEF1),
        onTealContainer = Color(0xFF12545C),
        readingBadgeContainer = Color(0xFFFCE4D2),
        onReadingBadgeContainer = Color(0xFF9C4D14),
        neutralBadgeContainer = Color(0xFFECEAE5),
        onNeutralBadgeContainer = Color(0xFF55524E),
        abandonedBadgeContainer = Color(0xFFF5DFDF),
        onAbandonedBadgeContainer = Color(0xFF8E3B3B)
    ),
    darkExtended = EstanteExtendedColors(
        cardBackground = Color(0xFF1B1B1F),
        cardBorder = Color(0xFF2E2E35),
        softSurface = Color(0xFF24242A),
        mutedText = Color(0xFFA3A09A),
        tealAccent = Color(0xFF5CC2C8),
        tealContainer = Color(0xFF153B3E),
        onTealContainer = Color(0xFF9EE6EA),
        readingBadgeContainer = Color(0xFF45290B),
        onReadingBadgeContainer = Color(0xFFF9C585),
        neutralBadgeContainer = Color(0xFF27272D),
        onNeutralBadgeContainer = Color(0xFFC7C4BE),
        abandonedBadgeContainer = Color(0xFF3D2222),
        onAbandonedBadgeContainer = Color(0xFFE89E9E)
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
