package com.tally.domain

import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.PostingEntity
import com.tally.data.db.TransactionEntity
import com.tally.data.db.TxnKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class AnalyticsTest {

    private val zone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val bank = AccountEntity(id = 1, name = "招行", type = AccountType.BANK)
    private val credit = AccountEntity(id = 2, name = "招行信用卡", type = AccountType.CREDIT)
    private val archivedBank = AccountEntity(id = 3, name = "旧卡", type = AccountType.BANK, archived = true)
    private val equity = AccountEntity(id = 4, name = "余额调整", type = AccountType.EQUITY)
    private val food = AccountEntity(id = 10, name = "餐饮", type = AccountType.EXPENSE)
    private val transport = AccountEntity(id = 11, name = "交通", type = AccountType.EXPENSE)
    private val salary = AccountEntity(id = 20, name = "工资", type = AccountType.INCOME)
    private val bonus = AccountEntity(id = 21, name = "奖金", type = AccountType.INCOME)
    private val accounts = listOf(bank, credit, archivedBank, equity, food, transport, salary, bonus)

    private fun millis(date: LocalDate, hour: Int = 12): Long =
        date.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun pair(
        id: Long,
        kind: TxnKind,
        date: LocalDate,
        fromId: Long,
        toId: Long,
        amount: Long,
        deletedAt: Long? = null,
    ): Pair<TransactionEntity, List<PostingEntity>> {
        val txn = TransactionEntity(id = id, occurredAt = millis(date), kind = kind, deletedAt = deletedAt)
        val postings = listOf(
            PostingEntity(txnId = id, accountId = fromId, amountMinor = -amount),
            PostingEntity(txnId = id, accountId = toId, amountMinor = amount),
        )
        return txn to postings
    }

    @Test
    fun `month summary excludes transfers adjustments and soft-deleted entries`() {
        val entries = listOf(
            pair(1, TxnKind.INCOME, LocalDate.of(2026, 12, 1), salary.id, bank.id, 1_000_000),
            pair(2, TxnKind.EXPENSE, LocalDate.of(2026, 12, 3), bank.id, food.id, 30_000),
            pair(3, TxnKind.EXPENSE, LocalDate.of(2026, 12, 5), credit.id, transport.id, 10_000),
            // 还款转账不计入收支
            pair(4, TxnKind.TRANSFER, LocalDate.of(2026, 12, 6), bank.id, credit.id, 10_000),
            // 余额调整不计入收支
            pair(5, TxnKind.ADJUST, LocalDate.of(2026, 12, 7), equity.id, bank.id, 500_000),
            // 软删除支出不计入收支
            pair(6, TxnKind.EXPENSE, LocalDate.of(2026, 12, 8), bank.id, food.id, 99_900, deletedAt = 1L),
        )
        val txns = entries.map { it.first }
        val postings = entries.flatMap { it.second }

        val stats = computePeriodStats(
            accounts = accounts,
            transactions = txns,
            postings = postings,
            yearMonth = YearMonth.of(2026, 12),
            granularity = StatsGranularity.MONTH,
            today = LocalDate.of(2026, 12, 10),
            zoneId = zone,
        )

        assertEquals(1_000_000L, stats.income)
        assertEquals(40_000L, stats.expense)
        assertEquals(960_000L, stats.balance)
        // 当前月第 10 天 -> 日均 40000 / 10 = 4000
        assertEquals(4_000L, stats.avgExpense)
        assertEquals(listOf("餐饮", "交通"), stats.expenseBreakdown.map { it.name })
        assertEquals(0.75f, stats.expenseBreakdown[0].fraction, 0.0001f)
        assertEquals(0.25f, stats.expenseBreakdown[1].fraction, 0.0001f)
        assertEquals(listOf("工资"), stats.incomeBreakdown.map { it.name })
    }

    @Test
    fun `past month and year use full period denominators and handle empty period`() {
        val entries = listOf(
            pair(1, TxnKind.EXPENSE, LocalDate.of(2026, 2, 10), bank.id, food.id, 28_000),
            pair(2, TxnKind.EXPENSE, LocalDate.of(2026, 11, 2), bank.id, transport.id, 8_000),
            pair(3, TxnKind.INCOME, LocalDate.of(2026, 11, 15), bonus.id, bank.id, 200_000),
        )
        val txns = entries.map { it.first }
        val postings = entries.flatMap { it.second }

        val pastMonth = computePeriodStats(
            accounts = accounts,
            transactions = txns,
            postings = postings,
            yearMonth = YearMonth.of(2026, 2),
            granularity = StatsGranularity.MONTH,
            today = LocalDate.of(2026, 12, 26),
            zoneId = zone,
        )
        assertEquals(1_000L, pastMonth.avgExpense) // 2026年2月有28天

        val currentYear = computePeriodStats(
            accounts = accounts,
            transactions = txns,
            postings = postings,
            yearMonth = YearMonth.of(2026, 12),
            granularity = StatsGranularity.YEAR,
            today = LocalDate.of(2026, 12, 26),
            zoneId = zone,
        )
        assertEquals(200_000L, currentYear.income)
        assertEquals(36_000L, currentYear.expense)
        assertEquals(3_000L, currentYear.avgExpense) // 12 月 -> 36000 / 12

        val pastYear = computePeriodStats(
            accounts = accounts,
            transactions = txns,
            postings = postings,
            yearMonth = YearMonth.of(2025, 1),
            granularity = StatsGranularity.YEAR,
            today = LocalDate.of(2026, 12, 26),
            zoneId = zone,
        )
        assertEquals(0L, pastYear.income)
        assertEquals(0L, pastYear.expense)
        assertEquals(0L, pastYear.balance)
        assertEquals(0L, pastYear.avgExpense)
        assertTrue(pastYear.expenseBreakdown.isEmpty())
        assertTrue(pastYear.incomeBreakdown.isEmpty())
    }

    @Test
    fun `monthly trend returns 6 months ending at selected month and 12 months for year`() {
        val entries = listOf(
            pair(1, TxnKind.INCOME, LocalDate.of(2026, 1, 5), salary.id, bank.id, 100_000),
            pair(2, TxnKind.EXPENSE, LocalDate.of(2026, 1, 6), bank.id, food.id, 20_000),
            pair(3, TxnKind.EXPENSE, LocalDate.of(2026, 12, 1), bank.id, food.id, 50_000),
            pair(4, TxnKind.TRANSFER, LocalDate.of(2026, 12, 2), bank.id, credit.id, 30_000),
        )
        val txns = entries.map { it.first }
        val postings = entries.flatMap { it.second }

        val sixMonths = computeMonthlyTrend(
            accounts = accounts,
            transactions = txns,
            postings = postings,
            yearMonth = YearMonth.of(2026, 1),
            granularity = StatsGranularity.MONTH,
            zoneId = zone,
        )
        assertEquals(6, sixMonths.size)
        assertEquals(YearMonth.of(2025, 8), sixMonths.first().yearMonth)
        assertEquals(YearMonth.of(2026, 1), sixMonths.last().yearMonth)
        assertEquals(100_000L, sixMonths.last().income)
        assertEquals(20_000L, sixMonths.last().expense)

        val fullYear = computeMonthlyTrend(
            accounts = accounts,
            transactions = txns,
            postings = postings,
            yearMonth = YearMonth.of(2026, 6),
            granularity = StatsGranularity.YEAR,
            zoneId = zone,
        )
        assertEquals(12, fullYear.size)
        assertEquals(YearMonth.of(2026, 1), fullYear.first().yearMonth)
        assertEquals(YearMonth.of(2026, 12), fullYear.last().yearMonth)
        assertEquals(50_000L, fullYear.last().expense)
        assertEquals(0L, fullYear.last().income)
    }

    @Test
    fun `net worth series folds pre-range balance and matches netWorthOf at endpoint`() {
        val today = LocalDate.of(2026, 12, 26)
        val entries = listOf(
            // 区间外期初余额（超过 30 天前）
            pair(1, TxnKind.ADJUST, LocalDate.of(2026, 1, 1), equity.id, bank.id, 1_000_000),
            // 归档账户不计入净资产（与 netWorthOf 一致）
            pair(2, TxnKind.ADJUST, LocalDate.of(2026, 1, 2), equity.id, archivedBank.id, 500_000),
            // 近 30 天内信用卡消费产生负债
            pair(3, TxnKind.EXPENSE, LocalDate.of(2026, 12, 10), credit.id, food.id, 200_000),
            // 软删除交易不计入
            pair(4, TxnKind.EXPENSE, LocalDate.of(2026, 12, 12), bank.id, food.id, 300_000, deletedAt = 1L),
            // 还款：资产 -100000，负债 -100000，净资产不变
            pair(5, TxnKind.TRANSFER, LocalDate.of(2026, 12, 20), bank.id, credit.id, 100_000),
        )
        val txns = entries.map { it.first }
        val postings = entries.flatMap { it.second }

        val series = buildNetWorthSeries(
            accounts = accounts,
            transactions = txns,
            postings = postings,
            range = TrendRange.DAYS_30,
            metric = AssetMetric.NET_WORTH,
            today = today,
            zoneId = zone,
        )

        assertEquals(30, series.points.size)
        assertEquals(LocalDate.of(2026, 11, 27), series.points.first().date)
        assertEquals(1_000_000L, series.points.first().net)
        assertEquals(today, series.points.last().date)

        val livePostings = txns.filter { it.deletedAt == null }.map { it.id }.toHashSet()
        val expectedNow = netWorthOf(accounts, balancesOf(postings.filter { it.txnId in livePostings }))
        assertEquals(expectedNow.assets, series.points.last().assets)
        assertEquals(expectedNow.liabilities, series.points.last().liabilities)
        assertEquals(expectedNow.net, series.points.last().net)

        assertEquals(1_000_000L, series.summary.start)
        assertEquals(800_000L, series.summary.end)
        assertEquals(-200_000L, series.summary.delta)
        assertEquals(-0.2, series.summary.deltaRatio!!, 0.0001)
    }

    @Test
    fun `net worth series handles zero baseline and negative net worth safely`() {
        val today = LocalDate.of(2026, 12, 26)
        val entries = listOf(
            pair(1, TxnKind.EXPENSE, LocalDate.of(2026, 12, 25), credit.id, food.id, 50_000),
        )
        val txns = entries.map { it.first }
        val postings = entries.flatMap { it.second }

        val series = buildNetWorthSeries(
            accounts = accounts,
            transactions = txns,
            postings = postings,
            range = TrendRange.ALL,
            metric = AssetMetric.NET_WORTH,
            today = today,
            zoneId = zone,
        )

        assertEquals(2, series.points.size)
        assertEquals(-50_000L, series.points.first().net)
        assertEquals(-50_000L, series.points.last().net)

        val emptyZero = buildNetWorthSeries(
            accounts = accounts,
            transactions = emptyList(),
            postings = emptyList(),
            range = TrendRange.DAYS_30,
            metric = AssetMetric.NET_WORTH,
            today = today,
            zoneId = zone,
        )
        assertEquals(0L, emptyZero.summary.start)
        assertEquals(0L, emptyZero.summary.end)
        assertNull(emptyZero.summary.deltaRatio)

        // 期初 0 -> 期末负值：不应除零
        val zeroToNeg = summarizeSeries(
            listOf(
                NetWorthPoint(LocalDate.of(2026, 12, 25), assets = 0L, liabilities = 0L),
                NetWorthPoint(LocalDate.of(2026, 12, 26), assets = 0L, liabilities = 50_000L),
            ),
            AssetMetric.NET_WORTH,
        )
        assertEquals(-50_000L, zeroToNeg.delta)
        assertNull(zeroToNeg.deltaRatio)

        // 负值改善：-100000 -> -50000 => +50%
        val recovering = summarizeSeries(
            listOf(
                NetWorthPoint(LocalDate.of(2026, 12, 25), assets = 0L, liabilities = 100_000L),
                NetWorthPoint(LocalDate.of(2026, 12, 26), assets = 0L, liabilities = 50_000L),
            ),
            AssetMetric.NET_WORTH,
        )
        assertEquals(50_000L, recovering.delta)
        assertEquals(0.5, recovering.deltaRatio!!, 0.0001)
    }
}
