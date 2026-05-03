package com.motohud.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    background = Color(0xFF080808),
    surface = Color(0xFF080808),
    primary = Color(0xFF1D9E75),
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun MotoHudTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
