package com.example.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DsShapes
import com.example.ui.theme.DsSizes
import com.example.ui.theme.DsSpacing
import com.example.ui.theme.DsType
import com.example.ui.theme.rememberDsPalette

/**
 * Shared empty state (DS PR 5): icon + one short message + one action
 * button. Static, no animation. Tokens only — icon and message in
 * [DsPalette.secondary], action button in accent/on-accent.
 * DS PR 6 fix: `icon` is a [Painter] (loaded with `painterResource` from a
 * Lucide drawable), not an ImageVector — `vectorResource` does not
 * resolve in this project's Compose version, so the icon is passed as a
 * Painter instead.
 */
@Composable
fun EmptyState(
    icon: Painter,
    message: String,
    actionLabel: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ds = rememberDsPalette()
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(DsSpacing.Large)
    ) {
        Icon(
            painter = icon,
            contentDescription = null,
            tint = ds.secondary,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(DsSpacing.Medium))
        Text(
            text = message,
            style = DsType.BodySmall,
            color = ds.secondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp)
        )
        Spacer(modifier = Modifier.height(DsSpacing.Large))
        // Press-scale (Polish PR D): 100ms, graphicsLayer lambda.
        val pressSource = remember { MutableInteractionSource() }
        Button(
            onClick = onAction,
            interactionSource = pressSource,
            colors = ButtonDefaults.buttonColors(
                containerColor = ds.accent,
                contentColor = ds.onAccent
            ),
            shape = RoundedCornerShape(DsShapes.Button),
            modifier = Modifier
                .heightIn(min = DsSizes.MinTouchTarget)
                .pressScale(pressSource)
        ) {
            Text(actionLabel)
        }
    }
}
