package com.example.ui.lab

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Lab (Milestone 1) haptics — one helper for every key tap in the rebuilt
 * screens (tab switches, Save, chip selection, sheet open, toggles).
 */
class LabHaptics(private val haptic: HapticFeedback) {
    /** Light tap: navigation, chips, rows, sheet open. */
    fun tap() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    /** Selection/confirmation: Save, toggles, destructive confirm. */
    fun select() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    /** Confirmation (alias of select — same strength, clearer intent). */
    fun confirm() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}

@Composable
fun rememberLabHaptics(): LabHaptics {
    val haptic = LocalHapticFeedback.current
    return remember(haptic) { LabHaptics(haptic) }
}
