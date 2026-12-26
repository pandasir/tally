package com.tally.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.components.TxnListItem
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialog
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogAction
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogActionVariant
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogCancel
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogFooter
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogHeader
import zed.rainxch.rikkaui.components.ui.button.Button
import zed.rainxch.rikkaui.components.ui.button.ButtonSize
import zed.rainxch.rikkaui.components.ui.button.ButtonVariant
import zed.rainxch.rikkaui.components.ui.button.IconButton
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val deletedTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.CHINA).withZone(ZoneId.systemDefault())

@Composable
fun RecycleBinScreen(
    viewModel: RecycleBinViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors
    var pendingHardDelete by remember { mutableStateOf<DeletedTxnItem?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }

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
                text = "回收站",
                variant = TextVariant.H4,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
            if (state.items.isNotEmpty()) {
                Button(
                    text = "清空",
                    onClick = { confirmEmpty = true },
                    enabled = !state.busy,
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Sm,
                )
            }
        }

        if (state.items.isEmpty()) {
            TallyCard(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "回收站是空的",
                    variant = TextVariant.P,
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "删除的记账记录会暂存在这里，随时可以恢复或彻底删除。",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(state.items, key = { it.row.id }) { item ->
                    TallyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
                        TxnListItem(row = item.row)
                        TallyDivider()
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "删除于 ${deletedTimeFormat.format(Instant.ofEpochMilli(item.deletedAt))}",
                                variant = TextVariant.Muted,
                                modifier = Modifier.weight(1f),
                                style = TextStyle(fontSize = 11.sp),
                            )
                            Button(
                                text = "彻底删除",
                                onClick = { pendingHardDelete = item },
                                enabled = !state.busy,
                                variant = ButtonVariant.Outline,
                                size = ButtonSize.Sm,
                            )
                            Spacer(Modifier.width(8.dp))
                            Button(
                                text = "恢复",
                                onClick = { viewModel.restore(item.row.id) },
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

    pendingHardDelete?.let { item ->
        AlertDialog(
            open = true,
            onDismiss = { pendingHardDelete = null },
            onConfirm = {
                pendingHardDelete = null
                viewModel.hardDelete(item.row.id)
            },
        ) {
            AlertDialogHeader(
                title = "彻底删除这笔记录？",
                description = "${item.row.title}  ${item.row.amountText}。彻底删除后无法恢复。",
            )
            AlertDialogFooter {
                AlertDialogCancel(text = "取消", onClick = { pendingHardDelete = null })
                AlertDialogAction(
                    text = "彻底删除",
                    variant = AlertDialogActionVariant.Destructive,
                    onClick = {
                        pendingHardDelete = null
                        viewModel.hardDelete(item.row.id)
                    },
                )
            }
        }
    }

    if (confirmEmpty) {
        AlertDialog(
            open = true,
            onDismiss = { confirmEmpty = false },
            onConfirm = {
                confirmEmpty = false
                viewModel.emptyAll()
            },
        ) {
            AlertDialogHeader(
                title = "清空回收站？",
                description = "将彻底删除全部 ${state.items.size} 笔已删除记录，操作不可撤销，正常账目不受影响。",
            )
            AlertDialogFooter {
                AlertDialogCancel(text = "取消", onClick = { confirmEmpty = false })
                AlertDialogAction(
                    text = "确认清空",
                    variant = AlertDialogActionVariant.Destructive,
                    onClick = {
                        confirmEmpty = false
                        viewModel.emptyAll()
                    },
                )
            }
        }
    }
}
