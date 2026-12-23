package com.tally.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import zed.rainxch.rikkaui.foundation.LocalContentColor as RikkaLocalContentColor
import zed.rainxch.rikkaui.foundation.RikkaPalettes
import zed.rainxch.rikkaui.foundation.RikkaTheme
import zed.rainxch.rikkaui.foundation.rikkaShapes
import zed.rainxch.rikkaui.foundation.rikkaTypography

// ─────────────────────────────────────────────────────────────
// RikkaUI 极简白底主题
// Zinc 中性灰阶 + 纯白底 + 近黑主色，shadcn/ui v4 风格
// ─────────────────────────────────────────────────────────────

object TallyColors {
    /** 环形图 / 分类占比色板：黑白灰为骨，少量低饱和彩色点缀。 */
    val Chart: List<Color> = listOf(
        Color(0xFF18181B),
        Color(0xFF22C55E),
        Color(0xFFF59E0B),
        Color(0xFF3B82F6),
        Color(0xFFA1A1AA),
        Color(0xFF8B5CF6),
        Color(0xFFEF4444),
        Color(0xFF14B8A6),
    )

    /** 白底上更清晰的正向数字绿。 */
    val Positive = Color(0xFF16A34A)

    /** 白底上的负向数字红。 */
    val Negative = Color(0xFFDC2626)

    /** 卡片内浅灰填充（分类图标底、键帽等）。 */
    val MutedFill = Color(0xFFF4F4F5)
}

/** Material 3 兜底配色，与 ZincLight 对齐，供仍使用 M3 的零星组件（Scaffold 等）保持一致。 */
private val M3FallbackScheme = lightColorScheme(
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

@Composable
fun TallyTheme(
    content: @Composable () -> Unit,
) {
    val colors = RikkaPalettes.ZincLight
    RikkaTheme(
        colors = colors,
        typography = rikkaTypography(),
        shapes = rikkaShapes(radius = 14.dp),
    ) {
        MaterialTheme(colorScheme = M3FallbackScheme) {
            CompositionLocalProvider(
                // 让 RikkaUI Text 的 Muted/Lead 变体回退到主题的 onMuted 色
                RikkaLocalContentColor provides Color.Unspecified,
                androidx.compose.material3.LocalContentColor provides colors.onBackground,
            ) {
                content()
            }
        }
    }
}
