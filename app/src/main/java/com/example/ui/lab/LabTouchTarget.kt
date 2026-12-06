package com.example.ui.lab

import androidx.compose.foundation.layout.sizeIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Minimum 48dp touch target, per the lab's tap-target rule: every tappable
 * gets a 48dp hit area, with 8dp between targets.
 *
 * A local replacement for Modifier.minimumInteractiveComponentSize(): that
 * helper lives in material3 (not foundation.layout, where it was first
 * imported from) and needs an ExperimentalMaterial3Api opt-in. sizeIn is
 * the same 48dp minimum, stable since Compose 1.0, no opt-in needed.
 */
fun Modifier.labTouchTarget(): Modifier =
    this.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
