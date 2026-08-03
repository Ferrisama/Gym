package com.asmitghosh.gym.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF006C5B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD5F4EC),
    onPrimaryContainer = Color(0xFF00382F),
    secondary = Color(0xFF425B7B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E6F8),
    onSecondaryContainer = Color(0xFF102A48),
    tertiary = Color(0xFFB94E35),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDED5),
    onTertiaryContainer = Color(0xFF4B170B),
    background = Color(0xFFF7F8F4),
    onBackground = Color(0xFF171D1A),
    surface = Color(0xFFFDFDF8),
    onSurface = Color(0xFF171D1A),
    surfaceVariant = Color(0xFFE2E8E1),
    onSurfaceVariant = Color(0xFF414942),
    outline = Color(0xFF738077),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF75DCC5),
    onPrimary = Color(0xFF00382F),
    primaryContainer = Color(0xFF005143),
    onPrimaryContainer = Color(0xFFD5F4EC),
    secondary = Color(0xFFAFC9EA),
    onSecondary = Color(0xFF102A48),
    secondaryContainer = Color(0xFF2A4361),
    onSecondaryContainer = Color(0xFFD9E6F8),
    tertiary = Color(0xFFFFB5A2),
    onTertiary = Color(0xFF4B170B),
    tertiaryContainer = Color(0xFF8E3823),
    onTertiaryContainer = Color(0xFFFFDED5),
    background = Color(0xFF101411),
    onBackground = Color(0xFFE6ECE6),
    surface = Color(0xFF151A17),
    onSurface = Color(0xFFE6ECE6),
    surfaceVariant = Color(0xFF3F4943),
    onSurfaceVariant = Color(0xFFC2CBC3),
    outline = Color(0xFF8C978F),
)

private val GymTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    ),
)

private val GymShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
)

@Composable
fun GymTheme(content: @Composable () -> Unit) {
    val colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = GymTypography,
        shapes = GymShapes,
        content = content,
    )
}
