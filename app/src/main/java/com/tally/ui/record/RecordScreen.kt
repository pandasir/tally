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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.data.db.AccountEntity
import com.tally.data.db.TxnKind
import com.tally.domain.formatMinor
import com.tally.ui.components.CategoryBadge
import com.tally.ui.components.Visual
import com.tally.ui.components.accountVisual
import com.tally.ui.components.categoryVisual
import java.util.Calendar

private enum class PickerTarget { FROM, TO }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordScreen(viewModel: RecordViewModel, onClose: () -> Unit) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    var picker by remember { mutableStateOf<PickerTarget?>(null) }

    LaunchedEffect(state.saved) {
        if (state.saved) onClose()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("记一笔", fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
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
                        },
                    ) {
                        Text(dateText(state.occurredAt))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            KindSegmented(state.kind, viewModel::setKind)

            AmountRow(
                expression = state.expression,
                amountMinor = state.amountMinor,
                error = state.error,
                onBackspace = viewModel::backspace,
                onClear = viewModel::clear,
            )

            when (state.kind) {
                TxnKind.TRANSFER -> {
                    TransferPicker(
                        from = state.accounts.firstOrNull { it.id == state.fromId },
                        to = state.accounts.firstOrNull { it.id == state.toId },
                        onPickFrom = { picker = PickerTarget.FROM },
                        onPickTo = { picker = PickerTarget.TO },
                        modifier = Modifier.weight(1f),
                    )
                }
                else -> {
                    val gridOptions = if (state.kind == TxnKind.INCOME) state.fromOptions else state.toOptions
                    val gridSelected = if (state.kind == TxnKind.INCOME) state.fromId else state.toId
                    val gridPick: (Long) -> Unit = { id ->
                        if (state.kind == TxnKind.INCOME) viewModel.setFrom(id) else viewModel.setTo(id)
                    }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(5),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(gridOptions, key = { it.id }) { account ->
                            CategoryCell(
                                visual = categoryVisual(account.name),
                                label = account.name,
                                selected = account.id == gridSelected,
                                onClick = { gridPick(account.id) },
                            )
                        }
                    }

                    val accountId = if (state.kind == TxnKind.INCOME) state.toId else state.fromId
                    val account = state.accounts.firstOrNull { it.id == accountId }
                    AccountChip(
                        label = if (state.kind == TxnKind.INCOME) "到账账户" else "付款账户",
                        account = account,
                        onClick = {
                            picker = if (state.kind == TxnKind.INCOME) PickerTarget.TO else PickerTarget.FROM
                        },
                    )
                }
            }

            if (state.kind != TxnKind.TRANSFER) {
                Spacer(Modifier.height(8.dp))
            }

            Keypad(
                onKey = viewModel::press,
                onBackspace = viewModel::backspace,
            )

            Spacer(Modifier.height(10.dp))

            Button(
                onClick = viewModel::save,
                enabled = state.canSave,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text("保存", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    picker?.let { target ->
        // fromOptions / toOptions 已经按 kind 区分：支出 FROM=资产、TO=分类；
        // 收入 FROM=分类、TO=资产；转账 两边都是资产
        val list = if (target == PickerTarget.FROM) state.fromOptions else state.toOptions
        val currentId = if (target == PickerTarget.FROM) state.fromId else state.toId

        AlertDialog(
            onDismissRequest = { picker = null },
            title = { Text(if (state.kind == TxnKind.TRANSFER) "选择账户" else "选择") },
            text = {
                LazyColumn {
                    items(list, key = { it.id }) { account ->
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
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (account.id == currentId) FontWeight.Bold else FontWeight.Normal,
                                color = if (account.id == currentId) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { picker = null }) { Text("关闭") }
            },
        )
    }
}

@Composable
private fun KindSegmented(kind: TxnKind, onPick: (TxnKind) -> Unit) {
    val items = listOf(
        TxnKind.EXPENSE to "支出",
        TxnKind.INCOME to "收入",
        TxnKind.TRANSFER to "转账",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEach { (value, label) ->
            val selected = kind == value
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    )
                    .clickable { onPick(value) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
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
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 44.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "¥ " + formatMinor(amountMinor),
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                color = if (amountMinor > 0) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                maxLines = 1,
            )
            if (expression.contains('+') || expression.contains('-')) {
                Text(
                    text = expression,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (error != null) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }

        if (expression.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .combinedClickable(
                        onClick = onBackspace,
                        onLongClick = onClear,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text("⌫", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(
                    visual.color.copy(alpha = if (selected) 0.32f else 0.13f),
                )
                .then(
                    if (selected) Modifier.border(1.5.dp, visual.color, CircleShape) else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = visual.emoji, fontSize = 20.sp, lineHeight = 23.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            maxLines = 1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AccountChip(label: String, account: AccountEntity?, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(10.dp))
            if (account != null) {
                CategoryBadge(accountVisual(account), size = 26.dp, emojiSize = 12.sp)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = account?.name ?: "选择",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Text("▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TransferCard("转出", from, onPickFrom)
        Spacer(Modifier.height(10.dp))
        Text("↓", fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        TransferCard("转入", to, onPickTo)
    }
}

@Composable
private fun TransferCard(label: String, account: AccountEntity?, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            if (account != null) {
                CategoryBadge(accountVisual(account), size = 34.dp, emojiSize = 15.sp)
                Spacer(Modifier.width(10.dp))
            }
            Text(
                text = account?.name ?: "选择账户",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(6.dp))
            Text("▾", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Keypad(onKey: (Char) -> Unit, onBackspace: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        KeyRow(listOf("1", "2", "3"), onKey)
        KeyRow(listOf("4", "5", "6"), onKey)
        KeyRow(listOf("7", "8", "9"), onKey)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            KeyButton(".", Modifier.weight(1f)) { onKey('.') }
            KeyButton("0", Modifier.weight(1f)) { onKey('0') }
            KeyButton("+", Modifier.weight(1f)) { onKey('+') }
        }
    }
}

@Composable
private fun KeyRow(keys: List<String>, onKey: (Char) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        keys.forEach { key ->
            KeyButton(key, Modifier.weight(1f)) { onKey(key[0]) }
        }
    }
}

@Composable
private fun KeyButton(key: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = key,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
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
