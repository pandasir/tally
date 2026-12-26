package com.tally.ui.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.repo.LedgerRepository
import com.tally.data.repo.LedgerSnapshot
import com.tally.domain.NetWorth
import com.tally.domain.displayAmount
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AccountRow(
    val account: AccountEntity,
    val amountMinor: Long,
    val creditLimit: Long?,
    val availableMinor: Long?,
    val billDay: Int?,
    val dueDay: Int?,
)

data class AccountsUiState(
    val assets: List<AccountRow> = emptyList(),
    val liabilities: List<AccountRow> = emptyList(),
    val archived: List<AccountRow> = emptyList(),
    val netWorth: NetWorth = NetWorth(0, 0),
)

internal fun buildAccountsUiState(snapshot: LedgerSnapshot): AccountsUiState {
    fun row(account: AccountEntity): AccountRow {
        val raw = snapshot.balances[account.id] ?: 0L
        val shown = displayAmount(account, raw)
        val limit = account.creditLimit
        val available = if (account.type == AccountType.CREDIT && limit != null) {
            limit - shown
        } else {
            null
        }
        return AccountRow(
            account = account,
            amountMinor = shown,
            creditLimit = limit,
            availableMinor = available,
            billDay = account.billDay,
            dueDay = account.dueDay,
        )
    }

    val archivedFunds = snapshot.accounts
        .filter { it.type.isFundAccount && it.archived }
        .map(::row)

    return AccountsUiState(
        assets = snapshot.assetAccounts.map(::row),
        liabilities = snapshot.liabilityAccounts.map(::row),
        archived = archivedFunds,
        netWorth = snapshot.netWorth,
    )
}

class AccountsViewModel(private val repository: LedgerRepository) : ViewModel() {

    val state: StateFlow<AccountsUiState> = repository.snapshot
        .map(::buildAccountsUiState)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AccountsUiState(),
        )

    fun restoreAccount(id: Long) {
        viewModelScope.launch { repository.archiveAccount(id, false) }
    }
}
