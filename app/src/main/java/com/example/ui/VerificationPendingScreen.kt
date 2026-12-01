package com.example.ui

import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerificationPendingScreen(
    viewModel: ReaderViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val currentUser by viewModel.currentUserFlow.collectAsState()
    val isFallback by viewModel.isFirebaseFallback.collectAsState()

    val userEmail = currentUser?.email ?: "your email address"

    // Cooldown management
    var cooldownSeconds by remember { mutableStateOf(0) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isStatusError by remember { mutableStateOf(false) }
    var isCheckingStatus by remember { mutableStateOf(false) }

    // Countdown active effect
    LaunchedEffect(cooldownSeconds) {
        if (cooldownSeconds > 0) {
            delay(1000)
            cooldownSeconds -= 1
        }
    }

    // Checking rotation animation for the refresh button
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val envelopeScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "envelope_pulse"
    )

    val isGlassy = LocalAppThemeStyle.current == "glassy"
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (isGlassy) {
                    Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Transparent))
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
                        )
                    )
                }
            )
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(DesignTokens.Space24),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(DesignTokens.Space16))

            // Animated Envelope Graphics
            Box(
                modifier = Modifier
                    .size(140.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MarkEmailUnread,
                    contentDescription = "Pending Verification",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .size(68.dp)
                        .graphicsLayer(
                            scaleX = envelopeScale,
                            scaleY = envelopeScale
                        )
                )
            }

            Spacer(modifier = Modifier.height(DesignTokens.Space24))

            // Header Texts
            Text(
                text = "Verify Your Email",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(DesignTokens.Space8))

            Text(
                text = "We sent a verification link to:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(DesignTokens.Space8))

            Text(
                text = userEmail,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
                    .padding(horizontal = DesignTokens.Space12, vertical = DesignTokens.Space8)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Please check your inbox and click the button in that email to proceed. If you cannot find it, please look inside your junk/spam folder.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(DesignTokens.Space24))

            // Info Alerts or Fallback Notice
            AnimatedVisibility(visible = isFallback) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
                    ),
                    border = CardDefaults.outlinedCardBorder().copy(
                        brush = Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.1f)
                            )
                        )
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Simulated Mode Hint",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Simulated Session Active",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(DesignTokens.Space8))
                        Text(
                            text = "To test email verification without relying on external servers, tap 'Simulate Verification Bypass' below to automatically activate this user.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Alerts message area
            AnimatedVisibility(
                visible = statusMessage != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                statusMessage?.let { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 24.dp)
                            .background(
                                color = if (isStatusError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (isStatusError) MaterialTheme.colorScheme.error.copy(alpha = 0.3f)
                                else MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .padding(DesignTokens.Space16),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space12)
                    ) {
                        Icon(
                            imageVector = if (isStatusError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                            tint = if (isStatusError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            contentDescription = "Feedback"
                        )
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isStatusError) MaterialTheme.colorScheme.onErrorContainer
                            else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Primary Interactive Actions Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(1.dp, RoundedCornerShape(DesignTokens.CornerLarge)),
                shape = RoundedCornerShape(DesignTokens.CornerLarge),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Refresh Validation status
                    Button(
                        onClick = {
                            isCheckingStatus = true
                            viewModel.reloadUser { res ->
                                isCheckingStatus = false
                                if (res.isSuccess) {
                                    val isVerifiedNow = viewModel.authRepository.isEmailVerified()
                                    if (isVerifiedNow) {
                                        isStatusError = false
                                        statusMessage = "Thank you! Your email is successfully verified. Transitioning..."
                                        Toast.makeText(context, "Verification Successful!", Toast.LENGTH_SHORT).show()
                                    } else {
                                        isStatusError = true
                                        statusMessage = "Your account is still registered as unverified. Please check your email inbox and tap the confirmation link, then try again."
                                    }
                                } else {
                                    isStatusError = true
                                    statusMessage = res.exceptionOrNull()?.localizedMessage ?: "Failed to refresh verification status."
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("verify_refresh_button"),
                        enabled = !isCheckingStatus,
                        shape = RoundedCornerShape(DesignTokens.CornerMedium)
                    ) {
                        if (isCheckingStatus) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(imageVector = Icons.Default.Sync, contentDescription = "Check")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("I Have Clicked the Verification Link", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Open Mail App
                    OutlinedButton(
                        onClick = {
                            try {
                                val emailIntent = Intent(Intent.ACTION_MAIN).apply {
                                    addCategory(Intent.CATEGORY_APP_EMAIL)
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(emailIntent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "No email application found on this device.", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("open_email_app_button"),
                        shape = RoundedCornerShape(DesignTokens.CornerMedium)
                    ) {
                        Icon(imageVector = Icons.Default.Email, contentDescription = "Inbox")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Email Client", fontWeight = FontWeight.Medium)
                    }

                    // Resend Key Cooldown
                    TextButton(
                        onClick = {
                            cooldownSeconds = 60
                            viewModel.sendEmailVerification { res ->
                                if (res.isSuccess) {
                                    isStatusError = false
                                    statusMessage = "A fresh email verification link has been resent to your address. Please check your spam folder if it doesn't arrive shortly."
                                } else {
                                    isStatusError = true
                                    statusMessage = res.exceptionOrNull()?.localizedMessage ?: "Failed to send email link."
                                    cooldownSeconds = 10 // Reduce cooldown on immediate error
                                }
                            }
                        },
                        enabled = cooldownSeconds == 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("resend_email_button"),
                        shape = RoundedCornerShape(DesignTokens.CornerMedium)
                    ) {
                        Icon(imageVector = Icons.Default.SendToMobile, contentDescription = "Resend")
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (cooldownSeconds > 0) "Resend Verification in ${cooldownSeconds}s" else "Resend Verification Email",
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Simulated Bypass Action
            AnimatedVisibility(visible = isFallback) {
                OutlinedButton(
                    onClick = {
                        viewModel.setSimulatedUserVerified(userEmail, true)
                        Toast.makeText(context, "Simulation Auth Bypass Triggered!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("simulate_verify_bypass"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.secondary
                    ),
                    shape = RoundedCornerShape(DesignTokens.CornerMedium),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f))
                ) {
                    Icon(imageVector = Icons.Default.DeveloperMode, contentDescription = "Dev Mode")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Simulate Verification Bypass", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Logout/Cancel Action to navigate Back
            TextButton(
                onClick = {
                    viewModel.simulateSignOut()
                    Toast.makeText(context, "Session cancelled. Please sign in again.", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("verify_logout_button")
            ) {
                Icon(imageVector = Icons.Default.ArrowBack, contentDescription = "Cancel")
                Spacer(modifier = Modifier.width(DesignTokens.Space8))
                Text("Cancel & Back to Log In", fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(DesignTokens.Space24))
        }
    }
}
