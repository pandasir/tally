package com.tally.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tally.data.repo.LedgerRepository
import com.tally.data.repo.LedgerSnapshot
import com.tally.domain.AssetMetric
import com.tally.domain.CategoryBreakdownItem
import com.tally.domain.MonthlyBucket
import com.tally.domain.NetWorthPoint
import com.tally.domain.NetWorthSeries
import com.tally.domain.PeriodStats
import com.tally.domain.StatsGranularity
import com.tally.domain.StatsTab
import com.tally.domain.TrendRange
import com.tally.domain.TrendSummary
import com.tally.domain.buildNetWorthSeries
import com.tally.domain.computeMonthlyTrend
import com.tally.domain.computePeriodStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

enum class BreakdownKind(val label: String) {
    EXPENSE("支出"),
    INCOME("收入"),
}

data class StatsSelection(
    val tab: StatsTab = StatsTab.FLOW,
    val granularity: StatsGranularity = StatsGranularity.MONTH,
    val selectedMonth: YearMonth = YearMonth.now(),
    val breakdownKind: BreakdownKind = BreakdownKind.EXPENSE,
    val trendRange: TrendRange = TrendRange.DAYS_30,
    val assetMetric: AssetMetric = AssetMetric.NET_WORTH,
    val scrubbedIndex: Int? = null,
) {
    fun stepPeriod(delta: Int): StatsSelection {
        val next = when (granularity) {
            StatsGranularity.MONTH -> selectedMonth.plusMonths(delta.toLong())
            StatsGranularity.YEAR -> selectedMonth.plusYears(delta.toLong())
        }
        return copy(selectedMonth = next)
    }

    fun selectBucket(bucket: MonthlyBucket): StatsSelection = copy(
        granularity = StatsGranularity.MONTH,
        selectedMonth = bucket.yearMonth,
    )

    fun withTab(nextTab: StatsTab): StatsSelection =
        if (nextTab == tab) this else copy(tab = nextTab, scrubbedIndex = null)

    fun withRange(range: TrendRange): StatsSelection =
        if (range == trendRange) this else copy(trendRange = range, scrubbedIndex = null)

    fun withMetric(metric: AssetMetric): StatsSelection =
        if (metric == assetMetric) this else copy(assetMetric = metric, scrubbedIndex = null)
}

data class StatsUiState(
    val selection: StatsSelection = StatsSelection(),
    val periodStats: PeriodStats = PeriodStats(0L, 0L, 0L, 0L, emptyList(), emptyList()),
    val monthlyTrend: List<MonthlyBucket> = emptyList(),
    val netWorthSeries: NetWorthSeries = NetWorthSeries(
        points = emptyList(),
        summary = TrendSummary(0L, 0L, 0L, null, 0L, 0L),
    ),
    val today: LocalDate = LocalDate.now(),
) {
    val activeBreakdown: List<CategoryBreakdownItem>
        get() = when (selection.breakdownKind) {
            BreakdownKind.EXPENSE -> periodStats.expenseBreakdown
            BreakdownKind.INCOME -> periodStats.incomeBreakdown
        }

    val selectedBucketIndex: Int?
        get() = when (selection.granularity) {
            StatsGranularity.MONTH -> monthlyTrend.indexOfFirst { it.yearMonth == selection.selectedMonth }
                .takeIf { it >= 0 }
            StatsGranularity.YEAR -> null
        }

    val inspectedPoint: NetWorthPoint?
        get() {
            val idx = selection.scrubbedIndex ?: return null
            return netWorthSeries.points.getOrNull(idx)
        }
}

internal fun computeStatsUiState(
    snapshot: LedgerSnapshot,
    selection: StatsSelection,
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): StatsUiState {
    val periodStats = computePeriodStats(
        accounts = snapshot.accounts,
        transactions = snapshot.transactions,
        postings = snapshot.postings,
        yearMonth = selection.selectedMonth,
        granularity = selection.granularity,
        today = today,
        zoneId = zoneId,
    )
    val trend = computeMonthlyTrend(
        accounts = snapshot.accounts,
        transactions = snapshot.transactions,
        postings = snapshot.postings,
        yearMonth = selection.selectedMonth,
        granularity = selection.granularity,
        zoneId = zoneId,
    )
    val netWorthSeries = buildNetWorthSeries(
        accounts = snapshot.accounts,
        transactions = snapshot.transactions,
        postings = snapshot.postings,
        range = selection.trendRange,
        metric = selection.assetMetric,
        today = today,
        zoneId = zoneId,
    )
    val safeScrub = selection.scrubbedIndex?.takeIf { it in netWorthSeries.points.indices }
    return StatsUiState(
        selection = if (safeScrub == selection.scrubbedIndex) selection else selection.copy(scrubbedIndex = safeScrub),
        periodStats = periodStats,
        monthlyTrend = trend,
        netWorthSeries = netWorthSeries,
        today = today,
    )
}

class StatsViewModel(
    repository: LedgerRepository,
) : ViewModel() {

    private val selection = MutableStateFlow(StatsSelection())

    val state: StateFlow<StatsUiState> = combine(repository.snapshot, selection) { snapshot, sel ->
        computeStatsUiState(snapshot = snapshot, selection = sel)
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatsUiState(),
        )

    fun setTab(tab: StatsTab) = selection.update { it.withTab(tab) }

    fun setGranularity(granularity: StatsGranularity) =
        selection.update { it.copy(granularity = granularity) }

    fun prevPeriod() = selection.update { it.stepPeriod(-1) }

    fun nextPeriod() = selection.update { it.stepPeriod(1) }

    fun selectBucket(index: Int) {
        val bucket = state.value.monthlyTrend.getOrNull(index) ?: return
        selection.update { it.selectBucket(bucket) }
    }

    fun setBreakdownKind(kind: BreakdownKind) =
        selection.update { it.copy(breakdownKind = kind) }

    fun setTrendRange(range: TrendRange) = selection.update { it.withRange(range) }

    fun setAssetMetric(metric: AssetMetric) = selection.update { it.withMetric(metric) }

    fun setScrubbedIndex(index: Int?) = selection.update { it.copy(scrubbedIndex = index) }
}
