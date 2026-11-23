package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val VizmoLightColorScheme = lightColorScheme(
    primary = VizmoOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEFE6),
    onPrimaryContainer = VizmoOrangeDark,
    secondary = VizmoTextPrimary,
    onSecondary = Color.White,
    secondaryContainer = VizmoChipSurface,
    onSecondaryContainer = VizmoTextPrimary,
    tertiary = VizmoLiveRed,
    onTertiary = Color.White,
    background = VizmoBackground,
    onBackground = VizmoTextPrimary,
    surface = VizmoBackground,
    onSurface = VizmoTextPrimary,
    surfaceVariant = VizmoSurface,
    onSurfaceVariant = VizmoTextSecondary,
    outline = VizmoDivider,
    outlineVariant = VizmoDivider,
    surfaceContainerLowest = VizmoBackground,
    surfaceContainerLow = VizmoSurface,
    surfaceContainer = VizmoSurfaceElevated,
    surfaceContainerHigh = VizmoChipSurface,
    surfaceContainerHighest = VizmoChipSurfacePressed
)

@Composable
fun VizmoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VizmoLightColorScheme,
        typography = VizmoTypography,
        content = content
    )
}
