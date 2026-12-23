package com.tally.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import zed.rainxch.rikkaui.foundation.LocalContentColor as RikkaLocalContentColor
import zed.rainxch.rikkaui.foundation.RikkaPalettes
import zed.rainxch.rikkaui.foundation.RikkaTheme
import zed.rainxch.rikkaui.foundation.rikkaShapes
import zed.rainxch.rikkaui.foundation.rikkaTypography

// ─────────────────────────────────────────────────────────────
// 混合玻璃主题：RikkaUI Zinc 白底 + 黑色主色 + 少量玻璃
// 跟随系统深浅色：ZincLight / ZincDark
// ─────────────────────────────────────────────────────────────

/** 当前是否深色主题；雾光背景、磨砂卡、玻璃底栏与状态色用它切换。 */
val LocalTallyDark = staticCompositionLocalOf { false }

object TallyColors {
    /** 浅色环形图色板：黑白灰为骨，少量彩色点缀。 */
    val ChartLight: List<Color> = listOf(
        Color(0xFF18181B),
        Color(0xFF22C55E),
        Color(0xFFF59E0B),
        Color(0xFF3B82F6),
        Color(0xFFA1A1AA),
        Color(0xFF8B5CF6),
        Color(0xFFEF4444),
        Color(0xFF14B8A6),
    )

    /** 深色环形图色板：黑色换成近白，其余提亮一档。 */
    val ChartDark: List<Color> = listOf(
        Color(0xFFFAFAFA),
        Color(0xFF4ADE80),
        Color(0xFFFBBF24),
        Color(0xFF60A5FA),
        Color(0xFF71717A),
        Color(0xFFA78BFA),
        Color(0xFFF87171),
        Color(0xFF2DD4BF),
    )
}

@Composable
fun positiveColor(): Color = if (LocalTallyDark.current) Color(0xFF4ADE80) else Color(0xFF16A34A)

@Composable
fun negativeColor(): Color = if (LocalTallyDark.current) Color(0xFFF87171) else Color(0xFFDC2626)

@Composable
fun tallyChartPalette(): List<Color> =
    if (LocalTallyDark.current) TallyColors.ChartDark else TallyColors.ChartLight

/** Material 3 兜底配色，与 RikkaUI ZincLight 对齐。 */
private val M3FallbackLight = lightColorScheme(
    primary = Color(0xFF18181B),
    onPrimary = Color(0xFFFAFAFA),
    primaryContainer = Color(0xFFF4F4F5),
    onPrimaryContainer = Color(0xFF18181B),
    secondary = Color(0xFF71717A),
    onSecondary = Color(0xFFFAFAFA),
    secondaryContainer = Color(0xFFF4F4F5),
    onSecondaryContainer = Color(0xFF18181B),
    tertiary = Color(0xFF3B82F6),
    onTertiary = Color(0xFFFAFAFA),
    background = Color.White,
    onBackground = Color(0xFF09090B),
    surface = Color.White,
    onSurface = Color(0xFF09090B),
    surfaceVariant = Color(0xFFF4F4F5),
    onSurfaceVariant = Color(0xFF71717A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFF4F4F5),
    outline = Color(0xFFE4E4E7),
    outlineVariant = Color(0xFFF4F4F5),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFAFAFA),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFFDC2626),
    scrim = Color.Black,
)

/** Material 3 兜底配色，与 RikkaUI ZincDark 对齐。 */
private val M3FallbackDark = darkColorScheme(
    primary = Color(0xFFFAFAFA),
    onPrimary = Color(0xFF18181B),
    primaryContainer = Color(0xFF27272A),
    onPrimaryContainer = Color(0xFFFAFAFA),
    secondary = Color(0xFFA1A1AA),
    onSecondary = Color(0xFF18181B),
    secondaryContainer = Color(0xFF27272A),
    onSecondaryContainer = Color(0xFFFAFAFA),
    tertiary = Color(0xFF60A5FA),
    onTertiary = Color(0xFF0B1E3D),
    background = Color(0xFF09090B),
    onBackground = Color(0xFFFAFAFA),
    surface = Color(0xFF18181B),
    onSurface = Color(0xFFFAFAFA),
    surfaceVariant = Color(0xFF27272A),
    onSurfaceVariant = Color(0xFFA1A1AA),
    surfaceContainerLowest = Color(0xFF09090B),
    surfaceContainerLow = Color(0xFF18181B),
    surfaceContainer = Color(0xFF18181B),
    surfaceContainerHigh = Color(0xFF27272A),
    surfaceContainerHighest = Color(0xFF3F3F46),
    outline = Color(0xFF3F3F46),
    outlineVariant = Color(0xFF27272A),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFCA5A5),
    scrim = Color.Black,
)

@Composable
fun TallyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) RikkaPalettes.ZincDark else RikkaPalettes.ZincLight
    RikkaTheme(
        colors = colors,
        typography = rikkaTypography(),
        shapes = rikkaShapes(radius = 14.dp),
    ) {
        MaterialTheme(colorScheme = if (darkTheme) M3FallbackDark else M3FallbackLight) {
            CompositionLocalProvider(
                LocalTallyDark provides darkTheme,
                // 让 RikkaUI Text 的 Muted/Lead 变体回退到主题的 onMuted 色
                RikkaLocalContentColor provides Color.Unspecified,
                androidx.compose.material3.LocalContentColor provides colors.onBackground,
            ) {
                content()
            }
        }
    }
}
