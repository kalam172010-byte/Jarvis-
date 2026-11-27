package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val JarvisColorScheme = darkColorScheme(
    primary = JarvisNeonCyan,
    onPrimary = JarvisBlack,
    primaryContainer = JarvisGlassSurface,
    onPrimaryContainer = JarvisCyanGlow,
    secondary = JarvisElectricBlue,
    onSecondary = JarvisTextPrimary,
    secondaryContainer = JarvisDeepNavy,
    onSecondaryContainer = JarvisArcBlue,
    tertiary = JarvisAmberGold,
    onTertiary = JarvisBlack,
    background = JarvisBlack,
    onBackground = JarvisTextPrimary,
    surface = JarvisDeepNavy,
    onSurface = JarvisTextPrimary,
    surfaceVariant = JarvisGlassSurface,
    onSurfaceVariant = JarvisTextSecondary,
    outline = JarvisGlassBorder,
    error = JarvisCrimsonAlert,
    onError = JarvisTextPrimary
)

@Composable
fun KalamJarvisTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = Typography,
        content = content
    )
}
