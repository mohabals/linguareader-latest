package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.ReaderViewModel
import com.example.ui.theme.DesignTokens
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: ReaderViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fontSizeScale by viewModel.fontSizeScale.collectAsState()
    val isDarkMode by viewModel.isDarkMode.collectAsState()
    val showTranslationAlways by viewModel.showTranslationAlways.collectAsState()

    val currentUser by viewModel.currentUserFlow.collectAsState()
    val isFallback by viewModel.isFirebaseFallback.collectAsState()

    var showResetConfirmation by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Scroll state is rememberSaveable (Polish PR D) so the tab Crossfade
    // keeps the scroll position on tab switch.
    val settingsScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(settingsScrollState)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(DesignTokens.Space16)
    ) {
        // --- Cloud Authentication & Session Controls Profile card ---
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(DesignTokens.CornerLarge),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
            ),
            border = CardDefaults.outlinedCardBorder().copy(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
                    )
                )
            )
        ) {
            Column(modifier = Modifier.padding(DesignTokens.Space16)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                ) {
                    Icon(
                        imageVector = Icons.Default.Cloud,
                        contentDescription = "Cloud",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Cloud Integration Status",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                Spacer(modifier = Modifier.height(DesignTokens.Space12))

                currentUser?.let { user ->
                    var showPasswordPanel by remember { mutableStateOf(false) }
                    var currentPassInput by remember { mutableStateOf("") }
                    var newPassInput by remember { mutableStateOf("") }
                    var confirmNewPassInput by remember { mutableStateOf("") }
                    var isPasswordLoading by remember { mutableStateOf(false) }
                    var passwordFeedbackMsg by remember { mutableStateOf<String?>(null) }
                    var isFeedbackError by remember { mutableStateOf(false) }
                    var showDeleteDialog by remember { mutableStateOf(false) }
                    var deleteConfirmText by remember { mutableStateOf("") }

                    val isGuest = user.email.contains("guest") || user.uid == "guest_user_uid" || user.uid.startsWith("simulated_")
                    val isVerified = !isGuest && (user.isVerified || viewModel.authRepository.isEmailVerified())

                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                .padding(DesignTokens.Space16)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = "Profile",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.name.ifEmpty { "Language Learner" },
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = user.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isVerified) Icons.Default.VerifiedUser else Icons.Default.Shield,
                                        contentDescription = "Verification Badge",
                                        tint = if (isVerified) Color(0xFF00FFCC) else Color(0xFFFFB300),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isGuest) "Guest Mode (not synced)" else if (isVerified) "Verified Account" else "Email Verification Pending",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = DesignTokens.LabelFloor,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isVerified) Color(0xFF2E7D32) else Color(0xFFC67100)
                                    )
                                }
                            }
                        }

                        // Cooldown verification resend option if unverified
                        if (!isVerified && !isGuest) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.sendEmailVerification { res ->
                                        if (res.isSuccess) {
                                            Toast.makeText(context, "A fresh verification link was sent to ${user.email}!", Toast.LENGTH_LONG).show()
                                        } else {
                                            Toast.makeText(context, "Failed: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Mail, contentDescription = "Mail Resend")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Resend Verification Email")
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Togglable Change Password Panel
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.15f), RoundedCornerShape(16.dp)),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.3f)
                        ) {
                            Column(modifier = Modifier.padding(DesignTokens.Space16)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = DesignTokens.MinTouchTarget)
                                        .clickable { showPasswordPanel = !showPasswordPanel }
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.VpnKey,
                                            contentDescription = "Password Update",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            "Security & Password",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    Icon(
                                        imageVector = if (showPasswordPanel) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = "Expand"
                                    )
                                }

                                AnimatedVisibility(visible = showPasswordPanel) {
                                    Column(
                                        modifier = Modifier.padding(top = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                                    ) {
                                        OutlinedTextField(
                                            value = currentPassInput,
                                            onValueChange = { currentPassInput = it },
                                            label = { Text("Current Password") },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        OutlinedTextField(
                                            value = newPassInput,
                                            onValueChange = { newPassInput = it },
                                            label = { Text("New Password (Min 8 chars)") },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )

                                        // Simple Strength Meter
                                        if (newPassInput.isNotEmpty()) {
                                            val len = newPassInput.length
                                            val strengthLabel = if (len < 8) "Too short" else if (newPassInput.any { it.isDigit() } && newPassInput.any { it.isUpperCase() }) "Strong" else "Medium"
                                            val strengthColor = if (len < 8) Color.Red else if (strengthLabel == "Strong") Color.Green else Color.Yellow
                                            Text("Strength: $strengthLabel", style = MaterialTheme.typography.bodySmall, color = strengthColor)
                                        }

                                        OutlinedTextField(
                                            value = confirmNewPassInput,
                                            onValueChange = { confirmNewPassInput = it },
                                            label = { Text("Confirm New Password") },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )

                                        passwordFeedbackMsg?.let { feedback ->
                                            Text(
                                                text = feedback,
                                                color = if (isFeedbackError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(top = 4.dp)
                                            )
                                        }

                                        Button(
                                            onClick = {
                                                if (currentPassInput.isEmpty() || newPassInput.isEmpty()) {
                                                    isFeedbackError = true
                                                    passwordFeedbackMsg = "Please populate all password fields."
                                                    return@Button
                                                }
                                                if (newPassInput.length < 8) {
                                                    isFeedbackError = true
                                                    passwordFeedbackMsg = "New password must be at least 8 characters long."
                                                    return@Button
                                                }
                                                if (newPassInput != confirmNewPassInput) {
                                                    isFeedbackError = true
                                                    passwordFeedbackMsg = "Confirmation doesn't match the new password."
                                                    return@Button
                                                }

                                                isPasswordLoading = true
                                                passwordFeedbackMsg = null

                                                viewModel.changePassword(currentPassInput, newPassInput) { res ->
                                                    isPasswordLoading = false
                                                    if (res.isSuccess) {
                                                        isFeedbackError = false
                                                        passwordFeedbackMsg = "Password successfully updated! It is active now."
                                                        currentPassInput = ""
                                                        newPassInput = ""
                                                        confirmNewPassInput = ""
                                                    } else {
                                                        isFeedbackError = true
                                                        passwordFeedbackMsg = res.exceptionOrNull()?.localizedMessage ?: "Failed to change password."
                                                    }
                                                }
                                            },
                                            enabled = !isPasswordLoading,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            if (isPasswordLoading) {
                                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                            } else {
                                                Text("Commit New Password", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Immediate Cloud Sync Action Button
                        var isSyncingNow by remember { mutableStateOf(false) }
                        Button(
                            onClick = {
                                isSyncingNow = true
                                scope.launch {
                                    viewModel.syncCloudUserData(user.uid)
                                    kotlinx.coroutines.delay(1200)
                                    isSyncingNow = false
                                    Toast.makeText(context, "Cloud sync complete! Your progress and library are up to date.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = !isSyncingNow,
                            modifier = Modifier.fillMaxWidth().testTag("sync_cloud_now_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isSyncingNow) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Syncing...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(imageVector = Icons.Default.Sync, contentDescription = "Sync Now")
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Sync Cloud Library & Progress", fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Standard Logout Action Button
                        OutlinedButton(
                            onClick = {
                                viewModel.simulateSignOut()
                                Toast.makeText(context, "Logged out successfully.", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.ExitToApp, contentDescription = "Exit")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Log Out Session", fontWeight = FontWeight.Bold)
                        }

                        // Danger Zone Delete Account Option
                        OutlinedButton(
                            onClick = { showDeleteDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.DeleteForever, contentDescription = "Delete Account")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Delete Account permanently", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Delete Confirm Dialog Modal
                    if (showDeleteDialog) {
                        AlertDialog(
                            onDismissRequest = { showDeleteDialog = false; deleteConfirmText = "" },
                            title = { Text("Permanently Delete Account?", fontWeight = FontWeight.Bold) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Space8)) {
                                    Text(
                                        text = "Warning: This action is irreversible. All your local and synchronised Firestore history, streak tallies, XP points, and settings profiles will be permanently destroyed.\n\nPlease type \"DELETE\" in the field below to confirm your decision:",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    OutlinedTextField(
                                        value = deleteConfirmText,
                                        onValueChange = { deleteConfirmText = it },
                                        placeholder = { Text("DELETE") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        if (deleteConfirmText.trim() == "DELETE") {
                                            viewModel.deleteAccount { res ->
                                                if (res.isSuccess) {
                                                    Toast.makeText(context, "Account permanently removed. Farewell!", Toast.LENGTH_LONG).show()
                                                } else {
                                                    Toast.makeText(context, "Failure: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_LONG).show()
                                                }
                                            }
                                            showDeleteDialog = false
                                        } else {
                                            Toast.makeText(context, "Incorrect confirmation token.", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    enabled = deleteConfirmText.trim() == "DELETE",
                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Text("I Confirm Deletion", fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDeleteDialog = false; deleteConfirmText = "" }) {
                                    Text("Dismiss")
                                }
                            }
                        )
                    }
                } ?: run {
                    Text(
                        text = "Sign in to compile, manage, and synchronize your progress automatically with Firebase.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 1. Text Size Customization Slider (With Preview!)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(DesignTokens.CornerLarge),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
            ),
            border = CardDefaults.outlinedCardBorder().copy(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.05f)
                    )
                )
            )
        ) {
            Column(modifier = Modifier.padding(DesignTokens.Space16)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatSize,
                        contentDescription = "Font Settings",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Reader Text Size",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Interactive Text Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Un día, la tortuga desafió a la liebre...",
                            fontSize = (18 * fontSizeScale).sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        if (showTranslationAlways) {
                            Spacer(modifier = Modifier.height(DesignTokens.Space8))
                            Text(
                                text = "One day, the tortoise challenged the hare...",
                                fontSize = (14 * fontSizeScale).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("A", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(
                        value = fontSizeScale,
                        onValueChange = { viewModel.fontSizeScale.value = it },
                        valueRange = 0.8f..1.6f,
                        steps = 4,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    Text("A", fontSize = 24.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // --- Sensory Speech Synthesis Settings Card ---
        val speechPitch by viewModel.speechPitch.collectAsState()
        val speechRate by viewModel.speechRate.collectAsState()

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(DesignTokens.CornerLarge),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
            ),
            border = CardDefaults.outlinedCardBorder().copy(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.05f)
                    )
                )
            )
        ) {
            Column(modifier = Modifier.padding(DesignTokens.Space16)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                ) {
                    Icon(
                        imageVector = Icons.Default.VolumeUp,
                        contentDescription = "Auditory Pronunciation Settings",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Speech Synthesis Auditory Controls",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(DesignTokens.Space12))

                // Pitch Setting Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Speech Pitch: ${"%.2f".format(speechPitch)}x",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Adjust the tonal frequency of language voices",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.speechPitch.value = 1.0f }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset Pitch",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Slider(
                    value = speechPitch,
                    onValueChange = { viewModel.speechPitch.value = it },
                    valueRange = 0.5f..1.8f,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )

                Spacer(modifier = Modifier.height(DesignTokens.Space8))

                // Rate Setting Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Speech Speed/Rate: ${"%.2f".format(speechRate)}x",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Modify speech rate - slower speed is perfect for beginners",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = DesignTokens.LabelFloor),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { viewModel.speechRate.value = 1.0f }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset Rate",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Slider(
                    value = speechRate,
                    onValueChange = { viewModel.speechRate.value = it },
                    valueRange = 0.5f..1.8f,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        // 2. Translation Mode Switch
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(DesignTokens.CornerLarge),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
            ),
            border = CardDefaults.outlinedCardBorder().copy(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.05f)
                    )
                )
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(DesignTokens.Space16),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = "Translation Settings",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Column {
                        Text(
                            text = "Always Show Translations",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (showTranslationAlways) "Translations displayed inline immediately" else "Translations revealed only on interaction",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = showTranslationAlways,
                    onCheckedChange = { viewModel.showTranslationAlways.value = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        // 4. Force App Theme overrides (System / Dark / Light)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(DesignTokens.CornerLarge),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
            ),
            border = CardDefaults.outlinedCardBorder().copy(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.05f)
                    )
                )
            )
        ) {
            Column(modifier = Modifier.padding(DesignTokens.Space16)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "Visual Palette Settings",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Application Theme Mode",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple(null, Icons.Default.SettingsSuggest, "System"),
                        Triple(false, Icons.Default.LightMode, "Light"),
                        Triple(true, Icons.Default.DarkMode, "Dark")
                    ).forEach { (mode, icon, text) ->
                        val isSelected = isDarkMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(DesignTokens.CornerMedium))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                                .clickable { viewModel.isDarkMode.value = mode }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = text,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4.1 Visual Theme Type Selection (Natural Tones vs. Liquid Glassy Theme)
        val appThemeStyle by viewModel.appTheme.collectAsState()
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(DesignTokens.CornerLarge),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
            ),
            border = CardDefaults.outlinedCardBorder().copy(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.05f)
                    )
                )
            )
        ) {
            Column(modifier = Modifier.padding(DesignTokens.Space16)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = "Visual Design Paradigm",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Visual Theme Style",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(DesignTokens.Space8))
                Text(
                    text = "Switch between Cupertino's WWDC25 Liquid Glass design paradigm with moving wallpaper refraction, or the classic Natural earthy tones.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                ) {
                    listOf(
                        Pair("natural", "Natural Tones"),
                        Pair("glassy", "Liquid Glassy")
                    ).forEach { (themeCode, themeLabel) ->
                        val isSelected = appThemeStyle == themeCode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(DesignTokens.CornerMedium))
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                )
                                .clickable { viewModel.appTheme.value = themeCode }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (themeCode == "glassy") Icons.Default.Layers else Icons.Default.Spa,
                                    contentDescription = themeLabel,
                                    tint = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = themeLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4.5. Onboarding Playback Control Panel
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(DesignTokens.CornerLarge),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
            ),
            border = CardDefaults.outlinedCardBorder().copy(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.15f),
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.05f)
                    )
                )
            )
        ) {
            Column(modifier = Modifier.padding(DesignTokens.Space16)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                ) {
                    Icon(
                        imageVector = Icons.Default.Launch,
                        contentDescription = "Onboarding Replay Icon",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Customize Experience",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(DesignTokens.Space8))

                Text(
                    text = "If you want to modify your avatar name, your mother tongue language translation index, or change target languages, you can re-run the onboarding configuration setup.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        viewModel.resetOnboarding()
                        Toast.makeText(context, "Redirecting to premium setup wizard...", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(DesignTokens.CornerMedium)
                ) {
                    Icon(Icons.Default.Celebration, contentDescription = "Rerun")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Re-enact Premium Onboarding Setup", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 5. Hard Reset Database Options (With safety latch!)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(DesignTokens.CornerLarge),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.15f)
            ),
            border = CardDefaults.outlinedCardBorder().copy(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.error.copy(alpha = 0.3f),
                        MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                    )
                )
            )
        ) {
            Column(modifier = Modifier.padding(DesignTokens.Space16)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Space8)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Reset Safety Warning",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = "Factory System Reset",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(DesignTokens.Space8))

                Text(
                    text = "This will erase all custom added category groups, bilingual story feeds, current bookmarks, and saved cards, restoring the default classic bilingual fables.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { showResetConfirmation = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(DesignTokens.CornerMedium)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset system")
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Revert to Classic Defaults", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Safety Latch Double Confirmation Dialog
    if (showResetConfirmation) {
        AlertDialog(
            onDismissRequest = { showResetConfirmation = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text("Confirm Hard Reset?")
                }
            },
            text = { Text("Are you absolutely sure you want to reset everything? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetDatabase()
                        showResetConfirmation = false
                        Toast.makeText(context, "System loaded classic defaults successfully!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Yes, Reset Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmation = false }) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(DesignTokens.CornerLarge)
        )
    }
}
