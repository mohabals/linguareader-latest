package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

val LocalIsDarkTheme = staticCompositionLocalOf { false }

// Redesign PR1 — M3 color schemes from the Claude-reviewed plan.
// All roles are opaque (alpha 1.0). Depth comes from the tonal
// surfaceContainer* roles and 1dp outlines, not transparency.
// The only translucent element in the app is the modal scrim
// (black at 32%, see DesignTokens.Scrim).
private val LightColorScheme =
    lightColorScheme(
        primary = M3LightPrimary,
        onPrimary = M3LightOnPrimary,
        primaryContainer = M3LightPrimaryContainer,
        onPrimaryContainer = M3LightOnPrimaryContainer,
        secondary = M3LightSecondary,
        onSecondary = M3LightOnSecondary,
        secondaryContainer = M3LightSecondaryContainer,
        onSecondaryContainer = M3LightOnSecondaryContainer,
        tertiary = M3LightTertiary,
        onTertiary = M3LightOnTertiary,
        tertiaryContainer = M3LightTertiaryContainer,
        onTertiaryContainer = M3LightOnTertiaryContainer,
        background = M3LightBackground,
        onBackground = M3LightOnBackground,
        surface = M3LightSurface,
        onSurface = M3LightOnSurface,
        surfaceVariant = M3LightSurfaceContainer,
        onSurfaceVariant = M3LightOnSurfaceVariant,
        surfaceContainerLow = M3LightSurfaceContainerLow,
        surfaceContainer = M3LightSurfaceContainer,
        surfaceContainerHigh = M3LightSurfaceContainerHigh,
        outline = M3LightOutline,
        outlineVariant = M3LightOutlineVariant,
        error = M3LightError,
        onError = M3LightOnError,
        errorContainer = M3LightErrorContainer,
        onErrorContainer = M3LightOnErrorContainer,
        inverseSurface = M3LightInverseSurface,
        inverseOnSurface = M3LightInverseOnSurface,
        inversePrimary = M3LightInversePrimary
    )

private val DarkColorScheme =
    darkColorScheme(
        primary = M3DarkPrimary,
        onPrimary = M3DarkOnPrimary,
        primaryContainer = M3DarkPrimaryContainer,
        onPrimaryContainer = M3DarkOnPrimaryContainer,
        secondary = M3DarkSecondary,
        onSecondary = M3DarkOnSecondary,
        secondaryContainer = M3DarkSecondaryContainer,
        onSecondaryContainer = M3DarkOnSecondaryContainer,
        tertiary = M3DarkTertiary,
        onTertiary = M3DarkOnTertiary,
        tertiaryContainer = M3DarkTertiaryContainer,
        onTertiaryContainer = M3DarkOnTertiaryContainer,
        background = M3DarkBackground,
        onBackground = M3DarkOnBackground,
        surface = M3DarkSurface,
        onSurface = M3DarkOnSurface,
        surfaceVariant = M3DarkSurfaceContainer,
        onSurfaceVariant = M3DarkOnSurfaceVariant,
        surfaceContainerLow = M3DarkSurfaceContainerLow,
        surfaceContainer = M3DarkSurfaceContainer,
        surfaceContainerHigh = M3DarkSurfaceContainerHigh,
        outline = M3DarkOutline,
        outlineVariant = M3DarkOutlineVariant,
        error = M3DarkError,
        onError = M3DarkOnError,
        errorContainer = M3DarkErrorContainer,
        onErrorContainer = M3DarkOnErrorContainer,
        inverseSurface = M3DarkInverseSurface,
        inverseOnSurface = M3DarkInverseOnSurface,
        inversePrimary = M3DarkInversePrimary
    )

// The "glassy" style keeps its animated background (GlassyBackground) but
// its surfaces are the same opaque M3 roles as the standard theme — the
// redesign removes translucent surfaces everywhere. The glassy style is
// otherwise unchanged here; PR2/PR3/PR4 replace its components with the
// opaque M3 surfaces.
private val GlassyLightColorScheme = LightColorScheme
private val GlassyDarkColorScheme = DarkColorScheme

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    appThemeStyle: String = "natural",
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }

            appThemeStyle == "glassy" -> {
                if (darkTheme) GlassyDarkColorScheme else GlassyLightColorScheme
            }

            darkTheme -> DarkColorScheme
            else -> LightColorScheme
        }

    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
