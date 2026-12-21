package com.tally.ui.record

import android.app.DatePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tally.data.db.AccountEntity
import com.tally.data.db.TxnKind
import com.tally.domain.formatMinor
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
                title = { Text("记一笔") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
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
            KindRow(state.kind, viewModel::setKind)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                AmountPanel(
                    expression = state.expression,
                    amountMinor = state.amountMinor,
                    error = state.error,
                )

                Spacer(Modifier.height(8.dp))

                val from = state.accounts.firstOrNull { it.id == state.fromId }
                val to = state.accounts.firstOrNull { it.id == state.toId }

                SelectorRow(
                    label = when (state.kind) {
                        TxnKind.EXPENSE -> "账户"
                        TxnKind.INCOME -> "来源"
                        else -> "转出"
                    },
                    value = from?.name ?: "选择",
                    onClick = { picker = PickerTarget.FROM },
                )
                SelectorRow(
                    label = when (state.kind) {
                        TxnKind.EXPENSE -> "分类"
                        TxnKind.INCOME -> "账户"
                        else -> "转入"
                    },
                    value = to?.name ?: "选择",
                    onClick = { picker = PickerTarget.TO },
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "备注",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = state.note,
                    onValueChange = viewModel::setNote,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("可选") },
                )

                Spacer(Modifier.height(8.dp))
            }

            Keypad(
                onKey = viewModel::press,
                onBackspace = viewModel::backspace,
                onClear = viewModel::clear,
            )

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = viewModel::save,
                enabled = state.canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text("保存", style = MaterialTheme.typography.titleMedium)
            }

            Spacer(Modifier.height(8.dp))
        }
    }

    picker?.let { target ->
        val options = if (target == PickerTarget.FROM) state.fromOptions else state.toOptions
        val currentId = if (target == PickerTarget.FROM) state.fromId else state.toId
        AlertDialog(
            onDismissRequest = { picker = null },
            title = {
                Text(
                    if (target == PickerTarget.FROM) "选择账户 / 来源" else "选择账户 / 分类",
                )
            },
            text = {
                LazyColumn {
                    items(options, key = { it.id }) { account ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (target == PickerTarget.FROM) {
                                        viewModel.setFrom(account.id)
                                    } else {
                                        viewModel.setTo(account.id)
                                    }
                                    picker = null
                                }
                                .padding(vertical = 12.dp),
                        ) {
                            Text(
                                text = account.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (account.id == currentId) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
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
private fun KindRow(kind: TxnKind, onPick: (TxnKind) -> Unit) {
    val items = listOf(
        TxnKind.EXPENSE to "支出",
        TxnKind.INCOME to "收入",
        TxnKind.TRANSFER to "转账",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (value, label) ->
            FilterChip(
                selected = kind == value,
                onClick = { onPick(value) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun AmountPanel(expression: String, amountMinor: Long, error: String?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.End,
    ) {
        Text(
            text = "¥ " + formatMinor(amountMinor),
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
        )
        if (expression.contains('+') || expression.contains('-')) {
            Text(
                text = expression,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun SelectorRow(label: String, value: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
}

@Composable
private fun Keypad(
    onKey: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onKey('+') }, modifier = Modifier.weight(1f)) { Text("+") }
            OutlinedButton(onClick = onClear, modifier = Modifier.weight(1f)) { Text("清空") }
            OutlinedButton(onClick = onBackspace, modifier = Modifier.weight(1f)) { Text("删除") }
        }
        KeyRow(listOf("1", "2", "3"), onKey)
        KeyRow(listOf("4", "5", "6"), onKey)
        KeyRow(listOf("7", "8", "9"), onKey)
        KeyRow(listOf(".", "0", "00"), onKey)
    }
}

@Composable
private fun KeyRow(keys: List<String>, onKey: (Char) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        keys.forEach { key ->
            OutlinedButton(
                onClick = {
                    if (key == "00") {
                        onKey('0')
                        onKey('0')
                    } else {
                        onKey(key[0])
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                contentPadding = PaddingValues(0.dp),
            ) {
                Text(key, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

private fun dateText(millis: Long): String {
    val now = Calendar.getInstance()
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val sameDay = now.get(Calendar.YEAR) == cal.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == cal.get(Calendar.DAY_OF_YEAR)
    return if (sameDay) {
        "今天"
    } else {
        "${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日"
    }
}
