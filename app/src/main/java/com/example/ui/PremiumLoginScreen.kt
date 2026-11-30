package com.example.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.delay
import com.example.ui.theme.*

enum class LoginScreenMode {
    SIGN_IN, SIGN_UP, FORGOT_PASSWORD
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumLoginScreen(
    viewModel: ReaderViewModel,
    onLoginSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isFallbackMode by viewModel.isFirebaseFallback.collectAsState()
    val isRememberMe by viewModel.isRememberMeEnabled.collectAsState()

    var activeMode by remember { mutableStateOf(LoginScreenMode.SIGN_IN) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    // Text field states
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var confirmPasswordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    // Photo avatar index (dicebear pixel seeds)
    val avatarSeeds = listOf("Lucky", "Snuggles", "Gizmo", "Buster")
    var selectedAvatarIndex by remember { mutableStateOf(0) }

    // Terms agreement
    var agreeToTerms by remember { mutableStateOf(false) }

    // Forgot password cooldown
    var resetCooldown by remember { mutableStateOf(0) }

    // Forgot Password custom step flow states
    var forgotStep by remember { mutableStateOf(1) } // 1 = Enter Email, 2 = Enter Verification Code, 3 = Create New Password
    var systemSentCode by remember { mutableStateOf("") }
    var userEnteredCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmNewPassword by remember { mutableStateOf("") }
    var newPasswordVisible by remember { mutableStateOf(false) }
    var showMockEmailNotification by remember { mutableStateOf(false) } // For local OTP display/testing

    // Show Terms dialog
    var showTermsDialog by remember { mutableStateOf(false) }

    LaunchedEffect(resetCooldown) {
        if (resetCooldown > 0) {
            delay(1000)
            resetCooldown -= 1
        }
    }

    // Password strength evaluator
    val passwordStrength = remember(passwordInput) {
        calculatePasswordStrength(passwordInput)
    }

    val isDark = MaterialTheme.colorScheme.onBackground == Color(0xFFFCFAF7)
    val startBg = if (isDark) Color(0xFF0F0E10) else Color(0xFFF9F9FB)
    val endBg = if (isDark) Color(0xFF161519) else Color(0xFFF1F0F5)
    val appThemeStyle = LocalAppThemeStyle.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                if (appThemeStyle != "glassy") {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(startBg, endBg)
                        )
                    )
                    drawCircle(
                        color = Color(0xFF00FFCC).copy(alpha = if (isDark) 0.08f else 0.04f),
                        radius = 400f,
                        center = Offset(size.width * 0.15f, size.height * 0.25f)
                    )
                    drawCircle(
                        color = Color(0xFFFF007F).copy(alpha = if (isDark) 0.06f else 0.03f),
                        radius = 500f,
                        center = Offset(size.width * 0.85f, size.height * 0.75f)
                    )
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Header Logo & Branding
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Language,
                        contentDescription = "Bilingual Reader Logo",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "BILINGUAL STORYREADER",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.5.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = when (activeMode) {
                        LoginScreenMode.SIGN_IN -> "Welcome Back"
                        LoginScreenMode.SIGN_UP -> "Create Account"
                        LoginScreenMode.FORGOT_PASSWORD -> "Recover Password"
                    },
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = when (activeMode) {
                        LoginScreenMode.SIGN_IN -> "Access your bilingual stories and cloud-synchronized progress."
                        LoginScreenMode.SIGN_UP -> "Join thousands of language learners and unlock comprehension."
                        LoginScreenMode.FORGOT_PASSWORD -> "Reset your credentials securely via automated verification email."
                    },
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Main Card
            val isGlassy = appThemeStyle == "glassy"
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (isGlassy) Modifier.glassySurface(shape = RoundedCornerShape(24.dp), depth = 4.dp)
                        else Modifier
                    ),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isGlassy) Color.Transparent else MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isGlassy) 0.dp else 2.dp),
                border = if (isGlassy) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Sign In / Sign Up Mode selector (Only visible if not Forgot Password)
                    if (activeMode != LoginScreenMode.FORGOT_PASSWORD) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                .padding(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (activeMode == LoginScreenMode.SIGN_IN) MaterialTheme.colorScheme.primary
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        activeMode = LoginScreenMode.SIGN_IN
                                        errorMessage = null
                                        successMessage = null
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Sign In",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (activeMode == LoginScreenMode.SIGN_IN) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (activeMode == LoginScreenMode.SIGN_UP) MaterialTheme.colorScheme.primary
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        activeMode = LoginScreenMode.SIGN_UP
                                        errorMessage = null
                                        successMessage = null
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Sign Up",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (activeMode == LoginScreenMode.SIGN_UP) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }

                    // Connected Network Banner
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (isFallbackMode) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.12f)
                                else Color(0xFF4CAF50).copy(alpha = 0.08f),
                        border = BorderStroke(
                            1.dp,
                            if (isFallbackMode) MaterialTheme.colorScheme.error.copy(alpha = 0.2f)
                            else Color(0xFF4CAF50).copy(alpha = 0.2f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isFallbackMode) MaterialTheme.colorScheme.error else Color(0xFF4CAF50))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isFallbackMode) "Simulation Mode (Offline-Resilient)" else "Firebase Cloud Services Active",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (isFallbackMode) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                                )
                            )
                        }
                    }

                    // Loading State
                    if (isLoading) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 3.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Securing session...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        // Error message
                        errorMessage?.let { err ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.2f))
                            ) {
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // Success message
                        successMessage?.let { success ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                            ) {
                                Text(
                                    text = success,
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // FORMS
                        when (activeMode) {
                            LoginScreenMode.SIGN_IN -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = emailInput,
                                        onValueChange = { emailInput = it },
                                        label = { Text("Email Address") },
                                        placeholder = { Text("you@example.com") },
                                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("login_email_input"),
                                        shape = RoundedCornerShape(14.dp)
                                    )

                                    OutlinedTextField(
                                        value = passwordInput,
                                        onValueChange = { passwordInput = it },
                                        label = { Text("Password") },
                                        placeholder = { Text("Enter your password") },
                                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                                val image = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                                                Icon(imageVector = image, contentDescription = "Toggle password")
                                            }
                                        },
                                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("login_password_input"),
                                        shape = RoundedCornerShape(14.dp)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        // Remember me
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.clickable { viewModel.setRememberMeEnabled(!isRememberMe) }
                                        ) {
                                            Checkbox(
                                                checked = isRememberMe,
                                                onCheckedChange = { viewModel.setRememberMeEnabled(it) },
                                                modifier = Modifier.testTag("remember_me_checkbox")
                                            )
                                            Text("Remember Me", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }

                                        // Forgot password
                                        Text(
                                            text = "Forgot Password?",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clickable {
                                                    activeMode = LoginScreenMode.FORGOT_PASSWORD
                                                    errorMessage = null
                                                    successMessage = null
                                                    forgotStep = 1
                                                    systemSentCode = ""
                                                    userEnteredCode = ""
                                                    newPassword = ""
                                                    confirmNewPassword = ""
                                                    showMockEmailNotification = false
                                                }
                                                .testTag("forgot_password_trigger")
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Button(
                                        onClick = {
                                            val normalizedEmail = emailInput.trim().lowercase()
                                            if (normalizedEmail.isEmpty() || passwordInput.isEmpty()) {
                                                errorMessage = "Please enter both email and password."
                                                return@Button
                                            }
                                            isLoading = true
                                            errorMessage = null
                                            successMessage = null

                                            viewModel.signInCustom(normalizedEmail, passwordInput) { result ->
                                                isLoading = false
                                                if (result.isSuccess) {
                                                    onLoginSuccess()
                                                } else {
                                                    val rawMsg = result.exceptionOrNull()?.localizedMessage ?: "Sign-in failed."
                                                    errorMessage = cleanFirebaseAuthError(rawMsg)
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_in_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Login, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Secure Sign In", fontWeight = FontWeight.Bold)
                                    }

                                    DividerSection()

                                    // One-tap simulator profile access
                                    InstantDemoSection(viewModel, onLoginSuccess)

                                    Spacer(modifier = Modifier.height(10.dp))

                                    // Guest entry access point
                                    GuestEntrySection(viewModel, onLoginSuccess)
                                }
                            }

                            LoginScreenMode.SIGN_UP -> {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = firstName,
                                            onValueChange = { firstName = it },
                                            label = { Text("First Name") },
                                            placeholder = { Text("Jane") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("register_first_name_input"),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                        OutlinedTextField(
                                            value = lastName,
                                            onValueChange = { lastName = it },
                                            label = { Text("Last Name") },
                                            placeholder = { Text("Doe") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f).testTag("register_last_name_input"),
                                            shape = RoundedCornerShape(14.dp)
                                        )
                                    }

                                    OutlinedTextField(
                                        value = emailInput,
                                        onValueChange = { emailInput = it },
                                        label = { Text("Email Address") },
                                        placeholder = { Text("jane@example.com") },
                                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("register_email_input"),
                                        shape = RoundedCornerShape(14.dp)
                                    )

                                    OutlinedTextField(
                                        value = passwordInput,
                                        onValueChange = { passwordInput = it },
                                        label = { Text("Secure Password (Min 8 chars)") },
                                        placeholder = { Text("At least 8 chars") },
                                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                        trailingIcon = {
                                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                                val image = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff
                                                Icon(imageVector = image, contentDescription = "Toggle password")
                                            }
                                        },
                                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("register_password_input"),
                                        shape = RoundedCornerShape(14.dp)
                                    )

                                    // Password Strength Analyzer Gauge
                                    if (passwordInput.isNotEmpty()) {
                                        PasswordStrengthBar(strength = passwordStrength)
                                    }

                                    OutlinedTextField(
                                        value = confirmPasswordInput,
                                        onValueChange = { confirmPasswordInput = it },
                                        label = { Text("Confirm Password") },
                                        placeholder = { Text("Repeat password exactly") },
                                        leadingIcon = { Icon(Icons.Default.LockReset, contentDescription = null) },
                                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("register_confirm_password_input"),
                                        shape = RoundedCornerShape(14.dp)
                                    )

                                    // Avatar Choice Carousel Selection
                                    Text(
                                        text = "Select Avatar Profile Seed",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        avatarSeeds.forEachIndexed { idx, seed ->
                                            val isSelected = selectedAvatarIndex == idx
                                            val borderCol = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                            val scale = if (isSelected) 1.15f else 1.0f
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f))
                                                    .border(BorderStroke(2.dp, borderCol), CircleShape)
                                                    .clickable { selectedAvatarIndex = idx }
                                                    .graphicsLayer(scaleX = scale, scaleY = scale),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = seed.first().toString(),
                                                    fontWeight = FontWeight.Black,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    // Terms Checkbox
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = agreeToTerms,
                                            onCheckedChange = { agreeToTerms = it },
                                            modifier = Modifier.testTag("terms_checkbox")
                                        )
                                        Row(modifier = Modifier.clickable { showTermsDialog = true }) {
                                            Text("I agree to the ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text("Terms & Privacy Policy", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary))
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Button(
                                        onClick = {
                                            val normFirst = firstName.trim()
                                            val normLast = lastName.trim()
                                            val normEmail = emailInput.trim().lowercase()

                                            if (normFirst.isEmpty() || normLast.isEmpty() || normEmail.isEmpty() || passwordInput.isEmpty()) {
                                                errorMessage = "Please fill in all mandatory details."
                                                return@Button
                                            }
                                            if (!agreeToTerms) {
                                                errorMessage = "You must agree to the Terms of Service and Privacy Policy to register."
                                                return@Button
                                            }
                                            if (!android.util.Patterns.EMAIL_ADDRESS.matcher(normEmail).matches()) {
                                                errorMessage = "Please enter a valid format for email address."
                                                return@Button
                                            }
                                            if (passwordInput.length < 8) {
                                                errorMessage = "Password length must be at least 8 characters."
                                                return@Button
                                            }
                                            if (passwordStrength == PasswordStrength.WEAK) {
                                                errorMessage = "Password is too weak. Please add numbers or capitalized letters."
                                                return@Button
                                            }
                                            if (passwordInput != confirmPasswordInput) {
                                                errorMessage = "Passwords do not match. Please verify confirmation."
                                                return@Button
                                            }

                                            isLoading = true
                                            errorMessage = null
                                            successMessage = null

                                            viewModel.signUpCustom(
                                                firstName = normFirst,
                                                lastName = normLast,
                                                email = normEmail,
                                                password = passwordInput
                                            ) { result ->
                                                isLoading = false
                                                if (result.isSuccess) {
                                                    successMessage = "Sign up successful! Triggering email verification pending state..."
                                                    onLoginSuccess()
                                                } else {
                                                    val rawMsg = result.exceptionOrNull()?.localizedMessage ?: "Registration failed."
                                                    errorMessage = cleanFirebaseAuthError(rawMsg)
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("sign_up_button"),
                                        shape = RoundedCornerShape(14.dp),
                                        enabled = agreeToTerms
                                    ) {
                                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Create Account", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            LoginScreenMode.FORGOT_PASSWORD -> {
                                val isEmailInputValid = remember(emailInput) {
                                    android.util.Patterns.EMAIL_ADDRESS.matcher(emailInput.trim()).matches()
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    // Simulated high-fidelity email delivery notification
                                    if (showMockEmailNotification && systemSentCode.isNotEmpty()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                            modifier = Modifier.fillMaxWidth().animateContentSize()
                                        ) {
                                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.Email,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "Simulated Reset Code Delivery",
                                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                    Spacer(modifier = Modifier.weight(1f))
                                                    IconButton(
                                                        onClick = { showMockEmailNotification = false },
                                                        modifier = Modifier.size(24.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Close,
                                                            contentDescription = "Close Simulated Banner",
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "To: $emailInput",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                                )
                                                Text(
                                                    text = "Subject: Verification code to reset password",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = systemSentCode,
                                                        style = MaterialTheme.typography.headlineMedium.copy(
                                                            fontWeight = FontWeight.Black,
                                                            letterSpacing = 4.sp
                                                        ),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                    Button(
                                                        onClick = {
                                                            userEnteredCode = systemSentCode
                                                            Toast.makeText(context, "Code filled!", Toast.LENGTH_SHORT).show()
                                                        },
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = MaterialTheme.colorScheme.primary,
                                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                                        ),
                                                        shape = RoundedCornerShape(8.dp),
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                                    ) {
                                                        Text("Auto-Fill", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Render steps
                                    when (forgotStep) {
                                        1 -> { // ENTER EMAIL
                                            Text(
                                                text = "Please enter your registered email. We will send you a 6-digit verification security code.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            OutlinedTextField(
                                                value = emailInput,
                                                onValueChange = { emailInput = it },
                                                label = { Text(stringResource(R.string.forgot_email_label)) },
                                                placeholder = { Text(stringResource(R.string.forgot_email_placeholder)) },
                                                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                                                singleLine = true,
                                                isError = emailInput.isNotEmpty() && !isEmailInputValid,
                                                supportingText = {
                                                    if (emailInput.isNotEmpty() && !isEmailInputValid) {
                                                        Text(
                                                            text = stringResource(R.string.forgot_invalid_email_error),
                                                            color = MaterialTheme.colorScheme.error,
                                                            style = MaterialTheme.typography.bodySmall
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth().testTag("forgot_email_input"),
                                                shape = RoundedCornerShape(14.dp)
                                            )

                                            Button(
                                                onClick = {
                                                    val normEmail = emailInput.trim().lowercase()
                                                    if (normEmail.isEmpty()) {
                                                        errorMessage = context.getString(R.string.forgot_empty_email_error)
                                                        return@Button
                                                    }
                                                    if (!android.util.Patterns.EMAIL_ADDRESS.matcher(normEmail).matches()) {
                                                        errorMessage = context.getString(R.string.forgot_invalid_email_error)
                                                        return@Button
                                                    }

                                                    // Network check
                                                    val connManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                                                    val activeNetwork = connManager?.activeNetworkInfo
                                                    val isConnected = activeNetwork != null && activeNetwork.isConnectedOrConnecting
                                                    if (!isConnected) {
                                                        errorMessage = context.getString(R.string.forgot_no_network_error)
                                                        return@Button
                                                    }

                                                    isLoading = true
                                                    errorMessage = null
                                                    successMessage = null

                                                    viewModel.generateAndStoreResetCode(normEmail) { result ->
                                                        isLoading = false
                                                        if (result.isSuccess) {
                                                            val otp = result.getOrNull() ?: ""
                                                            systemSentCode = otp
                                                            forgotStep = 2
                                                            resetCooldown = 60
                                                            showMockEmailNotification = true
                                                            successMessage = context.getString(R.string.forgot_success_message, normEmail)
                                                        } else {
                                                            val rawMsg = result.exceptionOrNull()?.localizedMessage ?: "Failed to generate code."
                                                            errorMessage = cleanFirebaseAuthError(rawMsg)
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("forgot_reset_button"),
                                                shape = RoundedCornerShape(14.dp),
                                                enabled = resetCooldown == 0 && isEmailInputValid
                                            ) {
                                                Icon(Icons.Default.Send, contentDescription = null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = if (resetCooldown > 0) {
                                                        stringResource(R.string.forgot_resend_cooldown, resetCooldown)
                                                    } else {
                                                        stringResource(R.string.forgot_send_reset_button)
                                                    },
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        2 -> { // ENTER CODE
                                            Text(
                                                text = stringResource(R.string.forgot_code_sent_success, emailInput),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            OutlinedTextField(
                                                value = userEnteredCode,
                                                onValueChange = {
                                                    // Only allow numbers, max length 6
                                                    if (it.length <= 6 && it.all { char -> char.isDigit() }) {
                                                        userEnteredCode = it
                                                    }
                                                },
                                                label = { Text("6-Digit Code") },
                                                placeholder = { Text("Enter Code") },
                                                leadingIcon = { Icon(Icons.Default.LockReset, contentDescription = null) },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth().testTag("forgot_code_input"),
                                                shape = RoundedCornerShape(14.dp)
                                            )

                                            Button(
                                                onClick = {
                                                    isLoading = true
                                                    errorMessage = null
                                                    successMessage = null
                                                    viewModel.verifyResetCode(emailInput.trim().lowercase(), userEnteredCode) { result ->
                                                        isLoading = false
                                                        if (result.isSuccess) {
                                                            errorMessage = null
                                                            successMessage = null
                                                            forgotStep = 3
                                                        } else {
                                                            val exception = result.exceptionOrNull()
                                                            val message = exception?.message ?: ""
                                                            if (message == "LOCKOUT_ERROR") {
                                                                errorMessage = context.getString(R.string.forgot_lockout_error)
                                                            } else if (message.startsWith("ATTEMPTS_REMAINING:")) {
                                                                val remaining = message.substringAfter("ATTEMPTS_REMAINING:").toIntOrNull() ?: 0
                                                                errorMessage = context.getString(R.string.forgot_attempts_remaining, remaining)
                                                            } else {
                                                                errorMessage = exception?.localizedMessage ?: context.getString(R.string.forgot_invalid_code_error)
                                                            }
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("forgot_verify_code_button"),
                                                shape = RoundedCornerShape(14.dp),
                                                enabled = userEnteredCode.length == 6
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Verify Verification Code", fontWeight = FontWeight.Bold)
                                            }

                                            // Resend option inside step 2
                                            TextButton(
                                                onClick = {
                                                    isLoading = true
                                                    errorMessage = null
                                                    successMessage = null
                                                    viewModel.generateAndStoreResetCode(emailInput.trim().lowercase()) { result ->
                                                        isLoading = false
                                                        if (result.isSuccess) {
                                                            val otp = result.getOrNull() ?: ""
                                                            systemSentCode = otp
                                                            resetCooldown = 60
                                                            showMockEmailNotification = true
                                                            successMessage = "New security verification code sent successfully."
                                                            Toast.makeText(context, "New code generated!", Toast.LENGTH_SHORT).show()
                                                        } else {
                                                            errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to generate new code."
                                                        }
                                                    }
                                                },
                                                enabled = resetCooldown == 0,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = if (resetCooldown > 0) {
                                                        stringResource(R.string.forgot_resend_cooldown, resetCooldown)
                                                    } else {
                                                        "Re-send Code"
                                                    },
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        3 -> { // CREATE NEW PASSWORD
                                            Text(
                                                text = "Create a secure new password for your account.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            OutlinedTextField(
                                                value = newPassword,
                                                onValueChange = { newPassword = it },
                                                label = { Text(stringResource(R.string.forgot_new_password_label)) },
                                                visualTransformation = if (newPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                                trailingIcon = {
                                                    IconButton(onClick = { newPasswordVisible = !newPasswordVisible }) {
                                                        Icon(
                                                            imageVector = if (newPasswordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                                            contentDescription = "Toggle visibility"
                                                        )
                                                    }
                                                },
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth().testTag("forgot_new_password_input"),
                                                shape = RoundedCornerShape(14.dp)
                                            )

                                            OutlinedTextField(
                                                value = confirmNewPassword,
                                                onValueChange = { confirmNewPassword = it },
                                                label = { Text(stringResource(R.string.forgot_confirm_password_label)) },
                                                visualTransformation = if (newPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                                singleLine = true,
                                                modifier = Modifier.fillMaxWidth().testTag("forgot_confirm_password_input"),
                                                shape = RoundedCornerShape(14.dp)
                                            )

                                            Button(
                                                onClick = {
                                                    if (newPassword.length < 6) {
                                                        errorMessage = context.getString(R.string.forgot_password_short_error)
                                                        return@Button
                                                    }
                                                    if (newPassword != confirmNewPassword) {
                                                        errorMessage = context.getString(R.string.forgot_password_mismatch_error)
                                                        return@Button
                                                    }

                                                    isLoading = true
                                                    errorMessage = null
                                                    successMessage = null

                                                    viewModel.resetPasswordWithCode(emailInput.trim().lowercase(), newPassword) { result ->
                                                        isLoading = false
                                                        if (result.isSuccess) {
                                                            forgotStep = 4
                                                            successMessage = null
                                                        } else {
                                                            errorMessage = result.exceptionOrNull()?.localizedMessage ?: "Failed to reset password."
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("forgot_save_password_button"),
                                                shape = RoundedCornerShape(14.dp),
                                                enabled = newPassword.isNotEmpty() && confirmNewPassword.isNotEmpty()
                                            ) {
                                                Icon(Icons.Default.Save, contentDescription = null)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text("Update Password", fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        4 -> { // SUCCESS VIEW
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(14.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(64.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = "Success",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(36.dp)
                                                    )
                                                }

                                                Text(
                                                    text = "Password Reset Completed!",
                                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    textAlign = TextAlign.Center
                                                )

                                                Text(
                                                    text = stringResource(R.string.forgot_reset_success_desc),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center
                                                )

                                                Button(
                                                    onClick = {
                                                        activeMode = LoginScreenMode.SIGN_IN
                                                        forgotStep = 1
                                                        systemSentCode = ""
                                                        userEnteredCode = ""
                                                        newPassword = ""
                                                        confirmNewPassword = ""
                                                        errorMessage = null
                                                        successMessage = null
                                                    },
                                                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("forgot_final_login_button"),
                                                    shape = RoundedCornerShape(14.dp)
                                                ) {
                                                    Icon(Icons.Default.Login, contentDescription = null)
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text("Login Now", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }

                                    // Main return to login trigger
                                    if (forgotStep < 4) {
                                        TextButton(
                                            onClick = {
                                                activeMode = LoginScreenMode.SIGN_IN
                                                forgotStep = 1
                                                systemSentCode = ""
                                                userEnteredCode = ""
                                                newPassword = ""
                                                confirmNewPassword = ""
                                                errorMessage = null
                                                successMessage = null
                                            },
                                            modifier = Modifier.fillMaxWidth().testTag("forgot_back_button")
                                        ) {
                                            Icon(Icons.Default.ArrowBack, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.forgot_back_button), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Benefits highlight banner
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.06f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Interactive Learning HUD",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Get real-time phonology hints, highlighted terminology and adaptive tracking.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }

    // Terms and conditions dialog
    if (showTermsDialog) {
        AlertDialog(
            onDismissRequest = { showTermsDialog = false },
            title = { Text("Terms of Service & Privacy Policy") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        text = "By registering and creating an account with Bilingual StoryReader, you agree to our terms of data, reading sync algorithms, and privacy frameworks:\n\n" +
                                "1. Account Security: You are solely responsible for keeping your email credentials safe.\n\n" +
                                "2. Progress Statistics: Your daily reading, bookmarks, level, XP, and active streaks will be safely aggregated on secure Firestore nodes to prevent state loss across diverse Android clients.\n\n" +
                                "3. Simulated Local Environment: When offline, state falls back seamlessly to the sandboxed SQLite / Room schemas on disk.\n\n" +
                                "Enjoy your linguistic comprehension voyage!",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTermsDialog = false }) {
                    Text("I Understand")
                }
            }
        )
    }
}

@Composable
fun DividerSection() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
        )
        Text(
            text = "OR USE SIMULATOR",
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
        )
    }
}

@Composable
fun InstantDemoSection(viewModel: ReaderViewModel, onLoginSuccess: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.04f))
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                RoundedCornerShape(16.dp)
            )
            .clickable {
                viewModel.loginSimulated(
                    name = "Demo Tester",
                    email = "tester@bilingual.com"
                ) {
                    onLoginSuccess()
                }
            }
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Instant Demo Account",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "tester@bilingual.com • One-tap access",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun GuestEntrySection(viewModel: ReaderViewModel, onLoginSuccess: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.04f))
            .border(
                1.dp,
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f),
                RoundedCornerShape(16.dp)
            )
            .clickable {
                viewModel.loginAsGuest {
                    onLoginSuccess()
                }
            }
            .padding(12.dp)
            .testTag("guest_entry_button")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountCircle,
                    contentDescription = "Guest",
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Continue as Guest",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "No account, no verification, enter instantly",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

enum class PasswordStrength {
    WEAK, MEDIUM, STRONG, EXCELLENT
}

fun calculatePasswordStrength(password: String): PasswordStrength {
    if (password.length < 8) return PasswordStrength.WEAK
    var score = 0
    if (password.any { it.isUpperCase() }) score++
    if (password.any { it.isLowerCase() }) score++
    if (password.any { it.isDigit() }) score++
    if (password.any { !it.isLetterOrDigit() }) score++

    return when {
        score <= 1 -> PasswordStrength.WEAK
        score == 2 -> PasswordStrength.MEDIUM
        score == 3 -> PasswordStrength.STRONG
        else -> PasswordStrength.EXCELLENT
    }
}

@Composable
fun PasswordStrengthBar(strength: PasswordStrength) {
    val (label, color, factor) = when (strength) {
        PasswordStrength.WEAK -> Triple("Strength: Weak (Requires upper/lower/numbers)", Color(0xFFEF5350), 0.25f)
        PasswordStrength.MEDIUM -> Triple("Strength: Medium", Color(0xFFFF9800), 0.5f)
        PasswordStrength.STRONG -> Triple("Strength: Strong (Passes security standards)", Color(0xFF8BC34A), 0.75f)
        PasswordStrength.EXCELLENT -> Triple("Strength: Excellent (Highly secure)", Color(0xFF00FFCC), 1.0f)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = color)
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(factor)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

/**
 * Handles error mappings safely, eliminating raw cryptographical strings.
 */
fun cleanFirebaseAuthError(rawMessage: String): String {
    return when {
        rawMessage.contains("WEAK_PASSWORD", ignoreCase = true) -> 
            "The configured password is too weak. Please include letters and numbers."
        rawMessage.contains("EMAIL_ALREADY_IN_USE", ignoreCase = true) || rawMessage.contains("already exists", ignoreCase = true) -> 
            "This email address is already bound to an active account. Please sign in or initiate recovery."
        rawMessage.contains("INVALID_EMAIL", ignoreCase = true) -> 
            "Please check the email format input. Provide a correct email address."
        rawMessage.contains("USER_NOT_FOUND", ignoreCase = true) || rawMessage.contains("no user record", ignoreCase = true) -> 
            "No active user matching this account was found. Please check spelling or sign up."
        rawMessage.contains("WRONG_PASSWORD", ignoreCase = true) || rawMessage.contains("invalid credentials", ignoreCase = true) -> 
            "Incorrect password. Please verify your password or use forgotten password recovery."
        rawMessage.contains("USER_DISABLED", ignoreCase = true) -> 
            "This account has been disabled by administrators. Contact help support."
        rawMessage.contains("TOO_MANY_ATTEMPTS", ignoreCase = true) -> 
            "Too many failed login attempts have occurred. This account is locked under protection. Please try again later."
        rawMessage.contains("network", ignoreCase = true) ->
            "A network communication error has occurred. Please confirm your internet connection is robust."
        else -> rawMessage
    }
}
