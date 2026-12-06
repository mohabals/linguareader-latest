package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.ui.theme.designTokens

enum class AppButtonVariant { Filled, Tonal, Outlined, Text, Destructive }

@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: AppButtonVariant = AppButtonVariant.Filled,
    enabled: Boolean = true,
    leadingIcon: @Composable (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.designTokens
    val shape = RoundedCornerShape(tokens.radii.md)
    val content: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.Center) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(tokens.spacing.sm))
            }
            Text(text = text)
        }
    }
    when (variant) {
        AppButtonVariant.Filled -> Button(
            onClick = onClick,
            modifier = modifier.height(tokens.spacing.xxxl),
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            content = { content() },
        )
        AppButtonVariant.Tonal -> FilledTonalButton(
            onClick = onClick,
            modifier = modifier.height(tokens.spacing.xxxl),
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            content = { content() },
        )
        AppButtonVariant.Outlined -> OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(tokens.spacing.xxxl),
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
            content = { content() },
        )
        AppButtonVariant.Text -> TextButton(
            onClick = onClick,
            modifier = modifier.height(tokens.spacing.xxxl),
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.textButtonColors(
                contentColor = MaterialTheme.colorScheme.primary,
            ),
            content = { content() },
        )
        AppButtonVariant.Destructive -> Button(
            onClick = onClick,
            modifier = modifier.height(tokens.spacing.xxxl),
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
            content = { content() },
        )
    }
}
