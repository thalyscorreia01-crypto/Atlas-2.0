package com.atlasfinance.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AtlasDarkColorScheme = darkColorScheme(
    primary = AtlasGreen,
    onPrimary = Color(0xFF00281A),
    primaryContainer = Color(0xFF003D2B),
    onPrimaryContainer = AtlasGreen,
    secondary = AtlasCyan,
    onSecondary = Color(0xFF00222E),
    secondaryContainer = Color(0xFF00384D),
    onSecondaryContainer = AtlasCyan,
    tertiary = AtlasViolet,
    onTertiary = Color(0xFF2A1454),
    tertiaryContainer = Color(0xFF3D2A6B),
    onTertiaryContainer = Color(0xFFE3D7FF),
    background = AtlasBlack,
    onBackground = AtlasTextPrimary,
    surface = AtlasDarkSurface,
    onSurface = AtlasTextPrimary,
    surfaceVariant = AtlasCard,
    onSurfaceVariant = AtlasTextSecondary,
    error = AtlasRed,
    onError = Color(0xFF2E000B),
    outline = Color(0xFF33415E)
)

@Composable
fun AtlasFinanceTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AtlasDarkColorScheme,
        typography = AtlasTypography,
        content = content
    )
}
