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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val LocalIsDarkTheme = staticCompositionLocalOf { false }

private val LightColorScheme =
    lightColorScheme(
        primary = Color(0xFF1B3B36),
        onPrimary = Color(0xFFFCFAF7),
        primaryContainer = Color(0xFFE7DFD3),
        onPrimaryContainer = Color(0xFF1C1B1F),
        secondary = Color(0xFF655D4D),
        onSecondary = Color(0xFFFCFAF7),
        secondaryContainer = Color(0xFFEDE6DA),
        onSecondaryContainer = Color(0xFF2B2720),
        tertiary = Color(0xFFB57C3A),
        onTertiary = Color.White,
        background = NaturalBg,
        onBackground = NaturalTextPrimary,
        surface = NaturalBg,
        onSurface = NaturalTextPrimary,
        surfaceVariant = NaturalCard,
        onSurfaceVariant = Color(0xFF5A554E),
        outline = NaturalBorder,
        outlineVariant = NaturalDivider
    )

private val DarkColorScheme =
    darkColorScheme(
        primary = Color(0xFFD8C6A8),
        onPrimary = Color(0xFF1A1916),
        primaryContainer = Color(0xFF344742),
        onPrimaryContainer = Color(0xFFF6F1E9),
        secondary = Color(0xFFB5AA98),
        onSecondary = Color(0xFF1D1B18),
        secondaryContainer = Color(0xFF312E29),
        onSecondaryContainer = Color(0xFFECE5DA),
        tertiary = Color(0xFFE2AE6D),
        onTertiary = Color(0xFF23190B),
        background = Color(0xFF141311),
        onBackground = Color(0xFFFCFAF7),
        surface = Color(0xFF1B1917),
        onSurface = Color(0xFFFCFAF7),
        surfaceVariant = Color(0xFF292622),
        onSurfaceVariant = Color(0xFFC8C0B4),
        outline = Color(0xFF433E37),
        outlineVariant = Color(0xFF322E28)
    )

private val GlassyLightColorScheme =
    lightColorScheme(
        primary = Color(0xFF007AFF),
        onPrimary = Color.White,
        primaryContainer = Color(0x1F007AFF),
        onPrimaryContainer = Color(0xFF005EC4),
        secondary = Color(0xFF4A4A52),
        onSecondary = Color.White,
        background = Color(0xFFF2F2F7),
        onBackground = Color(0xFF1C1C1E),
        surface = Color(0xCCFFFFFF),
        onSurface = Color(0xFF1C1C1E),
        surfaceVariant = Color(0x14000000),
        onSurfaceVariant = Color(0xFF48484F),
        outline = Color(0x28000000)
    )

private val GlassyDarkColorScheme =
    darkColorScheme(
        primary = Color(0xFF0A84FF),
        onPrimary = Color.White,
        primaryContainer = Color(0x330A84FF),
        onPrimaryContainer = Color(0xFF79BCFF),
        secondary = Color(0xFFAEAEB6),
        onSecondary = Color.Black,
        background = Color(0xFF0E0E11),
        onBackground = Color(0xFFF2F2F7),
        surface = Color(0xB31A1A1E),
        onSurface = Color(0xFFF2F2F7),
        surfaceVariant = Color(0x24FFFFFF),
        onSurfaceVariant = Color(0xFFB5B5BD),
        outline = Color(0x33FFFFFF)
    )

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
