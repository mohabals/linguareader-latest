package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.components.AppAppBar
import com.example.ui.components.AppButton
import com.example.ui.components.AppButtonVariant
import com.example.ui.components.AppCard
import com.example.ui.components.AppChip
import com.example.ui.components.AppListRow
import com.example.ui.components.AppSheet
import com.example.ui.components.AppTextField
import com.example.ui.components.AppTextFieldVariant
import com.example.ui.components.EmptyState
import com.example.ui.components.ErrorState
import com.example.ui.components.LoadingState
import com.example.ui.theme.DesignSystemTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.designTokens

/** Formats a theme colour as a hex string at runtime. */
private fun Color.toHexString(): String = "#%06X".format(0xFFFFFF and this.toArgb())

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ColorSwatch(name: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(
                    color = color,
                    shape = RoundedCornerShape(MaterialTheme.designTokens.radii.md),
                )
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(MaterialTheme.designTokens.radii.md),
                ),
        )
        Column {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = color.toHexString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SpacingBar(label: String, value: Dp) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .width(value)
                .height(16.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(MaterialTheme.designTokens.radii.sm),
                ),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun RadiusSwatch(label: String, radius: Dp) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 64.dp, height = 32.dp)
                .background(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(radius),
                ),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/**
 * Debug-only specimen screen: shows every design token and component of
 * the new design system. It applies [DesignSystemTheme] to its own
 * subtree only, so the rest of the app keeps its current look. Reachable
 * only from the debug-gated "Design system" row in Settings.
 */
@Composable
fun DesignSpecimenScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val isDarkTheme = LocalIsDarkTheme.current
    BackHandler { onBack() }
    DesignSystemTheme(darkTheme = isDarkTheme) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            AppAppBar(title = "Design System", onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // Colour
                SectionHeader("Colour")
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val scheme = MaterialTheme.colorScheme
                    ColorSwatch("primary", scheme.primary)
                    ColorSwatch("onPrimary", scheme.onPrimary)
                    ColorSwatch("primaryContainer", scheme.primaryContainer)
                    ColorSwatch("secondary", scheme.secondary)
                    ColorSwatch("secondaryContainer", scheme.secondaryContainer)
                    ColorSwatch("tertiary", scheme.tertiary)
                    ColorSwatch("background", scheme.background)
                    ColorSwatch("surface", scheme.surface)
                    ColorSwatch("surfaceVariant", scheme.surfaceVariant)
                    ColorSwatch("onSurface", scheme.onSurface)
                    ColorSwatch("onSurfaceVariant", scheme.onSurfaceVariant)
                    ColorSwatch("outline", scheme.outline)
                    ColorSwatch("error", scheme.error)
                    ColorSwatch("errorContainer", scheme.errorContainer)
                    ColorSwatch("amber (highlight)", MaterialTheme.designTokens.amber)
                }

                // Typography
                SectionHeader("Typography")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val type = MaterialTheme.typography
                    Text("Display Large", style = type.displayLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("Display Medium", style = type.displayMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("Display Small", style = type.displaySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("Headline Large", style = type.headlineLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("Headline Medium", style = type.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("Headline Small", style = type.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("Title Large", style = type.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("Title Medium", style = type.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("Title Small", style = type.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("Body Large", style = type.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("Body Medium", style = type.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("Body Small", style = type.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    Text("Label Large", style = type.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                    Text("Label Medium", style = type.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("Label Small", style = type.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }

                // Spacing
                SectionHeader("Spacing")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val spacing = MaterialTheme.designTokens.spacing
                    SpacingBar("xs 4.dp", spacing.xs)
                    SpacingBar("sm 8.dp", spacing.sm)
                    SpacingBar("md 12.dp", spacing.md)
                    SpacingBar("lg 16.dp", spacing.lg)
                    SpacingBar("xl 24.dp", spacing.xl)
                    SpacingBar("xxl 32.dp", spacing.xxl)
                    SpacingBar("xxxl 48.dp", spacing.xxxl)
                }

                // Radii
                SectionHeader("Radii")
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val radii = MaterialTheme.designTokens.radii
                    RadiusSwatch("8", radii.sm)
                    RadiusSwatch("12", radii.md)
                    RadiusSwatch("20", radii.lg)
                    RadiusSwatch("pill", radii.pill)
                }

                // Buttons
                SectionHeader("Buttons")
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppButton(
                        text = "Filled",
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                        variant = AppButtonVariant.Filled,
                    )
                    AppButton(
                        text = "Tonal",
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                        variant = AppButtonVariant.Tonal,
                    )
                    AppButton(
                        text = "Outlined",
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                        variant = AppButtonVariant.Outlined,
                    )
                    AppButton(
                        text = "Text",
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                        variant = AppButtonVariant.Text,
                    )
                    AppButton(
                        text = "Destructive",
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                        variant = AppButtonVariant.Destructive,
                    )
                }

                // Text fields
                SectionHeader("Text fields")
                var nameValue by remember { mutableStateOf("") }
                var emailValue by remember { mutableStateOf("") }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppTextField(
                        value = nameValue,
                        onValueChange = { nameValue = it },
                        label = "Name",
                        variant = AppTextFieldVariant.Outlined,
                        supportingText = "Your display name",
                    )
                    AppTextField(
                        value = emailValue,
                        onValueChange = { emailValue = it },
                        label = "Email",
                        variant = AppTextFieldVariant.Filled,
                        supportingText = "We never share your email",
                    )
                    AppTextField(
                        value = "not-an-email",
                        onValueChange = {},
                        label = "Email",
                        variant = AppTextFieldVariant.Outlined,
                        isError = true,
                        errorText = "Enter a valid email address",
                    )
                }

                // Cards
                SectionHeader("Cards")
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppCard(radius = 12.dp) {
                        Text(
                            text = "Card — 12.dp radius",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "A card with the medium corner radius.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    AppCard(radius = 20.dp) {
                        Text(
                            text = "Card — 20.dp radius",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "A card with the large corner radius.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // List rows
                SectionHeader("List rows")
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppListRow(
                        title = "Reading",
                        supportingText = "Side by side",
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Book,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        trailing = {
                            Text(
                                text = "12",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                    AppListRow(
                        title = "Saved",
                        supportingText = "Review later",
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Bookmark,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        trailing = {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                    )
                }

                // Chips
                SectionHeader("Chips")
                var selectedChip by remember { mutableStateOf(0) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppChip(
                        label = "All",
                        selected = selectedChip == 0,
                        onClick = { selectedChip = 0 },
                    )
                    AppChip(
                        label = "Articles",
                        selected = selectedChip == 1,
                        onClick = { selectedChip = 1 },
                    )
                    AppChip(
                        label = "Stories",
                        selected = selectedChip == 2,
                        onClick = { selectedChip = 2 },
                    )
                }

                // Sheet
                SectionHeader("Sheet")
                var showSheet by remember { mutableStateOf(false) }
                AppButton(
                    text = "Open sheet",
                    onClick = { showSheet = true },
                    variant = AppButtonVariant.Outlined,
                )
                if (showSheet) {
                    AppSheet(onDismissRequest = { showSheet = false }) {
                        Text(
                            text = "Sheet content",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "A bottom-sheet shell.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        AppButton(
                            text = "Close",
                            onClick = { showSheet = false },
                        )
                    }
                }

                // States
                SectionHeader("States")
                LoadingState()
                EmptyState(
                    title = "Nothing here yet",
                    message = "Stories you save will appear here.",
                    actionLabel = "Browse stories",
                    onAction = {},
                )
                ErrorState(
                    message = "Could not load the feed. Check your connection and try again.",
                    onRetry = {},
                )
            }
        }
    }
}
