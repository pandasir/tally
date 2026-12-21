package com.tally.data.repo

import androidx.room.withTransaction
import com.tally.data.db.AccountEntity
import com.tally.data.db.AppDatabase
import com.tally.data.db.NetWorthSnapshotEntity
import com.tally.data.db.PostingEntity
import com.tally.data.db.TxnKind
import com.tally.data.db.TransactionEntity
import com.tally.domain.NetWorth
import com.tally.domain.balancesOf
import com.tally.domain.netWorthOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class LedgerSnapshot(
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val postings: List<PostingEntity> = emptyList(),
    val history: List<NetWorthSnapshotEntity> = emptyList(),
) {
    val balances: Map<Long, Long> by lazy { balancesOf(postings) }
    val netWorth: NetWorth by lazy { netWorthOf(accounts, balances) }

    fun account(id: Long?): AccountEntity? = accounts.firstOrNull { it.id == id }

    fun postingsOf(txnId: Long): List<PostingEntity> = postings.filter { it.txnId == txnId }

    fun categories(categoryType: TxnKind): List<AccountEntity> = when (categoryType) {
        TxnKind.EXPENSE -> accounts.filter { it.type == com.tally.data.db.AccountType.EXPENSE }
        TxnKind.INCOME -> accounts.filter { it.type == com.tally.data.db.AccountType.INCOME }
        else -> emptyList()
    }

    val assetAccounts: List<AccountEntity>
        get() = accounts.filter { it.type.isAsset && !it.archived }

    val liabilityAccounts: List<AccountEntity>
        get() = accounts.filter { it.type.isLiability && !it.archived }
}

class LedgerRepository(private val db: AppDatabase) {

    private val accountDao = db.accountDao()
    private val txnDao = db.transactionDao()
    private val postingDao = db.postingDao()

    val snapshot: Flow<LedgerSnapshot> = combine(
        accountDao.observeAll(),
        txnDao.observeAll(),
        postingDao.observeAll(),
        db.snapshotDao().observeAll(),
    ) { accounts, txns, postings, history ->
        LedgerSnapshot(accounts, txns, postings, history)
    }

    /** 记一笔。金额始终传正数，方向由 from/to 决定。 */
    suspend fun record(
        kind: TxnKind,
        amountMinor: Long,
        fromAccountId: Long,
        toAccountId: Long,
        occurredAt: Long,
        note: String? = null,
    ): Long = db.withTransaction {
        require(amountMinor > 0) { "金额必须大于 0" }
        val txnId = txnDao.insert(
            TransactionEntity(
                occurredAt = occurredAt,
                kind = kind,
                note = note?.takeIf { it.isNotBlank() },
            ),
        )
        val postings = listOf(
            PostingEntity(txnId = txnId, accountId = fromAccountId, amountMinor = -amountMinor),
            PostingEntity(txnId = txnId, accountId = toAccountId, amountMinor = amountMinor),
        )
        check(postings.sumOf { it.amountMinor } == 0L) { "分录不平衡" }
        postingDao.insertAll(postings)
        txnId
    }

    suspend fun softDelete(txnId: Long) {
        txnDao.softDelete(txnId, System.currentTimeMillis())
    }

    suspend fun restore(txnId: Long) {
        txnDao.restore(txnId)
    }

    suspend fun archiveAccount(id: Long, archived: Boolean) {
        accountDao.setArchived(id, archived)
    }

    suspend fun saveSnapshot(date: String, netWorth: NetWorth) {
        db.snapshotDao().upsert(
            NetWorthSnapshotEntity(
                date = date,
                assetsMinor = netWorth.assets,
                liabilitiesMinor = netWorth.liabilities,
            ),
        )
    }

    suspend fun loadAll(): LedgerSnapshot {
        val accounts = accountDao.all()
        val txns = txnDao.all()
        val postings = postingDao.all()
        return LedgerSnapshot(accounts, txns, postings)
    }

    suspend fun replaceAll(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        postings: List<PostingEntity>,
    ) {
        db.clearAllTables()
        db.withTransaction {
            accountDao.insertAll(accounts)
            txnDao.insertAll(transactions)
            postingDao.insertAll(postings)
        }
    }

    suspend fun ensureSeeded(seed: List<AccountEntity>) {
        if (accountDao.count() == 0) {
            accountDao.insertAll(seed)
        }
    }
}
