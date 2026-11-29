package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = DinoGreenPrimary,
    onPrimary = Color.White,
    primaryContainer = DinoGreenContainer,
    onPrimaryContainer = DinoForestInk,
    secondary = DinoGreenBright,
    onSecondary = Color.White,
    secondaryContainer = DinoGreenSoft,
    onSecondaryContainer = DinoForestInk,
    tertiary = SunnyAmber,
    onTertiary = Color.White,
    background = CreamBackground,
    onBackground = DinoForestInk,
    surface = CreamSurface,
    onSurface = DinoForestInk,
    surfaceVariant = MintSurface,
    onSurfaceVariant = DinoSageMuted,
    outline = CardBorderSoft
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkGreenPrimary,
    onPrimary = DinoForestInk,
    primaryContainer = DarkGreenContainer,
    onPrimaryContainer = DarkCreamText,
    secondary = DinoGreenBright,
    onSecondary = DinoForestInk,
    background = DarkForestBackground,
    onBackground = DarkCreamText,
    surface = DarkForestSurface,
    onSurface = DarkCreamText,
    surfaceVariant = Color(0xFF1D3324),
    onSurfaceVariant = Color(0xFFA7C9B2),
    outline = Color(0xFF2D4D37)
)

val DinoShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp)
)

@Composable
fun DinoBuddyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = DinoShapes,
        content = content
    )
}
