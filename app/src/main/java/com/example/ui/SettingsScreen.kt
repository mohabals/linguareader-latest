package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ui.lab.*
import com.example.ui.lab.LabRadius
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class LearningSheet { TARGET, NATIVE, INTERESTS }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: ReaderViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = labColors()
    val haptics = rememberLabHaptics()
    val fontSizeScale by viewModel.fontSizeScale.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val showTranslationAlways by viewModel.showTranslationAlways.collectAsStateWithLifecycle()

    val currentUser by viewModel.currentUserFlow.collectAsStateWithLifecycle()
    val interests by viewModel.interests.collectAsStateWithLifecycle()
    val targetLang = currentUser?.targetLanguage ?: "Spanish"
    val nativeLang = currentUser?.nativeLanguage ?: "English"
    val interestsLabel = when {
        interests.isEmpty() -> "None yet"
        interests.size <= 3 -> interests.joinToString(", ")
        else -> interests.take(3).joinToString(", ") + " +${interests.size - 3} more"
    }
    val isFallback by viewModel.isFirebaseFallback.collectAsStateWithLifecycle()
    // Lab: the lab runs fully on local/demo data — cloud sync, sign-out and
    // account deletion are not available in the lab build (see Account
    // section below). Main is unaffected.
    val isLabBuild = BuildConfig.IS_LAB_BUILD

    val speechPitch by viewModel.speechPitch.collectAsStateWithLifecycle()
    val speechRate by viewModel.speechRate.collectAsStateWithLifecycle()

    var showResetConfirmation by remember { mutableStateOf(false) }
    var learningSheet by remember { mutableStateOf<LearningSheet?>(null) }
    val scope = rememberCoroutineScope()

    // Scroll state is rememberSaveable (Polish PR D) so the tab Crossfade
    // keeps the scroll position on tab switch.
    val settingsScrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.label,
        unfocusedTextColor = colors.label,
        focusedBorderColor = colors.systemBlue,
        unfocusedBorderColor = colors.separator,
        focusedLabelColor = colors.systemBlue,
        unfocusedLabelColor = colors.secondaryLabel,
        cursorColor = colors.systemBlue,
        focusedPlaceholderColor = colors.tertiaryLabel,
        unfocusedPlaceholderColor = colors.tertiaryLabel
    )

    LabScaffold(
        title = "Settings",
        modifier = modifier,
        scrollState = settingsScrollState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(settingsScrollState)
        ) {
            LabLargeTitle("Settings")

            // --- Account: profile, security, sync, logout, delete ---
            LabSection(header = "Account") {
                // Lab: the lab keeps everything on this device. Cloud sync,
                // sign-out and account deletion are not available in the lab.
                if (isLabBuild) {
                    Text(
                        text = "Lab build — everything stays on this device. Cloud sync, sign-out and account deletion are not available in the lab.",
                        style = LabType.footnote,
                        color = colors.secondaryLabel,
                        modifier = Modifier.padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8)
                    )
                }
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
                    var isSyncingNow by remember { mutableStateOf(false) }

                    val isGuest = user.email.contains("guest") || user.uid == "guest_user_uid" || user.uid.startsWith("simulated_")
                    val isVerified = !isGuest && (user.isVerified || viewModel.authRepository.isEmailVerified())

                    // Profile identity
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LabSpacing.s12),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s12)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(colors.fill),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Profile",
                                tint = colors.systemBlue,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = user.name.ifEmpty { "Language Learner" },
                                style = LabType.headline,
                                color = colors.label
                            )
                            Text(
                                text = user.email,
                                style = LabType.subheadline,
                                color = colors.secondaryLabel
                            )
                            Spacer(modifier = Modifier.height(LabSpacing.s4))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(LabSpacing.s4)
                            ) {
                                Icon(
                                    imageVector = if (isVerified) Icons.Default.Verified else Icons.Default.Shield,
                                    contentDescription = "Verification Badge",
                                    tint = if (isGuest) colors.secondaryLabel else if (isVerified) colors.systemGreen else colors.systemOrange,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isGuest) "Guest Mode (not synced)" else if (isVerified) "Verified Account" else "Email Verification Pending",
                                    style = LabType.footnote.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isGuest) colors.secondaryLabel else if (isVerified) colors.systemGreen else colors.systemOrange
                                )
                            }
                        }
                    }

                    // Cooldown verification resend option if unverified
                    if (!isVerified && !isGuest) {
                        LabRow(
                            title = "Resend Verification Email",
                            icon = Icons.Default.Email,
                            iconBackground = colors.systemBlue,
                            onClick = {
                                viewModel.sendEmailVerification { res ->
                                    if (res.isSuccess) {
                                        Toast.makeText(context, "A fresh verification link was sent to ${user.email}!", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(context, "Failed: ${res.exceptionOrNull()?.localizedMessage}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }

                    // Togglable Change Password Panel
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable {
                                haptics.tap()
                                showPasswordPanel = !showPasswordPanel
                            }
                            .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(LabRadius.s8))
                                .background(colors.systemBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = "Password Update",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(LabSpacing.s12))
                        Text(
                            text = "Security & Password",
                            style = LabType.body,
                            color = colors.label,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showPasswordPanel) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = "Expand",
                            tint = colors.tertiaryLabel,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    AnimatedVisibility(
                        visible = showPasswordPanel,
                        enter = expandVertically(animationSpec = LabSpring.content<IntSize>()) + fadeIn(animationSpec = LabSpring.content<Float>()),
                        exit = shrinkVertically(animationSpec = LabSpring.content<IntSize>()) + fadeOut(animationSpec = LabSpring.content<Float>())
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8),
                            verticalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                        ) {
                            OutlinedTextField(
                                value = currentPassInput,
                                onValueChange = { currentPassInput = it },
                                label = { Text("Current Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(LabRadius.s12),
                                colors = textFieldColors
                            )
                            OutlinedTextField(
                                value = newPassInput,
                                onValueChange = { newPassInput = it },
                                label = { Text("New Password (Min 8 chars)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(LabRadius.s12),
                                colors = textFieldColors
                            )

                            // Simple Strength Meter
                            if (newPassInput.isNotEmpty()) {
                                val len = newPassInput.length
                                val strengthLabel = if (len < 8) "Too short" else if (newPassInput.any { it.isDigit() } && newPassInput.any { it.isUpperCase() }) "Strong" else "Medium"
                                val strengthColor = if (len < 8) colors.systemRed else if (strengthLabel == "Strong") colors.systemGreen else colors.systemOrange
                                Text("Strength: $strengthLabel", style = LabType.subheadline, color = strengthColor)
                            }

                            OutlinedTextField(
                                value = confirmNewPassInput,
                                onValueChange = { confirmNewPassInput = it },
                                label = { Text("Confirm New Password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(LabRadius.s12),
                                colors = textFieldColors
                            )

                            passwordFeedbackMsg?.let { feedback ->
                                Text(
                                    text = feedback,
                                    color = if (isFeedbackError) colors.systemRed else colors.systemGreen,
                                    style = LabType.subheadline,
                                    modifier = Modifier.padding(top = LabSpacing.s4)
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
                                shape = RoundedCornerShape(LabRadius.s12),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.systemBlue,
                                    contentColor = Color.White
                                )
                            ) {
                                if (isPasswordLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color.White)
                                } else {
                                    Text("Commit New Password", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    HorizontalDivider(
                        color = colors.separator,
                        thickness = 1.dp,
                        modifier = Modifier.padding(start = LabSpacing.s16)
                    )

                    // Immediate Cloud Sync Action
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .testTag("sync_cloud_now_button")
                                .clickable(enabled = !isSyncingNow && !isLabBuild) {
                                    haptics.tap()
                                    isSyncingNow = true
                                    scope.launch {
                                        viewModel.syncCloudUserData(user.uid)
                                        delay(1200)
                                        isSyncingNow = false
                                        Toast.makeText(context, "Cloud sync complete! Your progress and library are up to date.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                                .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s8)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(LabRadius.s8))
                                    .background(if (isLabBuild) colors.secondaryLabel else colors.systemBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Sync Now",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(LabSpacing.s12))
                            if (isSyncingNow) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = colors.systemBlue)
                                Spacer(modifier = Modifier.width(LabSpacing.s8))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isSyncingNow) "Syncing..." else "Sync Cloud Library & Progress",
                                    style = LabType.body,
                                    color = if (isLabBuild) colors.secondaryLabel else colors.label
                                )
                                if (isLabBuild) {
                                    Text(
                                        text = "Not available in the lab",
                                        style = LabType.subheadline,
                                        color = colors.secondaryLabel
                                    )
                                }
                            }
                        }
                        HorizontalDivider(
                            color = colors.separator,
                            thickness = 1.dp,
                            modifier = Modifier.padding(start = 56.dp)
                        )
                    }

                    // Standard Logout Action
                    LabRow(
                        title = "Log Out Session",
                        subtitle = if (isLabBuild) "Not available in the lab" else null,
                        icon = Icons.Default.Logout,
                        iconBackground = colors.systemRed,
                        destructive = true,
                        enabled = !isLabBuild,
                        onClick = if (isLabBuild) null else ({
                            viewModel.simulateSignOut()
                            Toast.makeText(context, "Logged out successfully.", Toast.LENGTH_SHORT).show()
                        })
                    )

                    // Danger Zone Delete Account Option
                    LabRow(
                        title = "Delete Account permanently",
                        subtitle = if (isLabBuild) "Not available in the lab" else null,
                        icon = Icons.Default.Delete,
                        iconBackground = colors.systemRed,
                        destructive = true,
                        divider = false,
                        enabled = !isLabBuild,
                        onClick = if (isLabBuild) null else ({ showDeleteDialog = true })
                    )

                    // Delete Confirm Sheet
                    if (showDeleteDialog) {
                        LabSheet(onDismissRequest = { showDeleteDialog = false; deleteConfirmText = "" }) {
                            Text("Permanently Delete Account?", style = LabType.title2, color = colors.label)
                            Spacer(modifier = Modifier.height(LabSpacing.s8))
                            Text(
                                text = "Warning: This action is irreversible. All your local and synchronised Firestore history, streak tallies, XP points, and settings profiles will be permanently destroyed.\n\nPlease type \"DELETE\" in the field below to confirm your decision:",
                                style = LabType.body,
                                color = colors.label
                            )
                            Spacer(modifier = Modifier.height(LabSpacing.s16))
                            OutlinedTextField(
                                value = deleteConfirmText,
                                onValueChange = { deleteConfirmText = it },
                                placeholder = { Text("DELETE") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(LabRadius.s12),
                                colors = textFieldColors
                            )
                            Spacer(modifier = Modifier.height(LabSpacing.s16))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                TextButton(
                                    onClick = { showDeleteDialog = false; deleteConfirmText = "" },
                                    colors = ButtonDefaults.textButtonColors(contentColor = colors.secondaryLabel)
                                ) {
                                    Text("Dismiss")
                                }
                                Spacer(modifier = Modifier.width(LabSpacing.s8))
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
                                    colors = ButtonDefaults.textButtonColors(contentColor = colors.systemRed)
                                ) {
                                    Text("I Confirm Deletion", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } ?: run {
                    // Lab: the section note above ("Lab build — everything
                    // stays on this device...") is the single lab note for
                    // this section, so the signed-out prompt stays
                    // main-only and does not repeat it.
                    if (!isLabBuild) {
                        Text(
                            text = "Sign in to compile, manage, and synchronize your progress automatically with Firebase.",
                            style = LabType.subheadline,
                            color = colors.secondaryLabel,
                            modifier = Modifier.padding(LabSpacing.s16)
                        )
                    }
                }
            }

            // --- Learning: target language, native language, interests ---
            LabSection(header = "Learning") {
                LabRow(
                    title = "I want to learn",
                    value = targetLang,
                    icon = Icons.Default.Translate,
                    iconBackground = colors.systemBlue,
                    showChevron = true,
                    onClick = { learningSheet = LearningSheet.TARGET }
                )
                LabRow(
                    title = "Translate into",
                    value = nativeLang,
                    icon = Icons.Default.Language,
                    iconBackground = colors.systemGreen,
                    showChevron = true,
                    onClick = { learningSheet = LearningSheet.NATIVE }
                )
                LabRow(
                    title = "Interests",
                    value = interestsLabel,
                    icon = Icons.Default.Favorite,
                    iconBackground = colors.systemOrange,
                    showChevron = true,
                    divider = false,
                    onClick = { learningSheet = LearningSheet.INTERESTS }
                )
            }

            // --- Appearance: theme, text size, translation, speech ---
            LabSection(header = "Appearance") {
                // App theme picker — options must stay labelled exactly
                // "System" / "Light" / "Dark" (E2E tour taps the exact text).
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s12)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                    ) {
                        listOf(
                            Triple(null, Icons.Default.Settings, "System"),
                            Triple(false, Icons.Default.LightMode, "Light"),
                            Triple(true, Icons.Default.DarkMode, "Dark")
                        ).forEach { (mode, icon, text) ->
                            val isSelected = isDarkMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(LabRadius.s12))
                                    .background(if (isSelected) colors.systemBlue else colors.fill)
                                    .clickable {
                                        haptics.select()
                                        viewModel.isDarkMode.value = mode
                                    }
                                    .padding(vertical = LabSpacing.s16, horizontal = LabSpacing.s4),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(LabSpacing.s4)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = text,
                                        tint = if (isSelected) Color.White else colors.secondaryLabel
                                    )
                                    Text(
                                        text = text,
                                        style = LabType.subheadline.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) Color.White else colors.label
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = colors.separator,
                    thickness = 1.dp,
                    modifier = Modifier.padding(start = LabSpacing.s16)
                )

                // Reader text size (with preview)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s12),
                    verticalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                ) {
                    Text(
                        text = "Reader Text Size",
                        style = LabType.headline,
                        color = colors.label
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(LabRadius.s16))
                            .background(colors.fill)
                            .padding(LabSpacing.s16),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Un día, la tortuga desafió a la liebre...",
                                fontSize = (18 * fontSizeScale).sp,
                                fontWeight = FontWeight.Bold,
                                color = colors.label,
                                textAlign = TextAlign.Center
                            )
                            if (showTranslationAlways) {
                                Spacer(modifier = Modifier.height(LabSpacing.s8))
                                Text(
                                    text = "One day, the tortoise challenged the hare...",
                                    fontSize = (14 * fontSizeScale).sp,
                                    color = colors.secondaryLabel,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("A", style = LabType.subheadline.copy(fontWeight = FontWeight.Bold), color = colors.secondaryLabel)
                        Slider(
                            value = fontSizeScale,
                            onValueChange = { viewModel.fontSizeScale.value = it },
                            valueRange = 0.8f..1.6f,
                            steps = 4,
                            modifier = Modifier.weight(1f).padding(horizontal = LabSpacing.s8),
                            colors = SliderDefaults.colors(
                                thumbColor = colors.systemBlue,
                                activeTrackColor = colors.systemBlue,
                                inactiveTrackColor = colors.fill
                            )
                        )
                        Text("A", style = LabType.title1.copy(fontWeight = FontWeight.Black), color = colors.systemBlue)
                    }
                }

                HorizontalDivider(
                    color = colors.separator,
                    thickness = 1.dp,
                    modifier = Modifier.padding(start = LabSpacing.s16)
                )

                // Always show translations
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s12),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Always Show Translations",
                            style = LabType.headline,
                            color = colors.label
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (showTranslationAlways) "Translations displayed inline immediately" else "Translations revealed only on interaction",
                            style = LabType.subheadline,
                            color = colors.secondaryLabel
                        )
                    }
                    Switch(
                        checked = showTranslationAlways,
                        onCheckedChange = {
                            haptics.select()
                            viewModel.showTranslationAlways.value = it
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.systemBlue,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = colors.fill
                        )
                    )
                }

                HorizontalDivider(
                    color = colors.separator,
                    thickness = 1.dp,
                    modifier = Modifier.padding(start = LabSpacing.s16)
                )

                // Speech pitch
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s12)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Speech Pitch: ${"%.2f".format(speechPitch)}x",
                                style = LabType.headline,
                                color = colors.label
                            )
                            Text(
                                text = "Adjust the tonal frequency of language voices",
                                style = LabType.subheadline,
                                color = colors.secondaryLabel
                            )
                        }
                        IconButton(onClick = { viewModel.speechPitch.value = 1.0f }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset Pitch",
                                tint = colors.secondaryLabel,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Slider(
                        value = speechPitch,
                        onValueChange = { viewModel.speechPitch.value = it },
                        valueRange = 0.5f..1.8f,
                        modifier = Modifier.fillMaxWidth(),
                        colors = SliderDefaults.colors(
                            thumbColor = colors.systemBlue,
                            activeTrackColor = colors.systemBlue,
                            inactiveTrackColor = colors.fill
                        )
                    )
                }

                HorizontalDivider(
                    color = colors.separator,
                    thickness = 1.dp,
                    modifier = Modifier.padding(start = LabSpacing.s16)
                )

                // Speech rate
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = LabSpacing.s16, vertical = LabSpacing.s12)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Speech Speed/Rate: ${"%.2f".format(speechRate)}x",
                                style = LabType.headline,
                                color = colors.label
                            )
                            Text(
                                text = "Modify speech rate - slower speed is perfect for beginners",
                                style = LabType.subheadline,
                                color = colors.secondaryLabel
                            )
                        }
                        IconButton(onClick = { viewModel.speechRate.value = 1.0f }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Reset Rate",
                                tint = colors.secondaryLabel,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Slider(
                        value = speechRate,
                        onValueChange = { viewModel.speechRate.value = it },
                        valueRange = 0.5f..1.8f,
                        modifier = Modifier.fillMaxWidth(),
                        colors = SliderDefaults.colors(
                            thumbColor = colors.systemBlue,
                            activeTrackColor = colors.systemBlue,
                            inactiveTrackColor = colors.fill
                        )
                    )
                }
            }

            // --- About: re-run onboarding ---
            LabSection(
                header = "About",
                footer = "Change your learning languages and interests in the Learning section above. To modify your avatar name, re-run the onboarding configuration setup."
            ) {
                LabRow(
                    title = "Re-enact Premium Onboarding Setup",
                    icon = Icons.Default.Celebration,
                    iconBackground = colors.systemBlue,
                    showChevron = true,
                    divider = false,
                    onClick = {
                        viewModel.resetOnboarding()
                        Toast.makeText(context, "Redirecting to premium setup wizard...", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            // --- Factory reset ---
            LabSection(
                header = "Factory Reset",
                footer = "This will erase all custom added category groups, bilingual story feeds, current bookmarks, and saved cards, restoring the default classic bilingual fables."
            ) {
                LabRow(
                    title = "Revert to Classic Defaults",
                    icon = Icons.Default.Refresh,
                    iconBackground = colors.systemRed,
                    destructive = true,
                    divider = false,
                    onClick = { showResetConfirmation = true }
                )
            }

            Spacer(modifier = Modifier.height(LabSpacing.s40))
        }
    }

    // Learning language selection sheets
    if (learningSheet == LearningSheet.TARGET) {
        LabSheet(onDismissRequest = { learningSheet = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("I want to learn", style = LabType.title2, color = colors.label)
                Spacer(modifier = Modifier.height(LabSpacing.s8))
                ONBOARDING_LANGUAGES.filter { it.name != nativeLang }.forEach { language ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                haptics.select()
                                viewModel.updateLearningPreferences(
                                    nativeLang = nativeLang,
                                    targetLang = language.name,
                                    interests = interests
                                )
                                learningSheet = null
                            }
                            .padding(vertical = LabSpacing.s4),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LabSpacing.s12)
                    ) {
                        Text(
                            text = language.flag,
                            style = LabType.title2
                        )
                        Text(
                            text = language.name,
                            style = LabType.body,
                            color = colors.label,
                            modifier = Modifier.weight(1f)
                        )
                        if (language.name == targetLang) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = colors.systemBlue
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(LabSpacing.s16))
            }
        }
    }

    if (learningSheet == LearningSheet.NATIVE) {
        LabSheet(onDismissRequest = { learningSheet = null }) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Translate into", style = LabType.title2, color = colors.label)
                Spacer(modifier = Modifier.height(LabSpacing.s8))
                ONBOARDING_LANGUAGES.filter { it.name != targetLang }.forEach { language ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                haptics.select()
                                viewModel.updateLearningPreferences(
                                    nativeLang = language.name,
                                    targetLang = targetLang,
                                    interests = interests
                                )
                                learningSheet = null
                            }
                            .padding(vertical = LabSpacing.s4),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(LabSpacing.s12)
                    ) {
                        Text(
                            text = language.flag,
                            style = LabType.title2
                        )
                        Text(
                            text = language.name,
                            style = LabType.body,
                            color = colors.label,
                            modifier = Modifier.weight(1f)
                        )
                        if (language.name == nativeLang) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = colors.systemBlue
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(LabSpacing.s16))
            }
        }
    }

    if (learningSheet == LearningSheet.INTERESTS) {
        LabSheet(onDismissRequest = { learningSheet = null }) {
            var selectedInterests by remember { mutableStateOf(interests.toSet()) }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Interests", style = LabType.title2, color = colors.label)
                Spacer(modifier = Modifier.height(LabSpacing.s8))
                Text(
                    text = "Pick the topics your feed shows articles about.",
                    style = LabType.subheadline,
                    color = colors.secondaryLabel
                )
                Spacer(modifier = Modifier.height(LabSpacing.s16))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8),
                    verticalArrangement = Arrangement.spacedBy(LabSpacing.s8)
                ) {
                    ALL_INTERESTS.forEach { interest ->
                        FilterChip(
                            selected = interest in selectedInterests,
                            onClick = {
                                haptics.tap()
                                selectedInterests = if (interest in selectedInterests) {
                                    selectedInterests - interest
                                } else {
                                    selectedInterests + interest
                                }
                            },
                            label = { Text(interest) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colors.systemBlue,
                                selectedLabelColor = Color.White,
                                containerColor = colors.fill,
                                labelColor = colors.label
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(LabSpacing.s16))
                Button(
                    onClick = {
                        haptics.confirm()
                        viewModel.updateLearningPreferences(
                            nativeLang = nativeLang,
                            targetLang = targetLang,
                            interests = selectedInterests.toList()
                        )
                        learningSheet = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(LabRadius.s12),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.systemBlue,
                        contentColor = Color.White
                    )
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(LabSpacing.s8))
            }
        }
    }

    // Safety Latch Double Confirmation Sheet
    if (showResetConfirmation) {
        LabSheet(onDismissRequest = { showResetConfirmation = false }) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LabSpacing.s8)) {
                Icon(imageVector = Icons.Default.Delete, contentDescription = null, tint = colors.systemRed)
                Text("Confirm Hard Reset?", style = LabType.title2, color = colors.label)
            }
            Spacer(modifier = Modifier.height(LabSpacing.s8))
            Text("Are you absolutely sure you want to reset everything? This action cannot be undone.", style = LabType.body, color = colors.label)
            Spacer(modifier = Modifier.height(LabSpacing.s16))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { showResetConfirmation = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.secondaryLabel)
                ) {
                    Text("Cancel")
                }
                Spacer(modifier = Modifier.width(LabSpacing.s8))
                Button(
                    onClick = {
                        haptics.confirm()
                        viewModel.resetDatabase()
                        showResetConfirmation = false
                        Toast.makeText(context, "System loaded classic defaults successfully!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colors.systemRed, contentColor = Color.White)
                ) {
                    Text("Yes, Reset Everything")
                }
            }
        }
    }
}
