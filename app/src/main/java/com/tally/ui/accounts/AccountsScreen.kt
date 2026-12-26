package com.tally.ui.accounts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.domain.formatMinor
import com.tally.ui.components.CategoryBadge
import com.tally.ui.components.NetWorthCard
import com.tally.ui.components.ScreenHeader
import com.tally.ui.components.SectionTitle
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.components.accountVisual
import com.tally.ui.components.money
import com.tally.ui.theme.negativeColor
import zed.rainxch.rikkaui.components.ui.badge.Badge
import zed.rainxch.rikkaui.components.ui.badge.BadgeVariant
import zed.rainxch.rikkaui.components.ui.button.Button
import zed.rainxch.rikkaui.components.ui.button.ButtonSize
import zed.rainxch.rikkaui.components.ui.button.ButtonVariant
import zed.rainxch.rikkaui.components.ui.button.IconButton
import zed.rainxch.rikkaui.components.ui.progress.Progress
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    onEdit: (Long) -> Unit = {},
    onAdd: () -> Unit = {},
    onOpenNetWorthTrend: () -> Unit = {},
    onRepay: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors
    var showArchived by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 122.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(
                title = "账户",
                subtitle = "资产与负债",
            ) {
                IconButton(
                    icon = Icons.Default.Add,
                    contentDescription = "添加账户",
                    onClick = onAdd,
                    variant = ButtonVariant.Outline,
                )
            }
        }

        item { NetWorthCard(state.netWorth, onClick = onOpenNetWorthTrend) }

        item {
            SectionTitle(
                title = "资产",
                modifier = Modifier.padding(top = 2.dp),
            ) {
                Badge(text = "${state.assets.size} 个", variant = BadgeVariant.Outline)
            }
        }

        item {
            TallyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
                if (state.assets.isEmpty()) {
                    Text(
                        text = "还没有资产账户",
                        variant = TextVariant.Muted,
                        modifier = Modifier.padding(vertical = 10.dp),
                        style = TextStyle(fontSize = 14.sp),
                    )
                } else {
                    state.assets.forEachIndexed { index, row ->
                        if (index > 0) TallyDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onEdit(row.account.id) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryBadge(accountVisual(row.account), size = 38.dp, emojiSize = 17.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = row.account.name,
                                variant = TextVariant.P,
                                color = colors.onBackground,
                                modifier = Modifier.weight(1f),
                                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                            )
                            Text(
                                text = money(row.amountMinor),
                                variant = TextVariant.P,
                                color = colors.onBackground,
                                style = TextStyle(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "›",
                                variant = TextVariant.Muted,
                                style = TextStyle(fontSize = 16.sp),
                            )
                        }
                    }
                }
            }
        }

        item {
            SectionTitle(
                title = "负债",
                modifier = Modifier.padding(top = 2.dp),
            ) {
                if (state.liabilities.isNotEmpty()) {
                    Badge(text = "${state.liabilities.size} 个", variant = BadgeVariant.Outline)
                }
            }
        }

        if (state.liabilities.isEmpty()) {
            item {
                TallyCard {
                    Text(
                        text = "没有负债，挺好",
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 14.sp),
                    )
                }
            }
        } else {
            items(state.liabilities, key = { it.account.id }) { row ->
                LiabilityCard(
                    row = row,
                    onClick = { onEdit(row.account.id) },
                    onRepay = { onRepay(row.account.id) },
                )
            }
        }

        if (state.archived.isNotEmpty()) {
            item {
                TallyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showArchived = !showArchived }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "已归档账户（${state.archived.size}）",
                            variant = TextVariant.P,
                            color = colors.onMuted,
                            modifier = Modifier.weight(1f),
                            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        )
                        Text(
                            text = if (showArchived) "收起 ▴" else "展开 ▾",
                            variant = TextVariant.Muted,
                            style = TextStyle(fontSize = 12.sp),
                        )
                    }
                    if (showArchived) {
                        Spacer(Modifier.height(6.dp))
                        state.archived.forEachIndexed { index, row ->
                            TallyDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CategoryBadge(accountVisual(row.account), size = 36.dp, emojiSize = 16.sp)
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.account.name,
                                        variant = TextVariant.P,
                                        color = colors.onBackground,
                                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                                    )
                                    Text(
                                        text = if (row.account.type.isLiability) {
                                            "历史欠款 ${money(row.amountMinor)}"
                                        } else {
                                            "历史余额 ${money(row.amountMinor)}"
                                        },
                                        variant = TextVariant.Muted,
                                        style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                                    )
                                }
                                Button(
                                    text = "恢复",
                                    onClick = { viewModel.restoreAccount(row.account.id) },
                                    variant = ButtonVariant.Outline,
                                    size = ButtonSize.Sm,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiabilityCard(
    row: AccountRow,
    onClick: () -> Unit,
    onRepay: () -> Unit,
) {
    val colors = RikkaTheme.colors
    TallyCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(accountVisual(row.account), size = 40.dp, emojiSize = 17.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = row.account.name,
                    variant = TextVariant.P,
                    color = colors.onBackground,
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                )
                Text(
                    text = "欠款",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 12.sp),
                )
            }
            Text(
                text = money(row.amountMinor),
                variant = TextVariant.P,
                color = negativeColor(),
                style = TextStyle(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
            )
            Spacer(Modifier.width(10.dp))
            Button(
                text = "还款",
                onClick = onRepay,
                variant = ButtonVariant.Outline,
                size = ButtonSize.Sm,
            )
        }

        val limit = row.creditLimit
        if (limit != null && limit > 0) {
            val used = (row.amountMinor.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
            Spacer(Modifier.height(12.dp))
            Progress(
                progress = used,
                trackColor = colors.muted,
                fillColor = if (used > 0.8f) colors.destructive else colors.primary,
                height = 6.dp,
            )
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(
                    text = "可用 " + formatMinor(row.availableMinor ?: 0L),
                    variant = TextVariant.Muted,
                    modifier = Modifier.weight(1f),
                    style = TextStyle(fontSize = 12.sp),
                )
                Text(
                    text = buildString {
                        row.billDay?.let { append("账单日 ").append(it).append(" 号") }
                        if (row.billDay != null && row.dueDay != null) append(" · ")
                        row.dueDay?.let { append("还款日 ").append(it).append(" 号") }
                    },
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 12.sp),
                )
            }
        } else if (row.billDay != null || row.dueDay != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = buildString {
                    row.billDay?.let { append("账单日 ").append(it).append(" 号") }
                    if (row.billDay != null && row.dueDay != null) append(" · ")
                    row.dueDay?.let { append("还款日 ").append(it).append(" 号") }
                },
                variant = TextVariant.Muted,
                style = TextStyle(fontSize = 12.sp),
            )
        }
    }
}
