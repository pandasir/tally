package com.tally.data.repo

import androidx.room.withTransaction
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.AppDatabase
import com.tally.data.db.NetWorthSnapshotEntity
import com.tally.data.db.PostingEntity
import com.tally.data.db.TxnKind
import com.tally.data.db.TransactionEntity
import com.tally.domain.NetWorth
import com.tally.domain.balancesOf
import com.tally.domain.displayAmount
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
            return
        }
        // 老版本数据库补上权益账户
        ensureEquityAccount()
    }

    /** 余额调整用的对手方账户，不存在就建一个。 */
    suspend fun ensureEquityAccount(): Long {
        val existing = accountDao.firstByType(AccountType.EQUITY)
        if (existing != null) return existing.id
        return accountDao.insert(
            AccountEntity(name = "余额调整", type = AccountType.EQUITY, sortOrder = 999),
        )
    }

    // ------------------------------------------------------------ 账户管理

    suspend fun findAccount(id: Long): AccountEntity? = accountDao.byId(id)

    /** 返回账户以及它在界面上展示的余额（资产=余额，负债=欠款）。 */
    suspend fun accountWithBalance(id: Long): Pair<AccountEntity, Long>? {
        val account = accountDao.byId(id) ?: return null
        val raw = postingDao.balanceOf(id)
        return account to displayAmount(account, raw)
    }

    suspend fun transactionCountForAccount(id: Long): Int = postingDao.txnIdsOfAccount(id).size

    suspend fun createAccount(account: AccountEntity): Long = accountDao.insert(account)

    suspend fun updateAccount(account: AccountEntity) = accountDao.update(account)

    /** 删除账户，同时删掉用到它的交易（postings 随交易级联删除）。 */
    suspend fun deleteAccount(accountId: Long) {
        db.withTransaction {
            postingDao.txnIdsOfAccount(accountId).forEach { txnDao.hardDelete(it) }
            accountDao.deleteById(accountId)
        }
    }

    /**
     * 把账户余额调到目标值。差额生成一笔 ADJUST 交易，对手方是权益账户，
     * 所以不会影响收支统计，净资产只跟着账户本身变。
     *
     * @param targetShownMinor 界面上看到的余额（资产为余额，负债为欠款）
     */
    suspend fun adjustBalance(
        accountId: Long,
        targetShownMinor: Long,
        occurredAt: Long = System.currentTimeMillis(),
        note: String? = null,
    ): Boolean {
        val account = accountDao.byId(accountId) ?: return false
        val rawNow = postingDao.balanceOf(accountId)
        val rawTarget = if (account.type.isLiability) -targetShownMinor else targetShownMinor
        val delta = rawTarget - rawNow
        if (delta == 0L) return false

        val equityId = ensureEquityAccount()
        db.withTransaction {
            val txnId = txnDao.insert(
                TransactionEntity(
                    occurredAt = occurredAt,
                    kind = TxnKind.ADJUST,
                    note = note ?: "余额调整",
                ),
            )
            val postings = listOf(
                PostingEntity(txnId = txnId, accountId = accountId, amountMinor = delta),
                PostingEntity(txnId = txnId, accountId = equityId, amountMinor = -delta),
            )
            check(postings.sumOf { it.amountMinor } == 0L) { "分录不平衡" }
            postingDao.insertAll(postings)
        }
        return true
    }
}
