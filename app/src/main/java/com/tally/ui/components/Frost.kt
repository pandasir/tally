package com.tally.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.tally.ui.theme.LocalTallyDark
import zed.rainxch.rikkaui.foundation.RikkaTheme

/**
 * 白底上的极淡雾光背景：只在屏幕四角透一点薄荷/淡紫/天蓝/奶黄，
 * 整体仍然是白色（深色模式下是墨黑夜色上的极淡极光），
 * 只为玻璃表面提供一点可折射的颜色。
 */
@Composable
fun HybridBackground(modifier: Modifier = Modifier) {
    val colors = RikkaTheme.colors
    val dark = LocalTallyDark.current
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val w = size.width
        val h = size.height
        val mint = if (dark) Color(0xFF34D399) else Color(0xFFB9F6D6)
        val violet = if (dark) Color(0xFFA78BFA) else Color(0xFFDDD6FE)
        val sky = if (dark) Color(0xFF60A5FA) else Color(0xFFBAE6FD)
        val amber = if (dark) Color(0xFFFBBF24) else Color(0xFFFDE68A)
        val k = if (dark) 0.6f else 1f

        drawRect(
            Brush.radialGradient(
                colors = listOf(mint.copy(alpha = 0.32f * k), Color.Transparent),
                center = Offset(w * 0.02f, h * 0.0f),
                radius = w * 0.9f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(violet.copy(alpha = 0.28f * k), Color.Transparent),
                center = Offset(w * 1.02f, h * 0.24f),
                radius = w * 0.78f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(sky.copy(alpha = 0.22f * k), Color.Transparent),
                center = Offset(w * 0.0f, h * 0.64f),
                radius = w * 0.82f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(amber.copy(alpha = 0.18f * k), Color.Transparent),
                center = Offset(w * 0.96f, h * 0.94f),
                radius = w * 0.76f,
            ),
        )
    }
}

/**
 * 磨砂玻璃卡片：主题表面色上叠一层柔和的幻彩雾光，再覆半透明雾与高光描边。
 * 只用在最重要的位置（如净资产卡），其余卡片保持白底细边。
 */
@Composable
fun FrostedCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    contentPadding: PaddingValues = PaddingValues(20.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = RikkaTheme.colors
    val dark = LocalTallyDark.current
    val borderBrush = if (dark) {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.04f),
            ),
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White.copy(alpha = 0.98f),
                colors.onBackground.copy(alpha = 0.10f),
            ),
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.45f else 0.08f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.35f else 0.06f),
            )
            .clip(shape)
            .background(colors.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val mint = if (dark) Color(0xFF34D399) else Color(0xFFA7F3D0)
            val violet = if (dark) Color(0xFFA78BFA) else Color(0xFFDDD6FE)
            val sky = if (dark) Color(0xFF60A5FA) else Color(0xFFBAE6FD)
            val blobAlpha = if (dark) 0.62f else 1f

            drawRect(
                Brush.radialGradient(
                    colors = listOf(mint.copy(alpha = 0.85f * blobAlpha), Color.Transparent),
                    center = Offset(w * 0.06f, h * 0.0f),
                    radius = w * 0.74f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(violet.copy(alpha = 0.70f * blobAlpha), Color.Transparent),
                    center = Offset(w * 1.0f, h * 0.16f),
                    radius = w * 0.64f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(sky.copy(alpha = 0.60f * blobAlpha), Color.Transparent),
                    center = Offset(w * 0.42f, h * 1.04f),
                    radius = w * 0.68f,
                ),
            )
            // 半透明雾：压淡彩色，只留磨砂感
            drawRect(color = colors.surface.copy(alpha = if (dark) 0.42f else 0.50f))
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, borderBrush, shape)
                .padding(contentPadding),
            content = content,
        )
    }
}
