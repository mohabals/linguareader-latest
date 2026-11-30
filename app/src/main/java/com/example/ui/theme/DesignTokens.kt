package com.example.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Central design tokens for the Bilingual Reader UI polish (ui-1).
 *
 * Single source of truth for the type scale, spacing and shape sizes, taken
 * from the Material 3 type/spacing scale and the Apple HIG 8pt grid.
 * Prefer [androidx.compose.material3.MaterialTheme.typography] styles where a
 * style exists; use these constants only where an explicit size is needed.
 *
 * Scale:
 * - Reading body: 16sp with a 24sp line height (1.5x).
 * - Labels / metadata: 12-14sp, never below [LabelFloor].
 * - Titles: 20-22sp.
 * - Spacing: 4/8/12/16/24dp on a 4dp grid (8dp multiples for structure).
 * - Corner radii: 8/12/16/28dp (chips use a full/pill shape).
 * - Minimum touch target: 48x48dp.
 */
object DesignTokens {

    // Spacing — 4dp grid; 8dp multiples for structural spacing.
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space24 = 24.dp
    val Space32 = 32.dp
    val Space48 = 48.dp

    // Shapes — corner radii.
    val CornerSmall = 8.dp
    val CornerMedium = 12.dp
    val CornerLarge = 16.dp
    val CornerExtraLarge = 28.dp

    // Type scale (sp).
    val ReadingBody = 16.sp
    val ReadingBodyLineHeight = 24.sp
    val Title = 22.sp
    val LabelEmphasis = 14.sp

    /** Minimum text size anywhere in the app — never set text below this. */
    val LabelFloor = 12.sp

    /** Minimum touch-target size for interactive elements. */
    val MinTouchTarget = 48.dp
}
