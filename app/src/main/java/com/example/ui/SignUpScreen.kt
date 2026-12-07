package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.components.AppButton
import com.example.ui.components.AppButtonVariant
import com.example.ui.components.AppCard
import com.example.ui.components.AppTextField
import com.example.ui.theme.DesignSystemTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.designTokens
import com.example.viewmodel.ReaderViewModel

/**
 * Sign-up screen on the new design system, same visual language as
 * SignInScreen. Creates a real Firebase account via
 * AuthRepository.signUpWithEmailAndPassword — never a simulated account.
 */
@Composable
fun SignUpScreen(
    viewModel: ReaderViewModel,
    onBackToSignIn: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalIsDarkTheme.current
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    DesignSystemTheme(darkTheme = isDarkTheme) {
        val tokens = MaterialTheme.designTokens
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 40.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AuthHeader(
                title = "Bilingual Reader",
                subtitle = "Create your account to sync your library and progress."
            )
            Spacer(modifier = Modifier.height(tokens.spacing.xl))
            AppCard(
                modifier = Modifier.fillMaxWidth(),
                radius = tokens.radii.lg
            ) {
                AppTextField(
                    value = fullName,
                    onValueChange = { fullName = it; errorMessage = null },
                    label = "Name",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                )
                Spacer(modifier = Modifier.height(tokens.spacing.md))
                AppTextField(
                    value = email,
                    onValueChange = { email = it; errorMessage = null },
                    label = "Email",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                )
                Spacer(modifier = Modifier.height(tokens.spacing.md))
                AppTextField(
                    value = password,
                    onValueChange = { password = it; errorMessage = null },
                    label = "Password",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBusy,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Default.VisibilityOff
                                } else {
                                    Icons.Default.Visibility
                                },
                                contentDescription = if (passwordVisible) {
                                    "Hide password"
                                } else {
                                    "Show password"
                                }
                            )
                        }
                    },
                )
                errorMessage?.let {
                    Spacer(modifier = Modifier.height(tokens.spacing.md))
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(tokens.spacing.lg))
                AppButton(
                    text = "Create account",
                    onClick = {
                        val name = fullName.trim()
                        if (name.isBlank() || email.isBlank() || password.isBlank()) {
                            errorMessage = "Fill in your name, email and password."
                            return@AppButton
                        }
                        val firstName = name.substringBefore(" ")
                        val lastName = if (name.contains(" ")) name.substringAfter(" ") else ""
                        isBusy = true
                        errorMessage = null
                        viewModel.signUpCustom(firstName, lastName, email.trim(), password) { result ->
                            isBusy = false
                            if (result.isFailure) {
                                errorMessage = result.exceptionOrNull()?.message
                                    ?: "Could not create the account."
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBusy,
                )
                Spacer(modifier = Modifier.height(tokens.spacing.xs))
                AppButton(
                    text = "Back to sign in",
                    onClick = onBackToSignIn,
                    modifier = Modifier.fillMaxWidth(),
                    variant = AppButtonVariant.Text,
                    enabled = !isBusy,
                )
            }
        }
    }
}
