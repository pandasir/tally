package com.tally.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.ui.theme.positiveColor
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme
import kotlin.math.max

data class BarBucket(
    val label: String,
    val incomeMinor: Long,
    val expenseMinor: Long,
)

/**
 * 纯 Compose Canvas 分组柱状图：展示多月收入与支出对比，支持点击柱组切换月份。
 */
@Composable
fun GroupedBarChart(
    buckets: List<BarBucket>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 172.dp,
) {
    val colors = RikkaTheme.colors
    val incomeColor = positiveColor()
    val expenseColor = colors.primary
    val gridColor = colors.border.copy(alpha = 0.7f)
    val highlightColor = colors.muted.copy(alpha = 0.85f)

    val maxValue = buckets.maxOfOrNull { max(it.incomeMinor, it.expenseMinor) } ?: 0L

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(buckets.size) {
                    if (buckets.isEmpty()) return@pointerInput
                    detectTapGestures { offset ->
                        val slotWidth = size.width / buckets.size.toFloat()
                        val idx = (offset.x / slotWidth).toInt().coerceIn(0, buckets.lastIndex)
                        onSelect(idx)
                    }
                },
        ) {
            if (buckets.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val topPad = 10.dp.toPx()
            val bottomPad = 6.dp.toPx()
            val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)
            val baselineY = h - bottomPad

            // 水平参考线（顶 / 中 / 底）
            listOf(0f, 0.5f, 1f).forEach { fraction ->
                val y = topPad + plotH * fraction
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val count = buckets.size
            val slotW = w / count.toFloat()
            val gap = (if (count > 8) 2.dp else 4.dp).toPx()
            val maxBarW = if (count > 8) 9.dp.toPx() else 14.dp.toPx()
            val barW = ((slotW * 0.68f - gap) / 2f).coerceIn(3.dp.toPx(), maxBarW)
            val groupW = barW * 2f + gap
            val corner = CornerRadius(barW / 2.2f, barW / 2.2f)
            val safeMax = maxValue.coerceAtLeast(1L).toFloat()

            buckets.forEachIndexed { index, bucket ->
                val centerX = slotW * index + slotW / 2f
                val isSelected = selectedIndex == index
                if (isSelected) {
                    val pillW = (groupW + 10.dp.toPx()).coerceAtMost(slotW - 2.dp.toPx())
                    drawRoundRect(
                        color = highlightColor,
                        topLeft = Offset(centerX - pillW / 2f, topPad - 4.dp.toPx()),
                        size = Size(pillW, plotH + 8.dp.toPx()),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                }

                val alpha = when {
                    selectedIndex == null -> 1f
                    isSelected -> 1f
                    else -> 0.55f
                }

                val startX = centerX - groupW / 2f
                val incomeH = if (bucket.incomeMinor > 0L) {
                    ((bucket.incomeMinor / safeMax) * plotH).coerceAtLeast(3.dp.toPx())
                } else {
                    0f
                }
                if (incomeH > 0f) {
                    drawRoundRect(
                        color = incomeColor.copy(alpha = alpha),
                        topLeft = Offset(startX, baselineY - incomeH),
                        size = Size(barW, incomeH),
                        cornerRadius = corner,
                    )
                }

                val expenseH = if (bucket.expenseMinor > 0L) {
                    ((bucket.expenseMinor / safeMax) * plotH).coerceAtLeast(3.dp.toPx())
                } else {
                    0f
                }
                if (expenseH > 0f) {
                    drawRoundRect(
                        color = expenseColor.copy(alpha = alpha),
                        topLeft = Offset(startX + barW + gap, baselineY - expenseH),
                        size = Size(barW, expenseH),
                        cornerRadius = corner,
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            buckets.forEachIndexed { index, bucket ->
                val selected = selectedIndex == index
                val compact = buckets.size > 8
                Text(
                    text = bucket.label,
                    variant = TextVariant.Muted,
                    color = if (selected) colors.onBackground else colors.onMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    style = TextStyle(
                        fontSize = if (compact) 10.sp else 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
