package com.tally.ui.stats

import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.PostingEntity
import com.tally.data.db.TransactionEntity
import com.tally.data.db.TxnKind
import com.tally.data.repo.LedgerSnapshot
import com.tally.domain.AssetMetric
import com.tally.domain.MonthlyBucket
import com.tally.domain.StatsGranularity
import com.tally.domain.StatsTab
import com.tally.domain.TrendRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class StatsViewModelTest {

    private val zone = ZoneId.of("Asia/Shanghai")
    private val today = LocalDate.of(2026, 12, 26)
    private val bank = AccountEntity(id = 1, name = "招行", type = AccountType.BANK)
    private val food = AccountEntity(id = 10, name = "餐饮", type = AccountType.EXPENSE)
    private val salary = AccountEntity(id = 20, name = "工资", type = AccountType.INCOME)

    private fun millis(date: LocalDate): Long =
        date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun sampleSnapshot(): LedgerSnapshot {
        val accounts = listOf(bank, food, salary)
        val txns = listOf(
            TransactionEntity(id = 1, occurredAt = millis(LocalDate.of(2026, 3, 10)), kind = TxnKind.INCOME),
            TransactionEntity(id = 2, occurredAt = millis(LocalDate.of(2026, 3, 12)), kind = TxnKind.EXPENSE),
            TransactionEntity(id = 3, occurredAt = millis(LocalDate.of(2026, 12, 2)), kind = TxnKind.EXPENSE),
        )
        val postings = listOf(
            PostingEntity(txnId = 1, accountId = salary.id, amountMinor = -500_000),
            PostingEntity(txnId = 1, accountId = bank.id, amountMinor = 500_000),
            PostingEntity(txnId = 2, accountId = bank.id, amountMinor = -80_000),
            PostingEntity(txnId = 2, accountId = food.id, amountMinor = 80_000),
            PostingEntity(txnId = 3, accountId = bank.id, amountMinor = -20_000),
            PostingEntity(txnId = 3, accountId = food.id, amountMinor = 20_000),
        )
        return LedgerSnapshot(accounts = accounts, transactions = txns, postings = postings)
    }

    @Test
    fun `switching tabs range and metric clears active scrub index`() {
        val base = StatsSelection(tab = StatsTab.ASSETS, scrubbedIndex = 5)
        assertNull(base.withTab(StatsTab.FLOW).scrubbedIndex)
        assertNull(base.withRange(TrendRange.MONTHS_6).scrubbedIndex)
        assertNull(base.withMetric(AssetMetric.ASSETS).scrubbedIndex)
    }

    @Test
    fun `selecting bar bucket in year mode switches to month mode`() {
        val yearSelection = StatsSelection(
            granularity = StatsGranularity.YEAR,
            selectedMonth = YearMonth.of(2026, 12),
        )
        val marchBucket = MonthlyBucket(YearMonth.of(2026, 3), income = 500_000, expense = 80_000)
        val updated = yearSelection.selectBucket(marchBucket)

        assertEquals(StatsGranularity.MONTH, updated.granularity)
        assertEquals(YearMonth.of(2026, 3), updated.selectedMonth)

        val state = computeStatsUiState(sampleSnapshot(), updated, today = today, zoneId = zone)
        assertEquals(500_000L, state.periodStats.income)
        assertEquals(80_000L, state.periodStats.expense)
        assertEquals(5, state.selectedBucketIndex)
    }

    @Test
    fun `stepPeriod advances months in month mode and years in year mode`() {
        val month = StatsSelection(granularity = StatsGranularity.MONTH, selectedMonth = YearMonth.of(2026, 1))
        assertEquals(YearMonth.of(2025, 12), month.stepPeriod(-1).selectedMonth)
        assertEquals(YearMonth.of(2026, 2), month.stepPeriod(1).selectedMonth)

        val year = StatsSelection(granularity = StatsGranularity.YEAR, selectedMonth = YearMonth.of(2026, 6))
        assertEquals(YearMonth.of(2025, 6), year.stepPeriod(-1).selectedMonth)
        assertEquals(YearMonth.of(2027, 6), year.stepPeriod(1).selectedMonth)
    }

    @Test
    fun `computeStatsUiState switches breakdown and clamps stale scrub index`() {
        val snap = sampleSnapshot()
        val incomeSel = StatsSelection(
            selectedMonth = YearMonth.of(2026, 3),
            breakdownKind = BreakdownKind.INCOME,
            trendRange = TrendRange.DAYS_30,
            scrubbedIndex = 999,
        )
        val state = computeStatsUiState(snap, incomeSel, today = today, zoneId = zone)
        assertEquals(listOf("工资"), state.activeBreakdown.map { it.name })
        assertNull(state.inspectedPoint)
        assertNull(state.selection.scrubbedIndex)

        val validScrub = incomeSel.copy(scrubbedIndex = 29)
        val scrubbedState = computeStatsUiState(snap, validScrub, today = today, zoneId = zone)
        assertEquals(today, scrubbedState.inspectedPoint?.date)
        assertEquals(400_000L, scrubbedState.inspectedPoint?.net)
    }
}
