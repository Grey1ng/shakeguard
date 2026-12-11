package com.stablehand.shakeguard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7DD3C0),
    onPrimary = Color(0xFF00201A),
    primaryContainer = Color(0xFF12483A),
    onPrimaryContainer = Color(0xFFB8F2E2),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE6EDF7),
    surface = Color(0xFF111A2B),
    onSurface = Color(0xFFE6EDF7),
    surfaceVariant = Color(0xFF1B2739),
    onSurfaceVariant = Color(0xFFA9B7C9),
    outline = Color(0xFF33445C),
    error = Color(0xFFFF8A80),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF12876F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCF3E9),
    onPrimaryContainer = Color(0xFF00382D),
    background = Color(0xFFF6F8FB),
    onBackground = Color(0xFF111A2B),
    surface = Color.White,
    onSurface = Color(0xFF111A2B),
    surfaceVariant = Color(0xFFEDF2F8),
    onSurfaceVariant = Color(0xFF4A5A70),
    outline = Color(0xFFC7D2E0),
)

@Composable
fun ShakeGuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
