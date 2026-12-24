package com.tally.ui.accounts

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.data.db.AccountType
import com.tally.ui.components.TallyCard
import com.tally.ui.theme.negativeColor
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
import zed.rainxch.rikkaui.components.ui.input.Input
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

private val typeOptions = listOf(
    AccountType.CASH to "现金",
    AccountType.BANK to "银行卡",
    AccountType.INVEST to "理财",
    AccountType.CREDIT to "信用卡",
    AccountType.RECEIVABLE to "应收款",
)

@Composable
fun AccountEditScreen(
    viewModel: AccountEditViewModel,
    accountId: Long,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(accountId) { viewModel.load(accountId) }
    LaunchedEffect(state.saved, state.deleted) {
        if (state.saved || state.deleted) onClose()
    }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 20.dp, top = 6.dp, bottom = 4.dp),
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
                text = if (state.isNew) "添加账户" else "编辑账户",
                variant = TextVariant.H4,
                color = colors.onBackground,
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
        }

        if (!state.loaded) return@Column

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TallyCard {
                Text(
                    text = "名称",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                )
                Spacer(Modifier.height(6.dp))
                Input(
                    value = state.name,
                    onValueChange = viewModel::setName,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "例如：招行储蓄卡",
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    text = "类型",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                )
                Spacer(Modifier.height(8.dp))

                TypeChips(
                    selected = state.type,
                    allowed = state.allowedTypes,
                    onPick = viewModel::setType,
                )
            }

            TallyCard {
                Text(
                    text = if (state.isCredit) "当前欠款（元）" else "当前余额（元）",
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                )
                Spacer(Modifier.height(8.dp))
                Input(
                    value = state.balanceText,
                    onValueChange = viewModel::setBalance,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "0.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (state.isNew) {
                        "开户时的余额，会记为一笔「期初余额」调整"
                    } else {
                        "修改后会自动生成一条「余额调整」记录，不计入收支"
                    },
                    variant = TextVariant.Muted,
                    style = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
                )
            }

            if (state.isCredit) {
                TallyCard {
                    Text(
                        text = "信用卡信息",
                        variant = TextVariant.P,
                        color = colors.onBackground,
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.height(10.dp))
                    Input(
                        value = state.creditLimitText,
                        onValueChange = viewModel::setCreditLimit,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = "额度（元，可选）",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Input(
                            value = state.billDayText,
                            onValueChange = viewModel::setBillDay,
                            modifier = Modifier.weight(1f),
                            placeholder = "账单日 1-31",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                        Input(
                            value = state.dueDayText,
                            onValueChange = viewModel::setDueDay,
                            modifier = Modifier.weight(1f),
                            placeholder = "还款日 1-31",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "留空表示不设置",
                        variant = TextVariant.Muted,
                        style = TextStyle(fontSize = 12.sp),
                    )
                }
            }

            if (state.error != null) {
                Text(
                    text = state.error.orEmpty(),
                    variant = TextVariant.Muted,
                    color = negativeColor(),
                    modifier = Modifier.padding(horizontal = 2.dp),
                    style = TextStyle(fontSize = 12.sp),
                )
            }

            Button(
                text = "保存",
                onClick = viewModel::save,
                enabled = !state.saving,
                variant = ButtonVariant.Default,
                size = ButtonSize.Lg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            )

            if (!state.isNew) {
                Button(
                    text = if (state.hasRecords) "归档账户" else "删除账户",
                    onClick = { confirmDelete = true },
                    enabled = !state.saving,
                    variant = if (state.hasRecords) ButtonVariant.Outline else ButtonVariant.Destructive,
                    size = ButtonSize.Default,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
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
                title = if (state.hasRecords) "归档「${state.name}」？" else "删除「${state.name}」？",
                description = if (state.hasRecords) {
                    "归档后将从账户列表和记账选项中隐藏，但会保留历史流水，不影响其他账户余额。"
                } else {
                    "该账户暂无记账记录，删除后无法恢复。"
                },
            )
            AlertDialogFooter {
                AlertDialogCancel(onClick = { confirmDelete = false }, text = "取消")
                AlertDialogAction(
                    text = if (state.hasRecords) "归档" else "删除",
                    onClick = {
                        confirmDelete = false
                        viewModel.delete()
                    },
                    variant = if (state.hasRecords) AlertDialogActionVariant.Default else AlertDialogActionVariant.Destructive,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TypeChips(
    selected: AccountType,
    allowed: List<AccountType>,
    onPick: (AccountType) -> Unit,
) {
    val colors = RikkaTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        typeOptions.filter { it.first in allowed }.forEach { (type, label) ->
            val isSelected = selected == type
            Box(
                modifier = Modifier
                    .clip(RikkaTheme.shapes.md)
                    .background(if (isSelected) colors.primary else colors.muted)
                    .clickable { onPick(type) }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text(
                    text = label,
                    variant = TextVariant.Small,
                    color = if (isSelected) colors.onPrimary else colors.onSecondary,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                )
            }
        }
    }
}
