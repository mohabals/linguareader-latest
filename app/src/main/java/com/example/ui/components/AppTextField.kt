package com.example.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.VisualTransformation
import com.example.ui.theme.designTokens

enum class AppTextFieldVariant { Outlined, Filled }

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    variant: AppTextFieldVariant = AppTextFieldVariant.Outlined,
    supportingText: String? = null,
    isError: Boolean = false,
    errorText: String? = null,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(MaterialTheme.designTokens.radii.md)
    val supporting: @Composable (() -> Unit)? = when {
        isError && errorText != null -> {
            {
                Text(
                    text = errorText,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        supportingText != null -> {
            { Text(text = supportingText) }
        }
        else -> null
    }
    when (variant) {
        AppTextFieldVariant.Outlined -> OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            label = { Text(text = label) },
            supportingText = supporting,
            isError = isError,
            singleLine = singleLine,
            enabled = enabled,
            shape = shape,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
        )
        AppTextFieldVariant.Filled -> TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            label = { Text(text = label) },
            supportingText = supporting,
            isError = isError,
            singleLine = singleLine,
            enabled = enabled,
            shape = shape,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
        )
    }
}
