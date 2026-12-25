package com.tally.data.importing

import com.tally.data.db.SeedData
import com.tally.data.db.TxnKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BillMapperTest {

    private val accounts = SeedData.accounts

    private fun row(
        source: BillSource = BillSource.ALIPAY,
        occurredAt: Long = 1_700_000_000_000L,
        direction: RawDirection = RawDirection.EXPENSE,
        amountMinor: Long = 2500L,
        categoryText: String = "",
        payee: String = "商户",
        product: String = "商品",
        paymentMethod: String = "花呗",
        status: String = "交易成功",
        externalId: String = "ORD-1",
        remark: String = "",
    ) = RawBillRow(
        source = source,
        occurredAt = occurredAt,
        direction = direction,
        amountMinor = amountMinor,
        categoryText = categoryText,
        payee = payee,
        product = product,
        paymentMethod = paymentMethod,
        status = status,
        externalId = externalId,
        remark = remark,
    )

    @Test
    fun `filters closed orders and maps expense income and known internal transfers`() {
        val bill = ParsedBill(
            source = BillSource.ALIPAY,
            rows = listOf(
                row(externalId = "1", status = "交易关闭"),
                row(externalId = "2", direction = RawDirection.EXPENSE, payee = "瑞幸咖啡", paymentMethod = "花呗"),
                row(externalId = "3", direction = RawDirection.INCOME, payee = "余额宝", product = "余额宝收益", paymentMethod = "余额宝"),
                row(externalId = "4", direction = RawDirection.NEUTRAL, payee = "余额宝", product = "转入余额宝", paymentMethod = "支付宝余额"),
                row(externalId = "5", direction = RawDirection.NEUTRAL, payee = "未知机构", product = "奇怪划转", paymentMethod = "支付宝余额"),
                row(externalId = "6", direction = RawDirection.INCOME, payee = "某店铺", status = "退款成功", paymentMethod = "花呗"),
            ),
        )

        val result = BillMapper.map(bill, accounts)
        assertEquals(1, result.ignoredClosedCount)
        assertEquals(5, result.items.size)
        assertTrue(result.unresolvedMethods.isEmpty())

        // Expense: 花呗 (11) -> 餐饮 (100)
        val expense = result.items[0]
        assertEquals(TxnKind.EXPENSE, expense.kind)
        assertEquals(11L, expense.fromAccountId)
        assertEquals(100L, expense.toAccountId)
        assertEquals(PreviewStatus.READY, expense.status)
        assertTrue(expense.selected)

        // Income: 理财收益 (202) -> 余额宝 (5)
        val income = result.items[1]
        assertEquals(TxnKind.INCOME, income.kind)
        assertEquals(202L, income.fromAccountId)
        assertEquals(5L, income.toAccountId)
        assertEquals(PreviewStatus.READY, income.status)

        // Transfer: 支付宝余额 (4) -> 余额宝 (5)
        val transfer = result.items[2]
        assertEquals(TxnKind.TRANSFER, transfer.kind)
        assertEquals(4L, transfer.fromAccountId)
        assertEquals(5L, transfer.toAccountId)
        assertEquals(PreviewStatus.READY, transfer.status)
        assertTrue(transfer.selected)

        // Unknown neutral -> NEEDS_REVIEW, unchecked
        val unknownNeutral = result.items[3]
        assertEquals(PreviewStatus.NEEDS_REVIEW, unknownNeutral.status)
        assertFalse(unknownNeutral.selected)

        // Refund -> NEEDS_REVIEW, unchecked
        val refund = result.items[4]
        assertEquals(PreviewStatus.NEEDS_REVIEW, refund.status)
        assertFalse(refund.selected)
    }

    @Test
    fun `collects unresolved payment methods and honors saved and user-overridden mappings`() {
        val bill = ParsedBill(
            source = BillSource.WECHAT,
            rows = listOf(
                row(source = BillSource.WECHAT, externalId = "W1", paymentMethod = "招商银行信用卡(1234)"),
                row(source = BillSource.WECHAT, externalId = "W2", paymentMethod = "招商银行信用卡(1234)"),
                row(source = BillSource.WECHAT, externalId = "W3", paymentMethod = "工商银行储蓄卡(5678)"),
            ),
        )

        val initial = BillMapper.map(bill, accounts)
        assertEquals(listOf("招商银行信用卡(1234)", "工商银行储蓄卡(5678)"), initial.unresolvedMethods)

        val resolved = BillMapper.map(
            bill = bill,
            accounts = accounts,
            savedMappings = mapOf("工商银行储蓄卡(5678)" to 7L),
            userOverrides = mapOf("招商银行信用卡(1234)" to 10L),
        )
        assertTrue(resolved.unresolvedMethods.isEmpty())
        assertEquals(10L, resolved.items[0].fromAccountId)
        assertEquals(7L, resolved.items[2].fromAccountId)
    }

    @Test
    fun `applies exact order-number deduplication and 5-minute fuzzy duplicate detection`() {
        val baseTime = 1_700_000_000_000L
        val bill = ParsedBill(
            source = BillSource.ALIPAY,
            rows = listOf(
                row(externalId = "DUP-1", occurredAt = baseTime, amountMinor = 1500L),
                row(externalId = "NEW-WITHIN-5M", occurredAt = baseTime + 4 * 60_000L, amountMinor = 3200L),
                row(externalId = "NEW-OUTSIDE-5M", occurredAt = baseTime + 6 * 60_000L, amountMinor = 3200L),
            ),
        )

        val result = BillMapper.map(
            bill = bill,
            accounts = accounts,
            existingExternalIds = setOf("DUP-1"),
            existingFingerprints = listOf(ExistingTxnFingerprint(occurredAt = baseTime, amountMinor = 3200L)),
        )

        assertEquals(PreviewStatus.EXACT_DUPLICATE, result.items[0].status)
        assertFalse(result.items[0].selected)
        assertFalse(result.items[0].isCommittable)

        assertEquals(PreviewStatus.SUSPECTED_DUPLICATE, result.items[1].status)
        assertFalse(result.items[1].selected)

        assertEquals(PreviewStatus.READY, result.items[2].status)
        assertTrue(result.items[2].selected)
        assertTrue(result.items[2].isCommittable)
    }
}
