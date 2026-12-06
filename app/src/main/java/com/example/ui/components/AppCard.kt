package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.designTokens

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    radius: Dp = 12.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val containerColor = MaterialTheme.colorScheme.surfaceContainer
    val cardContent: @Composable ColumnScope.() -> Unit = {
        Column(modifier = Modifier.padding(MaterialTheme.designTokens.spacing.lg)) {
            content()
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            tonalElevation = MaterialTheme.designTokens.elevation.level0,
            shadowElevation = MaterialTheme.designTokens.elevation.level0,
            content = cardContent,
        )
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            tonalElevation = MaterialTheme.designTokens.elevation.level0,
            shadowElevation = MaterialTheme.designTokens.elevation.level0,
            content = cardContent,
        )
    }
}
