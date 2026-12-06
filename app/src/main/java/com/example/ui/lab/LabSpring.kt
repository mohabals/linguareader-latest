package com.example.ui.lab

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.spring

/**
 * Lab (Milestone 1) spring specs — use these instead of plain tweens where
 * the motion should read as springy: tab transitions, sheet entry, list
 * item animations, card expand/collapse.
 */
object LabSpring {
    /** Default content spring: a little bounce, quick settle. */
    fun <T> content(): AnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = 400f)

    /** Sheets: softer, slower settle. */
    fun <T> sheet(): AnimationSpec<T> = spring(dampingRatio = 0.85f, stiffness = 300f)

    /** Snappy micro-interactions (toggles, chips, star pop). */
    fun <T> snappy(): AnimationSpec<T> = spring(dampingRatio = 0.9f, stiffness = 500f)
}
