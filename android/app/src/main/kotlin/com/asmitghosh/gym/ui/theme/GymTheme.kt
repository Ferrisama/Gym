package com.asmitghosh.gym.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF176B52),
    onPrimary = Color.White,
    secondary = Color(0xFF53655D),
    tertiary = Color(0xFF8B5E14),
    background = Color(0xFFF9FAF7),
    surface = Color(0xFFF9FAF7),
    surfaceVariant = Color(0xFFE7ECE8),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF72D5AE),
    secondary = Color(0xFFB9CCC1),
    tertiary = Color(0xFFF3BC65),
    background = Color(0xFF111512),
    surface = Color(0xFF111512),
    surfaceVariant = Color(0xFF29332E),
)

@Composable
fun GymTheme(content: @Composable () -> Unit) {
    val colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(colorScheme = colorScheme, content = content)
}
