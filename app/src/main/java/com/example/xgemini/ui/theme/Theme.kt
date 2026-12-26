package com.example.xgemini.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val XDarkColorScheme = darkColorScheme(
    primary = XBlue,
    onPrimary = XTextPrimary,
    secondary = GeminiPurple,
    onSecondary = XTextPrimary,
    tertiary = GeminiBlue,
    background = XBlack,
    onBackground = XTextPrimary,
    surface = XBlack,
    onSurface = XTextPrimary,
    surfaceVariant = XSurface,
    onSurfaceVariant = XTextSecondary,
    outline = XDivider,
    error = XErrorRed,
    onError = XTextPrimary
)

@Composable
fun XGeminiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = XDarkColorScheme,
        typography = XTypography,
        content = content
    )
}
