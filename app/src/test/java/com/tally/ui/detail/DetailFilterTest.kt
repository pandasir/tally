package com.tally.ui.detail

import com.tally.data.db.TxnKind
import com.tally.ui.components.TxnRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class DetailFilterTest {

    private val zone = ZoneId.of("Asia/Shanghai")

    private fun millis(date: LocalDate): Long =
        date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()

    private fun row(
        id: Long,
        title: String,
        subtitle: String,
        amount: Long,
        kind: TxnKind,
        date: LocalDate,
        payee: String? = null,
        note: String? = null,
        accountIds: Set<Long> = emptySet(),
    ) = TxnRow(
        id = id,
        title = title,
        subtitle = subtitle,
        amountMinor = amount,
        amountText = "",
        kind = kind,
        occurredAt = millis(date),
        dayLabel = "",
        timeLabel = "",
        payee = payee,
        note = note,
        accountIds = accountIds,
    )

    private val sampleRows = listOf(
        row(
            id = 1,
            title = "餐饮",
            subtitle = "招行",
            amount = 3500,
            kind = TxnKind.EXPENSE,
            date = LocalDate.of(2026, 12, 10),
            payee = "星巴克",
            note = "拿铁",
            accountIds = setOf(1L, 100L),
        ),
        row(
            id = 2,
            title = "工资",
            subtitle = "招行",
            amount = 1_000_000,
            kind = TxnKind.INCOME,
            date = LocalDate.of(2026, 12, 1),
            payee = "公司",
            accountIds = setOf(1L, 200L),
        ),
        row(
            id = 3,
            title = "转账",
            subtitle = "招行 -> 信用卡",
            amount = 200_000,
            kind = TxnKind.TRANSFER,
            date = LocalDate.of(2026, 12, 5),
            note = "还款",
            accountIds = setOf(1L, 10L),
        ),
        row(
            id = 4,
            title = "余额调整",
            subtitle = "现金",
            amount = 50_000,
            kind = TxnKind.ADJUST,
            date = LocalDate.of(2026, 11, 20),
            accountIds = setOf(2L, 900L),
        ),
        row(
            id = 5,
            title = "交通",
            subtitle = "信用卡",
            amount = 1200,
            kind = TxnKind.EXPENSE,
            date = LocalDate.of(2025, 6, 15),
            note = "地铁",
            accountIds = setOf(10L, 101L),
        ),
    )

    @Test
    fun `search matches payee and note case-insensitively`() {
        val byPayee = filterDetailRows(sampleRows, DetailFilter(query = "星巴克"), zone)
        assertEquals(listOf(1L), byPayee.map { it.id })

        val byNote = filterDetailRows(sampleRows, DetailFilter(query = "还款"), zone)
        assertEquals(listOf(3L), byNote.map { it.id })
    }

    @Test
    fun `period kind account and category filters compose accurately`() {
        val dec2026 = filterDetailRows(
            sampleRows,
            DetailFilter(periodMode = DetailPeriodMode.MONTH, yearMonth = YearMonth.of(2026, 12)),
            zone,
        )
        assertEquals(listOf(1L, 2L, 3L), dec2026.map { it.id })

        val year2025 = filterDetailRows(
            sampleRows,
            DetailFilter(periodMode = DetailPeriodMode.YEAR, yearMonth = YearMonth.of(2025, 1)),
            zone,
        )
        assertEquals(listOf(5L), year2025.map { it.id })

        val combo = filterDetailRows(
            sampleRows,
            DetailFilter(
                periodMode = DetailPeriodMode.MONTH,
                yearMonth = YearMonth.of(2026, 12),
                kind = TxnKind.EXPENSE,
                accountId = 1L,
                categoryId = 100L,
            ),
            zone,
        )
        assertEquals(listOf(1L), combo.map { it.id })
    }

    @Test
    fun `subtotal excludes transfers and balance adjustments`() {
        val dec2026 = filterDetailRows(
            sampleRows,
            DetailFilter(periodMode = DetailPeriodMode.MONTH, yearMonth = YearMonth.of(2026, 12)),
            zone,
        )
        val subtotal = computeDetailSubtotal(dec2026)
        assertEquals(1_000_000L, subtotal.incomeMinor)
        assertEquals(3500L, subtotal.expenseMinor)
    }

    @Test
    fun `cleared resets all filter constraints and restores all-time period`() {
        val dirty = DetailFilter(
            periodMode = DetailPeriodMode.MONTH,
            yearMonth = YearMonth.of(2026, 12),
            kind = TxnKind.EXPENSE,
            accountId = 1L,
            categoryId = 100L,
            query = "咖啡",
        )
        val reset = dirty.cleared()
        assertEquals(DetailPeriodMode.ALL, reset.periodMode)
        assertNull(reset.kind)
        assertNull(reset.accountId)
        assertNull(reset.categoryId)
        assertEquals("", reset.query)
        assertFalse(reset.hasAnyFilter)
    }
}
