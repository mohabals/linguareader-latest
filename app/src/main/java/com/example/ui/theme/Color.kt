package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------------------
// Redesign PR1 — M3 color palette (Claude-reviewed plan, user-approved).
// Opaque roles only. No alpha below 1.0 on any surface; the only translucent
// element in the app is the modal scrim (black at 32%, see DesignTokens).
// ---------------------------------------------------------------------------

// --- Light ---
val M3LightPrimary = Color(0xFF3A5BA9)
val M3LightOnPrimary = Color(0xFFFFFFFF)
val M3LightPrimaryContainer = Color(0xFFDCE5FF)
val M3LightOnPrimaryContainer = Color(0xFF00164A)
val M3LightSecondary = Color(0xFF565E71)
val M3LightOnSecondary = Color(0xFFFFFFFF)
val M3LightSecondaryContainer = Color(0xFFE0E2F4)
val M3LightOnSecondaryContainer = Color(0xFF181B2C)
val M3LightTertiary = Color(0xFF7D5800)
val M3LightOnTertiary = Color(0xFFFFFFFF)
val M3LightTertiaryContainer = Color(0xFFFFDEA6)
val M3LightOnTertiaryContainer = Color(0xFF2A1700)
val M3LightBackground = Color(0xFFFBF8FF)
val M3LightOnBackground = Color(0xFF1B1B21)
val M3LightSurface = Color(0xFFFBF8FF)
val M3LightOnSurface = Color(0xFF1B1B21)
val M3LightSurfaceContainerLow = Color(0xFFF5F2FA)
val M3LightSurfaceContainer = Color(0xFFEFEDF4)
val M3LightSurfaceContainerHigh = Color(0xFFE9E7EF)
val M3LightOnSurfaceVariant = Color(0xFF45464F)
val M3LightOutline = Color(0xFF767680)
val M3LightOutlineVariant = Color(0xFFC6C6D0)
val M3LightError = Color(0xFFBA1A1A)
val M3LightOnError = Color(0xFFFFFFFF)
val M3LightErrorContainer = Color(0xFFFFDAD6)
val M3LightOnErrorContainer = Color(0xFF410002)
val M3LightInverseSurface = Color(0xFF2F3036)
val M3LightInverseOnSurface = Color(0xFFF2F0F7)
val M3LightInversePrimary = Color(0xFFB2C5FF)

// --- Dark ---
val M3DarkPrimary = Color(0xFFB2C5FF)
val M3DarkOnPrimary = Color(0xFF002B75)
val M3DarkPrimaryContainer = Color(0xFF234488)
val M3DarkOnPrimaryContainer = Color(0xFFDCE5FF)
val M3DarkSecondary = Color(0xFFC4C6D4)
val M3DarkOnSecondary = Color(0xFF2C2F42)
val M3DarkSecondaryContainer = Color(0xFF3F4254)
val M3DarkOnSecondaryContainer = Color(0xFFE0E2F4)
val M3DarkTertiary = Color(0xFFF5BE48)
val M3DarkOnTertiary = Color(0xFF2F2100)
val M3DarkTertiaryContainer = Color(0xFF5D4200)
val M3DarkOnTertiaryContainer = Color(0xFFFFDEA6)
val M3DarkBackground = Color(0xFF121318)
val M3DarkOnBackground = Color(0xFFE4E1E9)
val M3DarkSurface = Color(0xFF121318)
val M3DarkOnSurface = Color(0xFFE4E1E9)
val M3DarkSurfaceContainerLow = Color(0xFF1B1B21)
val M3DarkSurfaceContainer = Color(0xFF1F1F25)
val M3DarkSurfaceContainerHigh = Color(0xFF2A292F)
val M3DarkOnSurfaceVariant = Color(0xFFC6C6D0)
val M3DarkOutline = Color(0xFF90909A)
val M3DarkOutlineVariant = Color(0xFF45464F)
val M3DarkError = Color(0xFFFFB4AB)
val M3DarkOnError = Color(0xFF690005)
val M3DarkErrorContainer = Color(0xFF93000A)
val M3DarkOnErrorContainer = Color(0xFFFFDAD6)
val M3DarkInverseSurface = Color(0xFFE4E1E9)
val M3DarkInverseOnSurface = Color(0xFF1B1B21)
val M3DarkInversePrimary = Color(0xFF3A5BA9)

// Legacy template colors (unused by the redesign theme; kept so nothing else
// that references them breaks).
val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)
