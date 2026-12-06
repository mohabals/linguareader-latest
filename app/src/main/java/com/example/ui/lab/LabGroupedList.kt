package com.example.ui.lab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Lab (Milestone 1) inset grouped list — the iOS Settings look.
 * Section header (Footnote, uppercase, secondary label) + a rounded 16dp
 * card holding rows separated by 1dp dividers inset from the leading edge.
 */
@Composable
fun LabSection(
    header: String? = null,
    footer: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = labColors()
    Column(modifier = modifier.fillMaxWidth()) {
        if (header != null) {
            Text(
                text = header.uppercase(),
                style = LabType.footnote,
                color = colors.secondaryLabel,
                modifier = Modifier.padding(
                    start = LabSpacing.s32,
                    end = LabSpacing.s16,
                    top = LabSpacing.s24,
                    bottom = LabSpacing.s8
                )
            )
        }
        Surface(
            color = colors.card,
            shape = RoundedCornerShape(LabRadius.s16),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = LabSpacing.s16)
        ) {
            Column {
                content()
            }
        }
        if (footer != null) {
            Text(
                text = footer,
                style = LabType.footnote,
                color = colors.secondaryLabel,
                modifier = Modifier.padding(
                    start = LabSpacing.s32,
                    end = LabSpacing.s16,
                    top = LabSpacing.s8
                )
            )
        }
    }
}

/**
 * One row inside a [LabSection]. Leading icon sits in a 28dp rounded square
 * (systemBlue by default); title + optional subtitle on the left; optional
 * value and/or chevron on the right. Pass [divider] = false on the last row
 * of a section so no divider is drawn under it.
 */
@Composable
fun LabRow(
    title: String,
    subtitle: String? = null,
    value: String? = null,
    icon: ImageVector? = null,
    iconBackground: Color? = null,
    showChevron: Boolean = false,
    destructive: Boolean = false,
    divider: Boolean = true,
    // When false the row is visibly muted and not tappable (used by the
    // lab for cloud actions that are not available in the lab build).
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val colors = labColors()
    val haptics = rememberLabHaptics()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .then(
                    if (onClick != null && enabled) {
                        Modifier.clickable {
                            haptics.tap()
                            onClick()
                        }
                    } else {
                        Modifier
                    }
                )
                .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(LabRadius.s8))
                        .background(if (!enabled) colors.secondaryLabel else (iconBackground ?: colors.systemBlue)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(LabSpacing.s12))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = LabType.body,
                    color = if (!enabled) colors.secondaryLabel else if (destructive) colors.systemRed else colors.label
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = LabType.subheadline,
                        color = colors.secondaryLabel
                    )
                }
            }
            if (value != null) {
                // The value is bounded (weight + single line + ellipsis) so
                // a long value can never squeeze the title to near-zero
                // width — that rendered the title one character per line
                // (the "Interests" row showed I / n / t / e vertically).
                Text(
                    text = value,
                    style = LabType.body,
                    color = colors.secondaryLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(LabSpacing.s8))
            }
            if (showChevron) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = colors.tertiaryLabel,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        if (divider) {
            HorizontalDivider(
                color = colors.separator,
                thickness = 1.dp,
                modifier = Modifier.padding(
                    start = if (icon != null) 56.dp else LabSpacing.s16
                )
            )
        }
    }
}
