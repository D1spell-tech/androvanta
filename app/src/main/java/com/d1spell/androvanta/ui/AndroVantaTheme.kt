package com.d1spell.androvanta.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AndroVantaColors = darkColorScheme(
    primary = Color(0xFF8BD7C7),
    onPrimary = Color(0xFF06251F),
    secondary = Color(0xFF9AB8F5),
    onSecondary = Color(0xFF101E38),
    background = Color(0xFF0B1014),
    onBackground = Color(0xFFE7EEF0),
    surface = Color(0xFF121A20),
    onSurface = Color(0xFFE7EEF0),
    surfaceVariant = Color(0xFF1D2931),
    onSurfaceVariant = Color(0xFFB4C0C7),
    outline = Color(0xFF52636D),
    error = Color(0xFFFF8B80)
)

@Composable
fun AndroVantaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AndroVantaColors,
        content = content
    )
}
