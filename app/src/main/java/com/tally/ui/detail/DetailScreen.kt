package com.tally.ui.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.data.db.TxnKind
import com.tally.domain.formatMinor
import com.tally.ui.components.ScreenHeader
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.components.TxnListItem
import com.tally.ui.components.TxnRow
import com.tally.ui.components.money
import com.tally.ui.theme.positiveColor
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialog
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogAction
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogActionVariant
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogCancel
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogFooter
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogHeader
import zed.rainxch.rikkaui.components.ui.badge.Badge
import zed.rainxch.rikkaui.components.ui.badge.BadgeVariant
import zed.rainxch.rikkaui.components.ui.button.Button
import zed.rainxch.rikkaui.components.ui.button.ButtonSize
import zed.rainxch.rikkaui.components.ui.button.ButtonVariant
import zed.rainxch.rikkaui.components.ui.button.IconButton
import zed.rainxch.rikkaui.components.ui.dialog.Dialog
import zed.rainxch.rikkaui.components.ui.icon.Icon as RikkaIcon
import zed.rainxch.rikkaui.components.ui.input.Input
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

private enum class FilterPicker { KIND, ACCOUNT, CATEGORY }

private fun kindLabel(kind: TxnKind): String = when (kind) {
    TxnKind.EXPENSE -> "支出"
    TxnKind.INCOME -> "收入"
    TxnKind.TRANSFER -> "转账"
    TxnKind.ADJUST -> "调整"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DetailScreen(
    viewModel: DetailViewModel,
    onEditTxn: (Long) -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors
    var pendingDelete by remember { mutableStateOf<TxnRow?>(null) }
    var activePicker by remember { mutableStateOf<FilterPicker?>(null) }
    val filter = state.filter

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
            ScreenHeader(
                title = "明细",
                subtitle = when (filter.periodMode) {
                    DetailPeriodMode.ALL -> "全部流水"
                    DetailPeriodMode.MONTH -> "${filter.yearMonth.year}年${filter.yearMonth.monthValue}月"
                    DetailPeriodMode.YEAR -> "${filter.yearMonth.year}年"
                },
            ) {
                Badge(text = "${state.totalCount} 笔", variant = BadgeVariant.Outline)
            }

            Spacer(Modifier.height(10.dp))

            Input(
                value = state.query,
                onValueChange = viewModel::search,
                modifier = Modifier.fillMaxWidth(),
                placeholder = "搜索分类 / 账户 / 商户 / 备注",
                leadingIcon = Icons.Default.Search,
                clearable = true,
                onClear = { viewModel.search("") },
                style = TextStyle(fontSize = 14.sp),
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DetailPeriodMode.entries.forEach { mode ->
                    FilterChip(
                        label = mode.label,
                        selected = filter.periodMode == mode,
                        onClick = { viewModel.setPeriodMode(mode) },
                    )
                }
                FilterChip(
                    label = filter.kind?.let(::kindLabel) ?: "类型 ▾",
                    selected = filter.kind != null,
                    onClick = { activePicker = FilterPicker.KIND },
                )
                FilterChip(
                    label = state.accountName(filter.accountId) ?: "账户 ▾",
                    selected = filter.accountId != null,
                    onClick = { activePicker = FilterPicker.ACCOUNT },
                )
                FilterChip(
                    label = state.categoryName(filter.categoryId) ?: "分类 ▾",
                    selected = filter.categoryId != null,
                    onClick = { activePicker = FilterPicker.CATEGORY },
                )
                if (filter.hasAnyFilter) {
                    FilterChip(
                        label = "清除",
                        selected = false,
                        onClick = viewModel::clearFilters,
                    )
                }
            }

            if (filter.periodMode != DetailPeriodMode.ALL) {
                Spacer(Modifier.height(4.dp))
                val label = if (filter.periodMode == DetailPeriodMode.MONTH) {
                    "${filter.yearMonth.year}年${filter.yearMonth.monthValue}月"
                } else {
                    "${filter.yearMonth.year}年"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    IconButton(
                        icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "上一周期",
                        onClick = viewModel::prevPeriod,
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
                        onClick = viewModel::nextPeriod,
                        variant = ButtonVariant.Ghost,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            TallyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "收入 +${money(state.subtotal.incomeMinor)}",
                        variant = TextVariant.Small,
                        color = positiveColor(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "支出 ${money(state.subtotal.expenseMinor)}",
                        variant = TextVariant.Small,
                        color = colors.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                    )
                }
            }
        }

        if (state.groups.isEmpty()) {
            TallyCard(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = if (filter.hasAnyFilter) "没有匹配的记录" else "还没有记录",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 14.sp),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 122.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            state.groups.forEach { group ->
                item(key = "header-" + group.key) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 2.dp, end = 2.dp, top = 10.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = group.label,
                            variant = TextVariant.Muted,
                            modifier = Modifier.weight(1f),
                            style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
                        )
                        val total = group.rows
                            .filter { it.kind == TxnKind.EXPENSE }
                            .sumOf { it.amountMinor }
                        if (total > 0) {
                            Text(
                                text = "支出 " + formatMinor(total),
                                variant = TextVariant.Muted,
                                style = TextStyle(fontSize = 12.sp, lineHeight = 16.sp),
                            )
                        }
                    }
                }

                item(key = "card-" + group.key) {
                    TallyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
                        group.rows.forEachIndexed { index, row ->
                            if (index > 0) TallyDivider()
                            Column(
                                Modifier.combinedClickable(
                                    onClick = { onEditTxn(row.id) },
                                    onLongClick = { pendingDelete = row },
                                ),
                            ) {
                                TxnListItem(row = row)
                            }
                        }
                    }
                }
            }
        }
    }

    activePicker?.let { picker ->
        when (picker) {
            FilterPicker.KIND -> OptionPickerDialog(
                title = "筛选类型",
                options = listOf(null to "全部类型") + TxnKind.entries.map { it to kindLabel(it) },
                selected = filter.kind,
                onPick = {
                    viewModel.setKind(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null },
            )
            FilterPicker.ACCOUNT -> OptionPickerDialog(
                title = "筛选账户",
                options = listOf(null to "全部账户") + state.fundAccounts.map { it.id to it.name },
                selected = filter.accountId,
                onPick = {
                    viewModel.setAccount(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null },
            )
            FilterPicker.CATEGORY -> OptionPickerDialog(
                title = "筛选分类",
                options = listOf(null to "全部分类") + state.categories.map { it.id to it.name },
                selected = filter.categoryId,
                onPick = {
                    viewModel.setCategory(it)
                    activePicker = null
                },
                onDismiss = { activePicker = null },
            )
        }
    }

    pendingDelete?.let { row ->
        AlertDialog(
            open = true,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                viewModel.delete(row.id)
                pendingDelete = null
            },
        ) {
            AlertDialogHeader(
                title = "删除这笔记录？",
                description = "${row.title}  ${row.amountText}",
            )
            AlertDialogFooter {
                AlertDialogCancel(onClick = { pendingDelete = null }, text = "取消")
                AlertDialogAction(
                    text = "删除",
                    onClick = {
                        viewModel.delete(row.id)
                        pendingDelete = null
                    },
                    variant = AlertDialogActionVariant.Destructive,
                )
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = RikkaTheme.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) colors.primary else colors.surface)
            .border(1.dp, if (selected) colors.primary else colors.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            variant = TextVariant.Small,
            color = if (selected) colors.onPrimary else colors.onBackground,
            maxLines = 1,
            style = TextStyle(fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
        )
    }
}

@Composable
private fun <T> OptionPickerDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = RikkaTheme.colors
    Dialog(open = true, onDismiss = onDismiss, label = title) {
        Text(
            text = title,
            variant = TextVariant.H4,
            color = colors.onBackground,
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        )
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            options.forEachIndexed { index, (value, label) ->
                if (index > 0) TallyDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(value) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        variant = TextVariant.P,
                        color = colors.onBackground,
                        modifier = Modifier.weight(1f),
                        style = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = if (value == selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                    )
                    if (value == selected) {
                        RikkaIcon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "已选中",
                            tint = colors.onBackground,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            text = "关闭",
            onClick = onDismiss,
            variant = ButtonVariant.Outline,
            size = ButtonSize.Default,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
