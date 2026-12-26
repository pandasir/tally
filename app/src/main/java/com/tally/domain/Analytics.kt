package com.tally.domain

import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.PostingEntity
import com.tally.data.db.TransactionEntity
import com.tally.data.db.TxnKind
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.abs

enum class StatsTab { FLOW, ASSETS }

enum class StatsGranularity { MONTH, YEAR }

enum class TrendRange(val label: String) {
    DAYS_30("近30天"),
    MONTHS_6("近6月"),
    YEAR_1("近1年"),
    ALL("全部"),
}

enum class AssetMetric(val label: String) {
    NET_WORTH("净资产"),
    ASSETS("总资产"),
    LIABILITIES("总负债"),
}

data class PeriodBounds(val fromInclusive: Long, val toExclusive: Long)

data class CategoryBreakdownItem(
    val accountId: Long,
    val name: String,
    val amountMinor: Long,
    val fraction: Float,
)

data class PeriodStats(
    val income: Long,
    val expense: Long,
    val balance: Long,
    val avgExpense: Long,
    val expenseBreakdown: List<CategoryBreakdownItem>,
    val incomeBreakdown: List<CategoryBreakdownItem>,
)

data class MonthlyBucket(
    val yearMonth: YearMonth,
    val income: Long,
    val expense: Long,
)

data class NetWorthPoint(
    val date: LocalDate,
    val assets: Long,
    val liabilities: Long,
) {
    val net: Long get() = assets - liabilities

    fun valueFor(metric: AssetMetric): Long = when (metric) {
        AssetMetric.NET_WORTH -> net
        AssetMetric.ASSETS -> assets
        AssetMetric.LIABILITIES -> liabilities
    }
}

data class TrendSummary(
    val start: Long,
    val end: Long,
    val delta: Long,
    val deltaRatio: Double?,
    val min: Long,
    val max: Long,
)

data class NetWorthSeries(
    val points: List<NetWorthPoint>,
    val summary: TrendSummary,
)

/**
 * 计算选定自然月或自然年的 [fromInclusive, toExclusive) 毫秒区间。
 */
fun periodBounds(
    yearMonth: YearMonth,
    granularity: StatsGranularity,
    zoneId: ZoneId = ZoneId.systemDefault(),
): PeriodBounds {
    val startDate: LocalDate
    val endDate: LocalDate
    when (granularity) {
        StatsGranularity.MONTH -> {
            startDate = yearMonth.atDay(1)
            endDate = yearMonth.plusMonths(1).atDay(1)
        }
        StatsGranularity.YEAR -> {
            startDate = LocalDate.of(yearMonth.year, 1, 1)
            endDate = LocalDate.of(yearMonth.year + 1, 1, 1)
        }
    }
    return PeriodBounds(
        fromInclusive = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli(),
        toExclusive = endDate.atStartOfDay(zoneId).toInstant().toEpochMilli(),
    )
}

/**
 * 计算选定周期的收支汇总与分类占比排行。
 * 仅统计未删除的 EXPENSE / INCOME 交易，排除转账与余额调整。
 */
fun computePeriodStats(
    accounts: List<AccountEntity>,
    transactions: List<TransactionEntity>,
    postings: List<PostingEntity>,
    yearMonth: YearMonth,
    granularity: StatsGranularity,
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): PeriodStats {
    val bounds = periodBounds(yearMonth, granularity, zoneId)
    val includedTxnIds = HashSet<Long>()
    for (txn in transactions) {
        if (txn.deletedAt != null) continue
        if (txn.kind != TxnKind.EXPENSE && txn.kind != TxnKind.INCOME) continue
        if (txn.occurredAt in bounds.fromInclusive until bounds.toExclusive) {
            includedTxnIds.add(txn.id)
        }
    }

    val accountById = accounts.associateBy { it.id }
    val expenseByCategory = HashMap<Long, Long>()
    val incomeByCategory = HashMap<Long, Long>()
    var totalExpense = 0L
    var totalIncome = 0L

    for (posting in postings) {
        if (posting.txnId !in includedTxnIds) continue
        val account = accountById[posting.accountId] ?: continue
        when (account.type) {
            AccountType.EXPENSE -> {
                totalExpense += posting.amountMinor
                expenseByCategory[account.id] = (expenseByCategory[account.id] ?: 0L) + posting.amountMinor
            }
            AccountType.INCOME -> {
                val inflow = -posting.amountMinor
                totalIncome += inflow
                incomeByCategory[account.id] = (incomeByCategory[account.id] ?: 0L) + inflow
            }
            else -> Unit
        }
    }

    val divisor = when (granularity) {
        StatsGranularity.MONTH -> {
            if (yearMonth == YearMonth.from(today)) {
                today.dayOfMonth.coerceAtLeast(1)
            } else {
                yearMonth.lengthOfMonth()
            }
        }
        StatsGranularity.YEAR -> {
            if (yearMonth.year == today.year) {
                today.monthValue.coerceAtLeast(1)
            } else {
                12
            }
        }
    }

    return PeriodStats(
        income = totalIncome,
        expense = totalExpense,
        balance = totalIncome - totalExpense,
        avgExpense = totalExpense / divisor,
        expenseBreakdown = buildBreakdown(expenseByCategory, accountById),
        incomeBreakdown = buildBreakdown(incomeByCategory, accountById),
    )
}

private fun buildBreakdown(
    totals: Map<Long, Long>,
    accountById: Map<Long, AccountEntity>,
): List<CategoryBreakdownItem> {
    val positive = totals.entries
        .filter { it.value > 0L }
        .sortedByDescending { it.value }
    val sum = positive.sumOf { it.value }
    if (sum <= 0L) return emptyList()
    return positive.map { (accountId, amount) ->
        CategoryBreakdownItem(
            accountId = accountId,
            name = accountById[accountId]?.name.orEmpty(),
            amountMinor = amount,
            fraction = amount.toFloat() / sum.toFloat(),
        )
    }
}

/**
 * 计算多月收支对比柱状图数据：
 * - MONTH 模式：以 yearMonth 结尾的连续 6 个月
 * - YEAR 模式：yearMonth.year 的 1..12 月
 */
fun computeMonthlyTrend(
    accounts: List<AccountEntity>,
    transactions: List<TransactionEntity>,
    postings: List<PostingEntity>,
    yearMonth: YearMonth,
    granularity: StatsGranularity,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<MonthlyBucket> {
    val months = when (granularity) {
        StatsGranularity.MONTH -> (5 downTo 0).map { yearMonth.minusMonths(it.toLong()) }
        StatsGranularity.YEAR -> (1..12).map { YearMonth.of(yearMonth.year, it) }
    }
    val monthSet = months.toHashSet()
    val monthByTxnId = HashMap<Long, YearMonth>()

    for (txn in transactions) {
        if (txn.deletedAt != null) continue
        if (txn.kind != TxnKind.EXPENSE && txn.kind != TxnKind.INCOME) continue
        val ym = YearMonth.from(Instant.ofEpochMilli(txn.occurredAt).atZone(zoneId).toLocalDate())
        if (ym in monthSet) {
            monthByTxnId[txn.id] = ym
        }
    }

    val typeById = accounts.associate { it.id to it.type }
    val incomeByMonth = HashMap<YearMonth, Long>()
    val expenseByMonth = HashMap<YearMonth, Long>()

    for (posting in postings) {
        val ym = monthByTxnId[posting.txnId] ?: continue
        when (typeById[posting.accountId]) {
            AccountType.EXPENSE -> {
                expenseByMonth[ym] = (expenseByMonth[ym] ?: 0L) + posting.amountMinor
            }
            AccountType.INCOME -> {
                incomeByMonth[ym] = (incomeByMonth[ym] ?: 0L) + (-posting.amountMinor)
            }
            else -> Unit
        }
    }

    return months.map { ym ->
        MonthlyBucket(
            yearMonth = ym,
            income = incomeByMonth[ym] ?: 0L,
            expense = expenseByMonth[ym] ?: 0L,
        )
    }
}

/**
 * 由活跃复式分录按日期实时回算净资产、总资产、总负债日序列，
 * 与 netWorthOf 保持同一账户口径（仅统计未归档资产与负债账户，排除软删除交易）。
 */
fun buildNetWorthSeries(
    accounts: List<AccountEntity>,
    transactions: List<TransactionEntity>,
    postings: List<PostingEntity>,
    range: TrendRange,
    metric: AssetMetric = AssetMetric.NET_WORTH,
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): NetWorthSeries {
    val accountById = accounts.associateBy { it.id }
    val dateByTxnId = HashMap<Long, LocalDate>()
    var earliestDate: LocalDate? = null

    for (txn in transactions) {
        if (txn.deletedAt != null) continue
        val date = Instant.ofEpochMilli(txn.occurredAt).atZone(zoneId).toLocalDate()
        dateByTxnId[txn.id] = date
        if (earliestDate == null || date.isBefore(earliestDate)) {
            earliestDate = date
        }
    }

    val rangeStart = when (range) {
        TrendRange.DAYS_30 -> today.minusDays(29)
        TrendRange.MONTHS_6 -> today.minusMonths(6)
        TrendRange.YEAR_1 -> today.minusYears(1)
        TrendRange.ALL -> {
            val earliest = earliestDate
            if (earliest == null || earliest.isAfter(today)) today else earliest
        }
    }

    var openingAssets = 0L
    var openingLiabilities = 0L
    val assetDeltaByDate = HashMap<LocalDate, Long>()
    val liabilityDeltaByDate = HashMap<LocalDate, Long>()

    for (posting in postings) {
        val date = dateByTxnId[posting.txnId] ?: continue
        if (date.isAfter(today)) continue
        val account = accountById[posting.accountId] ?: continue
        if (account.archived) continue

        val assetDelta: Long
        val liabilityDelta: Long
        when {
            account.type.isAsset -> {
                assetDelta = posting.amountMinor
                liabilityDelta = 0L
            }
            account.type.isLiability -> {
                assetDelta = 0L
                liabilityDelta = -posting.amountMinor
            }
            else -> continue
        }

        if (date.isBefore(rangeStart)) {
            openingAssets += assetDelta
            openingLiabilities += liabilityDelta
        } else {
            if (assetDelta != 0L) {
                assetDeltaByDate[date] = (assetDeltaByDate[date] ?: 0L) + assetDelta
            }
            if (liabilityDelta != 0L) {
                liabilityDeltaByDate[date] = (liabilityDeltaByDate[date] ?: 0L) + liabilityDelta
            }
        }
    }

    var runningAssets = openingAssets
    var runningLiabilities = openingLiabilities
    val points = ArrayList<NetWorthPoint>()
    var cursor = rangeStart
    while (!cursor.isAfter(today)) {
        runningAssets += assetDeltaByDate[cursor] ?: 0L
        runningLiabilities += liabilityDeltaByDate[cursor] ?: 0L
        points.add(NetWorthPoint(date = cursor, assets = runningAssets, liabilities = runningLiabilities))
        cursor = cursor.plusDays(1)
    }

    return NetWorthSeries(points = points, summary = summarizeSeries(points, metric))
}

fun summarizeSeries(points: List<NetWorthPoint>, metric: AssetMetric): TrendSummary {
    if (points.isEmpty()) {
        return TrendSummary(start = 0L, end = 0L, delta = 0L, deltaRatio = null, min = 0L, max = 0L)
    }
    val start = points.first().valueFor(metric)
    val end = points.last().valueFor(metric)
    val delta = end - start
    val deltaRatio = if (start != 0L) delta.toDouble() / abs(start.toDouble()) else null
    var min = start
    var max = start
    for (p in points) {
        val v = p.valueFor(metric)
        if (v < min) min = v
        if (v > max) max = v
    }
    return TrendSummary(start = start, end = end, delta = delta, deltaRatio = deltaRatio, min = min, max = max)
}
