package com.example.ui.theme

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

// Design-system tokens — the single source of truth for the new design
// system. Tokens.kt is the ONLY file in the app allowed to contain
// hardcoded colour hex values (besides the pre-existing Google button
// white/black in SignInScreen.kt, which is untouched). Every hex lives
// here; components must read colours/tokens from the theme, never
// literals.
//
// The amber accent equals `tertiary` in each mode (#E0A100 light,
// #F2C14E dark). It is a highlight only — never a large fill.

// ---------------------------------------------------------------------------
// Color schemes
// ---------------------------------------------------------------------------

val LightDesignColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF625B71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    tertiary = Color(0xFFE0A100),
    onTertiary = Color(0xFF2E2000),
    tertiaryContainer = Color(0xFFFFEFC2),
    onTertiaryContainer = Color(0xFF2A1F00),
    background = Color(0xFFFBF7F2),
    onBackground = Color(0xFF17161A),
    surface = Color(0xFFFFFBF7),
    onSurface = Color(0xFF17161A),
    surfaceVariant = Color(0xFFE9E1E6),
    onSurfaceVariant = Color(0xFF57525C),
    surfaceTint = Color(0xFF6750A4),
    surfaceBright = Color(0xFFFFFBF7),
    surfaceDim = Color(0xFFE3DAD3),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9F4EF),
    surfaceContainer = Color(0xFFF3EDE7),
    surfaceContainerHigh = Color(0xFFEDE5DE),
    surfaceContainerHighest = Color(0xFFE7DED5),
    inverseSurface = Color(0xFF2E2A2E),
    inverseOnSurface = Color(0xFFF5EFF7),
    inversePrimary = Color(0xFFC7B6FF),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    outline = Color(0xFF7A757F),
    outlineVariant = Color(0xFFCAC4D0),
    scrim = Color(0xFF000000),
)

val DarkDesignColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFC7B6FF),
    onPrimary = Color(0xFF2A1B57),
    primaryContainer = Color(0xFF46337E),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC),
    onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiary = Color(0xFFF2C14E),
    onTertiary = Color(0xFF2E2000),
    tertiaryContainer = Color(0xFF574500),
    onTertiaryContainer = Color(0xFFFFE9A8),
    background = Color(0xFF12100F),
    onBackground = Color(0xFFEDE8F0),
    surface = Color(0xFF1A1817),
    onSurface = Color(0xFFEDE8F0),
    surfaceVariant = Color(0xFF2B282B),
    onSurfaceVariant = Color(0xFFB6AFBD),
    surfaceTint = Color(0xFFC7B6FF),
    surfaceBright = Color(0xFF2B282B),
    surfaceDim = Color(0xFF0D0C0B),
    surfaceContainerLowest = Color(0xFF0D0C0B),
    surfaceContainerLow = Color(0xFF1F1C1B),
    surfaceContainer = Color(0xFF242120),
    surfaceContainerHigh = Color(0xFF2E2A29),
    surfaceContainerHighest = Color(0xFF393433),
    inverseSurface = Color(0xFFEDE8F0),
    inverseOnSurface = Color(0xFF2E2A2E),
    inversePrimary = Color(0xFF6750A4),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    outline = Color(0xFF8C8691),
    outlineVariant = Color(0xFF49454F),
    scrim = Color(0xFF000000),
)

// ---------------------------------------------------------------------------
// Token extensions — what M3 lacks, read from the theme via CompositionLocal
// ---------------------------------------------------------------------------

data class Spacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
    val xxxl: Dp = 48.dp,
)

data class Radii(
    val sm: Dp = 8.dp,
    val md: Dp = 12.dp,
    val lg: Dp = 20.dp,
    val pill: Dp = 999.dp,
)

data class Motion(
    val stateMs: Int = 120,
    val enterMs: Int = 200,
    val screenMs: Int = 320,
    val easing: Easing = FastOutSlowInEasing,
)

data class Elevations(
    val level0: Dp = 0.dp,
    val level1: Dp = 1.dp,
    val level2: Dp = 2.dp,
)

data class DesignTokens(
    val spacing: Spacing = Spacing(),
    val radii: Radii = Radii(),
    val motion: Motion = Motion(),
    val elevation: Elevations = Elevations(),
    // Amber accent — same value as `tertiary` in each mode. Highlight only,
    // never a large fill.
    val amber: Color = Color(0xFFE0A100),
)

// Two instances, identical except `amber` (chosen over a
// designTokens(darkTheme: Boolean) function so the mode's tokens are plain
// values that can be passed around and previewed directly).
val LightDesignTokens: DesignTokens = DesignTokens(amber = Color(0xFFE0A100))
val DarkDesignTokens: DesignTokens = DesignTokens(amber = Color(0xFFF2C14E))

val LocalDesignTokens = staticCompositionLocalOf { LightDesignTokens }

// Read tokens from any @Composable as e.g.:
//   MaterialTheme.designTokens.spacing.md
//   MaterialTheme.designTokens.radii.lg
//   MaterialTheme.designTokens.motion.enterMs
//   MaterialTheme.designTokens.elevation.level1
//   MaterialTheme.designTokens.amber
val MaterialTheme.designTokens: DesignTokens
    @Composable
    get() = LocalDesignTokens.current

// ---------------------------------------------------------------------------
// Typography
// ---------------------------------------------------------------------------

// Each TTF in res/font is a single Regular weight; each family is built
// from its single Font — no other font files or weights are invented here.
val PlayfairDisplay = FontFamily(Font(R.font.playfair_display))
val PlusJakartaSans = FontFamily(Font(R.font.plus_jakarta_sans))

// Separate from the stock `Typography` in Type.kt, which MyApplicationTheme
// keeps using. DesignTypography is used only inside DesignSystemTheme.
val DesignTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = PlayfairDisplay,
        fontWeight = FontWeight.Normal,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp,
    ),
    displayMedium = TextStyle(
        fontFamily = PlayfairDisplay,
        fontWeight = FontWeight.Normal,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp,
    ),
    displaySmall = TextStyle(
        fontFamily = PlayfairDisplay,
        fontWeight = FontWeight.Normal,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = PlayfairDisplay,
        fontWeight = FontWeight.Normal,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = PlayfairDisplay,
        fontWeight = FontWeight.Normal,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = PlayfairDisplay,
        fontWeight = FontWeight.Normal,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.1.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp,
    ),
)

// ---------------------------------------------------------------------------
// Theme wrapper — applies the new system to a subtree only
// ---------------------------------------------------------------------------

// Applies the design system to `content` only. Does NOT touch the global
// MyApplicationTheme (Theme.kt) or the stock `Typography` (Type.kt): real
// screens keep their current look. The specimen screen uses this wrapper.
@Composable
fun DesignSystemTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalDesignTokens provides if (darkTheme) DarkDesignTokens else LightDesignTokens,
        LocalIsDarkTheme provides darkTheme,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkDesignColorScheme else LightDesignColorScheme,
            typography = DesignTypography,
            content = content,
        )
    }
}
