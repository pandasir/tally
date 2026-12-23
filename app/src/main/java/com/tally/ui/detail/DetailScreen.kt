package com.tally.ui.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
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
import com.tally.data.db.TxnKind
import com.tally.domain.formatMinor
import com.tally.ui.components.ScreenHeader
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.components.TxnListItem
import com.tally.ui.components.TxnRow
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialog
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogAction
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogActionVariant
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogCancel
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogFooter
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogHeader
import zed.rainxch.rikkaui.components.ui.badge.Badge
import zed.rainxch.rikkaui.components.ui.badge.BadgeVariant
import zed.rainxch.rikkaui.components.ui.input.Input
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DetailScreen(viewModel: DetailViewModel) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors
    var pendingDelete by remember { mutableStateOf<TxnRow?>(null) }
    val totalCount = state.groups.sumOf { it.rows.size }

    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
            ScreenHeader(
                title = "明细",
                subtitle = "全部流水",
            ) {
                Badge(text = "$totalCount 笔", variant = BadgeVariant.Outline)
            }

            Spacer(Modifier.height(12.dp))

            Input(
                value = state.query,
                onValueChange = viewModel::search,
                modifier = Modifier.fillMaxWidth(),
                placeholder = "搜索分类 / 账户",
                leadingIcon = Icons.Default.Search,
                clearable = true,
                onClear = { viewModel.search("") },
                style = TextStyle(fontSize = 14.sp),
            )
        }

        if (state.groups.isEmpty()) {
            TallyCard(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = if (state.query.isBlank()) "还没有记录" else "没有匹配的记录",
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
                                    onClick = {},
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
