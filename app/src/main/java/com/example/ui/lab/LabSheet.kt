package com.example.ui.lab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * Lab (Milestone 1) bottom sheet — stock ModalBottomSheet with a visible
 * drag handle (36x5dp rounded bar) and the lab card surface. Always opens
 * fully expanded (skipPartiallyExpanded) so content is never cut off.
 * No glass, no blur — opaque surface only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = labColors()
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = colors.card,
        contentColor = colors.label,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = LabSpacing.s8)
                    .size(width = 36.dp, height = 5.dp)
                    .clip(RoundedCornerShape(LabRadius.s8))
                    .background(colors.tertiaryLabel)
            )
        },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(
                    horizontal = LabSpacing.s16,
                    vertical = LabSpacing.s8
                )
        ) {
            content()
        }
    }
}
