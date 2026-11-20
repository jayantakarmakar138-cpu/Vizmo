package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val VizmoDarkColorScheme = darkColorScheme(
    primary = VizmoOrange,
    onPrimary = VizmoTextPrimary,
    primaryContainer = VizmoOrangeDark,
    onPrimaryContainer = VizmoTextPrimary,
    secondary = VizmoOrangeLight,
    onSecondary = VizmoBackground,
    secondaryContainer = VizmoChipSurface,
    onSecondaryContainer = VizmoTextPrimary,
    tertiary = VizmoLiveRed,
    onTertiary = VizmoTextPrimary,
    background = VizmoBackground,
    onBackground = VizmoTextPrimary,
    surface = VizmoBackground,
    onSurface = VizmoTextPrimary,
    surfaceVariant = VizmoSurfaceElevated,
    onSurfaceVariant = VizmoTextSecondary,
    outline = VizmoDivider,
    surfaceContainerLowest = VizmoBackground,
    surfaceContainerLow = VizmoSurface,
    surfaceContainer = VizmoSurfaceElevated,
    surfaceContainerHigh = VizmoChipSurface
)

@Composable
fun VizmoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = VizmoDarkColorScheme,
        typography = VizmoTypography,
        content = content
    )
}
