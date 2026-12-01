package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Press-scale (Polish PR D): shrinks an interactive element to 0.95x while
 * pressed, over 100ms. The scale is applied through the graphicsLayer
 * lambda, so the transform is cheap — it runs at draw time and never
 * triggers a layout pass. Pass the SAME interactionSource the clickable /
 * button uses, so the pressed state is observed.
 *
 * Usage:
 * ```
 * val pressSource = remember { MutableInteractionSource() }
 * IconButton(
 *     onClick = { ... },
 *     interactionSource = pressSource,
 *     modifier = Modifier.pressScale(pressSource)
 * ) { ... }
 * ```
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.95f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = tween(durationMillis = 100),
        label = "press_scale"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}
