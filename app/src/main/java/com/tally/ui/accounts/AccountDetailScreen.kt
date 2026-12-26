package com.tally.ui.accounts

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tally.domain.formatMinor
import com.tally.ui.components.CategoryBadge
import com.tally.ui.components.FrostedCard
import com.tally.ui.components.TallyCard
import com.tally.ui.components.TallyDivider
import com.tally.ui.components.TxnListItem
import com.tally.ui.components.accountVisual
import com.tally.ui.components.money
import com.tally.ui.theme.negativeColor
import com.tally.ui.theme.positiveColor
import zed.rainxch.rikkaui.components.ui.button.Button
import zed.rainxch.rikkaui.components.ui.button.ButtonSize
import zed.rainxch.rikkaui.components.ui.button.ButtonVariant
import zed.rainxch.rikkaui.components.ui.button.IconButton
import zed.rainxch.rikkaui.components.ui.progress.Progress
import zed.rainxch.rikkaui.components.ui.text.Text
import zed.rainxch.rikkaui.components.ui.text.TextVariant
import zed.rainxch.rikkaui.foundation.RikkaTheme

@Composable
fun AccountDetailScreen(
    viewModel: AccountDetailViewModel,
    accountId: Long,
    onClose: () -> Unit,
    onEditAccount: (Long) -> Unit,
    onRepay: (Long) -> Unit,
    onEditTxn: (Long) -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val colors = RikkaTheme.colors

    LaunchedEffect(accountId) { viewModel.load(accountId) }

    val account = state.account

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
                text = account?.name ?: "账户详情",
                variant = TextVariant.H4,
                color = colors.onBackground,
                modifier = Modifier.weight(1f),
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            )
            if (account != null) {
                Button(
                    text = "编辑",
                    onClick = { onEditAccount(account.id) },
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Sm,
                )
            }
        }

        if (!state.loaded) return@Column

        if (account == null || account.archived) {
            TallyCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
                Text(
                    text = "账户不存在或已归档",
                    variant = TextVariant.P,
                    style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    text = "返回",
                    onClick = onClose,
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Default,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                FrostedCard(contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryBadge(accountVisual(account), size = 38.dp, emojiSize = 17.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (account.type.isLiability) "当前欠款" else "当前余额",
                            variant = TextVariant.Muted,
                            modifier = Modifier.weight(1f),
                            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                        )
                        if (account.type.isLiability) {
                            Button(
                                text = "还款",
                                onClick = { onRepay(account.id) },
                                variant = ButtonVariant.Default,
                                size = ButtonSize.Sm,
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = money(state.shownBalanceMinor),
                        variant = TextVariant.H1,
                        color = if (account.type.isLiability && state.shownBalanceMinor > 0L) {
                            negativeColor()
                        } else {
                            colors.onBackground
                        },
                        style = TextStyle(
                            fontSize = 32.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-1).sp,
                            fontFeatureSettings = "tnum",
                        ),
                    )

                    val limit = account.creditLimit
                    if (account.type.isLiability && limit != null && limit > 0L) {
                        val used = (state.shownBalanceMinor.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
                        Spacer(Modifier.height(12.dp))
                        Progress(
                            progress = used,
                            trackColor = colors.muted,
                            fillColor = if (used > 0.8f) colors.destructive else colors.primary,
                            height = 6.dp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth()) {
                            Text(
                                text = "可用 ${formatMinor(state.availableMinor ?: 0L)}",
                                variant = TextVariant.Muted,
                                modifier = Modifier.weight(1f),
                                style = TextStyle(fontSize = 12.sp, fontFeatureSettings = "tnum"),
                            )
                            val dayInfo = buildString {
                                account.billDay?.let { append("账单日 ").append(it).append(" 号") }
                                if (account.billDay != null && account.dueDay != null) append(" · ")
                                account.dueDay?.let { append("还款日 ").append(it).append(" 号") }
                            }
                            if (dayInfo.isNotEmpty()) {
                                Text(
                                    text = dayInfo,
                                    variant = TextVariant.Muted,
                                    style = TextStyle(fontSize = 12.sp),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    TallyDivider()
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("累计流入", variant = TextVariant.Muted, style = TextStyle(fontSize = 11.sp))
                            Text(
                                text = "+" + money(state.totalInflowMinor),
                                variant = TextVariant.P,
                                color = positiveColor(),
                                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("累计流出", variant = TextVariant.Muted, style = TextStyle(fontSize = 11.sp))
                            Text(
                                text = money(state.totalOutflowMinor),
                                variant = TextVariant.P,
                                color = colors.onBackground,
                                style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                            )
                        }
                    }
                }
            }

            if (state.groups.isEmpty()) {
                item {
                    TallyCard {
                        Text(
                            text = "该账户还没有关联流水",
                            variant = TextVariant.Muted,
                            style = TextStyle(fontSize = 14.sp),
                        )
                    }
                }
            } else {
                state.groups.forEach { group ->
                    item(key = "hdr-${group.key}") {
                        Text(
                            text = group.label,
                            variant = TextVariant.Muted,
                            modifier = Modifier.padding(start = 2.dp, top = 6.dp),
                            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                    item(key = "grp-${group.key}") {
                        TallyCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 2.dp)) {
                            group.rows.forEachIndexed { index, row ->
                                if (index > 0) TallyDivider()
                                TxnListItem(row = row, onClick = { onEditTxn(row.id) })
                            }
                        }
                    }
                }
            }
        }
    }
}
