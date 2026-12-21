package com.tally.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// ---------------------------------------------------------------- 色板
// 深色为主：墨绿底 + 薄荷绿主色 + 金色点缀
// 浅色：暖纸底 + 深绿主色

object TallyColors {
    // 深色
    val DarkBg = Color(0xFF0C0F0D)
    val DarkSurface = Color(0xFF151A17)
    val DarkSurfaceHigh = Color(0xFF1E2521)
    val DarkOutline = Color(0xFF2A332E)
    val Mint = Color(0xFF6EE7A8)
    val MintDim = Color(0xFF9BE8BF)
    val Gold = Color(0xFFF0C36D)
    val Sky = Color(0xFF8FC2FF)
    val DarkText = Color(0xFFEAF0EC)
    val DarkTextDim = Color(0xFF93A29A)
    val Coral = Color(0xFFFF7A72)

    // 浅色
    val LightBg = Color(0xFFF4F1E9)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceHigh = Color(0xFFEDE8DD)
    val LightOutline = Color(0xFFE2DBCD)
    val Forest = Color(0xFF1E6B4B)
    val LightText = Color(0xFF16201A)
    val LightTextDim = Color(0xFF6C7A71)
    val Brick = Color(0xFFB3402F)
}

private val DarkScheme = darkColorScheme(
    primary = TallyColors.Mint,
    onPrimary = Color(0xFF05281A),
    primaryContainer = Color(0xFF1B4A35),
    onPrimaryContainer = Color(0xFFC9F5DD),
    secondary = TallyColors.Gold,
    onSecondary = Color(0xFF3B2B00),
    secondaryContainer = Color(0xFF3A2F12),
    onSecondaryContainer = Color(0xFFFFE2A6),
    tertiary = TallyColors.Sky,
    onTertiary = Color(0xFF0B2A47),
    background = TallyColors.DarkBg,
    onBackground = TallyColors.DarkText,
    surface = TallyColors.DarkSurface,
    onSurface = TallyColors.DarkText,
    surfaceVariant = TallyColors.DarkSurfaceHigh,
    onSurfaceVariant = TallyColors.DarkTextDim,
    outline = TallyColors.DarkOutline,
    outlineVariant = TallyColors.DarkOutline,
    error = TallyColors.Coral,
    onError = Color(0xFF3A0B08),
)

private val LightScheme = lightColorScheme(
    primary = TallyColors.Forest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EFDD),
    onPrimaryContainer = Color(0xFF0B2E1D),
    secondary = Color(0xFF8A6A1F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E7BD),
    onSecondaryContainer = Color(0xFF3B2B00),
    tertiary = Color(0xFF2F5F8F),
    onTertiary = Color.White,
    background = TallyColors.LightBg,
    onBackground = TallyColors.LightText,
    surface = TallyColors.LightSurface,
    onSurface = TallyColors.LightText,
    surfaceVariant = TallyColors.LightSurfaceHigh,
    onSurfaceVariant = TallyColors.LightTextDim,
    outline = TallyColors.LightOutline,
    outlineVariant = TallyColors.LightOutline,
    error = TallyColors.Brick,
    onError = Color.White,
)

private val TallyShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun TallyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        shapes = TallyShapes,
        content = content,
    )
}
