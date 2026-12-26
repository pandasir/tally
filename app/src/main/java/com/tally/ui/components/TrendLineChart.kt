package com.tally.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.domain.AssetMetric
import com.tally.domain.NetWorthPoint
import com.tally.ui.theme.negativeColor
import com.tally.ui.theme.positiveColor
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val shortDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd")
private val yearMonthDateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM")

/**
 * 纯 Compose Canvas 净资产 / 资产 / 负债趋势折线图。
 * 支持正负值缩放、零轴虚线、全零/恒定值安全绘制，以及点击与横向拖动游标查看单日数值。
 */
@Composable
fun TrendLineChart(
    points: List<NetWorthPoint>,
    metric: AssetMetric,
    selectedIndex: Int?,
    onScrub: (Int?) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 196.dp,
) {
    val colors = RikkaTheme.colors
    val lineColor = when (metric) {
        AssetMetric.NET_WORTH -> colors.primary
        AssetMetric.ASSETS -> positiveColor()
        AssetMetric.LIABILITIES -> negativeColor()
    }
    val gridColor = colors.border.copy(alpha = 0.7f)
    val zeroColor = colors.onMuted.copy(alpha = 0.45f)
    val dotCenter = colors.surface

    val values = points.map { it.valueFor(metric) }
    val rawMin = values.minOrNull() ?: 0L
    val rawMax = values.maxOrNull() ?: 0L
    val isFlat = rawMin == rawMax
    val plotMin: Double
    val plotMax: Double
    if (isFlat) {
        if (rawMin == 0L) {
            plotMin = -1.0
            plotMax = 1.0
        } else {
            val pad = kotlin.math.abs(rawMin.toDouble()) * 0.15
            plotMin = rawMin.toDouble() - pad
            plotMax = rawMax.toDouble() + pad
        }
    } else {
        val span = (rawMax - rawMin).toDouble()
        val pad = span * 0.12
        plotMin = rawMin.toDouble() - pad
        plotMax = rawMax.toDouble() + pad
    }

    val sampledIndices = rememberSampledIndices(points.size, maxPoints = 320)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(points.size) {
                    if (points.isEmpty()) return@pointerInput
                    fun indexFor(x: Float): Int {
                        if (points.size == 1) return 0
                        val ratio = (x / size.width.toFloat()).coerceIn(0f, 1f)
                        return (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                    }
                    detectTapGestures { offset ->
                        val next = indexFor(offset.x)
                        onScrub(if (selectedIndex == next) null else next)
                    }
                }
                .pointerInput(points.size) {
                    if (points.isEmpty()) return@pointerInput
                    fun indexFor(x: Float): Int {
                        if (points.size == 1) return 0
                        val ratio = (x / size.width.toFloat()).coerceIn(0f, 1f)
                        return (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> onScrub(indexFor(offset.x)) },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            onScrub(indexFor(change.position.x))
                        },
                        onDragEnd = { onScrub(null) },
                        onDragCancel = { onScrub(null) },
                    )
                },
        ) {
            if (points.isEmpty()) return@Canvas
            val w = size.width
            val h = size.height
            val padX = 6.dp.toPx()
            val topPad = 14.dp.toPx()
            val bottomPad = 12.dp.toPx()
            val plotW = (w - padX * 2f).coerceAtLeast(1f)
            val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)
            val span = (plotMax - plotMin).coerceAtLeast(1e-6)

            fun xOf(index: Int): Float = if (points.size == 1) {
                padX + plotW / 2f
            } else {
                padX + (index.toFloat() / points.lastIndex.toFloat()) * plotW
            }

            fun yOf(value: Long): Float {
                val ratio = ((value.toDouble() - plotMin) / span).toFloat().coerceIn(0f, 1f)
                return topPad + plotH * (1f - ratio)
            }

            // 顶部 / 中部 / 底部参考线
            listOf(0f, 0.5f, 1f).forEach { fraction ->
                val y = topPad + plotH * fraction
                drawLine(
                    color = gridColor,
                    start = Offset(padX, y),
                    end = Offset(w - padX, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            // 正负跨零时绘制零轴虚线
            val crossesZero = rawMin < 0L && rawMax > 0L
            val zeroY = yOf(0L)
            if (crossesZero) {
                drawLine(
                    color = zeroColor,
                    start = Offset(padX, zeroY),
                    end = Offset(w - padX, zeroY),
                    strokeWidth = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
                )
            }

            val baselineY = if (crossesZero) zeroY else topPad + plotH
            val linePath = Path()
            val fillPath = Path()

            sampledIndices.forEachIndexed { pos, idx ->
                val x = xOf(idx)
                val y = yOf(values[idx])
                if (pos == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, baselineY)
                    fillPath.lineTo(x, y)
                } else {
                    linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }

            val lastX = xOf(sampledIndices.last())
            if (sampledIndices.size == 1) {
                // 单点绘制居中短横线 + 圆点
                val y = yOf(values[0])
                drawLine(
                    color = lineColor,
                    start = Offset(padX, y),
                    end = Offset(w - padX, y),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            } else {
                fillPath.lineTo(lastX, baselineY)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = 0.20f),
                            lineColor.copy(alpha = 0.01f),
                        ),
                        startY = topPad,
                        endY = topPad + plotH,
                    ),
                )

                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(
                        width = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            // 选中点或终点指示器
            val highlightIdx = selectedIndex?.coerceIn(0, points.lastIndex) ?: points.lastIndex
            val hx = xOf(highlightIdx)
            val hy = yOf(values[highlightIdx])

            if (selectedIndex != null) {
                drawLine(
                    color = lineColor.copy(alpha = 0.45f),
                    start = Offset(hx, topPad),
                    end = Offset(hx, topPad + plotH),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
                )
            }

            drawCircle(
                color = lineColor.copy(alpha = 0.22f),
                radius = (if (selectedIndex != null) 8.dp else 6.dp).toPx(),
                center = Offset(hx, hy),
            )
            drawCircle(
                color = lineColor,
                radius = (if (selectedIndex != null) 4.5.dp else 3.5.dp).toPx(),
                center = Offset(hx, hy),
            )
            drawCircle(
                color = dotCenter,
                radius = 2.dp.toPx(),
                center = Offset(hx, hy),
            )
        }

        if (points.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            val formatter = if (points.size > 180) yearMonthDateFormat else shortDateFormat
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = points.first().date.format(formatter),
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 11.sp),
                )
                if (points.size >= 3) {
                    Text(
                        text = points[points.size / 2].date.format(formatter),
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 11.sp),
                    )
                }
                Text(
                    text = points.last().date.format(formatter),
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 11.sp),
                )
            }
        }
    }
}

private fun rememberSampledIndices(total: Int, maxPoints: Int): List<Int> {
    if (total <= 0) return emptyList()
    if (total <= maxPoints) return (0 until total).toList()
    val result = ArrayList<Int>(maxPoints)
    val step = (total - 1).toDouble() / (maxPoints - 1).toDouble()
    var prev = -1
    for (i in 0 until maxPoints) {
        val idx = (i * step).roundToInt().coerceIn(0, total - 1)
        if (idx != prev) {
            result.add(idx)
            prev = idx
        }
    }
    if (result.last() != total - 1) result.add(total - 1)
    return result
}
