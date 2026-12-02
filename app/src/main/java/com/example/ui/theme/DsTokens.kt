package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Modern Minimalist design system — central tokens (DS PR 1).
 *
 * Single source of truth for the Bilingual Reader design system (user-approved
 * 2026-12-02): premium iOS-inspired, selective Liquid Glass, Arabic RTL +
 * Russian/English LTR. This file DEFINES the tokens only; it does not change
 * any screen. Screens adopt these tokens in DS PR 2–5.
 *
 * Rules (see DESIGN_GUIDELINES.md at the repo root for the full guide):
 * - Colors: opaque roles only. The only translucency is selective Liquid
 *   Glass ([DsGlass]) for the bottom nav, floating controls, reading tools
 *   and some overlays — never whole screens, and only where text stays
 *   readable. The modal scrim ([DsColors.Scrim]) is black at 32%.
 * - Type: fixed scale only. Headings Semibold/Bold, body Regular, captions
 *   1–2 steps smaller. Font is the system font ([DsType.AppFontFamily]), which
 *   supports Arabic + Cyrillic (Noto Sans is an approved alternative if a
 *   font is ever bundled — license-checked first).
 * - Spacing: 4pt grid — 4 / 8 / 16 / 24 / 32dp. No 12dp step.
 * - Shapes: card 16–20dp, button 12–16dp, input 12dp, 1dp borders, no
 *   strong shadows. The single sanctioned shadow is the subtle elevation
 *   ([DsElevation], DS PR 7): drawn with `Modifier.dsShadow` (drawBehind +
 *   framework shadow layer, blur 16dp, dy 4dp, black at 14%) — NOT
 *   Modifier.shadow, which does not render on this device.
 * - Sizes: touch targets >= 48dp; icons 20/24dp.
 * - States: every component has a fixed shape plus Normal / Pressed /
 *   Disabled states.
 *
 * Legacy note: [DesignTokens] / the M3 palette in Color.kt / Type.kt are the
 * previous (Claude-plan) tokens. They stay in place in DS PR 1 so no screen
 * changes. As screens adopt DsTokens in DS PR 2–5, the legacy tokens are
 * phased out; do not add new usages of them.
 */
object DsColors {

    // --- Light ---
    /** App background. */
    val LightBackground = Color(0xFFFFFFFF)
    /** Secondary background / grouped surface. */
    val LightSurface = Color(0xFFF5F5F7)
    /** Elevated surface (cards sitting on [LightSurface]). */
    val LightSurfaceElevated = Color(0xFFFFFFFF)
    /** Primary text / primary foreground. */
    val LightPrimary = Color(0xFF171717)
    /** Secondary text. */
    val LightSecondary = Color(0xFF77777F)
    /** Accent (links, active states, primary actions). */
    val LightAccent = Color(0xFF3478F6)
    /** Text/icons on the accent color. */
    val LightOnAccent = Color(0xFFFFFFFF)
    /** Hairline borders / dividers. */
    val LightBorder = Color(0xFFE8E8ED)
    /** Success. */
    val LightSuccess = Color(0xFF30A46C)
    /** Error. */
    val LightError = Color(0xFFE5484D)
    /** Text/icons on the error color. */
    val LightOnError = Color(0xFFFFFFFF)

    // --- Dark (matching dark theme; same roles, inverted luminance) ---
    val DarkBackground = Color(0xFF000000)
    val DarkSurface = Color(0xFF1C1C1E)
    val DarkSurfaceElevated = Color(0xFF2C2C2E)
    val DarkPrimary = Color(0xFFFFFFFF)
    val DarkSecondary = Color(0xFF98989D)
    val DarkAccent = Color(0xFF5B9DFF)
    val DarkOnAccent = Color(0xFFFFFFFF)
    val DarkBorder = Color(0xFF38383A)
    val DarkSuccess = Color(0xFF32D583)
    val DarkError = Color(0xFFFF453A)
    val DarkOnError = Color(0xFFFFFFFF)

    /** The only translucent element besides selective glass: modal scrim, black 32%. */
    val Scrim = Color(0x52000000)
}

/** Selective Liquid Glass — translucent surfaces for the bottom nav, floating
 * controls, reading tools and some overlays ONLY. Never for whole screens.
 * Always paired with a 1dp [DsShapes.BorderWidth] border and only over a
 * background where text stays readable (DS PR 5 applies this to the bottom
 * nav and verifies readability). */
object DsGlass {
    /** Light glass surface: white at 72%. */
    val LightSurface = Color(0xB8FFFFFF)
    /** Dark glass surface: black at 60%. */
    val DarkSurface = Color(0x99000000)
    val LightBorder = DsColors.LightBorder
    val DarkBorder = DsColors.DarkBorder
}

/** Fixed type scale (sp). Headings Semibold/Bold, body Regular, captions
 * 1–2 steps smaller than body. No ad-hoc sizes — pick the nearest step. */
object DsType {

    /** System font. Supports Arabic + Cyrillic. Noto Sans is the approved
     * bundled alternative (license-checked first if ever added). */
    val AppFontFamily: FontFamily = FontFamily.Default

    // Headings.
    val Display = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp
    )
    val Title1 = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.Bold,
        fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.25).sp
    )
    val Title2 = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp, lineHeight = 28.sp, letterSpacing = 0.sp
    )
    val Title3 = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = 0.sp
    )
    val Headline = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = 0.sp
    )

    // Body.
    val Body = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 17.sp, lineHeight = 24.sp, letterSpacing = 0.sp
    )
    val BodySmall = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.sp
    )
    val Subheadline = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 20.sp, letterSpacing = 0.sp
    )

    // Captions (1–2 steps smaller than body).
    val Footnote = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.sp
    )
    val Caption = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.sp
    )
    val CaptionSmall = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.sp
    )

    // Reading: the source sentence in the reading card (kept from the
    // existing reading size; 20/30).
    val Reading = TextStyle(
        fontFamily = AppFontFamily, fontWeight = FontWeight.Normal,
        fontSize = 20.sp, lineHeight = 30.sp, letterSpacing = 0.sp
    )

    /** Minimum text size anywhere in the app — never set text below this. */
    val TextFloor = CaptionSmall
}

/** Spacing — 4pt grid. 4 small, 8 normal, 16 component, 24 section,
 * 32 large. No 12dp step. */
object DsSpacing {
    val XSmall = 4.dp
    val Small = 8.dp
    val Medium = 16.dp
    val Large = 24.dp
    val XLarge = 32.dp
}

/** Shapes — corner radii. Cards 16–20dp, buttons 12–16dp, inputs 12dp.
 * Borders are a very light 1dp; no strong shadows. */
object DsShapes {
    /** Default card radius. */
    val Card = 20.dp
    /** Small card / compact card radius. */
    val CardSmall = 16.dp
    /** Default button radius. */
    val Button = 14.dp
    /** Small button radius. */
    val ButtonSmall = 12.dp
    /** Text input radius. */
    val Input = 12.dp
    /** Bottom sheet radius. */
    val Sheet = 28.dp
    /** Hairline border width (very light 1dp borders). */
    val BorderWidth = 1.dp
}

/** Subtle depth (DS PR 7) — the single shared elevation for a premium feel.
 * One value only: a soft shadow in black at 14% opacity, blur 16dp,
 * offset 4dp down. Applied ONLY to stat cards, the category card, the
 * word-chip card, settings cards and primary buttons. Borders stay a light
 * 1dp; no heavy shadows anywhere. Drawn with [Modifier.dsShadow] — NEVER
 * use Modifier.shadow (it does not render on this device) and never set a
 * Card/Button `elevation` as well, or the shadow doubles. The shadow needs
 * at least 12dp of room around the card (padding / item spacing), or the
 * glow is cut off by the parent. */
object DsElevation {
    /** The single shared subtle elevation. */
    val Subtle: Dp = 4.dp
    /** Shadow colour for the subtle elevation: black at 14% opacity. */
    val SubtleShadow: Color = Color.Black.copy(alpha = 0.14f)
    /** Shadow blur radius for the drawn shadow. */
    val Blur: Dp = 16.dp
    /** Shadow vertical offset (down) for the drawn shadow. */
    val OffsetY: Dp = 4.dp
}

/**
 * Draws a soft shadow behind the composable with a framework shadow layer.
 * Use this INSTEAD of Modifier.shadow (which does not render on this device).
 * The composable MUST draw a solid background above it (e.g. a Card with a
 * solid containerColor) — the shadow is drawn behind that background.
 * Pass the card's corner radius (e.g. DsShapes.CardSmall).
 * Note: the shadow layer is set on the framework Paint, but the rect is
 * drawn with Canvas.drawRoundRect (which takes a Compose Paint) — the
 * Compose Canvas has no accessible nativeCanvas in this version.
 */
fun Modifier.dsShadow(cornerRadius: Dp): Modifier = this.drawBehind {
    val blurPx = DsElevation.Blur.toPx()
    val dyPx = DsElevation.OffsetY.toPx()
    val radiusPx = cornerRadius.toPx()
    // Opaque fill so the shadow layer has an alpha mask to blur. The Card's
    // own solid background (drawn after drawBehind) covers this rect; only
    // the blurred shadow around the edges remains visible.
    val paint = Paint().apply {
        color = Color.White
        asFrameworkPaint().setShadowLayer(blurPx, 0f, dyPx, DsElevation.SubtleShadow.toArgb())
    }
    drawIntoCanvas { canvas ->
        canvas.drawRoundRect(
            0f, 0f, size.width, size.height,
            radiusPx, radiusPx,
            paint
        )
    }
}

/** Sizes — touch targets, icons, content width. */
object DsSizes {
    /** Minimum touch-target size for interactive elements. */
    val MinTouchTarget = 48.dp
    /** Small icon (inline / dense rows). */
    val IconSmall = 20.dp
    /** Default icon. */
    val IconMedium = 24.dp
    /** Maximum content-column width for the reading card on tablets. */
    val MaxContentWidth = 600.dp
}

/** Component states. Every component has a fixed shape plus Normal / Pressed /
 * Disabled states. Light micro-interactions only (Compose built-in
 * animations; no Lottie/Rive unless clearly needed and license-checked). */
object DsStates {
    /** Content alpha for the Disabled state. */
    val DisabledAlpha = 0.38f
    /** Press scale for the Pressed state (light micro-interaction). */
    val PressedScale = 0.98f
    /** Pressed-state content alpha. */
    val PressedAlpha = 0.9f
}

/** Semantic palette — the [DsColors] roles grouped so a screen picks the
 * light or dark set in one place. Opaque only; see [DsGlass] for the single
 * sanctioned translucency. */
data class DsPalette(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    /** Primary text / primary foreground. */
    val primary: Color,
    /** Secondary text. */
    val secondary: Color,
    val accent: Color,
    val onAccent: Color,
    val border: Color,
    val success: Color,
    val error: Color,
    val onError: Color,
)

val DsLightPalette = DsPalette(
    background = DsColors.LightBackground,
    surface = DsColors.LightSurface,
    surfaceElevated = DsColors.LightSurfaceElevated,
    primary = DsColors.LightPrimary,
    secondary = DsColors.LightSecondary,
    accent = DsColors.LightAccent,
    onAccent = DsColors.LightOnAccent,
    border = DsColors.LightBorder,
    success = DsColors.LightSuccess,
    error = DsColors.LightError,
    onError = DsColors.LightOnError,
)

val DsDarkPalette = DsPalette(
    background = DsColors.DarkBackground,
    surface = DsColors.DarkSurface,
    surfaceElevated = DsColors.DarkSurfaceElevated,
    primary = DsColors.DarkPrimary,
    secondary = DsColors.DarkSecondary,
    accent = DsColors.DarkAccent,
    onAccent = DsColors.DarkOnAccent,
    border = DsColors.DarkBorder,
    success = DsColors.DarkSuccess,
    error = DsColors.DarkError,
    onError = DsColors.DarkOnError,
)

/** The palette for the current system theme (light/dark). Call once at the
 * top of a screen and pass the result down; do not call
 * `isSystemInDarkTheme()` per element. */
@Composable
fun rememberDsPalette(): DsPalette =
    if (isSystemInDarkTheme()) DsDarkPalette else DsLightPalette
