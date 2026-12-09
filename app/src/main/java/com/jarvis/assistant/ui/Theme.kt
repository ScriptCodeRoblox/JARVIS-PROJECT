package com.jarvis.assistant.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val JarvisColors = darkColorScheme(
    primary = Color(0xFF35E0F2),
    onPrimary = Color(0xFF03121A),
    primaryContainer = Color(0xFF0E3A4A),
    onPrimaryContainer = Color(0xFFBFF6FF),
    secondary = Color(0xFF7FD8FF),
    onSecondary = Color(0xFF03121A),
    background = Color(0xFF03070F),
    onBackground = Color(0xFFDCEBFA),
    surface = Color(0xFF0B1B2C),
    onSurface = Color(0xFFDCEBFA),
    surfaceVariant = Color(0xFF10233A),
    onSurfaceVariant = Color(0xFF9CB2CA),
    outline = Color(0xFF1E4560),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF2A0000)
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColors,
        typography = Typography(),
        content = content
    )
}
