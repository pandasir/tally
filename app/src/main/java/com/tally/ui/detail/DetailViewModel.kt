package com.tally.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.repo.LedgerRepository
import com.tally.ui.components.TxnRow
import com.tally.ui.components.buildRow
import com.tally.ui.components.dayKeyOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailUiState(
    val groups: List<DayGroup> = emptyList(),
    val query: String = "",
)

data class DayGroup(val key: String, val label: String, val rows: List<TxnRow>)

class DetailViewModel(private val repository: LedgerRepository) : ViewModel() {

    private val query = MutableStateFlow("")

    val state: StateFlow<DetailUiState> = combine(repository.snapshot, query) { snapshot, q ->
        val accountById = snapshot.accounts.associateBy { it.id }
        val rows = snapshot.transactions
            .map { buildRow(it, snapshot.postingsOf(it.id), accountById) }
            .filter { row ->
                q.isBlank() ||
                    row.title.contains(q, ignoreCase = true) ||
                    row.subtitle.contains(q, ignoreCase = true)
            }
        val groups = rows
            .groupBy { dayKeyOf(it.occurredAt) }
            .map { (key, list) -> DayGroup(key = key, label = list.first().dayLabel, rows = list) }
        DetailUiState(groups = groups, query = q)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DetailUiState(),
    )

    fun search(text: String) {
        query.value = text
    }

    fun delete(txnId: Long) {
        viewModelScope.launch { repository.softDelete(txnId) }
    }
}
