package com.example.ui.lab

import androidx.compose.ui.unit.dp

/**
 * Lab corner radii — the only radii in the lab. Use these, not ad-hoc dp.
 *
 * Scale (Untitled UI / Apple HIG convention): small controls 8, cards 12–16,
 * large cards and sheets 20, hero / circular 28. A radius larger than half
 * of its box is clamped to a pill/circle, so s28 also covers circular buttons.
 */
object LabRadius {
    val s8 = 8.dp
    val s12 = 12.dp
    val s16 = 16.dp
    val s20 = 20.dp
    val s28 = 28.dp
}
