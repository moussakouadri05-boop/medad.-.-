package com.medad.reader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.medad.reader.data.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F5F5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE8E4),
    onPrimaryContainer = Color(0xFF00201E),
    background = Color(0xFFFAF8F3),
    onBackground = Color(0xFF1B1C1A),
    surface = Color(0xFFFAF8F3),
    onSurface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFFE6E4DB),
    onSurfaceVariant = Color(0xFF45483F),
    outline = Color(0xFF75786E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8DD3CC),
    onPrimary = Color(0xFF00332F),
    primaryContainer = Color(0xFF004F4A),
    onPrimaryContainer = Color(0xFFCDE8E4),
    background = Color(0xFF121412),
    onBackground = Color(0xFFE3E3DE),
    surface = Color(0xFF121412),
    onSurface = Color(0xFFE3E3DE),
    surfaceVariant = Color(0xFF2B2E29),
    onSurfaceVariant = Color(0xFFC3C8BC),
    outline = Color(0xFF8D9287),
)

@Composable
fun MedadTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
