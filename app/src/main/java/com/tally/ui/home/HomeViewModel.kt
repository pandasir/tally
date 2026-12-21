package com.tally.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountType
import com.tally.data.repo.LedgerRepository
import com.tally.domain.NetWorth
import com.tally.domain.summarize
import com.tally.ui.components.TxnRow
import com.tally.ui.components.buildRow
import com.tally.ui.components.monthRange
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class CategorySpend(
    val name: String,
    val amountMinor: Long,
    val fraction: Float,
)

data class HomeUiState(
    val monthExpense: Long = 0,
    val monthIncome: Long = 0,
    val netWorth: NetWorth = NetWorth(0, 0),
    val recent: List<TxnRow> = emptyList(),
    val breakdown: List<CategorySpend> = emptyList(),
)

class HomeViewModel(repository: LedgerRepository) : ViewModel() {

    val state: StateFlow<HomeUiState> = repository.snapshot
        .map { snapshot ->
            val (from, to) = monthRange()
            val summary = summarize(
                accounts = snapshot.accounts,
                transactions = snapshot.transactions,
                postings = snapshot.postings,
                fromInclusive = from,
                toExclusive = to,
            )

            val monthTxnIds = snapshot.transactions
                .filter { it.occurredAt in from until to }
                .mapTo(HashSet()) { it.id }

            val grouped = snapshot.postings
                .filter { it.txnId in monthTxnIds }
                .groupBy { it.accountId }
                .mapNotNull { (accountId, postings) ->
                    val account = snapshot.account(accountId) ?: return@mapNotNull null
                    if (account.type != AccountType.EXPENSE) return@mapNotNull null
                    val sum = postings.sumOf { it.amountMinor }
                    if (sum <= 0) null else account.name to sum
                }
                .sortedByDescending { it.second }

            val total = grouped.sumOf { it.second }
            val breakdown = grouped.map { (name, amount) ->
                CategorySpend(
                    name = name,
                    amountMinor = amount,
                    fraction = if (total > 0) amount.toFloat() / total else 0f,
                )
            }

            val accountById = snapshot.accounts.associateBy { it.id }
            val recent = snapshot.transactions.take(6).map {
                buildRow(it, snapshot.postingsOf(it.id), accountById)
            }

            HomeUiState(
                monthExpense = summary.expense,
                monthIncome = summary.income,
                netWorth = snapshot.netWorth,
                recent = recent,
                breakdown = breakdown,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(),
        )
}
