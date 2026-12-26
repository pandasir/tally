package com.tally.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.domain.AssetMetric
import com.tally.domain.CategoryBreakdownItem
import com.tally.domain.StatsGranularity
import com.tally.domain.StatsTab
import com.tally.domain.TrendRange
import com.tally.domain.formatMinor
import com.tally.ui.components.BarBucket
import com.tally.ui.components.CategoryBadge
import com.tally.ui.components.DonutChart
import com.tally.ui.components.DonutSlice
import com.tally.ui.components.GroupedBarChart
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.components.TrendLineChart
import com.tally.ui.components.Visual
import com.tally.ui.components.categoryVisual
import com.tally.ui.components.money
import com.tally.ui.theme.negativeColor
import com.tally.ui.theme.positiveColor
import com.tally.ui.theme.tallyChartPalette
import zed.rainxch.rikkaui.components.ui.badge.Badge
import zed.rainxch.rikkaui.components.ui.badge.BadgeSize
import zed.rainxch.rikkaui.components.ui.badge.BadgeVariant
import zed.rainxch.rikkaui.components.ui.button.ButtonVariant
import zed.rainxch.rikkaui.components.ui.button.IconButton
import zed.rainxch.rikkaui.components.ui.progress.Progress
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val fullDateFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)

@Composable
fun StatsScreen(
    viewModel: StatsViewModel,
    onClose: () -> Unit,
    onOpenCategoryDetail: (YearMonth, StatsGranularity, BreakdownKind, Long) -> Unit = { _, _, _, _ -> },
) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 20.dp, top = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onClose,
                variant = ButtonVariant.Ghost,
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "统计",
                variant = TextVariant.H4,
                color = colors.onBackground,
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
        }

        Box(modifier = Modifier.padding(horizontal = 20.dp)) {
            SegmentedBar(
                options = listOf(StatsTab.FLOW to "收支", StatsTab.ASSETS to "资产"),
                selected = state.selection.tab,
                onSelect = viewModel::setTab,
            )
        }

        Spacer(Modifier.height(10.dp))

        when (state.selection.tab) {
            StatsTab.FLOW -> FlowTabContent(
                state = state,
                viewModel = viewModel,
                onCategoryClick = { categoryId ->
                    onOpenCategoryDetail(
                        state.selection.selectedMonth,
                        state.selection.granularity,
                        state.selection.breakdownKind,
                        categoryId,
                    )
                },
            )
            StatsTab.ASSETS -> AssetsTabContent(state = state, viewModel = viewModel)
        }
    }
}

@Composable
private fun FlowTabContent(
    state: StatsUiState,
    viewModel: StatsViewModel,
    onCategoryClick: (Long) -> Unit,
) {
    val selection = state.selection
    val periodLabel = when (selection.granularity) {
        StatsGranularity.MONTH -> "${selection.selectedMonth.year}年${selection.selectedMonth.monthValue}月"
        StatsGranularity.YEAR -> "${selection.selectedMonth.year}年"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(modifier = Modifier.width(126.dp)) {
                    SegmentedBar(
                        options = listOf(
                            StatsGranularity.MONTH to "按月",
                            StatsGranularity.YEAR to "按年",
                        ),
                        selected = selection.granularity,
                        onSelect = viewModel::setGranularity,
                    )
                }
                Spacer(Modifier.weight(1f))
                PeriodStepper(
                    label = periodLabel,
                    onPrev = viewModel::prevPeriod,
                    onNext = viewModel::nextPeriod,
                )
            }
        }

        item {
            PeriodSummaryCard(
                income = state.periodStats.income,
                expense = state.periodStats.expense,
                balance = state.periodStats.balance,
                avgExpense = state.periodStats.avgExpense,
                avgLabel = if (selection.granularity == StatsGranularity.MONTH) "日均支出" else "月均支出",
            )
        }

        item {
            MonthlyTrendCard(
                state = state,
                onSelectBucket = viewModel::selectBucket,
            )
        }

        item {
            BreakdownSectionCard(
                kind = selection.breakdownKind,
                items = state.activeBreakdown,
                total = if (selection.breakdownKind == BreakdownKind.EXPENSE) {
                    state.periodStats.expense
                } else {
                    state.periodStats.income
                },
                onKindChange = viewModel::setBreakdownKind,
                onCategoryClick = onCategoryClick,
            )
        }
    }
}

@Composable
private fun PeriodStepper(
    label: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = RikkaTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
            contentDescription = "上一周期",
            onClick = onPrev,
            variant = ButtonVariant.Ghost,
        )
        Text(
            text = label,
            variant = TextVariant.P,
            color = colors.onBackground,
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
        )
        IconButton(
            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "下一周期",
            onClick = onNext,
            variant = ButtonVariant.Ghost,
        )
    }
}

@Composable
private fun PeriodSummaryCard(
    income: Long,
    expense: Long,
    balance: Long,
    avgExpense: Long,
    avgLabel: String,
) {
    val colors = RikkaTheme.colors
    TallyCard(contentPadding = PaddingValues(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SummaryMetric(
                label = "支出",
                value = money(expense),
                valueColor = colors.onBackground,
                modifier = Modifier.weight(1f),
            )
            SummaryMetric(
                label = "收入",
                value = "+" + money(income),
                valueColor = positiveColor(),
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        TallyDivider()
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val balanceText = when {
                balance > 0L -> "+" + money(balance)
                else -> money(balance)
            }
            SummaryMetric(
                label = "结余",
                value = balanceText,
                valueColor = when {
                    balance > 0L -> positiveColor()
                    balance < 0L -> negativeColor()
                    else -> colors.onBackground
                },
                modifier = Modifier.weight(1f),
            )
            SummaryMetric(
                label = avgLabel,
                value = money(avgExpense),
                valueColor = colors.onMuted,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            variant = TextVariant.Muted,
            style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
        )
        Text(
            text = value,
            variant = TextVariant.P,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontSize = 16.sp,
                lineHeight = 22.sp,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
        )
    }
}

@Composable
private fun MonthlyTrendCard(
    state: StatsUiState,
    onSelectBucket: (Int) -> Unit,
) {
    val colors = RikkaTheme.colors
    val title = if (state.selection.granularity == StatsGranularity.MONTH) {
        "近 6 个月对比"
    } else {
        "${state.selection.selectedMonth.year} 年各月对比"
    }
    val buckets = state.monthlyTrend.map {
        BarBucket(
            label = "${it.yearMonth.monthValue}月",
            incomeMinor = it.income,
            expenseMinor = it.expense,
        )
    }

    TallyCard(contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                variant = TextVariant.P,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            )
            LegendDot(color = positiveColor(), label = "收入")
            Spacer(Modifier.width(10.dp))
            LegendDot(color = colors.primary, label = "支出")
        }
        Spacer(Modifier.height(14.dp))
        GroupedBarChart(
            buckets = buckets,
            selectedIndex = state.selectedBucketIndex,
            onSelect = onSelectBucket,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "点击柱组可切换至对应月份",
            variant = TextVariant.Muted,
            style = TextStyle(fontSize = 11.sp),
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            variant = TextVariant.Muted,
            style = TextStyle(fontSize = 11.sp),
        )
    }
}

@Composable
private fun BreakdownSectionCard(
    kind: BreakdownKind,
    items: List<CategoryBreakdownItem>,
    total: Long,
    onKindChange: (BreakdownKind) -> Unit,
    onCategoryClick: (Long) -> Unit,
) {
    val colors = RikkaTheme.colors
    val palette = tallyChartPalette()

    TallyCard(contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "分类构成",
                variant = TextVariant.P,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            )
            Box(modifier = Modifier.width(120.dp)) {
                SegmentedBar(
                    options = listOf(
                        BreakdownKind.EXPENSE to "支出",
                        BreakdownKind.INCOME to "收入",
                    ),
                    selected = kind,
                    onSelect = onKindChange,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        if (total <= 0L || items.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CategoryBadge(
                    visual = Visual("🍃", colors.onMuted),
                    size = 44.dp,
                    emojiSize = 20.sp,
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (kind == BreakdownKind.EXPENSE) "该周期暂无支出" else "该周期暂无收入",
                        variant = TextVariant.P,
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    )
                    Text(
                        text = "切换周期或记一笔后这里会展示排行",
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 12.sp),
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                DonutChart(
                    slices = items.mapIndexed { index, item ->
                        DonutSlice(
                            value = item.amountMinor.toFloat(),
                            color = palette[index % palette.size],
                        )
                    },
                    modifier = Modifier.size(136.dp),
                    stroke = 14.dp,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (kind == BreakdownKind.EXPENSE) "总支出" else "总收入",
                            variant = TextVariant.Muted,
                            style = TextStyle(fontSize = 11.sp),
                        )
                        Text(
                            text = formatMinor(total),
                            variant = TextVariant.P,
                            color = colors.onBackground,
                            style = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            items.forEachIndexed { index, item ->
                if (index > 0) TallyDivider()
                val sliceColor = palette[index % palette.size]
                val pct = (item.fraction * 100).roundToInt()
                val pctText = if (pct == 0 && item.fraction > 0f) "<1%" else "$pct%"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCategoryClick(item.accountId) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CategoryBadge(
                        visual = categoryVisual(item.name),
                        size = 36.dp,
                        emojiSize = 16.sp,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.name,
                                variant = TextVariant.P,
                                color = colors.onBackground,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                            )
                            Text(
                                text = pctText,
                                variant = TextVariant.Muted,
                                style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = formatMinor(item.amountMinor),
                                variant = TextVariant.P,
                                color = colors.onBackground,
                                style = TextStyle(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Progress(
                            progress = item.fraction.coerceIn(0f, 1f),
                            trackColor = colors.muted,
                            fillColor = sliceColor,
                            height = 4.dp,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssetsTabContent(
    state: StatsUiState,
    viewModel: StatsViewModel,
) {
    val colors = RikkaTheme.colors
    val selection = state.selection
    val metric = selection.assetMetric
    val series = state.netWorthSeries
    val summary = series.summary
    val inspected = state.inspectedPoint
    val displayValue = inspected?.valueFor(metric) ?: summary.end
    val headerDateLabel = inspected?.date?.format(fullDateFormat) ?: "截至 ${state.today.format(fullDateFormat)}"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SegmentedBar(
                options = TrendRange.entries.map { it to it.label },
                selected = selection.trendRange,
                onSelect = viewModel::setTrendRange,
            )
        }

        item {
            TallyCard(contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = metric.label,
                        variant = TextVariant.Muted,
                        modifier = Modifier.weight(1f),
                        style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    )
                    Badge(
                        text = headerDateLabel,
                        variant = BadgeVariant.Outline,
                        size = BadgeSize.Sm,
                    )
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = money(displayValue),
                    variant = TextVariant.H1,
                    color = colors.onBackground,
                    style = TextStyle(
                        fontSize = 30.sp,
                        lineHeight = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-1).sp,
                        fontFeatureSettings = "tnum",
                    ),
                )

                Spacer(Modifier.height(6.dp))

                if (inspected != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "资产 ${money(inspected.assets)}",
                            variant = TextVariant.Muted,
                            style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "负债 ${money(inspected.liabilities)}",
                            variant = TextVariant.Muted,
                            style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                        )
                        Text(
                            text = "净资产 ${money(inspected.net)}",
                            variant = TextVariant.Muted,
                            style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                        )
                    }
                } else {
                    DeltaBadgeRow(delta = summary.delta, ratio = summary.deltaRatio)
                }

                Spacer(Modifier.height(14.dp))

                SegmentedBar(
                    options = AssetMetric.entries.map { it to it.label },
                    selected = metric,
                    onSelect = viewModel::setAssetMetric,
                )

                Spacer(Modifier.height(14.dp))

                TrendLineChart(
                    points = series.points,
                    metric = metric,
                    selectedIndex = selection.scrubbedIndex,
                    onScrub = viewModel::setScrubbedIndex,
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "按住并左右拖动可查看每日明细",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 11.sp),
                )
            }
        }

        item {
            TallyCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "区间概览（${metric.label}）",
                    variant = TextVariant.P,
                    color = colors.onBackground,
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SummaryMetric("期初", money(summary.start), colors.onBackground, Modifier.weight(1f))
                    SummaryMetric("期末", money(summary.end), colors.onBackground, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                TallyDivider()
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SummaryMetric("最高", money(summary.max), colors.onBackground, Modifier.weight(1f))
                    SummaryMetric("最低", money(summary.min), colors.onBackground, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DeltaBadgeRow(delta: Long, ratio: Double?) {
    val colors = RikkaTheme.colors
    val color = when {
        delta > 0L -> positiveColor()
        delta < 0L -> negativeColor()
        else -> colors.onMuted
    }
    val deltaText = when {
        delta > 0L -> "+" + money(delta)
        else -> money(delta)
    }
    val pctText = if (ratio == null) {
        "--"
    } else {
        val pct = ratio * 100.0
        val sign = if (pct > 0.0) "+" else ""
        String.format(Locale.US, "%s%.1f%%", sign, pct)
    }

    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "区间变动 $deltaText",
            variant = TextVariant.Small,
            color = color,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
        )
        Text(
            text = "($pctText)",
            variant = TextVariant.Muted,
            color = color,
            style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun <T> SegmentedBar(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RikkaTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RikkaTheme.shapes.md)
            .background(colors.muted)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (value, label) ->
            val isSelected = selected == value
            val shape = RikkaTheme.shapes.sm
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .then(
                        if (isSelected) {
                            Modifier.shadow(
                                elevation = 1.dp,
                                shape = shape,
                                ambientColor = Color.Black.copy(alpha = 0.08f),
                                spotColor = Color.Black.copy(alpha = 0.08f),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clip(shape)
                    .background(if (isSelected) colors.background else Color.Transparent)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    variant = TextVariant.Small,
                    color = if (isSelected) colors.onBackground else colors.onMuted,
                    maxLines = 1,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            }
        }
    }
}
