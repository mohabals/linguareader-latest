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
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.viewmodel.ReaderViewModel
import com.example.ui.theme.DsElevation
import com.example.ui.theme.DsShapes
import com.example.ui.theme.DsSizes
import com.example.ui.theme.DsSpacing
import com.example.ui.theme.DsType
import com.example.ui.theme.rememberDsPalette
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
    val ds = rememberDsPalette()

    // Scroll state is rememberSaveable (Polish PR D) so the tab Crossfade
    // keeps the scroll position on tab switch.
    val settingsScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(settingsScrollState)
            .padding(horizontal = DsSpacing.Large, vertical = DsSpacing.Small),
        verticalArrangement = Arrangement.spacedBy(DsSpacing.Medium)
    ) {
        // --- Cloud Authentication & Session Controls Profile card ---
        Card(
            // DS PR 7: shared subtle elevation (4dp, black 14%). The Card's
            // own elevation stays at the default (0). Border stays 1dp.
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = DsElevation.Subtle,
                    clip = false,
                    shape = RoundedCornerShape(DsShapes.CardSmall),
                    ambientColor = DsElevation.SubtleShadow,
                    spotColor = DsElevation.SubtleShadow
                ),
            shape = RoundedCornerShape(DsShapes.CardSmall),
            colors = CardDefaults.cardColors(
                containerColor = ds.surfaceElevated
            ),
            border = BorderStroke(DsShapes.BorderWidth, ds.border)
        ) {
            Column(modifier = Modifier.padding(DsSpacing.Medium)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.lucide_cloud),
                        contentDescription = "Cloud",
                        tint = ds.accent,
                        modifier = Modifier.size(DsSizes.IconMedium)
                    )
                    Text(
                        text = "Cloud Integration Status",
                        style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                        color = ds.primary
                    )
                }

                Spacer(modifier = Modifier.height(DsSpacing.Small))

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

                    Column(verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small),
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ds.surface, RoundedCornerShape(DsShapes.CardSmall))
                                .padding(DsSpacing.Medium)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(DsSizes.MinTouchTarget)
                                    .clip(CircleShape)
                                    .background(ds.surfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.lucide_circle_user_round),
                                    contentDescription = "Profile",
                                    tint = ds.accent,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.name.ifEmpty { "Language Learner" },
                                    style = DsType.Body.copy(fontWeight = FontWeight.Bold),
                                    color = ds.primary
                                )
                                Text(
                                    text = user.email,
                                    style = DsType.Footnote,
                                    color = ds.secondary
                                )
                                Spacer(modifier = Modifier.height(DsSpacing.XSmall))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.XSmall)
                                ) {
                                    Icon(
                                        painter = painterResource(if (isVerified) R.drawable.lucide_shield_check else R.drawable.lucide_shield),
                                        contentDescription = "Verification Badge",
                                        tint = if (isVerified) ds.success else ds.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = if (isGuest) "Guest Mode (not synced)" else if (isVerified) "Verified Account" else "Email Verification Pending",
                                        style = DsType.Caption.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isVerified) ds.success else ds.accent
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
                                shape = RoundedCornerShape(DsShapes.Input),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = ds.accent),
                                border = BorderStroke(DsShapes.BorderWidth, ds.border)
                            ) {
                                Icon(painter = painterResource(R.drawable.lucide_mail), contentDescription = "Mail Resend")
                                Spacer(modifier = Modifier.width(DsSpacing.Small))
                                Text("Resend Verification Email")
                            }
                        }

                        Spacer(modifier = Modifier.height(DsSpacing.XSmall))

                        // Togglable Change Password Panel
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(DsShapes.CardSmall))
                                .border(DsShapes.BorderWidth, ds.border, RoundedCornerShape(DsShapes.CardSmall)),
                            color = ds.surface
                        ) {
                            Column(modifier = Modifier.padding(DsSpacing.Medium)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = DsSizes.MinTouchTarget)
                                        .clickable { showPasswordPanel = !showPasswordPanel }
                                        .padding(vertical = DsSpacing.XSmall),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                                    ) {
                                        Icon(
                                            painter = painterResource(R.drawable.lucide_key_round),
                                            contentDescription = "Password Update",
                                            tint = ds.accent,
                                            modifier = Modifier.size(DsSizes.IconSmall)
                                        )
                                        Text(
                                            "Security & Password",
                                            style = DsType.BodySmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    Icon(
                                        painter = painterResource(if (showPasswordPanel) R.drawable.lucide_chevron_up else R.drawable.lucide_chevron_down),
                                        contentDescription = "Expand"
                                    )
                                }

                                AnimatedVisibility(visible = showPasswordPanel) {
                                    Column(
                                        modifier = Modifier.padding(top = DsSpacing.Small),
                                        verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                                    ) {
                                        OutlinedTextField(
                                            value = currentPassInput,
                                            onValueChange = { currentPassInput = it },
                                            label = { Text("Current Password") },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(DsShapes.Input)
                                        )
                                        OutlinedTextField(
                                            value = newPassInput,
                                            onValueChange = { newPassInput = it },
                                            label = { Text("New Password (Min 8 chars)") },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(DsShapes.Input)
                                        )

                                        // Simple Strength Meter
                                        if (newPassInput.isNotEmpty()) {
                                            val len = newPassInput.length
                                            val strengthLabel = if (len < 8) "Too short" else if (newPassInput.any { it.isDigit() } && newPassInput.any { it.isUpperCase() }) "Strong" else "Medium"
                                            val strengthColor = if (len < 8) ds.error else if (strengthLabel == "Strong") ds.success else ds.accent
                                            Text("Strength: $strengthLabel", style = DsType.Footnote, color = strengthColor)
                                        }

                                        OutlinedTextField(
                                            value = confirmNewPassInput,
                                            onValueChange = { confirmNewPassInput = it },
                                            label = { Text("Confirm New Password") },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(DsShapes.Input)
                                        )

                                        passwordFeedbackMsg?.let { feedback ->
                                            Text(
                                                text = feedback,
                                                color = if (isFeedbackError) ds.error else ds.accent,
                                                style = DsType.Footnote,
                                                modifier = Modifier.padding(top = DsSpacing.XSmall)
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
                                            // DS PR 7: shared subtle elevation on this
                                            // primary accent button.
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .shadow(
                                                    elevation = DsElevation.Subtle,
                                                    clip = false,
                                                    shape = RoundedCornerShape(DsShapes.Input),
                                                    ambientColor = DsElevation.SubtleShadow,
                                                    spotColor = DsElevation.SubtleShadow
                                                ),
                                            shape = RoundedCornerShape(DsShapes.Input),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = ds.accent,
                                                contentColor = ds.onAccent
                                            )
                                        ) {
                                            if (isPasswordLoading) {
                                                CircularProgressIndicator(modifier = Modifier.size(DsSizes.IconSmall), strokeWidth = 2.dp, color = ds.onAccent)
                                            } else {
                                                Text("Commit New Password", fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(DsSpacing.XSmall))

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
                            // DS PR 7: shared subtle elevation on this primary
                            // accent button.
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(
                                    elevation = DsElevation.Subtle,
                                    clip = false,
                                    shape = RoundedCornerShape(DsShapes.Input),
                                    ambientColor = DsElevation.SubtleShadow,
                                    spotColor = DsElevation.SubtleShadow
                                )
                                .testTag("sync_cloud_now_button"),
                            shape = RoundedCornerShape(DsShapes.Input),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ds.accent,
                                contentColor = ds.onAccent
                            )
                        ) {
                            if (isSyncingNow) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = ds.onAccent)
                                Spacer(modifier = Modifier.width(DsSpacing.Small))
                                Text("Syncing...", fontWeight = FontWeight.Bold)
                            } else {
                                Icon(painter = painterResource(R.drawable.lucide_refresh_cw), contentDescription = "Sync Now")
                                Spacer(modifier = Modifier.width(DsSpacing.Small))
                                Text("Sync Cloud Library & Progress", fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(DsSpacing.XSmall))

                        // Standard Logout Action Button
                        OutlinedButton(
                            onClick = {
                                viewModel.simulateSignOut()
                                Toast.makeText(context, "Logged out successfully.", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = ds.error
                            ),
                            border = BorderStroke(DsShapes.BorderWidth, ds.error),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(DsShapes.Input)
                        ) {
                            Icon(painter = painterResource(R.drawable.lucide_log_out), contentDescription = "Exit")
                            Spacer(modifier = Modifier.width(DsSpacing.Small))
                            Text("Log Out Session", fontWeight = FontWeight.Bold)
                        }

                        // Danger Zone Delete Account Option
                        OutlinedButton(
                            onClick = { showDeleteDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = ds.error
                            ),
                            border = BorderStroke(DsShapes.BorderWidth, ds.error),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(DsShapes.Input)
                        ) {
                            Icon(painter = painterResource(R.drawable.lucide_trash), contentDescription = "Delete Account")
                            Spacer(modifier = Modifier.width(DsSpacing.Small))
                            Text("Delete Account permanently", fontWeight = FontWeight.Bold)
                        }
                    }

                    // Delete Confirm Dialog Modal
                    if (showDeleteDialog) {
                        AlertDialog(
                            shape = RoundedCornerShape(DsShapes.Sheet),
                            containerColor = ds.surfaceElevated,
                            tonalElevation = 0.dp,
                            onDismissRequest = { showDeleteDialog = false; deleteConfirmText = "" },
                            title = { Text("Permanently Delete Account?", style = DsType.Title3.copy(fontWeight = FontWeight.Bold)) },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(DsSpacing.Small)) {
                                    Text(
                                        text = "Warning: This action is irreversible. All your local and synchronised Firestore history, streak tallies, XP points, and settings profiles will be permanently destroyed.\n\nPlease type \"DELETE\" in the field below to confirm your decision:",
                                        style = DsType.BodySmall
                                    )
                                    OutlinedTextField(
                                        value = deleteConfirmText,
                                        onValueChange = { deleteConfirmText = it },
                                        placeholder = { Text("DELETE") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(DsShapes.Input)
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
                                    colors = ButtonDefaults.textButtonColors(contentColor = ds.error)
                                ) {
                                    Text("I Confirm Deletion", fontWeight = FontWeight.Bold)
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { showDeleteDialog = false; deleteConfirmText = "" },
                                    colors = ButtonDefaults.textButtonColors(contentColor = ds.secondary)
                                ) {
                                    Text("Dismiss")
                                }
                            }
                        )
                    }
                } ?: run {
                    Text(
                        text = "Sign in to compile, manage, and synchronize your progress automatically with Firebase.",
                        style = DsType.Footnote,
                        color = ds.secondary
                    )
                }
            }
        }

        // 1. Text Size Customization Slider (With Preview!)
        Card(
            // DS PR 7: shared subtle elevation (4dp, black 14%). The Card's
            // own elevation stays at the default (0). Border stays 1dp.
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = DsElevation.Subtle,
                    clip = false,
                    shape = RoundedCornerShape(DsShapes.CardSmall),
                    ambientColor = DsElevation.SubtleShadow,
                    spotColor = DsElevation.SubtleShadow
                ),
            shape = RoundedCornerShape(DsShapes.CardSmall),
            colors = CardDefaults.cardColors(
                containerColor = ds.surfaceElevated
            ),
            border = BorderStroke(DsShapes.BorderWidth, ds.border)
        ) {
            Column(modifier = Modifier.padding(DsSpacing.Medium)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.lucide_type),
                        contentDescription = "Font Settings",
                        tint = ds.accent,
                        modifier = Modifier.size(DsSizes.IconMedium)
                    )
                    Text(
                        text = "Reader Text Size",
                        style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                        color = ds.primary
                    )
                }

                Spacer(modifier = Modifier.height(DsSpacing.Small))

                // Interactive Text Preview Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(DsShapes.CardSmall))
                        .background(ds.surface)
                        .padding(DsSpacing.Medium),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Un día, la tortuga desafió a la liebre...",
                            fontSize = (18 * fontSizeScale).sp,
                            fontWeight = FontWeight.Bold,
                            color = ds.primary,
                            textAlign = TextAlign.Center
                        )
                        if (showTranslationAlways) {
                            Spacer(modifier = Modifier.height(DsSpacing.Small))
                            Text(
                                text = "One day, the tortoise challenged the hare...",
                                fontSize = (14 * fontSizeScale).sp,
                                color = ds.secondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(DsSpacing.Medium))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("A", style = DsType.Footnote.copy(fontWeight = FontWeight.Bold), color = ds.secondary)
                    Slider(
                        value = fontSizeScale,
                        onValueChange = { viewModel.fontSizeScale.value = it },
                        valueRange = 0.8f..1.6f,
                        steps = 4,
                        modifier = Modifier.weight(1f).padding(horizontal = DsSpacing.Small),
                        colors = SliderDefaults.colors(
                            thumbColor = ds.accent,
                            activeTrackColor = ds.accent,
                            inactiveTrackColor = ds.border
                        )
                    )
                    Text("A", style = DsType.Title2.copy(fontWeight = FontWeight.Black), color = ds.accent)
                }
            }
        }

        // --- Sensory Speech Synthesis Settings Card ---
        val speechPitch by viewModel.speechPitch.collectAsState()
        val speechRate by viewModel.speechRate.collectAsState()

        Card(
            // DS PR 7: shared subtle elevation (4dp, black 14%). The Card's
            // own elevation stays at the default (0). Border stays 1dp.
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = DsElevation.Subtle,
                    clip = false,
                    shape = RoundedCornerShape(DsShapes.CardSmall),
                    ambientColor = DsElevation.SubtleShadow,
                    spotColor = DsElevation.SubtleShadow
                ),
            shape = RoundedCornerShape(DsShapes.CardSmall),
            colors = CardDefaults.cardColors(
                containerColor = ds.surfaceElevated
            ),
            border = BorderStroke(DsShapes.BorderWidth, ds.border)
        ) {
            Column(modifier = Modifier.padding(DsSpacing.Medium)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.lucide_volume_2),
                        contentDescription = "Auditory Pronunciation Settings",
                        tint = ds.accent,
                        modifier = Modifier.size(DsSizes.IconMedium)
                    )
                    Text(
                        text = "Speech Synthesis Auditory Controls",
                        style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                        color = ds.primary
                    )
                }

                Spacer(modifier = Modifier.height(DsSpacing.Small))

                // Pitch Setting Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Speech Pitch: ${"%.2f".format(speechPitch)}x",
                            style = DsType.BodySmall.copy(fontWeight = FontWeight.Bold),
                            color = ds.primary
                        )
                        Text(
                            text = "Adjust the tonal frequency of language voices",
                            style = DsType.Caption,
                            color = ds.secondary
                        )
                    }
                    IconButton(onClick = { viewModel.speechPitch.value = 1.0f }) {
                        Icon(
                            painter = painterResource(R.drawable.lucide_refresh_cw),
                            contentDescription = "Reset Pitch",
                            tint = ds.secondary,
                            modifier = Modifier.size(DsSizes.IconSmall)
                        )
                    }
                }
                Slider(
                    value = speechPitch,
                    onValueChange = { viewModel.speechPitch.value = it },
                    valueRange = 0.5f..1.8f,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = ds.accent,
                        activeTrackColor = ds.accent,
                        inactiveTrackColor = ds.border
                    )
                )

                HorizontalDivider(
                    color = ds.border,
                    thickness = DsShapes.BorderWidth,
                    modifier = Modifier.padding(vertical = DsSpacing.Small)
                )

                // Rate Setting Row
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Speech Speed/Rate: ${"%.2f".format(speechRate)}x",
                            style = DsType.BodySmall.copy(fontWeight = FontWeight.Bold),
                            color = ds.primary
                        )
                        Text(
                            text = "Modify speech rate - slower speed is perfect for beginners",
                            style = DsType.Caption,
                            color = ds.secondary
                        )
                    }
                    IconButton(onClick = { viewModel.speechRate.value = 1.0f }) {
                        Icon(
                            painter = painterResource(R.drawable.lucide_refresh_cw),
                            contentDescription = "Reset Rate",
                            tint = ds.secondary,
                            modifier = Modifier.size(DsSizes.IconSmall)
                        )
                    }
                }
                Slider(
                    value = speechRate,
                    onValueChange = { viewModel.speechRate.value = it },
                    valueRange = 0.5f..1.8f,
                    modifier = Modifier.fillMaxWidth(),
                    colors = SliderDefaults.colors(
                        thumbColor = ds.accent,
                        activeTrackColor = ds.accent,
                        inactiveTrackColor = ds.border
                    )
                )
            }
        }

        // 2. Translation Mode Switch
        Card(
            // DS PR 7: shared subtle elevation (4dp, black 14%). The Card's
            // own elevation stays at the default (0). Border stays 1dp.
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = DsElevation.Subtle,
                    clip = false,
                    shape = RoundedCornerShape(DsShapes.CardSmall),
                    ambientColor = DsElevation.SubtleShadow,
                    spotColor = DsElevation.SubtleShadow
                ),
            shape = RoundedCornerShape(DsShapes.CardSmall),
            colors = CardDefaults.cardColors(
                containerColor = ds.surfaceElevated
            ),
            border = BorderStroke(DsShapes.BorderWidth, ds.border)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(DsSpacing.Medium),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.lucide_languages),
                        contentDescription = "Translation Settings",
                        tint = ds.accent,
                        modifier = Modifier.size(DsSizes.IconMedium)
                    )
                    Column {
                        Text(
                            text = "Always Show Translations",
                            style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                            color = ds.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (showTranslationAlways) "Translations displayed inline immediately" else "Translations revealed only on interaction",
                            style = DsType.Footnote,
                            color = ds.secondary
                        )
                    }
                }
                Switch(
                    checked = showTranslationAlways,
                    onCheckedChange = { viewModel.showTranslationAlways.value = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ds.onAccent,
                        checkedTrackColor = ds.accent,
                        uncheckedThumbColor = ds.onAccent,
                        uncheckedTrackColor = ds.border
                    )
                )
            }
        }

        // 4. Force App Theme overrides (System / Dark / Light)
        Card(
            // DS PR 7: shared subtle elevation (4dp, black 14%). The Card's
            // own elevation stays at the default (0). Border stays 1dp.
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = DsElevation.Subtle,
                    clip = false,
                    shape = RoundedCornerShape(DsShapes.CardSmall),
                    ambientColor = DsElevation.SubtleShadow,
                    spotColor = DsElevation.SubtleShadow
                ),
            shape = RoundedCornerShape(DsShapes.CardSmall),
            colors = CardDefaults.cardColors(
                containerColor = ds.surfaceElevated
            ),
            border = BorderStroke(DsShapes.BorderWidth, ds.border)
        ) {
            Column(modifier = Modifier.padding(DsSpacing.Medium)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.lucide_palette),
                        contentDescription = "Visual Palette Settings",
                        tint = ds.accent,
                        modifier = Modifier.size(DsSizes.IconMedium)
                    )
                    Text(
                        text = "Application Theme Mode",
                        style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                        color = ds.primary
                    )
                }

                Spacer(modifier = Modifier.height(DsSpacing.Medium))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    listOf(
                        // DS PR 6 fix: painterResource, not vectorResource —
                        // vectorResource does not resolve in this project's
                        // Compose version, so the icon is a Painter.
                        Triple(null, painterResource(R.drawable.lucide_settings_2), "System"),
                        Triple(false, painterResource(R.drawable.lucide_sun), "Light"),
                        Triple(true, painterResource(R.drawable.lucide_moon), "Dark")
                    ).forEach { (mode, icon, text) ->
                        val isSelected = isDarkMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(DsShapes.Input))
                                .background(
                                    if (isSelected) ds.accent
                                    else ds.surface
                                )
                                .clickable { viewModel.isDarkMode.value = mode }
                                .padding(vertical = DsSpacing.Medium, horizontal = DsSpacing.XSmall),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(DsSpacing.XSmall)
                            ) {
                                Icon(
                                    painter = icon,
                                    contentDescription = text,
                                    tint = if (isSelected) ds.onAccent
                                    else ds.secondary
                                )
                                Text(
                                    text = text,
                                    style = DsType.Caption.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) ds.onAccent
                                    else ds.primary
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
            // DS PR 7: shared subtle elevation (4dp, black 14%). The Card's
            // own elevation stays at the default (0). Border stays 1dp.
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = DsElevation.Subtle,
                    clip = false,
                    shape = RoundedCornerShape(DsShapes.CardSmall),
                    ambientColor = DsElevation.SubtleShadow,
                    spotColor = DsElevation.SubtleShadow
                ),
            shape = RoundedCornerShape(DsShapes.CardSmall),
            colors = CardDefaults.cardColors(
                containerColor = ds.surfaceElevated
            ),
            border = BorderStroke(DsShapes.BorderWidth, ds.border)
        ) {
            Column(modifier = Modifier.padding(DsSpacing.Medium)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.lucide_palette),
                        contentDescription = "Visual Design Paradigm",
                        tint = ds.accent,
                        modifier = Modifier.size(DsSizes.IconMedium)
                    )
                    Text(
                        text = "Visual Theme Style",
                        style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                        color = ds.primary
                    )
                }

                Spacer(modifier = Modifier.height(DsSpacing.Small))
                Text(
                    text = "Switch between Cupertino's WWDC25 Liquid Glass design paradigm with moving wallpaper refraction, or the classic Natural earthy tones.",
                    style = DsType.Footnote,
                    color = ds.secondary
                )

                Spacer(modifier = Modifier.height(DsSpacing.Medium))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    listOf(
                        Pair("natural", "Natural Tones"),
                        Pair("glassy", "Liquid Glassy")
                    ).forEach { (themeCode, themeLabel) ->
                        val isSelected = appThemeStyle == themeCode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(DsShapes.Input))
                                .background(
                                    if (isSelected) ds.accent
                                    else ds.surface
                                )
                                .clickable { viewModel.appTheme.value = themeCode }
                                .padding(vertical = DsSpacing.Medium, horizontal = DsSpacing.XSmall),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(DsSpacing.XSmall)
                            ) {
                                Icon(
                                    painter = painterResource(if (themeCode == "glassy") R.drawable.lucide_layers else R.drawable.lucide_leaf),
                                    contentDescription = themeLabel,
                                    tint = if (isSelected) ds.onAccent
                                    else ds.secondary
                                )
                                Text(
                                    text = themeLabel,
                                    style = DsType.Caption.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) ds.onAccent
                                    else ds.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4.5. Onboarding Playback Control Panel
        Card(
            // DS PR 7: shared subtle elevation (4dp, black 14%). The Card's
            // own elevation stays at the default (0). Border stays 1dp.
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = DsElevation.Subtle,
                    clip = false,
                    shape = RoundedCornerShape(DsShapes.CardSmall),
                    ambientColor = DsElevation.SubtleShadow,
                    spotColor = DsElevation.SubtleShadow
                ),
            shape = RoundedCornerShape(DsShapes.CardSmall),
            colors = CardDefaults.cardColors(
                containerColor = ds.surfaceElevated
            ),
            border = BorderStroke(DsShapes.BorderWidth, ds.border)
        ) {
            Column(modifier = Modifier.padding(DsSpacing.Medium)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.lucide_external_link),
                        contentDescription = "Onboarding Replay Icon",
                        tint = ds.accent,
                        modifier = Modifier.size(DsSizes.IconMedium)
                    )
                    Text(
                        text = "Customize Experience",
                        style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                        color = ds.primary
                    )
                }

                Spacer(modifier = Modifier.height(DsSpacing.Small))

                Text(
                    text = "If you want to modify your avatar name, your mother tongue language translation index, or change target languages, you can re-run the onboarding configuration setup.",
                    style = DsType.Footnote,
                    color = ds.secondary
                )

                Spacer(modifier = Modifier.height(DsSpacing.Medium))

                Button(
                    onClick = {
                        viewModel.resetOnboarding()
                        Toast.makeText(context, "Redirecting to premium setup wizard...", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ds.accent, contentColor = ds.onAccent),
                    // DS PR 7: shared subtle elevation on this primary accent button.
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = DsElevation.Subtle,
                            clip = false,
                            shape = RoundedCornerShape(DsShapes.Input),
                            ambientColor = DsElevation.SubtleShadow,
                            spotColor = DsElevation.SubtleShadow
                        ),
                    shape = RoundedCornerShape(DsShapes.Input)
                ) {
                    Icon(painter = painterResource(R.drawable.lucide_party_popper), contentDescription = "Rerun")
                    Spacer(modifier = Modifier.width(DsSpacing.Small))
                    Text("Re-enact Premium Onboarding Setup", fontWeight = FontWeight.Bold)
                }
            }
        }

        // 5. Hard Reset Database Options (With safety latch!)
        Card(
            // DS PR 7: shared subtle elevation (4dp, black 14%). The Card's
            // own elevation stays at the default (0). Border stays 1dp.
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = DsElevation.Subtle,
                    clip = false,
                    shape = RoundedCornerShape(DsShapes.CardSmall),
                    ambientColor = DsElevation.SubtleShadow,
                    spotColor = DsElevation.SubtleShadow
                ),
            shape = RoundedCornerShape(DsShapes.CardSmall),
            colors = CardDefaults.cardColors(
                containerColor = ds.surfaceElevated
            ),
            border = BorderStroke(DsShapes.BorderWidth, ds.border)
        ) {
            Column(modifier = Modifier.padding(DsSpacing.Medium)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = "Reset Safety Warning",
                        tint = ds.error,
                        modifier = Modifier.size(DsSizes.IconMedium)
                    )
                    Text(
                        text = "Factory System Reset",
                        style = DsType.Title3.copy(fontWeight = FontWeight.Bold),
                        color = ds.error
                    )
                }

                Spacer(modifier = Modifier.height(DsSpacing.Small))

                Text(
                    text = "This will erase all custom added category groups, bilingual story feeds, current bookmarks, and saved cards, restoring the default classic bilingual fables.",
                    style = DsType.Footnote,
                    color = ds.error
                )

                Spacer(modifier = Modifier.height(DsSpacing.Medium))

                Button(
                    onClick = { showResetConfirmation = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ds.error, contentColor = ds.onError),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(DsShapes.Input)
                ) {
                    Icon(painter = painterResource(R.drawable.lucide_refresh_cw), contentDescription = "Reset system")
                    Spacer(modifier = Modifier.width(DsSpacing.Small))
                    Text("Revert to Classic Defaults", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    // Safety Latch Double Confirmation Dialog
    if (showResetConfirmation) {
        AlertDialog(
            shape = RoundedCornerShape(DsShapes.Sheet),
            containerColor = ds.surfaceElevated,
            tonalElevation = 0.dp,
            onDismissRequest = { showResetConfirmation = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(DsSpacing.Small)) {
                    Icon(painter = painterResource(R.drawable.lucide_trash), contentDescription = null, tint = ds.error)
                    Text("Confirm Hard Reset?", style = DsType.Title3.copy(fontWeight = FontWeight.Bold))
                }
            },
            text = { Text("Are you absolutely sure you want to reset everything? This action cannot be undone.", style = DsType.BodySmall) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.resetDatabase()
                        showResetConfirmation = false
                        Toast.makeText(context, "System loaded classic defaults successfully!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ds.error, contentColor = ds.onError)
                ) {
                    Text("Yes, Reset Everything")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetConfirmation = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = ds.secondary)
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
