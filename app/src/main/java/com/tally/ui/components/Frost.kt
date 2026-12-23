package com.tally.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import zed.rainxch.rikkaui.foundation.RikkaTheme

/**
 * 白底上的极淡雾光背景：只在屏幕四角透一点薄荷/淡紫/天蓝/奶黄，
 * 整体仍然是白色，只为玻璃表面提供一点可折射的颜色。
 */
@Composable
fun HybridBackground(modifier: Modifier = Modifier) {
    val colors = RikkaTheme.colors
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val w = size.width
        val h = size.height
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0xFFB9F6D6).copy(alpha = 0.32f), Color.Transparent),
                center = Offset(w * 0.02f, h * 0.0f),
                radius = w * 0.9f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0xFFDDD6FE).copy(alpha = 0.28f), Color.Transparent),
                center = Offset(w * 1.02f, h * 0.24f),
                radius = w * 0.78f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0xFFBAE6FD).copy(alpha = 0.22f), Color.Transparent),
                center = Offset(w * 0.0f, h * 0.64f),
                radius = w * 0.82f,
            ),
        )
        drawRect(
            Brush.radialGradient(
                colors = listOf(Color(0xFFFDE68A).copy(alpha = 0.18f), Color.Transparent),
                center = Offset(w * 0.96f, h * 0.94f),
                radius = w * 0.76f,
            ),
        )
    }
}

/**
 * 磨砂玻璃卡片：白底上叠一层柔和的幻彩雾光，再覆半透明白雾与高光描边。
 * 只用在最重要的位置（如净资产卡），其余卡片保持白底细边。
 */
@Composable
fun FrostedCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = RikkaTheme.colors
    val borderBrush = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.98f),
            colors.onBackground.copy(alpha = 0.10f),
        ),
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = colors.onBackground.copy(alpha = 0.08f),
                spotColor = colors.onBackground.copy(alpha = 0.06f),
            )
            .clip(shape)
            .background(Color.White),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color(0xFFA7F3D0).copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(w * 0.06f, h * 0.0f),
                    radius = w * 0.74f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color(0xFFDDD6FE).copy(alpha = 0.70f), Color.Transparent),
                    center = Offset(w * 1.0f, h * 0.16f),
                    radius = w * 0.64f,
                ),
            )
            drawRect(
                Brush.radialGradient(
                    colors = listOf(Color(0xFFBAE6FD).copy(alpha = 0.60f), Color.Transparent),
                    center = Offset(w * 0.42f, h * 1.04f),
                    radius = w * 0.68f,
                ),
            )
            // 半透明白雾：压淡彩色，只留磨砂感
            drawRect(color = Color.White.copy(alpha = 0.50f))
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
