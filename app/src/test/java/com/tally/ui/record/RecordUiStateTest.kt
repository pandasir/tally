package com.tally.ui.record

import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.PostingEntity
import com.tally.data.db.TransactionEntity
import com.tally.data.db.TxnKind
import com.tally.data.repo.LedgerSnapshot
import com.tally.domain.evaluateExpression
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordUiStateTest {

    private val bank = AccountEntity(id = 1, name = "银行卡", type = AccountType.BANK)
    private val credit = AccountEntity(id = 10, name = "信用卡", type = AccountType.CREDIT)
    private val archivedCredit = AccountEntity(id = 11, name = "旧信用卡", type = AccountType.CREDIT, archived = true)
    private val expenseCat = AccountEntity(id = 100, name = "餐饮", type = AccountType.EXPENSE)
    private val incomeCat = AccountEntity(id = 200, name = "工资", type = AccountType.INCOME)
    private val allAccounts = listOf(bank, credit, archivedCredit, expenseCat, incomeCat)

    @Test
    fun `expense and transfer options include active credit accounts and exclude archived`() {
        val expenseState = RecordUiState(kind = TxnKind.EXPENSE, accounts = allAccounts)
        assertEquals(listOf(1L, 10L), expenseState.fromOptions.map { it.id })
        assertEquals(listOf(100L), expenseState.toOptions.map { it.id })

        val transferState = RecordUiState(kind = TxnKind.TRANSFER, accounts = allAccounts)
        assertEquals(listOf(1L, 10L), transferState.fromOptions.map { it.id })
        assertEquals(listOf(1L, 10L), transferState.toOptions.map { it.id })

        val incomeState = RecordUiState(kind = TxnKind.INCOME, accounts = allAccounts)
        assertEquals(listOf(200L), incomeState.fromOptions.map { it.id })
        assertEquals(listOf(1L, 10L), incomeState.toOptions.map { it.id })
    }

    @Test
    fun `canSave is false while saving`() {
        val state = RecordUiState(
            kind = TxnKind.EXPENSE,
            amountMinor = 1000,
            fromId = 10,
            toId = 100,
            saving = true,
        )
        assertFalse(state.canSave)
        assertTrue(state.copy(saving = false).canSave)
    }

    @Test
    fun `resolveDefaultsFor uses last active credit card expense and ignores soft-deleted txns`() {
        val snapshot = LedgerSnapshot(
            accounts = allAccounts,
            transactions = listOf(
                // 最新的这笔已经软删除，应该被忽略
                TransactionEntity(id = 2, occurredAt = 2000, kind = TxnKind.EXPENSE, deletedAt = 3000),
                // 次新的这笔是信用卡消费，应该作为默认
                TransactionEntity(id = 1, occurredAt = 1000, kind = TxnKind.EXPENSE),
            ),
            postings = listOf(
                PostingEntity(id = 3, txnId = 2, accountId = 1, amountMinor = -2000),
                PostingEntity(id = 4, txnId = 2, accountId = 100, amountMinor = 2000),
                PostingEntity(id = 1, txnId = 1, accountId = 10, amountMinor = -5000),
                PostingEntity(id = 2, txnId = 1, accountId = 100, amountMinor = 5000),
            ),
        )

        val (from, to) = resolveDefaultsFor(TxnKind.EXPENSE, snapshot)
        assertEquals(10L, from)
        assertEquals(100L, to)
    }

    @Test
    fun `resolveDefaultsFor supports credit card repayment transfer`() {
        val snapshot = LedgerSnapshot(
            accounts = allAccounts,
            transactions = listOf(
                TransactionEntity(id = 1, occurredAt = 1000, kind = TxnKind.TRANSFER),
            ),
            postings = listOf(
                PostingEntity(id = 1, txnId = 1, accountId = 1, amountMinor = -300_000),
                PostingEntity(id = 2, txnId = 1, accountId = 10, amountMinor = 300_000),
            ),
        )

        val (from, to) = resolveDefaultsFor(TxnKind.TRANSFER, snapshot)
        assertEquals(1L, from)
        assertEquals(10L, to)
    }

    @Test
    fun `subtraction keypad expression evaluates to expected minor units`() {
        assertEquals(7950L, evaluateExpression("100-20.5"))
        assertEquals(1000L, evaluateExpression("50-25-15"))
    }

    @Test
    fun `edit mode preserves currently bound archived account and flags adjust read-only`() {
        val editArchived = RecordUiState(
            editingTxnId = 42L,
            kind = TxnKind.EXPENSE,
            fromId = archivedCredit.id,
            toId = expenseCat.id,
            amountMinor = 3000L,
            accounts = allAccounts,
        )
        assertTrue(editArchived.isEditMode)
        assertTrue(editArchived.fromOptions.any { it.id == archivedCredit.id })
        assertTrue(editArchived.canSave)

        val adjustState = RecordUiState(
            editingTxnId = 99L,
            kind = TxnKind.ADJUST,
            amountMinor = 5000L,
            accounts = allAccounts,
        )
        assertTrue(adjustState.isAdjustReadOnly)
        assertFalse(adjustState.canSave)
    }

    @Test
    fun `normalizeMetadata trims whitespace and maps blank strings to null`() {
        assertEquals("星巴克", normalizeMetadata("  星巴克  "))
        assertNull(normalizeMetadata(""))
        assertNull(normalizeMetadata("   \t "))
    }

    @Test
    fun `archived categories are excluded in create mode and preserved in edit mode`() {
        val archivedCat = AccountEntity(id = 101, name = "旧分类", type = AccountType.EXPENSE, archived = true)
        val accountsWithArchivedCat = allAccounts + archivedCat

        val createState = RecordUiState(kind = TxnKind.EXPENSE, accounts = accountsWithArchivedCat)
        assertEquals(listOf(100L), createState.toOptions.map { it.id })

        val editState = RecordUiState(
            editingTxnId = 55L,
            kind = TxnKind.EXPENSE,
            fromId = bank.id,
            toId = archivedCat.id,
            amountMinor = 2000L,
            accounts = accountsWithArchivedCat,
        )
        assertTrue(editState.toOptions.any { it.id == archivedCat.id })
        assertTrue(editState.canSave)
    }

    @Test
    fun `resolveTransferDefaultsForTarget picks distinct active source account`() {
        val snapshot = LedgerSnapshot(accounts = allAccounts)
        val (from, to) = resolveTransferDefaultsForTarget(credit.id, snapshot)
        assertEquals(bank.id, from)
        assertEquals(credit.id, to)
    }
}
