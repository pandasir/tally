package com.tally.ui.importing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.data.importing.BillSource
import com.tally.ui.components.CategoryBadge
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.components.accountVisual
import com.tally.ui.theme.negativeColor
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialog
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogAction
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogActionVariant
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogCancel
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogFooter
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogHeader
import zed.rainxch.rikkaui.components.ui.badge.Badge
import zed.rainxch.rikkaui.components.ui.badge.BadgeSize
import zed.rainxch.rikkaui.components.ui.badge.BadgeVariant
import zed.rainxch.rikkaui.components.ui.button.Button
import zed.rainxch.rikkaui.components.ui.button.ButtonSize
import zed.rainxch.rikkaui.components.ui.button.ButtonVariant
import zed.rainxch.rikkaui.components.ui.button.IconButton
import zed.rainxch.rikkaui.components.ui.dialog.Dialog
import zed.rainxch.rikkaui.components.ui.icon.Icon as RikkaIcon
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

@Composable
fun ImportMappingsScreen(
    viewModel: ImportMappingsViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors
    var pendingRebind by remember { mutableStateOf<ImportMappingItem?>(null) }
    var pendingDelete by remember { mutableStateOf<ImportMappingItem?>(null) }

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
                text = "支付方式映射",
                variant = TextVariant.H4,
                color = colors.onBackground,
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
        }

        if (state.items.isEmpty()) {
            TallyCard(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "暂无已保存的映射",
                    variant = TextVariant.P,
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "导入支付宝或微信账单时手动绑定的支付方式会显示在这里，方便后续改绑或清理。",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = "修改或删除仅影响后续账单导入，不会自动改写已导入的历史记录。",
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                    )
                }

                items(
                    items = state.items,
                    key = { "${it.mapping.source}::${it.mapping.rawMethodName}" },
                ) { item ->
                    val sourceLabel = runCatching { BillSource.valueOf(item.mapping.source).label }
                        .getOrDefault(item.mapping.source)
                    TallyCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Badge(text = sourceLabel, variant = BadgeVariant.Outline, size = BadgeSize.Sm)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = item.mapping.rawMethodName,
                                variant = TextVariant.P,
                                color = colors.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = buildString {
                                    append("绑定至：")
                                    append(item.accountName)
                                    if (item.accountArchived) append("（已归档）")
                                },
                                variant = TextVariant.Muted,
                                color = if (item.accountArchived) negativeColor() else colors.onMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                                style = TextStyle(fontSize = 12.sp),
                            )
                            Button(
                                text = "删除",
                                onClick = { pendingDelete = item },
                                enabled = !state.busy,
                                variant = ButtonVariant.Outline,
                                size = ButtonSize.Sm,
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                text = "改绑",
                                onClick = { pendingRebind = item },
                                enabled = !state.busy,
                                variant = ButtonVariant.Default,
                                size = ButtonSize.Sm,
                            )
                        }
                    }
                }
            }
        }
    }

    pendingRebind?.let { item ->
        Dialog(open = true, onDismiss = { pendingRebind = null }, label = "改绑账户") {
            Text(
                text = "改绑「${item.mapping.rawMethodName}」",
                variant = TextVariant.H4,
                color = colors.onBackground,
                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
            )
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                state.activeFundAccounts.forEachIndexed { index, account ->
                    if (index > 0) TallyDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.rebind(item.mapping.source, item.mapping.rawMethodName, account.id)
                                pendingRebind = null
                            }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CategoryBadge(accountVisual(account), size = 34.dp, emojiSize = 15.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = account.name,
                            variant = TextVariant.P,
                            color = colors.onBackground,
                            modifier = Modifier.weight(1f),
                            style = TextStyle(
                                fontSize = 15.sp,
                                fontWeight = if (account.id == item.mapping.accountId) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                },
                            ),
                        )
                        if (account.id == item.mapping.accountId) {
                            RikkaIcon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "当前绑定",
                                tint = colors.onBackground,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(
                text = "取消",
                onClick = { pendingRebind = null },
                variant = ButtonVariant.Outline,
                size = ButtonSize.Default,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            open = true,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                viewModel.delete(item.mapping.source, item.mapping.rawMethodName)
            },
        ) {
            AlertDialogHeader(
                title = "删除这条映射？",
                description = "删除后，下次导入包含「${item.mapping.rawMethodName}」的账单时会重新提示绑定。",
            )
            AlertDialogFooter {
                AlertDialogCancel(text = "取消", onClick = { pendingDelete = null })
                AlertDialogAction(
                    text = "删除",
                    variant = AlertDialogActionVariant.Destructive,
                    onClick = {
                        pendingDelete = null
                        viewModel.delete(item.mapping.source, item.mapping.rawMethodName)
                    },
                )
            }
        }
    }
}
