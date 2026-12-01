package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Central design tokens for the Bilingual Reader redesign (PR1).
 *
 * Single source of truth for the type scale, spacing and shape sizes, from the
 * Claude-reviewed redesign plan (user-approved 2026-12-01). Prefer
 * [androidx.compose.material3.MaterialTheme.typography] styles where a style
 * exists; use these constants only where an explicit size is needed.
 *
 * Rules:
 * - No alpha below 1.0 on any surface. Depth comes from M3 tonal surfaces
 *   (surfaceContainerLow / surfaceContainer / surfaceContainerHigh) and 1dp
 *   outlines, not transparency. The only translucent element in the app is
 *   the modal scrim ([Scrim], black at 32%).
 * - Type scale (always sp, with lineHeight in sp so it scales with the text).
 * - Spacing: 4/8/12/16/24/32dp on a 4dp grid.
 * - Corner radii: 8dp (chips), 16dp (cards), 28dp (sheets).
 * - Minimum touch target: 48x48dp.
 */
object DesignTokens {

    // Spacing — 4dp grid.
    val Space4 = 4.dp
    val Space8 = 8.dp
    val Space12 = 12.dp
    val Space16 = 16.dp
    val Space24 = 24.dp
    val Space32 = 32.dp
    val Space48 = 48.dp

    // Shapes — corner radii.
    /** Chips. */
    val CornerChip = 8.dp
    /** Cards. */
    val CornerCard = 16.dp
    /** Bottom sheets. */
    val CornerSheet = 28.dp

    // Legacy corner names (kept so existing call sites keep compiling).
    val CornerSmall = CornerChip
    val CornerMedium = 12.dp
    val CornerLarge = CornerCard
    val CornerExtraLarge = CornerSheet

    // Type scale (sp) with line heights (sp).
    /** Source sentence in the reading card. */
    val Reading = 20.sp
    val ReadingLineHeight = 32.sp
    /** Translation text. */
    val BodyLarge = 16.sp
    val BodyLargeLineHeight = 24.sp
    val BodyMedium = 14.sp
    val BodyMediumLineHeight = 20.sp
    val TitleLarge = 22.sp
    val TitleLargeLineHeight = 28.sp
    val TitleMedium = 16.sp
    val TitleMediumLineHeight = 24.sp
    val LabelLarge = 14.sp
    val LabelLargeLineHeight = 20.sp
    val LabelSmall = 12.sp
    val LabelSmallLineHeight = 16.sp
    /** Word in the word popup. */
    val PopupWord = 28.sp
    val PopupWordLineHeight = 36.sp

    // Legacy type names (kept so existing call sites keep compiling).
    val ReadingBody = BodyLarge
    val ReadingBodyLineHeight = BodyLargeLineHeight
    val Title = TitleLarge
    val LabelEmphasis = LabelLarge

    /** Minimum text size anywhere in the app — never set text below this. */
    val LabelFloor = LabelSmall

    /** Minimum touch-target size for interactive elements. */
    val MinTouchTarget = 48.dp

    /** The only translucent element in the app: the modal scrim, black at 32%. */
    val Scrim = Color(0x52000000)

    /** Maximum content-column width for the reading card on tablets. */
    val MaxCardColumnWidth = 640.dp
}
