package com.sonorastream.app.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val SonoraDarkColorScheme = darkColorScheme(
    primary = SonoraGreen,
    onPrimary = Color.Black,
    primaryContainer = SonoraGreenDark,
    onPrimaryContainer = SonoraTextPrimary,
    secondary = SonoraTextPrimary,
    onSecondary = Color.Black,
    background = SonoraBackground,
    onBackground = SonoraTextPrimary,
    surface = SonoraSurface,
    onSurface = SonoraTextPrimary,
    surfaceVariant = SonoraSurfaceElevated,
    onSurfaceVariant = SonoraTextSecondary,
    outline = SonoraOutline,
    error = SonoraLiveRed,
    onError = SonoraTextPrimary
)

@Composable
fun SonoraTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SonoraDarkColorScheme,
        typography = SonoraTypography,
        content = content
    )
}
