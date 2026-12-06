package com.example.ui.lab

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Lab (Milestone 1) Apple-style palette.
 *
 * Light: grouped background #F2F2F7, white cards, black label.
 * Dark: black background, #1C1C1E cards, white label.
 * Accents are the Apple system colors. No glass, no blur — opaque surfaces only.
 */
data class LabColors(
    val background: Color,
    val card: Color,
    val label: Color,
    val secondaryLabel: Color,
    val tertiaryLabel: Color,
    val separator: Color,
    val fill: Color,
    val systemBlue: Color,
    val systemGreen: Color,
    val systemRed: Color,
    val systemOrange: Color,
)

fun lightLabColors() = LabColors(
    background = Color(0xFFF2F2F7),
    card = Color.White,
    label = Color.Black,
    secondaryLabel = Color(0x993C3C43),
    tertiaryLabel = Color(0x4D3C3C43),
    separator = Color(0xFFC6C6C8),
    fill = Color(0x1F787880),
    systemBlue = Color(0xFF007AFF),
    systemGreen = Color(0xFF34C759),
    systemRed = Color(0xFFFF3B30),
    systemOrange = Color(0xFFFF9500),
)

fun darkLabColors() = LabColors(
    background = Color.Black,
    card = Color(0xFF1C1C1E),
    label = Color.White,
    secondaryLabel = Color(0x99EBEBF5),
    tertiaryLabel = Color(0x4DEBEBF5),
    separator = Color(0xFF38383A),
    fill = Color(0x5C787880),
    systemBlue = Color(0xFF0A84FF),
    systemGreen = Color(0xFF30D158),
    systemRed = Color(0xFFFF453A),
    systemOrange = Color(0xFFFF9F0A),
)

val LocalLabColors = staticCompositionLocalOf { lightLabColors() }

/** Current lab palette (follows the app dark/light setting via LabTheme). */
@Composable
fun labColors(): LabColors = LocalLabColors.current

/**
 * Provides the lab palette for the subtree. Place inside MyApplicationTheme,
 * passing the same resolved darkTheme MainActivity computed from the app
 * setting (never the raw system theme).
 */
@Composable
fun LabTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colors = if (darkTheme) darkLabColors() else lightLabColors()
    CompositionLocalProvider(LocalLabColors provides colors, content = content)
}
