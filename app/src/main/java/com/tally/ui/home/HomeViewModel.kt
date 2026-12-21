package com.tally.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

data class HomeUiState(
    val monthExpense: Long = 0,
    val monthIncome: Long = 0,
    val netWorth: NetWorth = NetWorth(0, 0),
    val recent: List<TxnRow> = emptyList(),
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
            val accountById = snapshot.accounts.associateBy { it.id }
            val recent = snapshot.transactions.take(8).map {
                buildRow(it, snapshot.postingsOf(it.id), accountById)
            }
            HomeUiState(
                monthExpense = summary.expense,
                monthIncome = summary.income,
                netWorth = snapshot.netWorth,
                recent = recent,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(),
        )
}
