package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.AppButton
import com.example.ui.components.AppButtonVariant
import com.example.ui.components.AppCard
import com.example.ui.components.AppTextField
import com.example.ui.theme.DesignSystemTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.designTokens
import com.example.viewmodel.ReaderViewModel

/**
 * Sign-in screen on the new design system: the warm surface, the app name in
 * the display face, and one card holding the form. "Continue with Google"
 * stays the standard Google button — white surface, Google mark, dark label
 * (the one literal white/black the design system allows; see Tokens.kt) —
 * and runs the real Credential Manager flow, never a simulated account.
 * Shown only when the user has neither an account nor guest mode.
 */
@Composable
fun SignInScreen(
    viewModel: ReaderViewModel,
    onCreateAccount: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isDarkTheme = LocalIsDarkTheme.current
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var forgotMode by remember { mutableStateOf(false) }
    var resetMessage by remember { mutableStateOf<String?>(null) }

    DesignSystemTheme(darkTheme = isDarkTheme) {
        val tokens = MaterialTheme.designTokens
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 24.dp)
                .padding(top = 40.dp, bottom = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AuthHeader(
                    title = "Bilingual Reader",
                    subtitle = "Read in two languages, side by side."
                )
                Spacer(modifier = Modifier.height(tokens.spacing.xl))
                AppCard(
                    modifier = Modifier.fillMaxWidth(),
                    radius = tokens.radii.lg
                ) {
                    if (forgotMode) {
                        Text(
                            text = "Reset password",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(tokens.spacing.sm))
                        Text(
                            text = "Enter your email and we will send you a reset link.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(tokens.spacing.lg))
                        AppTextField(
                            value = email,
                            onValueChange = { email = it; resetMessage = null },
                            label = "Email",
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isBusy,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Done
                            ),
                        )
                        Spacer(modifier = Modifier.height(tokens.spacing.lg))
                        AppButton(
                            text = "Send reset link",
                            onClick = {
                                if (email.isBlank()) {
                                    resetMessage = "Enter your email first."
                                    return@AppButton
                                }
                                isBusy = true
                                resetMessage = null
                                viewModel.sendPasswordResetEmail(email.trim()) { result ->
                                    isBusy = false
                                    resetMessage = if (result.isSuccess) {
                                        "Reset link sent. Check your inbox."
                                    } else {
                                        result.exceptionOrNull()?.message
                                            ?: "Could not send the reset link."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isBusy,
                        )
                        resetMessage?.let {
                            Spacer(modifier = Modifier.height(tokens.spacing.md))
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (it.startsWith("Reset link sent")) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(modifier = Modifier.height(tokens.spacing.xs))
                        AppButton(
                            text = "Back to sign in",
                            onClick = { forgotMode = false; resetMessage = null },
                            modifier = Modifier.fillMaxWidth(),
                            variant = AppButtonVariant.Text,
                            enabled = !isBusy,
                        )
                    } else {
                        // "Continue with Google": the standard Google button,
                        // one tap, no password typing. Real Credential Manager
                        // flow; a device with no Google account answers
                        // "No Google account found on this device."
                        OutlinedButton(
                            onClick = {
                                isBusy = true
                                errorMessage = null
                                viewModel.signInWithGoogle(context) { result ->
                                    isBusy = false
                                    if (result.isFailure) {
                                        errorMessage = result.exceptionOrNull()?.message
                                            ?: "Google sign-in failed."
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            enabled = !isBusy,
                            shape = RoundedCornerShape(tokens.radii.md),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black
                            )
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_google_g),
                                contentDescription = null,
                                tint = Color.Unspecified,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Continue with Google")
                        }
                        Spacer(modifier = Modifier.height(tokens.spacing.lg))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f))
                            Text(
                                text = "or",
                                modifier = Modifier.padding(horizontal = tokens.spacing.md),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(tokens.spacing.lg))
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            AppButton(
                                text = "Forgot password?",
                                onClick = { forgotMode = true; errorMessage = null },
                                variant = AppButtonVariant.Text,
                                enabled = !isBusy,
                            )
                        }
                        errorMessage?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(tokens.spacing.sm))
                        }
                        AppButton(
                            text = "Log in",
                            onClick = {
                                if (email.isBlank() || password.isBlank()) {
                                    errorMessage = "Enter your email and password."
                                    return@AppButton
                                }
                                isBusy = true
                                errorMessage = null
                                viewModel.signInCustom(email.trim(), password) { result ->
                                    isBusy = false
                                    if (result.isFailure) {
                                        errorMessage = result.exceptionOrNull()?.message
                                            ?: "Sign-in failed."
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isBusy,
                        )
                        Spacer(modifier = Modifier.height(tokens.spacing.xs))
                        AppButton(
                            text = "Create account",
                            onClick = onCreateAccount,
                            modifier = Modifier.fillMaxWidth(),
                            variant = AppButtonVariant.Text,
                            enabled = !isBusy,
                        )
                    }
                }
            }
            // Guest entry, pinned at the bottom. No account needed; the guest
            // lands on Explore and local progress is kept if they later
            // create an account.
            AppButton(
                text = "Browse as guest",
                onClick = {
                    isBusy = true
                    errorMessage = null
                    viewModel.loginAsGuest { result ->
                        isBusy = false
                        if (result.isFailure) {
                            errorMessage = result.exceptionOrNull()?.message
                                ?: "Could not continue as guest."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                variant = AppButtonVariant.Text,
                enabled = !isBusy,
            )
        }
    }
}
