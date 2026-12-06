package com.example.ui.lab

import androidx.compose.ui.unit.dp

/**
 * Lab elevation — use only where elevation is real (a surface genuinely
 * floating above content). Cards are flat (none): hierarchy comes from the
 * page background versus card contrast, not from shadows, per Refactoring UI.
 * The tab bar separates with a hairline divider (Apple HIG), not a shadow,
 * and sheets separate with a scrim. These tokens exist for the rare surface
 * that does float — do not add a shadow to a card to "give it depth".
 */
object LabElevation {
    val none = 0.dp
    val s2 = 2.dp
    val s4 = 4.dp
    val s8 = 8.dp
    val s16 = 16.dp
}
