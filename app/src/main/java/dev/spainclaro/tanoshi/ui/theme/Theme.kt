package dev.spainclaro.tanoshi.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * User-selectable app theme. [id] is the value persisted in
 * [dev.spainclaro.tanoshi.settings.AppSettings.themeId]; unknown/legacy ids
 * fall back to [DARK]. [isDark] drives the system-bar icon contrast.
 *
 * The embedded Tanoshi web UI is served by the native binary and keeps its own
 * theme independently of this selection.
 */
enum class ThemeMode(val id: String, val isDark: Boolean) {
    DARK("dark", true),
    LIGHT("light", false),
    ;

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

// ---------------------------------------------------------------------------
// Color schemes
// ---------------------------------------------------------------------------

/**
 * Default dark scheme: near-black blue-grey surfaces with an amber accent and
 * teal/pink support colours. Kept from the original app design.
 */
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFE8B84B),
    onPrimary = Color(0xFF2A1F04),
    primaryContainer = Color(0xFF3E2F0B),
    onPrimaryContainer = Color(0xFFFFE3A1),
    inversePrimary = Color(0xFF7A5F0E),
    secondary = Color(0xFF5FD0C5),
    onSecondary = Color(0xFF04211E),
    secondaryContainer = Color(0xFF0F3B37),
    onSecondaryContainer = Color(0xFFB9F2EC),
    tertiary = Color(0xFFF29BB6),
    onTertiary = Color(0xFF3C0B1B),
    tertiaryContainer = Color(0xFF4F1729),
    onTertiaryContainer = Color(0xFFFFD9E3),
    background = Color(0xFF101418),
    onBackground = Color(0xFFE7EBF0),
    surface = Color(0xFF101418),
    onSurface = Color(0xFFE7EBF0),
    surfaceVariant = Color(0xFF2A343E),
    onSurfaceVariant = Color(0xFFA3AFBC),
    surfaceTint = Color(0xFFE8B84B),
    inverseSurface = Color(0xFFE7EBF0),
    inverseOnSurface = Color(0xFF1B222A),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF43070A),
    errorContainer = Color(0xFF5C151A),
    onErrorContainer = Color(0xFFFFD9D9),
    outline = Color(0xFF4B5866),
    outlineVariant = Color(0xFF2C3742),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF323C47),
    surfaceDim = Color(0xFF101418),
    surfaceContainerLowest = Color(0xFF0B0F12),
    surfaceContainerLow = Color(0xFF151B21),
    surfaceContainer = Color(0xFF181F26),
    surfaceContainerHigh = Color(0xFF1F272F),
    surfaceContainerHighest = Color(0xFF2A343E),
)

/**
 * Warm light scheme: paper-tinted surfaces with the same amber identity, but a
 * darker amber so it stays readable as a button/primary colour on light
 * backgrounds (it is not just an inverted copy of the dark scheme).
 */
private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF7A5F0E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE3A1),
    onPrimaryContainer = Color(0xFF251A00),
    inversePrimary = Color(0xFFE8B84B),
    secondary = Color(0xFF00696A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFB6F2EC),
    onSecondaryContainer = Color(0xFF00201E),
    tertiary = Color(0xFF9C3F5B),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD9E3),
    onTertiaryContainer = Color(0xFF3C0B1B),
    background = Color(0xFFFFFBF2),
    onBackground = Color(0xFF1D1B16),
    surface = Color(0xFFFFFBF2),
    onSurface = Color(0xFF1D1B16),
    surfaceVariant = Color(0xFFE9E3D5),
    onSurfaceVariant = Color(0xFF4C4639),
    surfaceTint = Color(0xFF7A5F0E),
    inverseSurface = Color(0xFF32302A),
    inverseOnSurface = Color(0xFFF5EFE3),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFF7C7668),
    outlineVariant = Color(0xFFD3CDBF),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFBF2),
    surfaceDim = Color(0xFFDDD7C9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFBF5E9),
    surfaceContainer = Color(0xFFF4EDDF),
    surfaceContainerHigh = Color(0xFFEDE6D6),
    surfaceContainerHighest = Color(0xFFE6DECC),
)

/** Neutral frosted-glass palette: no warm/brown accent colors. */
private fun monochromeScheme(base: ColorScheme, dark: Boolean): ColorScheme {
    val accent = if (dark) Color(0xFFE8EDF2) else Color(0xFF343A40)
    val onAccent = if (dark) Color(0xFF111417) else Color(0xFFFFFFFF)
    val accentContainer = if (dark) Color(0xFF30363D) else Color(0xFFDCE2E8)
    val onAccentContainer = if (dark) Color(0xFFF2F5F8) else Color(0xFF1B2025)
    return base.copy(
        primary = accent,
        onPrimary = onAccent,
        primaryContainer = accentContainer,
        onPrimaryContainer = onAccentContainer,
        inversePrimary = if (dark) Color(0xFF5E666F) else Color(0xFFB7BEC6),
        secondary = if (dark) Color(0xFFC5CDD5) else Color(0xFF5B626A),
        onSecondary = if (dark) Color(0xFF15191D) else Color(0xFFFFFFFF),
        secondaryContainer = if (dark) Color(0xFF2A3037) else Color(0xFFD3D9DF),
        onSecondaryContainer = if (dark) Color(0xFFEDF1F5) else Color(0xFF20252A),
        tertiary = if (dark) Color(0xFFB8C1CA) else Color(0xFF6A7179),
        onTertiary = if (dark) Color(0xFF15191D) else Color(0xFFFFFFFF),
        tertiaryContainer = if (dark) Color(0xFF262C33) else Color(0xFFC9D0D7),
        onTertiaryContainer = if (dark) Color(0xFFE9EDF1) else Color(0xFF24292E),
        background = if (dark) Color(0xFF0F1113) else Color(0xFFF5F7FA),
        onBackground = if (dark) Color(0xFFE8EDF2) else Color(0xFF171A1D),
        surface = Color.Transparent,
        onSurface = if (dark) Color(0xFFE8EDF2) else Color(0xFF171A1D),
        surfaceVariant = if (dark) Color(0xFF2A3036) else Color(0xFFE2E7EC),
        onSurfaceVariant = if (dark) Color(0xFFADB6BF) else Color(0xFF4A525A),
        surfaceTint = accent,
        inverseSurface = if (dark) Color(0xFFE8EDF2) else Color(0xFF1B2025),
        inverseOnSurface = if (dark) Color(0xFF1B2025) else Color(0xFFE8EDF2),
        outline = if (dark) Color(0xFF59626C) else Color(0xFF7C858E),
        outlineVariant = if (dark) Color(0xFF303840) else Color(0xFFD2D8DE),
        surfaceBright = if (dark) Color(0xFF3A424A) else Color(0xFFFFFFFF),
        surfaceDim = if (dark) Color(0xFF0C0E10) else Color(0xFFDDE2E7),
        surfaceContainerLowest = if (dark) Color(0xFF0B0D0F) else Color(0xFFFFFFFF),
        surfaceContainerLow = if (dark) Color(0xFF14171A) else Color(0xFFF0F3F6),
        surfaceContainer = if (dark) Color(0xFF1A1E22) else Color(0xFFE9EDF1),
        surfaceContainerHigh = if (dark) Color(0xFF22272C) else Color(0xFFE2E7EC),
        surfaceContainerHighest = if (dark) Color(0xFF2A3036) else Color(0xFFDCE2E8),
    )
}

/** Resolves the Material3 scheme for a theme mode (also used by the picker swatches). */
internal fun colorSchemeFor(mode: ThemeMode): ColorScheme =
    monochromeScheme(if (mode.isDark) DarkColorScheme else LightColorScheme, mode.isDark)

/** Accent colours for the server lifecycle badge. */
object TanoshiStatusColors {
    val Running = Color(0xFF63C77E)
    val Starting = Color(0xFFE8B84B)
    val Stopping = Color(0xFFF29BB6)
    val Error = Color(0xFFFF6B6B)
    val Stopped = Color(0xFF8A97A5)
}

private val TanoshiTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

/** Shared monospace style for log output, URLs and the config editor. */
val TanoshiMonoTextStyle: TextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 12.sp,
    lineHeight = 17.sp,
)

private val TanoshiShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun TanoshiTheme(
    mode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val base = colorSchemeFor(mode)
    // Translucent Material surfaces turn every Card/Scaffold/content surface
    // into part of the frosted shell over the ambient background.
    val glassScheme = base.copy(
        background = Color.Transparent,
        surface = Color.Transparent,
        surfaceVariant = base.surfaceVariant.copy(alpha = 0.34f),
        surfaceContainerLowest = base.surfaceContainerLowest.copy(alpha = 0.42f),
        surfaceContainerLow = base.surfaceContainerLow.copy(alpha = 0.48f),
        surfaceContainer = base.surfaceContainer.copy(alpha = 0.54f),
        surfaceContainerHigh = base.surfaceContainerHigh.copy(alpha = 0.60f),
        surfaceContainerHighest = base.surfaceContainerHighest.copy(alpha = 0.68f),
        outlineVariant = base.outlineVariant.copy(alpha = 0.35f),
    )
    MaterialTheme(
        colorScheme = glassScheme,
        typography = TanoshiTypography,
        shapes = TanoshiShapes,
        content = content,
    )
}
