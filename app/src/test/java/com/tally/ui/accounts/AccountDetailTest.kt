package com.tally.ui.accounts

import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.PostingEntity
import com.tally.data.db.TransactionEntity
import com.tally.data.db.TxnKind
import com.tally.data.repo.LedgerSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class AccountDetailTest {

    @Test
    fun `filters transactions for target account and computes inflow outflow and debt`() {
        val bank = AccountEntity(id = 1, name = "招行", type = AccountType.BANK)
        val credit = AccountEntity(id = 2, name = "信用卡", type = AccountType.CREDIT, creditLimit = 500_000)
        val food = AccountEntity(id = 10, name = "餐饮", type = AccountType.EXPENSE)

        val snapshot = LedgerSnapshot(
            accounts = listOf(bank, credit, food),
            transactions = listOf(
                // 信用卡消费 100
                TransactionEntity(id = 1, occurredAt = 1_700_000_000_000L, kind = TxnKind.EXPENSE),
                // 招行还款 40
                TransactionEntity(id = 2, occurredAt = 1_700_086_400_000L, kind = TxnKind.TRANSFER),
                // 不相关招行消费 20
                TransactionEntity(id = 3, occurredAt = 1_700_172_800_000L, kind = TxnKind.EXPENSE),
            ),
            postings = listOf(
                PostingEntity(txnId = 1, accountId = credit.id, amountMinor = -10_000),
                PostingEntity(txnId = 1, accountId = food.id, amountMinor = 10_000),
                PostingEntity(txnId = 2, accountId = bank.id, amountMinor = -4_000),
                PostingEntity(txnId = 2, accountId = credit.id, amountMinor = 4_000),
                PostingEntity(txnId = 3, accountId = bank.id, amountMinor = -2_000),
                PostingEntity(txnId = 3, accountId = food.id, amountMinor = 2_000),
            ),
        )

        val detail = buildAccountDetailUiState(credit.id, snapshot)
        assertEquals(2, detail.txnCount)
        assertEquals(6_000L, detail.shownBalanceMinor)
        assertEquals(494_000L, detail.availableMinor)
        assertEquals(4_000L, detail.totalInflowMinor)
        assertEquals(10_000L, detail.totalOutflowMinor)
    }
}
