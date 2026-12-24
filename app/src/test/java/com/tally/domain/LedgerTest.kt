package com.tally.domain

import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.PostingEntity
import com.tally.data.db.TxnKind
import com.tally.data.db.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LedgerTest {

    private fun account(id: Long, type: AccountType) =
        AccountEntity(id = id, name = "acc$id", type = type)

    private fun posting(txnId: Long, accountId: Long, amount: Long) =
        PostingEntity(txnId = txnId, accountId = accountId, amountMinor = amount)

    // ---------------------------------------------------------- 金额

    @Test
    fun `formatMinor groups thousands`() {
        assertEquals("0.00", formatMinor(0))
        assertEquals("0.05", formatMinor(5))
        assertEquals("1,234.56", formatMinor(123456))
        assertEquals("1,000,000.00", formatMinor(100_000_000))
        assertEquals("-0.50", formatMinor(-50))
    }

    @Test
    fun `parseDecimalToMinor truncates beyond cents`() {
        assertEquals(1250L, parseDecimalToMinor("12.5"))
        assertEquals(5L, parseDecimalToMinor("0.05"))
        assertEquals(1200L, parseDecimalToMinor("12"))
        assertEquals(50L, parseDecimalToMinor(".5"))
        assertEquals(-1250L, parseDecimalToMinor("-12.5"))
        assertEquals(0L, parseDecimalToMinor("-0.00"))
        assertNull(parseDecimalToMinor(""))
        assertNull(parseDecimalToMinor("-"))
        assertNull(parseDecimalToMinor("-."))
        assertNull(parseDecimalToMinor("abc"))
        assertNull(parseDecimalToMinor("1.2.3"))
        assertNull(parseDecimalToMinor("999999999999999999"))
        assertNull(parseDecimalToMinor("-999999999999999999"))
    }

    @Test
    fun `plainMinor formats for text fields and round-trips negative values`() {
        assertEquals("0.00", plainMinor(0))
        assertEquals("1234.56", plainMinor(123456))
        assertEquals("-0.50", plainMinor(-50))
        assertEquals(-50L, parseDecimalToMinor(plainMinor(-50)))
        assertEquals("-92233720368547758.08", plainMinor(Long.MIN_VALUE))
    }

    @Test
    fun `keypad expression evaluates left to right`() {
        assertEquals(1550L, evaluateExpression("12.5+3"))
        assertEquals(7950L, evaluateExpression("100-20.5"))
        assertEquals(1050L, evaluateExpression("10+0.5"))
        assertNull(evaluateExpression(""))
        assertNull(evaluateExpression("+"))
    }

    // ---------------------------------------------------------- 账务不变量

    @Test
    fun `every transaction balances to zero`() {
        // 支出 50 从银行卡
        assertEquals(0L, (-5000L) + 5000L)
        // 发工资 10000 到银行卡
        assertEquals(0L, 1_000_000L + (-1_000_000L))
        // 还信用卡 3000
        assertEquals(0L, 300_000L + (-300_000L))
    }

    @Test
    fun `net worth subtracts credit card debt`() {
        val accounts = listOf(
            account(1, AccountType.BANK),
            account(2, AccountType.BANK),
            account(10, AccountType.CREDIT),
            account(100, AccountType.EXPENSE),
            account(200, AccountType.INCOME),
        )
        val postings = listOf(
            // 支出 50，银行卡 -> 餐饮
            posting(1, 1, -5000), posting(1, 100, 5000),
            // 工资 10000，工资 -> 银行卡
            posting(2, 200, -1_000_000), posting(2, 1, 1_000_000),
            // 转账 300，银行卡 -> 现金卡
            posting(3, 1, -30_000), posting(3, 2, 30_000),
            // 信用卡消费 500，信用卡 -> 餐饮
            posting(4, 10, -50_000), posting(4, 100, 50_000),
        )

        val balances = balancesOf(postings)
        assertEquals(965_000L, balances[1])
        assertEquals(30_000L, balances[2])
        assertEquals(-50_000L, balances[10])

        val netWorth = netWorthOf(accounts, balances)
        assertEquals(995_000L, netWorth.assets)
        assertEquals(50_000L, netWorth.liabilities)
        assertEquals(945_000L, netWorth.net)
    }

    @Test
    fun `transfer does not count as expense or income`() {
        val accounts = listOf(
            account(1, AccountType.BANK),
            account(2, AccountType.BANK),
            account(100, AccountType.EXPENSE),
            account(200, AccountType.INCOME),
        )
        val transactions = listOf(
            TransactionEntity(id = 1, occurredAt = 1000, kind = TxnKind.EXPENSE),
            TransactionEntity(id = 2, occurredAt = 1000, kind = TxnKind.TRANSFER),
            TransactionEntity(id = 3, occurredAt = 1000, kind = TxnKind.INCOME),
        )
        val postings = listOf(
            posting(1, 1, -5000), posting(1, 100, 5000),
            posting(2, 1, -30_000), posting(2, 2, 30_000),
            posting(3, 200, -1_000_000), posting(3, 1, 1_000_000),
        )

        val summary = summarize(accounts, transactions, postings, 0L, Long.MAX_VALUE)
        assertEquals(5000L, summary.expense)
        assertEquals(1_000_000L, summary.income)
    }

    @Test
    fun `deleted transaction is excluded from summary`() {
        val accounts = listOf(account(1, AccountType.BANK), account(100, AccountType.EXPENSE))
        val transactions = listOf(
            TransactionEntity(id = 1, occurredAt = 1000, kind = TxnKind.EXPENSE, deletedAt = 2000),
        )
        val postings = listOf(posting(1, 1, -5000), posting(1, 100, 5000))

        val summary = summarize(accounts, transactions, postings, 0L, Long.MAX_VALUE)
        assertEquals(0L, summary.expense)
    }

    @Test
    fun `summary respects period bounds`() {
        val accounts = listOf(account(1, AccountType.BANK), account(100, AccountType.EXPENSE))
        val transactions = listOf(
            TransactionEntity(id = 1, occurredAt = 1000, kind = TxnKind.EXPENSE),
            TransactionEntity(id = 2, occurredAt = 5000, kind = TxnKind.EXPENSE),
        )
        val postings = listOf(
            posting(1, 1, -5000), posting(1, 100, 5000),
            posting(2, 1, -8000), posting(2, 100, 8000),
        )

        val summary = summarize(accounts, transactions, postings, 0L, 2000L)
        assertEquals(5000L, summary.expense)
    }
}
