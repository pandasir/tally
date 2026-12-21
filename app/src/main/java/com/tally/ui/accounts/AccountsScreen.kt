package com.tally.ui.accounts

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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tally.domain.formatMinor
import com.tally.ui.components.LabelValue
import com.tally.ui.components.SectionCard
import com.tally.ui.components.money

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(viewModel: AccountsViewModel) {
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = { TopAppBar(title = { Text("账户") }) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionCard {
                    Text(
                        text = "净资产",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = money(state.netWorth.net),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth()) {
                        LabelValue("总资产", money(state.netWorth.assets), Modifier.weight(1f))
                        LabelValue(
                            "总负债",
                            money(state.netWorth.liabilities),
                            Modifier.weight(1f),
                            valueColor = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            item { SectionHeader("资产") }

            if (state.assets.isEmpty()) {
                item { EmptyHint("还没有资产账户") }
            } else {
                items(state.assets, key = { "a" + it.account.id }) { row ->
                    AccountLine(
                        name = row.account.name,
                        amount = money(row.amountMinor),
                        hint = null,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }

            item { SectionHeader("负债") }

            if (state.liabilities.isEmpty()) {
                item { EmptyHint("没有负债，挺好") }
            } else {
                items(state.liabilities, key = { "l" + it.account.id }) { row ->
                    val hint = buildString {
                        if (row.availableMinor != null) {
                            append("可用 ").append(formatMinor(row.availableMinor))
                        }
                        if (row.billDay != null) {
                            if (isNotEmpty()) append("    ")
                            append("账单日 ").append(row.billDay).append(" 号")
                        }
                        if (row.dueDay != null) {
                            append("   还款日 ").append(row.dueDay).append(" 号")
                        }
                    }
                    AccountLine(
                        name = row.account.name,
                        amount = money(row.amountMinor),
                        hint = hint.ifBlank { null },
                        amountColor = MaterialTheme.colorScheme.error,
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 12.dp),
    )
}

@Composable
private fun AccountLine(
    name: String,
    amount: String,
    hint: String?,
    amountColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            if (!hint.isNullOrBlank()) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = amount,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = amountColor,
        )
    }
}
