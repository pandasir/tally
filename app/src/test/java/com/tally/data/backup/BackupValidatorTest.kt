package com.tally.data.backup

import com.tally.data.db.AccountType
import com.tally.data.db.TxnKind
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupValidatorTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun validBackup(withSnapshots: Boolean = true) = BackupFile(
        version = 1,
        exportedAt = 1_700_000_000_000L,
        accounts = listOf(
            AccountDto(id = 1, name = "银行卡", type = AccountType.BANK.name),
            AccountDto(id = 100, name = "餐饮", type = AccountType.EXPENSE.name),
        ),
        transactions = listOf(
            TransactionDto(id = 1, occurredAt = 1_700_000_000_000L, kind = TxnKind.EXPENSE.name),
        ),
        postings = listOf(
            PostingDto(id = 1, txnId = 1, accountId = 1, amountMinor = -5000),
            PostingDto(id = 2, txnId = 1, accountId = 100, amountMinor = 5000),
        ),
        snapshots = if (withSnapshots) {
            listOf(NetWorthSnapshotDto(date = "2026-12-24", assetsMinor = 100_000, liabilitiesMinor = 20_000))
        } else {
            emptyList()
        },
    )

    @Test
    fun `valid backup with snapshots converts cleanly`() {
        val result = BackupValidator.validateAndConvert(validBackup(withSnapshots = true))
        assertEquals(2, result.accounts.size)
        assertEquals(1, result.transactions.size)
        assertEquals(2, result.postings.size)
        assertEquals(1, result.snapshots.size)
        assertEquals("2026-12-24", result.snapshots.first().date)
    }

    @Test
    fun `v1 backup JSON omitting snapshots field deserializes and validates`() {
        val legacyJson = """
            {
              "version": 1,
              "exportedAt": 1700000000000,
              "accounts": [
                {"id": 1, "name": "现金", "type": "CASH"},
                {"id": 100, "name": "餐饮", "type": "EXPENSE"}
              ],
              "transactions": [
                {"id": 1, "occurredAt": 1700000000000, "kind": "EXPENSE"}
              ],
              "postings": [
                {"id": 1, "txnId": 1, "accountId": 1, "amountMinor": -1000},
                {"id": 2, "txnId": 1, "accountId": 100, "amountMinor": 1000}
              ]
            }
        """.trimIndent()
        val parsed = json.decodeFromString(BackupFile.serializer(), legacyJson)
        val result = BackupValidator.validateAndConvert(parsed)
        assertEquals(2, result.accounts.size)
        assertEquals(0, result.snapshots.size)
    }

    @Test
    fun `empty JSON object is rejected`() {
        val parsed = json.decodeFromString(BackupFile.serializer(), "{}")
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validateAndConvert(parsed)
        }
    }

    @Test
    fun `unsupported version is rejected`() {
        val backup = validBackup().copy(version = 99)
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validateAndConvert(backup)
        }
    }

    @Test
    fun `unknown account type is rejected`() {
        val backup = validBackup().copy(
            accounts = listOf(AccountDto(id = 1, name = "未知", type = "CRYPTO")),
            transactions = emptyList(),
            postings = emptyList(),
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validateAndConvert(backup)
        }
    }

    @Test
    fun `unknown transaction kind is rejected`() {
        val backup = validBackup().copy(
            transactions = listOf(TransactionDto(id = 1, occurredAt = 1000L, kind = "MAGIC")),
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validateAndConvert(backup)
        }
    }

    @Test
    fun `posting referencing missing account is rejected`() {
        val backup = validBackup().copy(
            postings = listOf(
                PostingDto(id = 1, txnId = 1, accountId = 999, amountMinor = -5000),
                PostingDto(id = 2, txnId = 1, accountId = 100, amountMinor = 5000),
            ),
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validateAndConvert(backup)
        }
    }

    @Test
    fun `unbalanced postings are rejected`() {
        val backup = validBackup().copy(
            postings = listOf(
                PostingDto(id = 1, txnId = 1, accountId = 1, amountMinor = -5000),
                PostingDto(id = 2, txnId = 1, accountId = 100, amountMinor = 4999),
            ),
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validateAndConvert(backup)
        }
    }

    @Test
    fun `transaction with fewer than two postings is rejected`() {
        val backup = validBackup().copy(
            postings = listOf(PostingDto(id = 1, txnId = 1, accountId = 1, amountMinor = 0)),
        )
        assertThrows(IllegalArgumentException::class.java) {
            BackupValidator.validateAndConvert(backup)
        }
    }
}
