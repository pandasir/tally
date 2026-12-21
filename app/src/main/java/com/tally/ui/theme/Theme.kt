package com.tally.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Green = Color(0xFF2E6B4F)
private val GreenLight = Color(0xFF7FC8A0)
private val Sand = Color(0xFFF3EFE7)
private val Ink = Color(0xFF1B1F1C)
private val Red = Color(0xFFB3261E)

private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EFDD),
    onPrimaryContainer = Color(0xFF0B2E1D),
    secondary = Color(0xFF5C6358),
    background = Sand,
    onBackground = Ink,
    surface = Color(0xFFFBF9F4),
    onSurface = Ink,
    surfaceVariant = Color(0xFFE7E3D9),
    error = Red,
)

private val DarkColors = darkColorScheme(
    primary = GreenLight,
    onPrimary = Color(0xFF003921),
    primaryContainer = Color(0xFF134D33),
    onPrimaryContainer = Color(0xFFC9F0D8),
    secondary = Color(0xFFC3C9BE),
    background = Color(0xFF12140F),
    onBackground = Color(0xFFE4E6DE),
    surface = Color(0xFF1A1D17),
    onSurface = Color(0xFFE4E6DE),
    surfaceVariant = Color(0xFF43483F),
    error = Color(0xFFFFB4AB),
)

@Composable
fun TallyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content,
    )
}
