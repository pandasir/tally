package com.tally.data.repo

import androidx.room.withTransaction
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountImportMappingEntity
import com.tally.data.db.AccountType
import com.tally.data.db.AppDatabase
import com.tally.data.db.ImportBatchEntity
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
import java.time.LocalDate

data class LedgerSnapshot(
    val accounts: List<AccountEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val postings: List<PostingEntity> = emptyList(),
    val history: List<NetWorthSnapshotEntity> = emptyList(),
) {
    private val accountById: Map<Long, AccountEntity> by lazy { accounts.associateBy { it.id } }
    private val postingsByTxn: Map<Long, List<PostingEntity>> by lazy { postings.groupBy { it.txnId } }
    val balances: Map<Long, Long> by lazy { balancesOf(postings) }
    val netWorth: NetWorth by lazy { netWorthOf(accounts, balances) }

    fun account(id: Long?): AccountEntity? = if (id == null) null else accountById[id]

    fun postingsOf(txnId: Long): List<PostingEntity> = postingsByTxn[txnId].orEmpty()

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

data class ImportedTxnInput(
    val kind: TxnKind,
    val amountMinor: Long,
    val fromAccountId: Long,
    val toAccountId: Long,
    val occurredAt: Long,
    val payee: String? = null,
    val note: String? = null,
    val externalId: String? = null,
)

data class TransactionDetail(
    val transaction: TransactionEntity,
    val postings: List<PostingEntity>,
)

class LedgerRepository(private val db: AppDatabase) {

    private val accountDao = db.accountDao()
    private val txnDao = db.transactionDao()
    private val postingDao = db.postingDao()
    private val snapshotDao = db.snapshotDao()
    private val importBatchDao = db.importBatchDao()
    private val accountImportMappingDao = db.accountImportMappingDao()

    val importBatches: Flow<List<ImportBatchEntity>> = importBatchDao.observeAll()

    val accountImportMappings: Flow<List<AccountImportMappingEntity>> = accountImportMappingDao.observeAll()

    val deletedSnapshot: Flow<LedgerSnapshot> = combine(
        accountDao.observeAll(),
        txnDao.observeDeleted(),
        postingDao.observeDeleted(),
    ) { accounts, txns, postings ->
        LedgerSnapshot(accounts = accounts, transactions = txns, postings = postings)
    }

    val snapshot: Flow<LedgerSnapshot> = combine(
        accountDao.observeAll(),
        txnDao.observeAll(),
        postingDao.observeAll(),
        snapshotDao.observeAll(),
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
        payee: String? = null,
    ): Long {
        val txnId = db.withTransaction {
            require(amountMinor > 0) { "金额必须大于 0" }
            require(fromAccountId != toAccountId) { "转出和转入不能相同" }
            val id = txnDao.insert(
                TransactionEntity(
                    occurredAt = occurredAt,
                    kind = kind,
                    payee = payee?.trim()?.takeIf { it.isNotEmpty() },
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
            val postings = listOf(
                PostingEntity(txnId = id, accountId = fromAccountId, amountMinor = -amountMinor),
                PostingEntity(txnId = id, accountId = toAccountId, amountMinor = amountMinor),
            )
            check(postings.sumOf { it.amountMinor } == 0L) { "分录不平衡" }
            postingDao.insertAll(postings)
            id
        }
        refreshTodaySnapshot()
        return txnId
    }

    suspend fun loadTransactionDetail(txnId: Long): TransactionDetail? = db.withTransaction {
        val txn = txnDao.byId(txnId) ?: return@withTransaction null
        if (txn.deletedAt != null) return@withTransaction null
        TransactionDetail(transaction = txn, postings = postingDao.byTxn(txnId))
    }

    /**
     * 原子编辑已有交易：更新元数据（保留 source / externalId / importBatchId 溯源字段），
     * 并用新的零平衡分录替换原分录，然后刷新当日净值快照。
     */
    suspend fun updateTransaction(
        txnId: Long,
        kind: TxnKind,
        amountMinor: Long,
        fromAccountId: Long,
        toAccountId: Long,
        occurredAt: Long,
        payee: String? = null,
        note: String? = null,
    ) {
        db.withTransaction {
            val existing = txnDao.byId(txnId) ?: error("记录不存在")
            require(existing.deletedAt == null) { "已删除的记录无法编辑" }
            require(existing.kind != TxnKind.ADJUST) { "余额调整记录不支持编辑" }
            require(kind != TxnKind.ADJUST) { "不支持改为余额调整类型" }
            require(amountMinor > 0) { "金额必须大于 0" }
            require(fromAccountId != toAccountId) { "转出和转入不能相同" }

            txnDao.update(
                existing.copy(
                    occurredAt = occurredAt,
                    kind = kind,
                    payee = payee?.trim()?.takeIf { it.isNotEmpty() },
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
            val postings = listOf(
                PostingEntity(txnId = txnId, accountId = fromAccountId, amountMinor = -amountMinor),
                PostingEntity(txnId = txnId, accountId = toAccountId, amountMinor = amountMinor),
            )
            check(postings.sumOf { it.amountMinor } == 0L) { "分录不平衡" }
            postingDao.deleteByTxn(txnId)
            postingDao.insertAll(postings)
        }
        refreshTodaySnapshot()
    }

    suspend fun softDelete(txnId: Long) {
        txnDao.softDelete(txnId, System.currentTimeMillis())
        refreshTodaySnapshot()
    }

    suspend fun restore(txnId: Long) {
        txnDao.restore(txnId)
        refreshTodaySnapshot()
    }

    suspend fun hardDelete(txnId: Long) {
        txnDao.hardDelete(txnId)
        refreshTodaySnapshot()
    }

    suspend fun emptyRecycleBin(): Int {
        val count = txnDao.clearDeleted()
        refreshTodaySnapshot()
        return count
    }

    suspend fun rebindAccountImportMapping(source: String, rawMethodName: String, accountId: Long) {
        accountImportMappingDao.upsert(
            AccountImportMappingEntity(
                source = source,
                rawMethodName = rawMethodName,
                accountId = accountId,
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteAccountImportMapping(source: String, rawMethodName: String) {
        accountImportMappingDao.delete(source, rawMethodName)
    }

    suspend fun archiveAccount(id: Long, archived: Boolean) {
        accountDao.setArchived(id, archived)
        refreshTodaySnapshot()
    }

    suspend fun saveSnapshot(date: String, netWorth: NetWorth) {
        snapshotDao.upsert(
            NetWorthSnapshotEntity(
                date = date,
                assetsMinor = netWorth.assets,
                liabilitiesMinor = netWorth.liabilities,
            ),
        )
    }

    /** 刷新当日净值快照，保持与当前账本一致。 */
    suspend fun refreshTodaySnapshot() {
        val snapshot = loadAll()
        val liveIds = snapshot.transactions.filter { it.deletedAt == null }.mapTo(HashSet()) { it.id }
        val balances = balancesOf(snapshot.postings.filter { it.txnId in liveIds })
        val netWorth = netWorthOf(snapshot.accounts, balances)
        saveSnapshot(LocalDate.now().toString(), netWorth)
    }

    suspend fun loadAll(): LedgerSnapshot {
        val accounts = accountDao.all()
        val txns = txnDao.all()
        val postings = postingDao.all()
        val history = snapshotDao.all()
        return LedgerSnapshot(accounts, txns, postings, history)
    }

    suspend fun replaceAll(
        accounts: List<AccountEntity>,
        transactions: List<TransactionEntity>,
        postings: List<PostingEntity>,
        snapshots: List<NetWorthSnapshotEntity> = emptyList(),
        importBatches: List<ImportBatchEntity> = emptyList(),
        accountImportMappings: List<AccountImportMappingEntity> = emptyList(),
    ) {
        db.withTransaction {
            postingDao.deleteAll()
            txnDao.deleteAll()
            snapshotDao.deleteAll()
            importBatchDao.deleteAll()
            accountImportMappingDao.deleteAll()
            accountDao.deleteAll()
            accountDao.insertAll(accounts)
            if (importBatches.isNotEmpty()) {
                importBatchDao.insertAll(importBatches)
            }
            txnDao.insertAll(transactions)
            postingDao.insertAll(postings)
            if (snapshots.isNotEmpty()) {
                snapshotDao.insertAll(snapshots)
            }
            if (accountImportMappings.isNotEmpty()) {
                accountImportMappingDao.upsertAll(accountImportMappings)
            }
            ensureEquityAccount()
        }
        refreshTodaySnapshot()
    }

    // ------------------------------------------------------------ 账单导入

    suspend fun loadImportBatches(): List<ImportBatchEntity> = importBatchDao.all()

    suspend fun loadAccountImportMappings(source: String? = null): List<AccountImportMappingEntity> =
        if (source == null) accountImportMappingDao.all() else accountImportMappingDao.bySource(source)

    suspend fun existingExternalIds(source: String): Set<String> =
        txnDao.existingExternalIds(source).toHashSet()

    /**
     * 原子提交一次账单导入：保存账户映射、创建导入批次、写入所有平衡分录，并刷新当日净值快照。
     */
    suspend fun commitBillImport(
        source: String,
        fileName: String,
        skippedCount: Int,
        items: List<ImportedTxnInput>,
        newMappings: List<AccountImportMappingEntity> = emptyList(),
    ): ImportBatchEntity {
        val batch = db.withTransaction {
            if (newMappings.isNotEmpty()) {
                accountImportMappingDao.upsertAll(newMappings)
            }
            val now = System.currentTimeMillis()
            val batchEntity = ImportBatchEntity(
                source = source,
                fileName = fileName,
                importedAt = now,
                importedCount = items.size,
                skippedCount = skippedCount,
            )
            val batchId = importBatchDao.insert(batchEntity)
            for (item in items) {
                require(item.amountMinor > 0) { "金额必须大于 0" }
                val txnId = txnDao.insert(
                    TransactionEntity(
                        occurredAt = item.occurredAt,
                        payee = item.payee?.takeIf { it.isNotBlank() },
                        note = item.note?.takeIf { it.isNotBlank() },
                        kind = item.kind,
                        createdAt = now,
                        source = source,
                        externalId = item.externalId?.takeIf { it.isNotBlank() },
                        importBatchId = batchId,
                    ),
                )
                val postings = listOf(
                    PostingEntity(txnId = txnId, accountId = item.fromAccountId, amountMinor = -item.amountMinor),
                    PostingEntity(txnId = txnId, accountId = item.toAccountId, amountMinor = item.amountMinor),
                )
                check(postings.sumOf { it.amountMinor } == 0L) { "分录不平衡" }
                postingDao.insertAll(postings)
            }
            batchEntity.copy(id = batchId)
        }
        refreshTodaySnapshot()
        return batch
    }

    /**
     * 撤销导入批次：原子硬删除该批次所有交易（级联删除分录）并标记批次已撤销，
     * 释放订单号唯一约束以便用户修正映射后重新导入同一份账单。
     */
    suspend fun undoImportBatch(batchId: Long): Int {
        val deleted = db.withTransaction {
            val batch = importBatchDao.byId(batchId) ?: return@withTransaction 0
            if (batch.undoneAt != null) return@withTransaction 0
            val count = txnDao.deleteByImportBatch(batchId)
            importBatchDao.markUndone(batchId, System.currentTimeMillis())
            count
        }
        refreshTodaySnapshot()
        return deleted
    }

    suspend fun ensureSeeded(seed: List<AccountEntity>) {
        db.withTransaction {
            if (accountDao.count() == 0) {
                accountDao.insertAll(seed)
                return@withTransaction
            }
            // 老版本数据库补上权益账户
            ensureEquityAccount()
        }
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

    suspend fun createCategory(name: String, type: AccountType): Long = db.withTransaction {
        require(type.isCategory) { "仅支持创建支出或收入分类" }
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "请输入分类名称" }
        val sameType = accountDao.all().filter { it.type == type }
        val dup = sameType.any { !it.archived && it.name.equals(trimmed, ignoreCase = true) }
        require(!dup) { "已存在同名分类" }
        val nextOrder = (sameType.maxOfOrNull { it.sortOrder } ?: -1) + 1
        accountDao.insert(
            AccountEntity(
                name = trimmed,
                type = type,
                sortOrder = nextOrder,
            ),
        )
    }

    suspend fun saveCategoryOrder(orderedIds: List<Long>) = db.withTransaction {
        orderedIds.forEachIndexed { index, id ->
            accountDao.updateSortOrder(id, index)
        }
    }

    /** 仅当账户没有任何分录引用时物理删除，返回是否已删除。 */
    suspend fun deleteAccountIfUnused(accountId: Long): Boolean = db.withTransaction {
        if (postingDao.txnIdsOfAccount(accountId).isNotEmpty()) {
            false
        } else {
            accountDao.deleteById(accountId)
            true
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
        refreshTodaySnapshot()
        return true
    }
}
