package com.example.ui.lab

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.ReaderScreenType

/**
 * Lab (Milestone 1) bottom tab bar — clean, minimal, 5 items.
 *
 * Kept at the same size and position as the stock NavigationBar it replaces
 * (80dp row + system navigation inset) so the existing e2e tap coordinates
 * (NAVY=2155, x = 188/366/543/721/895) keep landing on the right tab.
 * Order is Explore, Home, Reading, Reviews, Settings — do not reorder.
 */
@Composable
fun LabTabBar(
    currentScreen: ReaderScreenType,
    onSelect: (ReaderScreenType) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = labColors()
    val haptics = rememberLabHaptics()
    val items: List<Triple<ReaderScreenType, String, ImageVector>> = listOf(
        Triple(ReaderScreenType.DISCOVER, "Explore", Icons.Default.Explore),
        Triple(ReaderScreenType.LIBRARY, "Home", Icons.Default.Home),
        Triple(ReaderScreenType.FEED, "Reading", Icons.Default.MenuBook),
        Triple(ReaderScreenType.SAVED, "Reviews", Icons.Default.Bookmark),
        Triple(ReaderScreenType.SETTINGS, "Settings", Icons.Default.Settings),
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.card)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = colors.separator, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (screen, label, icon) ->
                val selected = currentScreen == screen
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clickable {
                            haptics.tap()
                            onSelect(screen)
                        }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (selected) colors.systemBlue else colors.secondaryLabel,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                    Text(
                        text = label,
                        style = LabType.caption2,
                        color = if (selected) colors.systemBlue else colors.secondaryLabel,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
