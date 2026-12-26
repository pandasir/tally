package com.tally.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.repo.LedgerRepository
import com.tally.ui.components.TxnRow
import com.tally.ui.components.buildRow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DeletedTxnItem(
    val row: TxnRow,
    val deletedAt: Long,
)

data class RecycleBinUiState(
    val items: List<DeletedTxnItem> = emptyList(),
    val busy: Boolean = false,
)

class RecycleBinViewModel(private val repository: LedgerRepository) : ViewModel() {

    private val busy = MutableStateFlow(false)

    val state: StateFlow<RecycleBinUiState> = combine(repository.deletedSnapshot, busy) { snapshot, isBusy ->
        val accountById = snapshot.accounts.associateBy { it.id }
        val items = snapshot.transactions.map { txn ->
            DeletedTxnItem(
                row = buildRow(txn, snapshot.postingsOf(txn.id), accountById),
                deletedAt = txn.deletedAt ?: txn.occurredAt,
            )
        }
        RecycleBinUiState(items = items, busy = isBusy)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecycleBinUiState(),
    )

    fun restore(txnId: Long) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            try {
                repository.restore(txnId)
            } finally {
                busy.value = false
            }
        }
    }

    fun hardDelete(txnId: Long) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            try {
                repository.hardDelete(txnId)
            } finally {
                busy.value = false
            }
        }
    }

    fun emptyAll() {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            try {
                repository.emptyRecycleBin()
            } finally {
                busy.value = false
            }
        }
    }
}
