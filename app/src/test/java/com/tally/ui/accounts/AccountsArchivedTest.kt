package com.tally.ui.accounts

import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.PostingEntity
import com.tally.data.db.TransactionEntity
import com.tally.data.db.TxnKind
import com.tally.data.repo.LedgerSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountsArchivedTest {

    @Test
    fun `archived fund accounts are separated from active lists with displayed balance`() {
        val activeBank = AccountEntity(id = 1, name = "招行", type = AccountType.BANK)
        val archivedBank = AccountEntity(id = 2, name = "旧储蓄卡", type = AccountType.BANK, archived = true)
        val archivedCredit = AccountEntity(id = 3, name = "旧信用卡", type = AccountType.CREDIT, archived = true)
        val archivedCat = AccountEntity(id = 100, name = "旧分类", type = AccountType.EXPENSE, archived = true)
        val equity = AccountEntity(id = 900, name = "余额调整", type = AccountType.EQUITY)

        val snapshot = LedgerSnapshot(
            accounts = listOf(activeBank, archivedBank, archivedCredit, archivedCat, equity),
            transactions = listOf(
                TransactionEntity(id = 1, occurredAt = 1000L, kind = TxnKind.ADJUST),
                TransactionEntity(id = 2, occurredAt = 2000L, kind = TxnKind.ADJUST),
            ),
            postings = listOf(
                PostingEntity(txnId = 1, accountId = equity.id, amountMinor = -50_000),
                PostingEntity(txnId = 1, accountId = archivedBank.id, amountMinor = 50_000),
                PostingEntity(txnId = 2, accountId = archivedCredit.id, amountMinor = -20_000),
                PostingEntity(txnId = 2, accountId = equity.id, amountMinor = 20_000),
            ),
        )

        val uiState = buildAccountsUiState(snapshot)
        assertEquals(listOf(1L), uiState.assets.map { it.account.id })
        assertEquals(emptyList<Long>(), uiState.liabilities.map { it.account.id })
        assertEquals(listOf(2L, 3L), uiState.archived.map { it.account.id })
        assertEquals(50_000L, uiState.archived[0].amountMinor)
        // 负债账户展示欠款取反：raw -20000 -> shown 20000
        assertEquals(20_000L, uiState.archived[1].amountMinor)
    }
}
