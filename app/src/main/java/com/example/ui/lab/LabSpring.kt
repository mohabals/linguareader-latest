package com.example.ui.lab

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring

/**
 * Lab (Milestone 1) spring specs — use these instead of plain tweens where
 * the motion should read as springy: tab transitions, sheet entry, list
 * item animations, card expand/collapse.
 *
 * The return type is SpringSpec<T> (a FiniteAnimationSpec), NOT the general
 * AnimationSpec<T>: the FiniteAnimationSpec APIs (animateContentSize,
 * expandVertically/shrinkVertically, fadeIn/fadeOut, slideIn/OutVertically)
 * require a FiniteAnimationSpec, and a generic AnimationSpec<T> cannot be
 * inferred to one. Call sites spell the type out explicitly, e.g.
 * LabSpring.content<IntSize>(), LabSpring.snappy<Float>().
 */
object LabSpring {
    /** Default content spring: a little bounce, quick settle. */
    fun <T> content(): SpringSpec<T> = spring(dampingRatio = 0.8f, stiffness = 400f)

    /** Sheets: softer, slower settle. */
    fun <T> sheet(): SpringSpec<T> = spring(dampingRatio = 0.85f, stiffness = 300f)

    /** Snappy micro-interactions (toggles, chips, star pop). */
    fun <T> snappy(): SpringSpec<T> = spring(dampingRatio = 0.9f, stiffness = 500f)
}
