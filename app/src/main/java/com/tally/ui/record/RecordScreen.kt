package com.tally.ui.record

import android.app.DatePickerDialog
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.data.db.AccountEntity
import com.tally.data.db.TxnKind
import com.tally.data.importing.BillSource
import com.tally.domain.formatMinor
import com.tally.ui.components.CategoryBadge
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.components.Visual
import com.tally.ui.components.accountVisual
import com.tally.ui.components.categoryVisual
import com.tally.ui.components.dayLabelOf
import com.tally.ui.components.money
import com.tally.ui.components.timeLabelOf
import com.tally.ui.theme.negativeColor
import java.util.Calendar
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
import zed.rainxch.rikkaui.components.ui.input.Input
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

private enum class PickerTarget { FROM, TO }

@Composable
fun RecordScreen(viewModel: RecordViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val colors = RikkaTheme.colors
    var picker by remember { mutableStateOf<PickerTarget?>(null) }
    var showMetaDialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.saved, state.deleted) {
        if (state.saved || state.deleted) onClose()
    }

    fun openDatePicker() {
        val cal = Calendar.getInstance().apply { timeInMillis = state.occurredAt }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val picked = Calendar.getInstance().apply {
                    timeInMillis = state.occurredAt
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                }
                viewModel.setDate(picked.timeInMillis)
            },
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH),
            cal.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onClose,
                variant = ButtonVariant.Ghost,
                size = zed.rainxch.rikkaui.components.ui.button.IconButtonSize.Default,
            )
            Text(
                text = when {
                    state.isAdjustReadOnly -> "余额调整"
                    state.isEditMode -> "编辑记录"
                    else -> "记一笔"
                },
                variant = TextVariant.H4,
                color = colors.onBackground,
                modifier = Modifier.padding(start = 4.dp).weight(1f),
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
            if (!state.isAdjustReadOnly) {
                Button(
                    text = dateText(state.occurredAt) + " ▾",
                    onClick = { openDatePicker() },
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Sm,
                )
            }
            if (state.isEditMode) {
                Spacer(Modifier.width(4.dp))
                IconButton(
                    icon = Icons.Default.DeleteOutline,
                    contentDescription = "删除记录",
                    onClick = { confirmDelete = true },
                    variant = ButtonVariant.Ghost,
                )
            }
        }

        if (state.isAdjustReadOnly) {
            AdjustReadOnlyView(
                state = state,
                onDelete = { confirmDelete = true },
            )
        } else {
            Spacer(Modifier.height(10.dp))

            KindSegmented(state.kind, viewModel::setKind)

            AmountRow(
                expression = state.expression,
                amountMinor = state.amountMinor,
                error = state.error,
                onBackspace = viewModel::backspace,
                onClear = viewModel::clear,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                when (state.kind) {
                    TxnKind.TRANSFER -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            TransferPicker(
                                from = state.accounts.firstOrNull { it.id == state.fromId },
                                to = state.accounts.firstOrNull { it.id == state.toId },
                                onPickFrom = { picker = PickerTarget.FROM },
                                onPickTo = { picker = PickerTarget.TO },
                            )
                            Spacer(Modifier.height(10.dp))
                            MetadataChip(
                                payee = state.payee,
                                note = state.note,
                                onClick = { showMetaDialog = true },
                            )
                            state.source?.let { src ->
                                Spacer(Modifier.height(8.dp))
                                ProvenanceBanner(source = src, externalId = state.externalId)
                            }
                        }
                    }
                    else -> {
                        val gridOptions = if (state.kind == TxnKind.INCOME) state.fromOptions else state.toOptions
                        val gridSelected = if (state.kind == TxnKind.INCOME) state.fromId else state.toId
                        val gridPick: (Long) -> Unit = { id ->
                            if (state.kind == TxnKind.INCOME) viewModel.setFrom(id) else viewModel.setTo(id)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RikkaTheme.shapes.lg)
                                    .background(colors.surface)
                                    .border(1.dp, colors.border, RikkaTheme.shapes.lg)
                                    .padding(horizontal = 6.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                gridOptions.chunked(5).forEach { rowItems ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        rowItems.forEach { account ->
                                            CategoryCell(
                                                visual = categoryVisual(account.name),
                                                label = account.name,
                                                selected = account.id == gridSelected,
                                                onClick = { gridPick(account.id) },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        repeat(5 - rowItems.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            val accountId = if (state.kind == TxnKind.INCOME) state.toId else state.fromId
                            val account = state.accounts.firstOrNull { it.id == accountId }
                            AccountChip(
                                label = if (state.kind == TxnKind.INCOME) "到账账户" else "付款账户",
                                account = account,
                                onClick = {
                                    picker = if (state.kind == TxnKind.INCOME) PickerTarget.TO else PickerTarget.FROM
                                },
                            )

                            Spacer(Modifier.height(8.dp))

                            MetadataChip(
                                payee = state.payee,
                                note = state.note,
                                onClick = { showMetaDialog = true },
                            )

                            state.source?.let { src ->
                                Spacer(Modifier.height(8.dp))
                                ProvenanceBanner(source = src, externalId = state.externalId)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Keypad(
                onKey = viewModel::press,
                onBackspace = viewModel::backspace,
            )

            Spacer(Modifier.height(10.dp))

            Button(
                text = if (state.isEditMode) "保存修改" else "保存",
                onClick = viewModel::save,
                enabled = state.canSave,
                variant = ButtonVariant.Default,
                size = ButtonSize.Lg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            )

            Spacer(Modifier.height(12.dp))
        }
    }

    if (showMetaDialog) {
        MetadataDialog(
            initialPayee = state.payee,
            initialNote = state.note,
            onDismiss = { showMetaDialog = false },
            onSave = { payee, note ->
                viewModel.setMetadata(payee, note)
                showMetaDialog = false
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            open = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                viewModel.delete()
            },
        ) {
            AlertDialogHeader(
                title = "删除这笔记录？",
                description = "删除后可在后续操作中恢复，并会立即更新统计与净资产。",
            )
            AlertDialogFooter {
                AlertDialogCancel(onClick = { confirmDelete = false }, text = "取消")
                AlertDialogAction(
                    text = "删除",
                    onClick = {
                        confirmDelete = false
                        viewModel.delete()
                    },
                    variant = AlertDialogActionVariant.Destructive,
                )
            }
        }
    }

    picker?.let { target ->
        // fromOptions / toOptions 已经按 kind 区分：支出 FROM=资金账户、TO=分类；
        // 收入 FROM=分类、TO=资金账户；转账 两边都是资金账户
        val list = if (target == PickerTarget.FROM) state.fromOptions else state.toOptions
        val currentId = if (target == PickerTarget.FROM) state.fromId else state.toId

        Dialog(
            open = true,
            onDismiss = { picker = null },
            label = if (state.kind == TxnKind.TRANSFER) "选择账户" else "选择",
        ) {
            Text(
                text = if (state.kind == TxnKind.TRANSFER) "选择账户" else "选择",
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
                list.forEachIndexed { index, account ->
                    if (index > 0) TallyDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (target == PickerTarget.FROM) viewModel.setFrom(account.id)
                                else viewModel.setTo(account.id)
                                picker = null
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
                                fontWeight = if (account.id == currentId) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                        )
                        if (account.id == currentId) {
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
                onClick = { picker = null },
                variant = ButtonVariant.Outline,
                size = ButtonSize.Default,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun KindSegmented(kind: TxnKind, onPick: (TxnKind) -> Unit) {
    val colors = RikkaTheme.colors
    val items = listOf(
        TxnKind.EXPENSE to "支出",
        TxnKind.INCOME to "收入",
        TxnKind.TRANSFER to "转账",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RikkaTheme.shapes.md)
            .background(colors.muted)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { (value, label) ->
            val selected = kind == value
            val shape = RikkaTheme.shapes.sm
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .then(
                        if (selected) {
                            Modifier.shadow(
                                elevation = 1.dp,
                                shape = shape,
                                ambientColor = Color.Black.copy(alpha = 0.10f),
                                spotColor = Color.Black.copy(alpha = 0.10f),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .clip(shape)
                    .background(if (selected) colors.background else Color.Transparent)
                    .clickable { onPick(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    variant = TextVariant.Small,
                    color = if (selected) colors.onBackground else colors.onMuted,
                    style = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AmountRow(
    expression: String,
    amountMinor: Long,
    error: String?,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
) {
    val colors = RikkaTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "¥ " + formatMinor(amountMinor),
                variant = TextVariant.H1,
                color = if (amountMinor > 0) colors.onBackground else colors.onMuted.copy(alpha = 0.45f),
                maxLines = 1,
                style = TextStyle(
                    fontSize = 46.sp,
                    lineHeight = 52.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.2).sp,
                    fontFeatureSettings = "tnum",
                ),
            )
            if (expression.contains('+') || expression.contains('-')) {
                Text(
                    text = expression,
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 12.sp),
                )
            }
            if (error != null) {
                Text(
                    text = error,
                    variant = TextVariant.Muted,
                    color = negativeColor(),
                    style = TextStyle(fontSize = 12.sp),
                )
            }
        }

        if (expression.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(1.dp, colors.border, CircleShape)
                    .combinedClickable(
                        onClick = onBackspace,
                        onLongClick = onClear,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "⌫",
                    variant = TextVariant.P,
                    color = colors.onMuted,
                    style = TextStyle(fontSize = 15.sp),
                )
            }
        }
    }
}

@Composable
private fun CategoryCell(
    visual: Visual,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = RikkaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) colors.primary else colors.muted),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = visual.emoji, color = colors.onBackground, style = TextStyle(fontSize = 19.sp, lineHeight = 22.sp))
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = label,
            variant = TextVariant.Small,
            maxLines = 1,
            color = if (selected) colors.onBackground else colors.onMuted,
            style = TextStyle(
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
        )
    }
}

@Composable
private fun AccountChip(label: String, account: AccountEntity?, onClick: () -> Unit) {
    val colors = RikkaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RikkaTheme.shapes.md)
            .background(colors.surface)
            .border(1.dp, colors.border, RikkaTheme.shapes.md)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            variant = TextVariant.Muted,
            style = TextStyle(fontSize = 12.sp),
        )
        Spacer(Modifier.width(10.dp))
        if (account != null) {
            CategoryBadge(accountVisual(account), size = 24.dp, emojiSize = 12.sp)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = account?.name ?: "选择",
            variant = TextVariant.P,
            color = colors.onBackground,
            modifier = Modifier.weight(1f),
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
        )
        Text("⌄", variant = TextVariant.Muted, style = TextStyle(fontSize = 14.sp))
    }
}

@Composable
private fun TransferPicker(
    from: AccountEntity?,
    to: AccountEntity?,
    onPickFrom: () -> Unit,
    onPickTo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TransferCard("转出", from, onPickFrom)
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(RikkaTheme.colors.muted),
            contentAlignment = Alignment.Center,
        ) {
            Text("↓", variant = TextVariant.Muted, style = TextStyle(fontSize = 16.sp))
        }
        Spacer(Modifier.height(10.dp))
        TransferCard("转入", to, onPickTo)
    }
}

@Composable
private fun TransferCard(label: String, account: AccountEntity?, onClick: () -> Unit) {
    val colors = RikkaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RikkaTheme.shapes.lg)
            .background(colors.surface)
            .border(1.dp, colors.border, RikkaTheme.shapes.lg)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            variant = TextVariant.Muted,
            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
        )
        Spacer(Modifier.weight(1f))
        if (account != null) {
            CategoryBadge(accountVisual(account), size = 32.dp, emojiSize = 14.sp)
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text = account?.name ?: "选择账户",
            variant = TextVariant.P,
            color = colors.onBackground,
            style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium),
        )
        Spacer(Modifier.width(6.dp))
        Text("⌄", variant = TextVariant.Muted, style = TextStyle(fontSize = 14.sp))
    }
}

@Composable
private fun Keypad(onKey: (Char) -> Unit, onBackspace: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        KeyRow(listOf("1", "2", "3"), onKey)
        KeyRow(listOf("4", "5", "6"), onKey)
        KeyRow(listOf("7", "8", "9"), onKey)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KeyButton(".", Modifier.weight(1f)) { onKey('.') }
            KeyButton("0", Modifier.weight(1f)) { onKey('0') }
            KeyButton("+", Modifier.weight(1f), muted = true) { onKey('+') }
            KeyButton("-", Modifier.weight(1f), muted = true) { onKey('-') }
        }
    }
}

@Composable
private fun KeyRow(keys: List<String>, onKey: (Char) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        keys.forEach { key ->
            KeyButton(key, Modifier.weight(1f)) { onKey(key[0]) }
        }
    }
}

@Composable
private fun KeyButton(
    key: String,
    modifier: Modifier = Modifier,
    muted: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = RikkaTheme.colors
    val shape = RikkaTheme.shapes.md
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(if (muted) colors.muted else colors.background)
            .then(if (muted) Modifier else Modifier.border(1.dp, colors.border, shape))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = key,
            variant = TextVariant.H4,
            color = colors.onBackground,
            style = TextStyle(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        )
    }
}

private fun dateText(millis: Long): String {
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val sameDay = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) "今天" else "${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日"
}

@Composable
private fun MetadataChip(
    payee: String,
    note: String,
    onClick: () -> Unit,
) {
    val colors = RikkaTheme.colors
    val summary = listOf(payee.trim(), note.trim()).filter { it.isNotEmpty() }.joinToString(" · ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RikkaTheme.shapes.md)
            .background(colors.surface)
            .border(1.dp, colors.border, RikkaTheme.shapes.md)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "商户/备注",
            variant = TextVariant.Muted,
            style = TextStyle(fontSize = 12.sp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = summary.ifEmpty { "点击添加（可选）" },
            variant = TextVariant.P,
            color = if (summary.isEmpty()) colors.onMuted else colors.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
            style = TextStyle(fontSize = 13.sp, fontWeight = if (summary.isEmpty()) FontWeight.Normal else FontWeight.Medium),
        )
        Text("›", variant = TextVariant.Muted, style = TextStyle(fontSize = 15.sp))
    }
}

@Composable
private fun MetadataDialog(
    initialPayee: String,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    val colors = RikkaTheme.colors
    var payee by remember { mutableStateOf(initialPayee) }
    var note by remember { mutableStateOf(initialNote) }

    Dialog(open = true, onDismiss = onDismiss, label = "商户与备注") {
        Text(
            text = "商户与备注",
            variant = TextVariant.H4,
            color = colors.onBackground,
            style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "商户 / 对方",
            variant = TextVariant.Muted,
            style = TextStyle(fontSize = 12.sp),
        )
        Spacer(Modifier.height(6.dp))
        Input(
            value = payee,
            onValueChange = { payee = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "例如：星巴克（可选）",
            clearable = true,
            onClear = { payee = "" },
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "备注",
            variant = TextVariant.Muted,
            style = TextStyle(fontSize = 12.sp),
        )
        Spacer(Modifier.height(6.dp))
        Input(
            value = note,
            onValueChange = { note = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "添加说明（可选）",
            clearable = true,
            onClear = { note = "" },
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                text = "取消",
                onClick = onDismiss,
                variant = ButtonVariant.Outline,
                size = ButtonSize.Default,
                modifier = Modifier.weight(1f),
            )
            Button(
                text = "确定",
                onClick = { onSave(payee, note) },
                variant = ButtonVariant.Default,
                size = ButtonSize.Default,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ProvenanceBanner(source: String, externalId: String?) {
    val sourceLabel = runCatching { BillSource.valueOf(source).label }.getOrDefault(source)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RikkaTheme.shapes.md)
            .background(RikkaTheme.colors.muted.copy(alpha = 0.7f))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Badge(text = "导入 · $sourceLabel", variant = BadgeVariant.Outline, size = BadgeSize.Sm)
        if (!externalId.isNullOrBlank()) {
            Text(
                text = "单号 $externalId",
                variant = TextVariant.Muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
                style = TextStyle(fontSize = 11.sp, fontFeatureSettings = "tnum"),
            )
        }
    }
}

@Composable
private fun AdjustReadOnlyView(
    state: RecordUiState,
    onDelete: () -> Unit,
) {
    val colors = RikkaTheme.colors
    val sign = if (state.adjustDeltaMinor >= 0L) "+" else "-"
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        TallyCard {
            Text(
                text = "余额调整记录（只读）",
                variant = TextVariant.Muted,
                style = TextStyle(fontSize = 12.sp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "$sign${money(state.amountMinor)}",
                variant = TextVariant.H1,
                color = colors.onBackground,
                style = TextStyle(
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFeatureSettings = "tnum",
                ),
            )
            Spacer(Modifier.height(14.dp))
            TallyDivider()
            Spacer(Modifier.height(12.dp))
            ReadOnlyInfoRow("账户", state.adjustTargetAccountName ?: "账户")
            Spacer(Modifier.height(8.dp))
            ReadOnlyInfoRow("时间", "${dayLabelOf(state.occurredAt)} ${timeLabelOf(state.occurredAt)}")
            if (state.note.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                ReadOnlyInfoRow("备注", state.note)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "余额调整由账户编辑页面自动生成，不计入收支。如需调整请编辑对应账户余额或删除本条记录。",
                variant = TextVariant.Muted,
                style = TextStyle(fontSize = 12.sp, lineHeight = 18.sp),
            )
        }

        Button(
            text = "删除此条记录",
            onClick = onDelete,
            enabled = !state.saving,
            variant = ButtonVariant.Destructive,
            size = ButtonSize.Default,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ReadOnlyInfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            variant = TextVariant.Muted,
            style = TextStyle(fontSize = 13.sp),
            modifier = Modifier.width(56.dp),
        )
        Text(
            text = value,
            variant = TextVariant.P,
            color = RikkaTheme.colors.onBackground,
            style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
        )
    }
}
