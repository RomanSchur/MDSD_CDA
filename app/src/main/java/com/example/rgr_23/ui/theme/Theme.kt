package com.example.rgr_23.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = PrimaryBlue,
    onPrimary = OnPrimaryWhite,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryTeal,
    secondaryContainer = SecondaryContainerLight,
    background = SurfaceLight,
    surface = CardLight,
    surfaceVariant = Color(0xFFE8EEF7),
    error = StatusCriticalRed
)

private val DarkColors = darkColorScheme(
    primary = PrimaryBlueDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF70DBCE),
    secondaryContainer = Color(0xFF004F47),
    background = SurfaceDark,
    surface = CardDark,
    surfaceVariant = Color(0xFF252C36),
    error = Color(0xFFF87171)
)

@Composable
fun RGR23Theme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        content = content
    )
}
