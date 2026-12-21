package com.tally.ui.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.repo.LedgerRepository
import com.tally.domain.NetWorth
import com.tally.domain.displayAmount
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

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
    val netWorth: NetWorth = NetWorth(0, 0),
)

class AccountsViewModel(repository: LedgerRepository) : ViewModel() {

    val state: StateFlow<AccountsUiState> = repository.snapshot
        .map { snapshot ->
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
            AccountsUiState(
                assets = snapshot.assetAccounts.map(::row),
                liabilities = snapshot.liabilityAccounts.map(::row),
                netWorth = snapshot.netWorth,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AccountsUiState(),
        )
}
