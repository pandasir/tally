package com.tally.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.db.AccountEntity
import com.tally.data.db.TxnKind
import com.tally.data.repo.LedgerRepository
import com.tally.domain.StatsGranularity
import com.tally.domain.periodBounds
import com.tally.ui.components.TxnRow
import com.tally.ui.components.buildRow
import com.tally.ui.components.dayKeyOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.ZoneId

enum class DetailPeriodMode(val label: String) {
    ALL("全部"),
    MONTH("按月"),
    YEAR("按年"),
}

data class DetailFilter(
    val periodMode: DetailPeriodMode = DetailPeriodMode.ALL,
    val yearMonth: YearMonth = YearMonth.now(),
    val kind: TxnKind? = null,
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val query: String = "",
) {
    val hasFacetFilters: Boolean
        get() = kind != null || accountId != null || categoryId != null

    val hasAnyFilter: Boolean
        get() = hasFacetFilters || periodMode != DetailPeriodMode.ALL || query.isNotBlank()

    fun stepPeriod(delta: Int): DetailFilter = when (periodMode) {
        DetailPeriodMode.MONTH -> copy(yearMonth = yearMonth.plusMonths(delta.toLong()))
        DetailPeriodMode.YEAR -> copy(yearMonth = yearMonth.plusYears(delta.toLong()))
        DetailPeriodMode.ALL -> this
    }

    fun cleared(): DetailFilter = DetailFilter(periodMode = DetailPeriodMode.ALL, yearMonth = yearMonth)
}

data class DetailSubtotal(
    val incomeMinor: Long = 0L,
    val expenseMinor: Long = 0L,
)

data class DayGroup(val key: String, val label: String, val rows: List<TxnRow>)

data class DetailUiState(
    val groups: List<DayGroup> = emptyList(),
    val filter: DetailFilter = DetailFilter(),
    val subtotal: DetailSubtotal = DetailSubtotal(),
    val totalCount: Int = 0,
    val fundAccounts: List<AccountEntity> = emptyList(),
    val categories: List<AccountEntity> = emptyList(),
) {
    val query: String get() = filter.query

    fun accountName(id: Long?): String? =
        if (id == null) null else fundAccounts.firstOrNull { it.id == id }?.name

    fun categoryName(id: Long?): String? =
        if (id == null) null else categories.firstOrNull { it.id == id }?.name
}

internal fun filterDetailRows(
    rows: List<TxnRow>,
    filter: DetailFilter,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<TxnRow> {
    val bounds = when (filter.periodMode) {
        DetailPeriodMode.ALL -> null
        DetailPeriodMode.MONTH -> periodBounds(filter.yearMonth, StatsGranularity.MONTH, zoneId)
        DetailPeriodMode.YEAR -> periodBounds(filter.yearMonth, StatsGranularity.YEAR, zoneId)
    }
    val q = filter.query.trim()

    return rows.filter { row ->
        if (bounds != null && row.occurredAt !in bounds.fromInclusive until bounds.toExclusive) {
            return@filter false
        }
        if (filter.kind != null && row.kind != filter.kind) {
            return@filter false
        }
        if (filter.accountId != null && filter.accountId !in row.accountIds) {
            return@filter false
        }
        if (filter.categoryId != null && filter.categoryId !in row.accountIds) {
            return@filter false
        }
        if (q.isNotEmpty()) {
            val matches = row.title.contains(q, ignoreCase = true) ||
                row.subtitle.contains(q, ignoreCase = true) ||
                (row.payee?.contains(q, ignoreCase = true) == true) ||
                (row.note?.contains(q, ignoreCase = true) == true)
            if (!matches) return@filter false
        }
        true
    }
}

internal fun computeDetailSubtotal(rows: List<TxnRow>): DetailSubtotal {
    var income = 0L
    var expense = 0L
    for (row in rows) {
        when (row.kind) {
            TxnKind.INCOME -> income += row.amountMinor
            TxnKind.EXPENSE -> expense += row.amountMinor
            else -> Unit
        }
    }
    return DetailSubtotal(incomeMinor = income, expenseMinor = expense)
}

class DetailViewModel(private val repository: LedgerRepository) : ViewModel() {

    private val filter = MutableStateFlow(DetailFilter())

    val state: StateFlow<DetailUiState> = combine(repository.snapshot, filter) { snapshot, activeFilter ->
        val accountById = snapshot.accounts.associateBy { it.id }
        val allRows = snapshot.transactions.map { buildRow(it, snapshot.postingsOf(it.id), accountById) }
        val filtered = filterDetailRows(allRows, activeFilter)
        val groups = filtered
            .groupBy { dayKeyOf(it.occurredAt) }
            .map { (key, list) -> DayGroup(key = key, label = list.first().dayLabel, rows = list) }
        DetailUiState(
            groups = groups,
            filter = activeFilter,
            subtotal = computeDetailSubtotal(filtered),
            totalCount = filtered.size,
            fundAccounts = snapshot.accounts.filter { it.type.isFundAccount },
            categories = snapshot.accounts.filter { it.type.isCategory },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DetailUiState(),
    )

    fun search(text: String) {
        filter.update { it.copy(query = text) }
    }

    fun setPeriodMode(mode: DetailPeriodMode) {
        filter.update { it.copy(periodMode = mode) }
    }

    fun prevPeriod() {
        filter.update { it.stepPeriod(-1) }
    }

    fun nextPeriod() {
        filter.update { it.stepPeriod(1) }
    }

    fun setKind(kind: TxnKind?) {
        filter.update { it.copy(kind = kind) }
    }

    fun setAccount(accountId: Long?) {
        filter.update { it.copy(accountId = accountId) }
    }

    fun setCategory(categoryId: Long?) {
        filter.update { it.copy(categoryId = categoryId) }
    }

    fun applyFilter(preset: DetailFilter) {
        filter.value = preset
    }

    fun clearFilters() {
        filter.update { it.cleared() }
    }

    fun delete(txnId: Long) {
        viewModelScope.launch { repository.softDelete(txnId) }
    }
}
