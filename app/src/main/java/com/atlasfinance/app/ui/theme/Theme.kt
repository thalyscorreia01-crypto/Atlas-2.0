package com.atlasfinance.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Tema dark vibrante que reage à saúde do mês:
 * [health] perto de 1 = folga (verde neon), perto de 0 = apertado
 * (laranja/rosa quente). Os acentos mudam suavemente entre os tons.
 */
private fun atlasColorScheme(health: Double) = darkColorScheme(
    primary = healthAccent(health),
    onPrimary = Color(0xFF00281A),
    primaryContainer = Color(0xFF003D2B),
    onPrimaryContainer = healthAccent(health),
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

/** Verde (folga) -> ciano -> laranja -> rosa (apertado). */
fun healthAccent(health: Double): Color {
    val h = health.coerceIn(0.0, 1.0).toFloat()
    return when {
        h >= 0.66f -> lerp(AtlasCyan, AtlasGreen, (h - 0.66f) / 0.34f)
        h >= 0.33f -> lerp(AtlasOrange, AtlasCyan, (h - 0.33f) / 0.33f)
        else -> lerp(AtlasRed, AtlasOrange, h / 0.33f)
    }
}

@Composable
fun AtlasFinanceTheme(
    health: Double = 0.8,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = atlasColorScheme(health),
        typography = AtlasTypography,
        content = content
    )
}
