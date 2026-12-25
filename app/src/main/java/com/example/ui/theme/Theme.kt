package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val FiestaDarkColorScheme = darkColorScheme(
    primary = FiestaAccent,
    onPrimary = FiestaBg,
    primaryContainer = FiestaAccentDim,
    onPrimaryContainer = FiestaTextPrimary,
    secondary = FiestaHealthy,
    onSecondary = FiestaBg,
    tertiary = FiestaWarning,
    error = FiestaDanger,
    onError = FiestaTextPrimary,
    background = FiestaBg,
    onBackground = FiestaTextPrimary,
    surface = FiestaCardBase,
    onSurface = FiestaTextPrimary,
    surfaceVariant = FiestaBarBase,
    onSurfaceVariant = FiestaTextSecondary,
    outline = FiestaBorder
)

@Composable
fun FiestaObdTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = FiestaDarkColorScheme,
        typography = FiestaTypography,
        content = content
    )
}
