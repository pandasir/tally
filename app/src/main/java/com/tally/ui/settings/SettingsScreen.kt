package com.tally.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.tally.data.db.ImportBatchEntity
import com.tally.data.importing.BillSource
import com.tally.ui.components.ScreenHeader
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.theme.positiveColor
import kotlinx.coroutines.launch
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
import zed.rainxch.rikkaui.components.ui.dialog.Dialog
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val batchTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.CHINA).withZone(ZoneId.systemDefault())

@Composable
private fun SettingsSectionTitle(emoji: String, title: String) {
    val colors = RikkaTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.muted),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = emoji, variant = TextVariant.P, style = TextStyle(fontSize = 16.sp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = title,
            variant = TextVariant.P,
            color = colors.onBackground,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenBillImport: () -> Unit = {},
    onOpenRecycleBin: () -> Unit = {},
    onOpenImportMappings: () -> Unit = {},
    onOpenCategories: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingUndoBatch by remember { mutableStateOf<ImportBatchEntity?>(null) }
    var showAllBatches by remember { mutableStateOf(false) }
    var selectedBackup by remember { mutableStateOf<BackupItem?>(null) }
    var pendingRestoreBackup by remember { mutableStateOf<BackupItem?>(null) }

    fun shareBackupFile(file: java.io.File) {
        runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                context.packageName + ".files",
                file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "导出备份到"))
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch { viewModel.importFrom(uri) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 122.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(title = "设置", subtitle = "备份与数据")
        }

        item {
            TallyCard(contentPadding = PaddingValues(16.dp)) {
                SettingsSectionTitle("📥", "账单导入")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "离线导入支付宝与微信官方账单（支持 .csv、.xlsx 及加密 .zip），自动去重并支持按批次撤销。",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    text = "导入支付宝 / 微信账单",
                    onClick = onOpenBillImport,
                    enabled = !state.busy,
                    variant = ButtonVariant.Default,
                    size = ButtonSize.Default,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    text = if (state.mappingCount > 0) "管理支付方式映射（${state.mappingCount}）" else "管理支付方式映射",
                    onClick = onOpenImportMappings,
                    enabled = !state.busy,
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Default,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (state.importBatches.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    TallyDivider()
                    val visibleBatches = if (showAllBatches) state.importBatches else state.importBatches.take(5)
                    visibleBatches.forEachIndexed { idx, batch ->
                        if (idx > 0) TallyDivider()
                        val sourceLabel = runCatching { BillSource.valueOf(batch.source).label }
                            .getOrDefault(batch.source)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$sourceLabel · ${batch.fileName}",
                                    variant = TextVariant.P,
                                    color = colors.onBackground,
                                    style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${batchTimeFormat.format(Instant.ofEpochMilli(batch.importedAt))} · 导入 ${batch.importedCount} 笔",
                                    variant = TextVariant.Muted,
                                    style = TextStyle(fontSize = 11.sp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            if (batch.undoneAt != null) {
                                Badge(text = "已撤销", variant = BadgeVariant.Outline, size = BadgeSize.Sm)
                            } else {
                                Button(
                                    text = "撤销",
                                    onClick = { pendingUndoBatch = batch },
                                    enabled = !state.busy,
                                    variant = ButtonVariant.Outline,
                                    size = ButtonSize.Sm,
                                )
                            }
                        }
                    }
                    if (state.importBatches.size > 5) {
                        Spacer(Modifier.height(6.dp))
                        Button(
                            text = if (showAllBatches) "收起批次记录" else "展开全部（共 ${state.importBatches.size} 条）",
                            onClick = { showAllBatches = !showAllBatches },
                            variant = ButtonVariant.Ghost,
                            size = ButtonSize.Sm,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        item {
            TallyCard(
                onClick = onOpenCategories,
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        SettingsSectionTitle("🏷", "分类管理")
                    }
                    Text(
                        text = "›",
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 18.sp),
                    )
                }
            }
        }

        item {
            TallyCard(
                onClick = onOpenRecycleBin,
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) {
                        SettingsSectionTitle("🗑", "回收站")
                    }
                    if (state.deletedCount > 0) {
                        Badge(text = "${state.deletedCount} 笔", variant = BadgeVariant.Outline, size = BadgeSize.Sm)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = "›",
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 18.sp),
                    )
                }
            }
        }

        item {
            TallyCard(contentPadding = PaddingValues(16.dp)) {
                SettingsSectionTitle("💾", "备份与恢复")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "每天首次打开自动备份一次，保留最近 7 份。备份是完整 JSON，恢复时会整体替换现有数据。",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        text = "备份并导出",
                        onClick = {
                            scope.launch {
                                val file = viewModel.exportNow()
                                shareBackupFile(file)
                            }
                        },
                        enabled = !state.busy,
                        variant = ButtonVariant.Default,
                        size = ButtonSize.Default,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        text = "从文件恢复",
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        enabled = !state.busy,
                        variant = ButtonVariant.Outline,
                        size = ButtonSize.Default,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (state.message != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.message.orEmpty(),
                        variant = TextVariant.Muted,
                        color = positiveColor(),
                        style = TextStyle(fontSize = 12.sp),
                    )
                }
            }
        }

        item {
            TallyCard(contentPadding = PaddingValues(16.dp)) {
                SettingsSectionTitle("🗂", "最近的备份")
                Spacer(Modifier.height(8.dp))
                if (state.backups.isEmpty()) {
                    Text(
                        text = "还没有备份",
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 13.sp),
                    )
                } else {
                    state.backups.forEachIndexed { index, item ->
                        if (index > 0) TallyDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !state.busy) { selectedBackup = item }
                                .padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.label,
                                variant = TextVariant.P,
                                color = colors.onBackground,
                                style = TextStyle(fontSize = 14.sp),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = item.sizeText,
                                    variant = TextVariant.Muted,
                                    style = TextStyle(fontSize = 12.sp),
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
        }

        item {
            TallyCard(contentPadding = PaddingValues(16.dp)) {
                SettingsSectionTitle("✨", "关于")
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Tally 0.1.0",
                    variant = TextVariant.P,
                    color = colors.onBackground,
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "单设备 · 纯本地 · 无网络权限，账本只属于你。",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Badge(text = "复式记账", variant = BadgeVariant.Outline, size = BadgeSize.Sm)
                    Badge(text = "本地存储", variant = BadgeVariant.Outline, size = BadgeSize.Sm)
                    Badge(text = "JSON 备份", variant = BadgeVariant.Outline, size = BadgeSize.Sm)
                }
            }
        }
    }

    selectedBackup?.let { item ->
        Dialog(open = true, onDismiss = { selectedBackup = null }, label = "本地备份操作") {
            Text(
                text = "本地备份",
                variant = TextVariant.H4,
                color = colors.onBackground,
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${item.label} · ${item.sizeText}",
                variant = TextVariant.Muted,
                style = TextStyle(fontSize = 13.sp),
            )
            Spacer(Modifier.height(14.dp))
            Button(
                text = "从此备份恢复",
                onClick = {
                    selectedBackup = null
                    pendingRestoreBackup = item
                },
                enabled = !state.busy,
                variant = ButtonVariant.Default,
                size = ButtonSize.Default,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                text = "分享导出",
                onClick = {
                    selectedBackup = null
                    shareBackupFile(item.file)
                },
                enabled = !state.busy,
                variant = ButtonVariant.Outline,
                size = ButtonSize.Default,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    pendingRestoreBackup?.let { item ->
        AlertDialog(
            open = true,
            onDismiss = { pendingRestoreBackup = null },
            onConfirm = {
                val target = item.file
                pendingRestoreBackup = null
                scope.launch { viewModel.importFromFile(target) }
            },
        ) {
            AlertDialogHeader(
                title = "从该备份恢复？",
                description = "将使用「${item.label}」整体替换当前账本数据，不会与现有账目合并。",
            )
            AlertDialogFooter {
                AlertDialogCancel(text = "取消", onClick = { pendingRestoreBackup = null })
                AlertDialogAction(
                    text = "确认恢复",
                    variant = AlertDialogActionVariant.Destructive,
                    onClick = {
                        val target = item.file
                        pendingRestoreBackup = null
                        scope.launch { viewModel.importFromFile(target) }
                    },
                )
            }
        }
    }

    val undoTarget = pendingUndoBatch
    if (undoTarget != null) {
        AlertDialog(
            open = true,
            onDismiss = { pendingUndoBatch = null },
            onConfirm = {
                pendingUndoBatch = null
                viewModel.undoImportBatch(undoTarget.id)
            },
        ) {
            AlertDialogHeader(
                title = "撤销本次导入？",
                description = "将彻底删除「${undoTarget.fileName}」导入的 ${undoTarget.importedCount} 笔交易并重新计算净资产，之后可重新导入该账单。",
            )
            AlertDialogFooter {
                AlertDialogCancel(text = "取消", onClick = { pendingUndoBatch = null })
                AlertDialogAction(
                    text = "确认撤销",
                    variant = AlertDialogActionVariant.Destructive,
                    onClick = {
                        pendingUndoBatch = null
                        viewModel.undoImportBatch(undoTarget.id)
                    },
                )
            }
        }
    }
}
