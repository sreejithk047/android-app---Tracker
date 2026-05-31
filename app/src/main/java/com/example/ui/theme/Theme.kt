package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SoloColorScheme = darkColorScheme(
    primary = NeonBlueGlow,
    secondary = NeonPurpleGlow,
    tertiary = GoldReward,
    background = SoloBackground,
    surface = SoloSurface,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    primaryContainer = SoloSurfaceHeader,
    surfaceVariant = SoloSurface,
    outline = SoloSurfaceBorder
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SoloColorScheme,
        typography = Typography,
        content = content
    )
}
