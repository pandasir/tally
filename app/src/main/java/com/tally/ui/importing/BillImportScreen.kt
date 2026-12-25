package com.tally.ui.importing

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.TxnKind
import com.tally.data.importing.ImportPreviewItem
import com.tally.data.importing.PreviewStatus
import com.tally.domain.formatMinor
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.theme.negativeColor
import com.tally.ui.theme.positiveColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialog
import zed.rainxch.rikkaui.components.ui.alertdialog.AlertDialogAction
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
import zed.rainxch.rikkaui.components.ui.icon.Icon
import zed.rainxch.rikkaui.components.ui.input.Input
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val rowTimeFormat: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MM-dd HH:mm", Locale.CHINA).withZone(ZoneId.of("Asia/Shanghai"))

@Composable
fun BillImportScreen(
    viewModel: BillImportViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) { readUriBytes(context, uri) }
                if (loaded != null) {
                    viewModel.onFileLoaded(loaded.first, loaded.second)
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 20.dp, top = 6.dp, bottom = 6.dp),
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
                text = "导入账单",
                variant = TextVariant.H4,
                color = colors.onBackground,
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
        }

        if (state.error != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(negativeColor().copy(alpha = 0.12f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = state.error.orEmpty(),
                    variant = TextVariant.Small,
                    color = negativeColor(),
                    style = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
                )
            }
        }

        when (val step = state.step) {
            BillImportStep.PickFile -> PickFileStep(
                busy = state.busy,
                onPick = {
                    filePicker.launch(
                        arrayOf(
                            "text/csv",
                            "text/comma-separated-values",
                            "application/zip",
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            "*/*",
                        ),
                    )
                },
            )
            is BillImportStep.PasswordPrompt -> PasswordStep(
                fileName = step.fileName,
                busy = state.busy,
                onSubmit = viewModel::submitPassword,
                onCancel = viewModel::reset,
            )
            is BillImportStep.AccountMapping -> AccountMappingStep(
                step = step,
                fundAccounts = state.activeFundAccounts,
                busy = state.busy,
                onSelect = viewModel::selectAccountMapping,
                onCreateAndBind = viewModel::createAccountAndBind,
                onConfirm = viewModel::confirmAccountMappings,
            )
            is BillImportStep.Preview -> PreviewStep(
                step = step,
                state = state,
                onFilter = viewModel::setFilter,
                onToggle = viewModel::toggleItemSelected,
                onEdit = viewModel::openEditor,
                onUpdate = viewModel::updateItem,
                onCommit = viewModel::commitImport,
            )
            BillImportStep.Committing -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "正在写入账本...",
                    variant = TextVariant.P,
                    color = colors.onMuted,
                )
            }
            is BillImportStep.Result -> ResultStep(
                step = step,
                onImportAnother = viewModel::reset,
                onDone = onClose,
            )
        }
    }
}

@Composable
private fun PickFileStep(
    busy: Boolean,
    onPick: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            TallyCard(contentPadding = PaddingValues(18.dp)) {
                Text(
                    text = "支持支付宝 / 微信官方账单",
                    variant = TextVariant.P,
                    style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "纯本地解析，不上传任何数据。支持直接选择加密 .zip（输入 6 位解压密码）、.csv 或微信新版 .xlsx 账单文件。",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 20.sp),
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    text = if (busy) "正在解析..." else "选择账单文件",
                    onClick = onPick,
                    enabled = !busy,
                    variant = ButtonVariant.Default,
                    size = ButtonSize.Default,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        item {
            TallyCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "如何导出账单",
                    variant = TextVariant.P,
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "• 支付宝：我的 → 账单 → 右上角「开具交易流水证明」→ 用于个人对账\n" +
                        "• 微信：我 → 服务 → 钱包 → 账单 → 常见问题 → 下载账单 → 用于个人对账",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 12.sp, lineHeight = 19.sp),
                )
            }
        }
    }
}

@Composable
private fun PasswordStep(
    fileName: String,
    busy: Boolean,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TallyCard(contentPadding = PaddingValues(18.dp)) {
            Text(
                text = "输入压缩包解压密码",
                variant = TextVariant.P,
                style = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = fileName,
                variant = TextVariant.Muted,
                style = TextStyle(fontSize = 12.sp),
            )
            Spacer(Modifier.height(12.dp))
            Input(
                value = password,
                onValueChange = { password = it },
                placeholder = "6 位数字密码",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    text = "取消",
                    onClick = onCancel,
                    enabled = !busy,
                    variant = ButtonVariant.Outline,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    text = if (busy) "解压中..." else "确认解压",
                    onClick = { onSubmit(password.trim()) },
                    enabled = !busy && password.isNotBlank(),
                    variant = ButtonVariant.Default,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccountMappingStep(
    step: BillImportStep.AccountMapping,
    fundAccounts: List<AccountEntity>,
    busy: Boolean,
    onSelect: (String, Long) -> Unit,
    onCreateAndBind: (String, String, AccountType) -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = RikkaTheme.colors
    var creatingForMethod by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "请将账单中未识别的支付方式对应到 Tally 账户（下次导入会自动记住）",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 13.sp, lineHeight = 19.sp),
                )
            }
            items(step.unresolvedMethods) { rawMethod ->
                val selectedId = step.selections[rawMethod]
                TallyCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = rawMethod,
                            variant = TextVariant.P,
                            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            text = "+ 新建账户",
                            onClick = { creatingForMethod = rawMethod },
                            variant = ButtonVariant.Ghost,
                            size = ButtonSize.Sm,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        fundAccounts.forEach { acc ->
                            val isSelected = acc.id == selectedId
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) colors.primary else colors.muted)
                                    .clickable { onSelect(rawMethod, acc.id) }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = acc.name,
                                    variant = TextVariant.Small,
                                    color = if (isSelected) colors.onPrimary else colors.onBackground,
                                    style = TextStyle(fontSize = 12.sp),
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Button(
                text = "下一步：预览账单",
                onClick = onConfirm,
                enabled = !busy && step.allMapped,
                variant = ButtonVariant.Default,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    val targetMethod = creatingForMethod
    if (targetMethod != null) {
        QuickCreateAccountDialog(
            initialName = targetMethod,
            onDismiss = { creatingForMethod = null },
            onCreate = { name, type ->
                creatingForMethod = null
                onCreateAndBind(targetMethod, name, type)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickCreateAccountDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onCreate: (String, AccountType) -> Unit,
) {
    val colors = RikkaTheme.colors
    var name by remember { mutableStateOf(initialName) }
    var type by remember {
        mutableStateOf(
            if (initialName.contains("信用卡") || initialName.contains("花呗") || initialName.contains("白条")) {
                AccountType.CREDIT
            } else {
                AccountType.BANK
            },
        )
    }
    val types = listOf(
        AccountType.BANK to "储蓄卡/钱包",
        AccountType.CREDIT to "信用卡/信用",
        AccountType.INVEST to "理财",
        AccountType.CASH to "现金",
    )

    AlertDialog(
        open = true,
        onDismiss = onDismiss,
        onConfirm = { if (name.isNotBlank()) onCreate(name.trim(), type) },
    ) {
        AlertDialogHeader(
            title = "新建账户",
            description = "创建后将自动绑定「$initialName」",
        )
        Input(
            value = name,
            onValueChange = { name = it },
            placeholder = "账户名称",
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            types.forEach { (t, label) ->
                val active = type == t
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) colors.primary else colors.muted)
                        .clickable { type = t }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = label,
                        variant = TextVariant.Small,
                        color = if (active) colors.onPrimary else colors.onBackground,
                        style = TextStyle(fontSize = 12.sp),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        AlertDialogFooter {
            AlertDialogCancel(text = "取消", onClick = onDismiss)
            AlertDialogAction(
                text = "创建并绑定",
                onClick = { if (name.isNotBlank()) onCreate(name.trim(), type) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewStep(
    step: BillImportStep.Preview,
    state: BillImportUiState,
    onFilter: (PreviewFilter) -> Unit,
    onToggle: (Int) -> Unit,
    onEdit: (Int?) -> Unit,
    onUpdate: (Int, Long?, Long?, Boolean) -> Unit,
    onCommit: () -> Unit,
) {
    val colors = RikkaTheme.colors
    val visibleItems = step.filteredItems()

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
            TallyCard(contentPadding = PaddingValues(14.dp)) {
                Text(
                    text = "${step.source.label}账单 · ${step.fileName}",
                    variant = TextVariant.P,
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "将导入 ${step.selectedCount} 条 · 需确认 ${step.reviewCount} 条 · 跳过 ${step.skippedCount} 条",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 12.sp),
                )
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PreviewFilter.entries.forEach { f ->
                    val active = step.filter == f
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) colors.primary else colors.muted)
                            .clickable { onFilter(f) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = f.label,
                            variant = TextVariant.Small,
                            color = if (active) colors.onPrimary else colors.onBackground,
                            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(visibleItems, key = { it.index }) { item ->
                PreviewRowCard(
                    item = item,
                    fromName = state.accountName(item.fromAccountId),
                    toName = state.accountName(item.toAccountId),
                    onToggle = { onToggle(item.index) },
                    onEdit = { onEdit(item.index) },
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Button(
                text = "确认导入 ${step.selectedCount} 笔交易",
                onClick = onCommit,
                enabled = step.selectedCount > 0 && !state.busy,
                variant = ButtonVariant.Default,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    val editingIdx = step.editingIndex
    val editingItem = if (editingIdx != null) step.items.firstOrNull { it.index == editingIdx } else null
    if (editingItem != null) {
        PreviewItemEditDialog(
            item = editingItem,
            state = state,
            onDismiss = { onEdit(null) },
            onSave = { fromId, toId, selected -> onUpdate(editingItem.index, fromId, toId, selected) },
        )
    }
}

@Composable
private fun PreviewRowCard(
    item: ImportPreviewItem,
    fromName: String,
    toName: String,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
) {
    val colors = RikkaTheme.colors
    val isExactDup = item.status == PreviewStatus.EXACT_DUPLICATE
    val amountColor = when (item.kind) {
        TxnKind.EXPENSE -> negativeColor()
        TxnKind.INCOME -> positiveColor()
        else -> colors.onBackground
    }
    val prefix = when (item.kind) {
        TxnKind.EXPENSE -> "-"
        TxnKind.INCOME -> "+"
        else -> ""
    }

    TallyCard(
        onClick = if (isExactDup) null else onEdit,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (item.selected) colors.primary else colors.muted)
                    .border(
                        width = 1.dp,
                        color = if (item.selected) colors.primary else colors.border,
                        shape = CircleShape,
                    )
                    .clickable(enabled = !isExactDup, onClick = onToggle),
                contentAlignment = Alignment.Center,
            ) {
                if (item.selected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = colors.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.payee ?: item.note ?: item.raw.categoryText.ifBlank { "交易" },
                    variant = TextVariant.P,
                    color = if (isExactDup) colors.onMuted else colors.onBackground,
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${rowTimeFormat.format(Instant.ofEpochMilli(item.raw.occurredAt))} · $fromName → $toName",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.statusReason != null) {
                    Spacer(Modifier.height(4.dp))
                    Badge(
                        text = item.statusReason,
                        variant = BadgeVariant.Outline,
                        size = BadgeSize.Sm,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$prefix¥${formatMinor(item.raw.amountMinor)}",
                variant = TextVariant.P,
                color = if (isExactDup) colors.onMuted else amountColor,
                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewItemEditDialog(
    item: ImportPreviewItem,
    state: BillImportUiState,
    onDismiss: () -> Unit,
    onSave: (Long?, Long?, Boolean) -> Unit,
) {
    val colors = RikkaTheme.colors
    var fromId by remember { mutableStateOf(item.fromAccountId) }
    var toId by remember { mutableStateOf(item.toAccountId) }
    var selected by remember { mutableStateOf(item.selected) }

    val fromOptions = when (item.kind) {
        TxnKind.EXPENSE, TxnKind.TRANSFER -> state.activeFundAccounts
        TxnKind.INCOME -> state.categoriesFor(TxnKind.INCOME)
        TxnKind.ADJUST -> state.activeFundAccounts
    }
    val toOptions = when (item.kind) {
        TxnKind.EXPENSE -> state.categoriesFor(TxnKind.EXPENSE)
        TxnKind.INCOME, TxnKind.TRANSFER -> state.activeFundAccounts
        TxnKind.ADJUST -> state.activeFundAccounts
    }

    AlertDialog(
        open = true,
        onDismiss = onDismiss,
        onConfirm = { onSave(fromId, toId, true) },
    ) {
        AlertDialogHeader(
            title = item.payee ?: "调整条目",
            description = "¥${formatMinor(item.raw.amountMinor)} · ${item.note ?: item.raw.categoryText}",
        )
        Text(
            text = if (item.kind == TxnKind.INCOME) "收入分类" else "转出账户",
            variant = TextVariant.Small,
            color = colors.onMuted,
        )
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            fromOptions.forEach { acc ->
                val active = acc.id == fromId
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) colors.primary else colors.muted)
                        .clickable { fromId = acc.id }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = acc.name,
                        variant = TextVariant.Small,
                        color = if (active) colors.onPrimary else colors.onBackground,
                        style = TextStyle(fontSize = 12.sp),
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        TallyDivider()
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (item.kind == TxnKind.EXPENSE) "支出分类" else "转入账户",
            variant = TextVariant.Small,
            color = colors.onMuted,
        )
        Spacer(Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            toOptions.forEach { acc ->
                val active = acc.id == toId
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) colors.primary else colors.muted)
                        .clickable { toId = acc.id }
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    Text(
                        text = acc.name,
                        variant = TextVariant.Small,
                        color = if (active) colors.onPrimary else colors.onBackground,
                        style = TextStyle(fontSize = 12.sp),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        AlertDialogFooter {
            AlertDialogCancel(text = "取消", onClick = onDismiss)
            AlertDialogAction(
                text = "保存",
                onClick = { onSave(fromId, toId, true) },
            )
        }
    }
}

@Composable
private fun ResultStep(
    step: BillImportStep.Result,
    onImportAnother: () -> Unit,
    onDone: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TallyCard(contentPadding = PaddingValues(20.dp)) {
            Text(
                text = "导入完成",
                variant = TextVariant.H4,
                color = positiveColor(),
                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "已从 ${step.source.label}账单（${step.fileName}）导入 ${step.importedCount} 笔交易，跳过 ${step.skippedCount} 条。",
                variant = TextVariant.P,
                style = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "如需回滚，可在「设置 → 账单导入」中一键撤销本次导入。",
                variant = TextVariant.Muted,
                style = TextStyle(fontSize = 12.sp),
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    text = "继续导入",
                    onClick = onImportAnother,
                    variant = ButtonVariant.Outline,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    text = "完成",
                    onClick = onDone,
                    variant = ButtonVariant.Default,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun readUriBytes(context: Context, uri: Uri): Pair<String, ByteArray>? {
    val fileName = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/') ?: "bill.csv"

    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    return fileName to bytes
}
