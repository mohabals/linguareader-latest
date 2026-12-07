package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.DesignSystemTheme
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.designTokens

/**
 * Shared interests picker (DS PR 15): the same stock Material 3 sheet
 * Settings used to render inline, now reused by Settings and by the
 * "Pick your interests" prompt on the For you feed. ALL_INTERESTS is
 * the list from PremiumOnboardingScreen (same package).
 *
 * On the design system since DS PR 17: the sheet wraps its content in the
 * same per-screen DesignSystemTheme the other converted screens use, so the
 * chips, the title and the Save button take the design colours and type
 * without restyling anything outside this sheet.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InterestsSheet(
    currentInterests: List<String>,
    onSave: (List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    DesignSystemTheme(darkTheme = LocalIsDarkTheme.current) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            val spacing = MaterialTheme.designTokens.spacing
            val radii = MaterialTheme.designTokens.radii
            var selectedInterests by remember { mutableStateOf(currentInterests.toSet()) }
            Column(
                Modifier
                    .padding(spacing.xl)
                    .verticalScroll(rememberScrollState())
            ) {
                Text("Interests", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Spacer(modifier = Modifier.height(spacing.sm))
                Text(
                    text = "Pick the topics your feed shows articles about.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(spacing.lg))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm)
                ) {
                    ALL_INTERESTS.forEach { interest ->
                        FilterChip(
                            selected = interest in selectedInterests,
                            onClick = {
                                selectedInterests = if (interest in selectedInterests) {
                                    selectedInterests - interest
                                } else {
                                    selectedInterests + interest
                                }
                            },
                            label = { Text(interest) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(spacing.lg))
                Button(
                    onClick = { onSave(selectedInterests.toList()) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(radii.md),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
