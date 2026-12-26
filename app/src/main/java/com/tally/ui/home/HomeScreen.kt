package com.tally.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.domain.StatsTab
import com.tally.domain.formatMinor
import com.tally.ui.components.CategoryBadge
import com.tally.ui.components.DonutChart
import com.tally.ui.components.DonutSlice
import com.tally.ui.components.NetWorthCard
import com.tally.ui.components.SectionTitle
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.components.TxnListItem
import com.tally.ui.components.Visual
import com.tally.ui.components.money
import com.tally.ui.components.monthLabel
import com.tally.ui.theme.positiveColor
import com.tally.ui.theme.tallyChartPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import zed.rainxch.rikkaui.components.ui.badge.Badge
import zed.rainxch.rikkaui.components.ui.badge.BadgeVariant
import zed.rainxch.rikkaui.components.ui.button.Button
import zed.rainxch.rikkaui.components.ui.button.ButtonSize
import zed.rainxch.rikkaui.components.ui.button.ButtonVariant
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

private data class HomeGreeting(val greeting: String, val date: String)

private fun currentGreeting(): HomeGreeting {
    val now = Calendar.getInstance()
    val greeting = when (now.get(Calendar.HOUR_OF_DAY)) {
        in 5..11 -> "早上好"
        in 12..17 -> "下午好"
        else -> "晚上好"
    }
    val date = SimpleDateFormat("M月d日 EEEE", Locale.CHINA).format(Date())
    return HomeGreeting(greeting, date)
}

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onAdd: () -> Unit,
    onSeeAll: () -> Unit,
    onOpenStats: (StatsTab) -> Unit = {},
    onEditTxn: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val greeting = remember { currentGreeting() }
    val colors = RikkaTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 122.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${greeting.greeting} · ${greeting.date}",
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 13.sp, lineHeight = 18.sp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "我的账本",
                        variant = TextVariant.H1,
                        color = colors.onBackground,
                        style = TextStyle(
                            fontSize = 31.sp,
                            lineHeight = 36.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1).sp,
                        ),
                    )
                }
                Badge(text = monthLabel(), variant = BadgeVariant.Outline)
            }
        }

        item { NetWorthCard(state.netWorth, onClick = { onOpenStats(StatsTab.ASSETS) }) }

        item { MonthTiles(state) }

        item { BreakdownCard(state, onClick = { onOpenStats(StatsTab.FLOW) }) }

        item {
            SectionTitle(
                title = "最近记录",
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Text(
                    text = "全部明细 →",
                    variant = TextVariant.Small,
                    color = colors.onBackground,
                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onSeeAll)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        if (state.recent.isEmpty()) {
            item { EmptyRecentCard(onAdd) }
        } else {
            item {
                TallyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
                    state.recent.forEachIndexed { index, row ->
                        if (index > 0) TallyDivider()
                        TxnListItem(row = row, onClick = { onEditTxn(row.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun MonthTiles(state: HomeUiState) {
    val colors = RikkaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TallyCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            shape = RikkaTheme.shapes.lg,
        ) {
            Text(
                text = "本月支出",
                variant = TextVariant.Muted,
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = money(state.monthExpense),
                variant = TextVariant.H4,
                color = colors.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontSize = 19.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    fontFeatureSettings = "tnum",
                ),
            )
        }

        TallyCard(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            shape = RikkaTheme.shapes.lg,
        ) {
            Text(
                text = "本月收入",
                variant = TextVariant.Muted,
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "+" + money(state.monthIncome),
                variant = TextVariant.H4,
                color = positiveColor(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontSize = 19.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    fontFeatureSettings = "tnum",
                ),
            )
        }
    }
}

@Composable
private fun BreakdownCard(
    state: HomeUiState,
    onClick: () -> Unit,
) {
    val colors = RikkaTheme.colors
    val palette = tallyChartPalette()
    val cal = remember { Calendar.getInstance() }
    val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
    val dailyAverage = state.monthExpense / dayOfMonth

    TallyCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "支出构成",
                variant = TextVariant.P,
                modifier = Modifier.weight(1f),
                style = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
            )
            if (state.monthExpense > 0L) {
                Text(
                    text = "日均 ${formatMinor(dailyAverage)}",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = "统计 →",
                variant = TextVariant.Small,
                color = colors.onBackground,
                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
            )
        }

        Spacer(Modifier.height(10.dp))

        if (state.monthExpense <= 0L || state.breakdown.isEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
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
                        text = "本月还没有支出",
                        variant = TextVariant.P,
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    )
                    Text(
                        text = "记一笔后这里会出现分类占比",
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 12.sp),
                    )
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                DonutChart(
                    slices = state.breakdown.mapIndexed { index, item ->
                        DonutSlice(
                            value = item.amountMinor.toFloat(),
                            color = palette[index % palette.size],
                        )
                    },
                    modifier = Modifier.size(100.dp),
                    stroke = 11.dp,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "分类",
                            variant = TextVariant.Muted,
                            style = TextStyle(fontSize = 11.sp, lineHeight = 14.sp),
                        )
                        Text(
                            text = "${state.breakdown.size} 类",
                            variant = TextVariant.P,
                            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        )
                    }
                }

                Spacer(Modifier.width(16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    state.breakdown.take(4).forEachIndexed { index, item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(palette[index % palette.size]),
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    variant = TextVariant.P,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = TextStyle(
                                        fontSize = 13.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                                val pct = (item.fraction * 100).roundToInt()
                                Text(
                                    text = if (pct == 0 && item.fraction > 0f) "<1%" else "$pct%",
                                    variant = TextVariant.Muted,
                                    style = TextStyle(fontSize = 11.sp, lineHeight = 14.sp),
                                )
                            }
                            Text(
                                text = formatMinor(item.amountMinor),
                                variant = TextVariant.P,
                                color = colors.onBackground,
                                style = TextStyle(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                    if (state.breakdown.size > 4) {
                        Text(
                            text = "还有 ${state.breakdown.size - 4} 个分类",
                            variant = TextVariant.Muted,
                            style = TextStyle(fontSize = 11.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyRecentCard(onAdd: () -> Unit) {
    TallyCard {
        Text(
            text = "还没有记录",
            variant = TextVariant.P,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "点底部的 + 记下第一笔，首页会展示分类占比和最近流水。",
            variant = TextVariant.Muted,
            style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            text = "记下第一笔",
            onClick = onAdd,
            variant = ButtonVariant.Default,
            size = ButtonSize.Lg,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
