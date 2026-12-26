package com.tally.ui.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.repo.LedgerRepository
import com.tally.data.repo.LedgerSnapshot
import com.tally.domain.displayAmount
import com.tally.ui.components.TxnRow
import com.tally.ui.components.buildRow
import com.tally.ui.components.dayKeyOf
import com.tally.ui.detail.DayGroup
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class AccountDetailUiState(
    val loaded: Boolean = false,
    val account: AccountEntity? = null,
    val shownBalanceMinor: Long = 0L,
    val availableMinor: Long? = null,
    val totalInflowMinor: Long = 0L,
    val totalOutflowMinor: Long = 0L,
    val groups: List<DayGroup> = emptyList(),
    val txnCount: Int = 0,
)

internal fun buildAccountDetailUiState(
    accountId: Long,
    snapshot: LedgerSnapshot,
): AccountDetailUiState {
    if (accountId <= 0L) return AccountDetailUiState(loaded = true)
    val account = snapshot.account(accountId) ?: return AccountDetailUiState(loaded = true)
    val accountById = snapshot.accounts.associateBy { it.id }

    var inflow = 0L
    var outflow = 0L
    val matchingTxns = snapshot.transactions.filter { txn ->
        val postings = snapshot.postingsOf(txn.id)
        var touches = false
        for (p in postings) {
            if (p.accountId == accountId) {
                touches = true
                if (p.amountMinor > 0L) inflow += p.amountMinor
                else if (p.amountMinor < 0L) outflow += -p.amountMinor
            }
        }
        touches
    }

    val raw = snapshot.balances[accountId] ?: 0L
    val shown = displayAmount(account, raw)
    val available = if (account.type == AccountType.CREDIT && account.creditLimit != null) {
        account.creditLimit - shown
    } else {
        null
    }

    val rows: List<TxnRow> = matchingTxns.map { buildRow(it, snapshot.postingsOf(it.id), accountById) }
    val groups = rows
        .groupBy { dayKeyOf(it.occurredAt) }
        .map { (key, list) -> DayGroup(key = key, label = list.first().dayLabel, rows = list) }

    return AccountDetailUiState(
        loaded = true,
        account = account,
        shownBalanceMinor = shown,
        availableMinor = available,
        totalInflowMinor = inflow,
        totalOutflowMinor = outflow,
        groups = groups,
        txnCount = rows.size,
    )
}

class AccountDetailViewModel(repository: LedgerRepository) : ViewModel() {

    private val accountIdFlow = MutableStateFlow(0L)

    val state: StateFlow<AccountDetailUiState> = combine(
        repository.snapshot,
        accountIdFlow,
    ) { snapshot, accountId ->
        buildAccountDetailUiState(accountId, snapshot)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountDetailUiState(),
    )

    fun load(accountId: Long) {
        accountIdFlow.value = accountId
    }
}
