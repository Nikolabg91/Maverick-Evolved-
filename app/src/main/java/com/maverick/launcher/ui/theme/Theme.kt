package com.maverick.launcher.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

object Accents {
    val Media = Color(0xFFF2A94B)
    val Music = Color(0xFF4FB3D9)
    val Settings = Color(0xFFFFA24C)
    val Apps = Color(0xFF9B8CFF)
    val Neutral = Color(0xFFE8EEF7)
}

/** Boja fokusa i oznaka sadrzaja: topla u temi Mehurici, cyan u temi Neon. */
val LocalAccent = androidx.compose.runtime.staticCompositionLocalOf { Accents.Media }

private val MaverickColors = darkColorScheme(
    primary = Accents.Music,
    onPrimary = Color.White,
    background = Color(0xFF0B111B),
    surface = Color(0xFF162133),
    onSurface = Color(0xFFE6ECF5),
)

@Composable
fun MaverickTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MaverickColors, content = content)
}
