package com.tally.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder, id")
    suspend fun all(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun byId(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE type = :type LIMIT 1")
    suspend fun firstByType(type: AccountType): AccountEntity?

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun count(): Int

    @Insert
    suspend fun insert(item: AccountEntity): Long

    @Insert
    suspend fun insertAll(items: List<AccountEntity>)

    @Update
    suspend fun update(item: AccountEntity)

    @Delete
    suspend fun delete(item: AccountEntity)

    @Query("UPDATE accounts SET archived = :archived WHERE id = :id")
    suspend fun setArchived(id: Long, archived: Boolean)

    @Query("UPDATE accounts SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Int)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY occurredAt DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY occurredAt DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id DESC")
    fun observeDeleted(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC, id DESC")
    suspend fun all(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun byId(id: Long): TransactionEntity?

    @Insert
    suspend fun insert(item: TransactionEntity): Long

    @Insert
    suspend fun insertAll(items: List<TransactionEntity>)

    @Update
    suspend fun update(item: TransactionEntity)

    @Query("UPDATE transactions SET deletedAt = :ts WHERE id = :id")
    suspend fun softDelete(id: Long, ts: Long)

    @Query("UPDATE transactions SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun hardDelete(id: Long)

    @Query("DELETE FROM transactions WHERE deletedAt IS NOT NULL")
    suspend fun clearDeleted(): Int

    @Query("DELETE FROM transactions WHERE importBatchId = :batchId")
    suspend fun deleteByImportBatch(batchId: Long): Int

    @Query("SELECT externalId FROM transactions WHERE source = :source AND externalId IS NOT NULL")
    suspend fun existingExternalIds(source: String): List<String>

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}

@Dao
interface PostingDao {
    @Query("SELECT p.* FROM postings p INNER JOIN transactions t ON t.id = p.txnId WHERE t.deletedAt IS NULL")
    fun observeAll(): Flow<List<PostingEntity>>

    @Query("SELECT p.* FROM postings p INNER JOIN transactions t ON t.id = p.txnId WHERE t.deletedAt IS NOT NULL")
    fun observeDeleted(): Flow<List<PostingEntity>>

    @Query("SELECT * FROM postings")
    suspend fun all(): List<PostingEntity>

    @Query("SELECT * FROM postings WHERE txnId = :txnId")
    suspend fun byTxn(txnId: Long): List<PostingEntity>

    @Insert
    suspend fun insertAll(items: List<PostingEntity>)

    @Query("DELETE FROM postings WHERE txnId = :txnId")
    suspend fun deleteByTxn(txnId: Long)

    @Query(
        "SELECT COALESCE(SUM(p.amountMinor), 0) FROM postings p " +
            "INNER JOIN transactions t ON t.id = p.txnId " +
            "WHERE p.accountId = :accountId AND t.deletedAt IS NULL",
    )
    suspend fun balanceOf(accountId: Long): Long

    @Query("SELECT DISTINCT txnId FROM postings WHERE accountId = :accountId")
    suspend fun txnIdsOfAccount(accountId: Long): List<Long>

    @Query("DELETE FROM postings")
    suspend fun deleteAll()
}

@Dao
interface SnapshotDao {
    @Query("SELECT * FROM net_worth_snapshots ORDER BY date")
    fun observeAll(): Flow<List<NetWorthSnapshotEntity>>

    @Query("SELECT * FROM net_worth_snapshots ORDER BY date")
    suspend fun all(): List<NetWorthSnapshotEntity>

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun upsert(item: NetWorthSnapshotEntity)

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<NetWorthSnapshotEntity>)

    @Query("DELETE FROM net_worth_snapshots")
    suspend fun deleteAll()
}

@Dao
interface ImportBatchDao {
    @Query("SELECT * FROM import_batches ORDER BY importedAt DESC, id DESC")
    fun observeAll(): Flow<List<ImportBatchEntity>>

    @Query("SELECT * FROM import_batches ORDER BY importedAt DESC, id DESC")
    suspend fun all(): List<ImportBatchEntity>

    @Query("SELECT * FROM import_batches WHERE id = :id")
    suspend fun byId(id: Long): ImportBatchEntity?

    @Insert
    suspend fun insert(item: ImportBatchEntity): Long

    @Insert
    suspend fun insertAll(items: List<ImportBatchEntity>)

    @Query("UPDATE import_batches SET undoneAt = :ts WHERE id = :id")
    suspend fun markUndone(id: Long, ts: Long)

    @Query("DELETE FROM import_batches")
    suspend fun deleteAll()
}

@Dao
interface AccountImportMappingDao {
    @Query("SELECT * FROM account_import_mappings ORDER BY source, rawMethodName")
    fun observeAll(): Flow<List<AccountImportMappingEntity>>

    @Query("SELECT * FROM account_import_mappings ORDER BY source, rawMethodName")
    suspend fun all(): List<AccountImportMappingEntity>

    @Query("SELECT * FROM account_import_mappings WHERE source = :source")
    suspend fun bySource(source: String): List<AccountImportMappingEntity>

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun upsert(item: AccountImportMappingEntity)

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<AccountImportMappingEntity>)

    @Query("DELETE FROM account_import_mappings WHERE source = :source AND rawMethodName = :rawMethodName")
    suspend fun delete(source: String, rawMethodName: String)

    @Query("DELETE FROM account_import_mappings")
    suspend fun deleteAll()
}
