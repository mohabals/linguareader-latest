package com.example.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ui.theme.DesignSystemTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.viewmodel.ReaderViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class LearningSheet { TARGET, NATIVE, INTERESTS }

// Settings is a plain Material 3 grouped list: section headers, list rows and
// dividers. No cards, no borders around every item, one rhythm for every row.
@Composable
fun SettingsScreen(
    viewModel: ReaderViewModel,
    onOpenDesignSystem: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    DesignSystemTheme(darkTheme = LocalIsDarkTheme.current) {
        SettingsScreenContent(
            viewModel = viewModel,
            onOpenDesignSystem = onOpenDesignSystem,
            modifier = modifier,
        )
    }
}

// --- Building blocks -------------------------------------------------------

@Composable
private fun SettingsSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 4.dp)
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 56.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    )
}

@Composable
private fun SettingsRow(
    title: String,
    icon: ImageVector,
    supporting: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    iconColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    rowTag: String? = null,
) {
    // A plain Row instead of a material ListItem. ListItem measures its
    // supporting content's minimum intrinsic height, and in a first measure
    // pass at zero width (an activity recreation while Settings is on screen)
    // the width it hands down is negative, which throws. The paddings below are
    // ListItem's own metrics, so the row looks the same as before.
    // ListItem picks its height from how many text lines it holds: 56dp for
    // one, 72dp for two, 88dp for three. Reproduce that, counting the lines the
    // supporting text actually took.
    var supportingLines by remember(supporting) { mutableIntStateOf(1) }
    val minHeight = when {
        supporting == null -> 56.dp
        supportingLines <= 1 -> 72.dp
        else -> 88.dp
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (rowTag != null) Modifier.testTag(rowTag) else Modifier)
            .heightIn(min = minHeight)
            .padding(horizontal = 16.dp, vertical = if (supporting != null) 12.dp else 8.dp),
        // ListItem top-aligns the text in a row tall enough for three lines and
        // centres it in a shorter one; matching that keeps the text where it was.
        verticalAlignment = if (supporting != null && supportingLines >= 2) Alignment.Top else Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = titleColor)
            if (supporting != null) {
                Text(
                    supporting,
                    style = MaterialTheme.typography.bodyMedium,
                    onTextLayout = { supportingLines = it.lineCount }
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(16.dp))
            trailing()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    supporting: String? = null,
) {
    SettingsRow(
        title = title,
        icon = icon,
        supporting = supporting,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        }
    )
}

@Composable
private fun SettingsSliderRow(
    title: String,
    supporting: String? = null,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onReset: (() -> Unit)? = null,
    leadingLabel: String? = null,
    trailingLabel: String? = null,
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                if (supporting != null) {
                    Text(
                        supporting,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onReset != null) {
                IconButton(onClick = onReset) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Reset",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leadingLabel != null) {
                Text(
                    leadingLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            )
            if (trailingLabel != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    trailingLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// --- Screen ----------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreenContent(
    viewModel: ReaderViewModel,
    onOpenDesignSystem: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val fontSizeScale by viewModel.fontSizeScale.collectAsStateWithLifecycle()
    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val showTranslationAlways by viewModel.showTranslationAlways.collectAsStateWithLifecycle()
    val feedImagesEnabled by viewModel.feedImagesEnabled.collectAsStateWithLifecycle()
    val translateArticleTitles by viewModel.translateArticleTitles.collectAsStateWithLifecycle()
    val speechPitch by viewModel.speechPitch.collectAsStateWithLifecycle()
    val speechRate by viewModel.speechRate.collectAsStateWithLifecycle()

    val currentUser by viewModel.currentUserFlow.collectAsStateWithLifecycle()
    val interests by viewModel.interests.collectAsStateWithLifecycle()
    val targetLang = currentUser?.targetLanguage ?: "Spanish"
    val nativeLang = currentUser?.nativeLanguage ?: "English"
    val interestsLabel = when {
        interests.isEmpty() -> "None yet"
        interests.size <= 3 -> interests.joinToString(", ")
        else -> interests.take(3).joinToString(", ") + " +${interests.size - 3} more"
    }

    var showResetConfirmation by remember { mutableStateOf(false) }
    var learningSheet by remember { mutableStateOf<LearningSheet?>(null) }
    var showPasswordSheet by remember { mutableStateOf(false) }
    var showDeleteSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Scroll state is rememberSaveable (Polish PR D) so the tab Crossfade
    // keeps the scroll position on tab switch.
    val settingsScrollState = rememberSaveable(saver = androidx.compose.foundation.ScrollState.Saver) {
        androidx.compose.foundation.ScrollState(0)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(settingsScrollState)
            .padding(bottom = 24.dp)
    ) {
        // ---------------------------------------------------------------- Account
        SettingsSectionHeader("Account")

        if (currentUser != null) {
            val user = currentUser!!
            val isGuest = user.email.contains("guest") || user.uid == "guest_user_uid" || user.uid.startsWith("simulated_")
            val isVerified = !isGuest && (user.isVerified || viewModel.authRepository.isEmailVerified())

            // Same reason as SettingsRow: no material ListItem here, so this
            // row never asks for an intrinsic size at a negative width. The
            // paddings are the three-line ListItem metrics it used before.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 88.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = "Profile",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        user.name.ifEmpty { "Language Learner" },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(user.email, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isVerified) Icons.Default.Verified else Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isGuest) "Guest mode, not synced" else if (isVerified) "Verified account" else "Email verification pending",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (!isVerified && !isGuest) {
                SettingsDivider()
                SettingsRow(
                    title = "Resend verification email",
                    icon = Icons.Default.Email,
                    supporting = "Send a fresh confirmation link to ${user.email}",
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

            SettingsDivider()
            SettingsRow(
                title = "Password",
                icon = Icons.Default.Key,
                supporting = "Change the password for this account",
                onClick = { showPasswordSheet = true },
                trailing = {
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )

            var isSyncingNow by remember { mutableStateOf(false) }
            SettingsDivider()
            SettingsRow(
                title = "Cloud sync",
                icon = Icons.Default.Refresh,
                supporting = "Uploads your profile and story list.",
                trailing = {
                    if (isSyncingNow) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp).testTag("sync_cloud_now_button"),
                            strokeWidth = 2.dp
                        )
                    } else {
                        TextButton(
                            onClick = {
                                isSyncingNow = true
                                scope.launch {
                                    viewModel.syncCloudUserData(user.uid)
                                    delay(1200)
                                    isSyncingNow = false
                                    Toast.makeText(context, "Uploaded your profile and story list. Saved words, sentences and reading history stay on this device.", Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.testTag("sync_cloud_now_button")
                        ) {
                            Text("Sync now")
                        }
                    }
                }
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Not signed in", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Sign in to keep your profile and story list in the cloud.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // --------------------------------------------------------- Backup & restore
        SettingsSectionHeader("Backup & restore")

        val backupStatusText by viewModel.backupStatus.collectAsStateWithLifecycle()
        val exportLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri -> if (uri != null) viewModel.exportBackup(uri) }
        val importLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri -> if (uri != null) viewModel.importBackup(uri) }

        SettingsRow(
            title = "Export my data to a file",
            icon = Icons.Default.Upload,
            supporting = "Library, saved words, history and settings, in one file.",
            onClick = { exportLauncher.launch("bilingual-reader-backup.json") },
            rowTag = "export_backup_button"
        )
        SettingsDivider()
        SettingsRow(
            title = "Import data from a file",
            icon = Icons.Default.Download,
            supporting = "Replaces what is on this phone. A bad file leaves your data untouched.",
            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
            rowTag = "import_backup_button"
        )
        if (BuildConfig.DEBUG) {
            SettingsDivider()
            SettingsRow(
                title = "Run backup self-test (debug)",
                icon = Icons.Default.Save,
                supporting = "Exports, re-imports and checks the data is intact.",
                onClick = { viewModel.runBackupSelfTest() },
                rowTag = "backup_self_test_button"
            )
        }
        backupStatusText?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("backup_status_text")
            )
        }

        // ---------------------------------------------------------------- Reading
        SettingsSectionHeader("Reading")

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Text size", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "Every article you read uses this size.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Un día, la tortuga desafió a la liebre...",
                        fontSize = (17 * fontSizeScale).sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    if (showTranslationAlways) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "One day, the tortoise challenged the hare...",
                            fontSize = (13 * fontSizeScale).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "A",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = fontSizeScale,
                    onValueChange = { viewModel.fontSizeScale.value = it },
                    valueRange = 0.8f..1.6f,
                    steps = 4,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                )
                Text(
                    "A",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // -------------------------------------------------- Translation & language
        SettingsSectionHeader("Translation & language")

        SettingsSwitchRow(
            title = "Always show translations",
            icon = Icons.Default.Translate,
            checked = showTranslationAlways,
            onCheckedChange = { viewModel.showTranslationAlways.value = it },
            supporting = if (showTranslationAlways) {
                "Translation sits under every sentence."
            } else {
                "Tap a card to reveal its translation."
            }
        )
        SettingsDivider()
        SettingsRow(
            title = "I want to learn",
            icon = Icons.Default.Translate,
            supporting = targetLang,
            onClick = { learningSheet = LearningSheet.TARGET },
            trailing = {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
        SettingsDivider()
        SettingsRow(
            title = "Translate into",
            icon = Icons.Default.Language,
            supporting = nativeLang,
            onClick = { learningSheet = LearningSheet.NATIVE },
            trailing = {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )
        SettingsDivider()
        SettingsRow(
            title = "Interests",
            icon = Icons.Default.Favorite,
            supporting = interestsLabel,
            onClick = { learningSheet = LearningSheet.INTERESTS },
            trailing = {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )

        // ------------------------------------------------------------ Explore feed
        SettingsSectionHeader("Explore feed")

        SettingsSwitchRow(
            title = "Load article images",
            icon = Icons.Default.Palette,
            checked = feedImagesEnabled,
            onCheckedChange = { viewModel.setFeedImagesEnabled(it) },
            supporting = if (feedImagesEnabled) {
                "Photos load with each article."
            } else {
                "Off uses less data."
            }
        )
        SettingsDivider()
        SettingsSwitchRow(
            title = "Translate article titles",
            icon = Icons.Default.Translate,
            checked = translateArticleTitles,
            onCheckedChange = { viewModel.setTranslateArticleTitles(it) },
            supporting = if (translateArticleTitles) {
                "A translated title appears under the original."
            } else {
                "Titles stay in the article's own language."
            }
        )

        // ------------------------------------------------------------- Appearance
        SettingsSectionHeader("Appearance")

        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text("Theme", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "System follows your phone. Light and Dark override it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            val themeOptions: List<Pair<Boolean?, String>> = listOf(
                null to "System",
                false to "Light",
                true to "Dark"
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                themeOptions.forEach { option ->
                    FilterChip(
                        selected = isDarkMode == option.first,
                        onClick = { viewModel.isDarkMode.value = option.first },
                        label = { Text(option.second) },
                        leadingIcon = if (isDarkMode == option.first) {
                            {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            null
                        }
                    )
                }
            }
        }

        // ------------------------------------------------------------------ Audio
        SettingsSectionHeader("Audio")

        SettingsSliderRow(
            title = "Speech pitch",
            supporting = "How high or low the reading voice sounds.",
            value = speechPitch,
            onValueChange = { viewModel.speechPitch.value = it },
            valueRange = 0.5f..1.8f,
            onReset = { viewModel.speechPitch.value = 1.0f },
            trailingLabel = "%.2fx".format(speechPitch)
        )
        SettingsDivider()
        SettingsSliderRow(
            title = "Speech speed",
            supporting = "Slower is easier to follow.",
            value = speechRate,
            onValueChange = { viewModel.speechRate.value = it },
            valueRange = 0.5f..1.8f,
            onReset = { viewModel.speechRate.value = 1.0f },
            trailingLabel = "%.2fx".format(speechRate)
        )

        // ------------------------------------------------------------------ Setup
        SettingsSectionHeader("Setup")

        SettingsRow(
            title = "Re-enact Premium Onboarding Setup",
            icon = Icons.Default.Celebration,
            supporting = "Runs the language and interest setup again.",
            onClick = {
                viewModel.resetOnboarding()
                Toast.makeText(context, "Redirecting to premium setup wizard...", Toast.LENGTH_SHORT).show()
            },
            trailing = {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        )

        // ------------------------------------------------------------ Danger zone
        Text(
            text = "Danger zone",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 4.dp)
        )

        SettingsRow(
            title = "Log Out Session",
            icon = Icons.Default.Logout,
            supporting = "Signs out on this phone. Your data stays.",
            onClick = {
                viewModel.simulateSignOut()
                Toast.makeText(context, "Logged out successfully.", Toast.LENGTH_SHORT).show()
            }
        )
        SettingsDivider()
        SettingsRow(
            title = "Delete Account permanently",
            icon = Icons.Default.Delete,
            supporting = "Removes the account and its cloud data.",
            onClick = { showDeleteSheet = true },
            titleColor = MaterialTheme.colorScheme.error,
            iconColor = MaterialTheme.colorScheme.error
        )
        SettingsDivider()
        SettingsRow(
            title = "Revert to Classic Defaults",
            icon = Icons.Default.Warning,
            supporting = "Erases your groups, bookmarks and saved cards, then restores the starter library.",
            onClick = { showResetConfirmation = true },
            titleColor = MaterialTheme.colorScheme.error,
            iconColor = MaterialTheme.colorScheme.error
        )

        // Debug-only design system preview and the build identity, last in the
        // list so they never compete with a real setting.
        if (BuildConfig.DEBUG) {
            SettingsSectionHeader("Developer")
            SettingsRow(
                title = "Design system",
                icon = Icons.Default.Palette,
                supporting = "Preview the design tokens and components (debug only)",
                onClick = { onOpenDesignSystem() },
                trailing = {
                    Icon(
                        Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            )
        }

        // Build identity (roadmap 0.6): which build this is. versionName is
        // the commit the build came from, versionCode grows with every build,
        // so two APKs can be told apart on the device.
        Text(
            text = "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("build_version_text")
                .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)
        )
    }

    // ------------------------------------------------------------- Sheets

    if (showPasswordSheet) {
        var currentPassInput by remember { mutableStateOf("") }
        var newPassInput by remember { mutableStateOf("") }
        var confirmNewPassInput by remember { mutableStateOf("") }
        var isPasswordLoading by remember { mutableStateOf(false) }
        var passwordFeedbackMsg by remember { mutableStateOf<String?>(null) }
        var isFeedbackError by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { showPasswordSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Change password",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Used for signing in with your email address.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = currentPassInput,
                    onValueChange = { currentPassInput = it },
                    label = { Text("Current password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPassInput,
                    onValueChange = { newPassInput = it },
                    label = { Text("New password (min 8 characters)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (newPassInput.isNotEmpty()) {
                    val len = newPassInput.length
                    val strengthLabel = if (len < 8) "Too short" else if (newPassInput.any { it.isDigit() } && newPassInput.any { it.isUpperCase() }) "Strong" else "Medium"
                    Text(
                        "Strength: $strengthLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (len < 8) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = confirmNewPassInput,
                    onValueChange = { confirmNewPassInput = it },
                    label = { Text("Confirm new password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                passwordFeedbackMsg?.let { feedback ->
                    Text(
                        text = feedback,
                        color = if (isFeedbackError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodySmall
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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isPasswordLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Update password")
                    }
                }
            }
        }
    }

    if (showDeleteSheet) {
        var deleteConfirmText by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showDeleteSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(
                        "Permanently delete account?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    "This cannot be undone. Your local and cloud history, streak, XP and settings are destroyed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = deleteConfirmText,
                    onValueChange = { deleteConfirmText = it },
                    label = { Text("Type DELETE to confirm") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { showDeleteSheet = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    ) {
                        Text("Dismiss")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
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
                                showDeleteSheet = false
                            } else {
                                Toast.makeText(context, "Incorrect confirmation token.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        enabled = deleteConfirmText.trim() == "DELETE",
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("I Confirm Deletion", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showResetConfirmation) {
        ModalBottomSheet(
            onDismissRequest = { showResetConfirmation = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Text(
                        "Confirm Hard Reset?",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Text(
                    "Are you absolutely sure you want to reset everything? This action cannot be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { showResetConfirmation = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant)
                    ) {
                        Text("Cancel")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            viewModel.resetDatabase()
                            showResetConfirmation = false
                            Toast.makeText(context, "System loaded classic defaults successfully!", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text("Yes, Reset Everything")
                    }
                }
            }
        }
    }

    if (learningSheet == LearningSheet.TARGET) {
        ModalBottomSheet(
            onDismissRequest = { learningSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("I want to learn", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                ONBOARDING_LANGUAGES.filter { it.name != nativeLang }.forEach { language ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                viewModel.updateLearningPreferences(
                                    nativeLang = nativeLang,
                                    targetLang = language.name,
                                    interests = interests
                                )
                                learningSheet = null
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(text = language.flag, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = language.name,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        if (language.name == targetLang) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (learningSheet == LearningSheet.NATIVE) {
        ModalBottomSheet(
            onDismissRequest = { learningSheet = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                Modifier
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Translate into", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(8.dp))
                ONBOARDING_LANGUAGES.filter { it.name != targetLang }.forEach { language ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                viewModel.updateLearningPreferences(
                                    nativeLang = language.name,
                                    targetLang = targetLang,
                                    interests = interests
                                )
                                learningSheet = null
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(text = language.flag, style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = language.name,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        if (language.name == nativeLang) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (learningSheet == LearningSheet.INTERESTS) {
        InterestsSheet(
            currentInterests = interests,
            onSave = { selected ->
                viewModel.updateLearningPreferences(
                    nativeLang = nativeLang,
                    targetLang = targetLang,
                    interests = selected
                )
                learningSheet = null
            },
            onDismiss = { learningSheet = null }
        )
    }
}
