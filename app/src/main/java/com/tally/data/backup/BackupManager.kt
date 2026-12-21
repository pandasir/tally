package com.tally.data.backup

import android.content.Context
import android.net.Uri
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.PostingEntity
import com.tally.data.db.TxnKind
import com.tally.data.db.TransactionEntity
import com.tally.data.repo.LedgerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 备份 = 全量导出，恢复 = 清空后整体替换。
 * 没有合并逻辑，因为没有同步。
 */
class BackupManager(
    private val context: Context,
    private val repository: LedgerRepository,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dir: File
        get() = File(context.filesDir, "backups").apply { mkdirs() }

    private val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)

    suspend fun exportToLocalFile(): File = withContext(Dispatchers.IO) {
        val payload = buildPayload()
        val file = File(dir, "tally-${stamp.format(Date())}.json")
        file.writeText(json.encodeToString(BackupFile.serializer(), payload))
        prune()
        file
    }

    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        val payload = buildPayload()
        val text = json.encodeToString(BackupFile.serializer(), payload)
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
        } ?: error("无法写入所选文件")
    }

    suspend fun importFrom(uri: Uri): BackupFile = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.readBytes().toString(Charsets.UTF_8)
        } ?: error("无法读取所选文件")
        applyPayload(json.decodeFromString(BackupFile.serializer(), text))
    }

    /** 每天最多自动备份一次，保留最近 7 个文件。 */
    suspend fun autoBackupIfDue(): File? = withContext(Dispatchers.IO) {
        val today = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val exists = dir.listFiles()?.any { it.name.startsWith("tally-$today") } == true
        if (exists) null else exportToLocalFile()
    }

    fun listBackups(): List<File> =
        dir.listFiles()?.sortedByDescending { it.name } ?: emptyList()

    private suspend fun buildPayload(): BackupFile {
        val snapshot = repository.loadAll()
        return BackupFile(
            exportedAt = System.currentTimeMillis(),
            accounts = snapshot.accounts.map {
                AccountDto(
                    id = it.id,
                    name = it.name,
                    type = it.type.name,
                    parentId = it.parentId,
                    currency = it.currency,
                    sortOrder = it.sortOrder,
                    archived = it.archived,
                    creditLimit = it.creditLimit,
                    billDay = it.billDay,
                    dueDay = it.dueDay,
                )
            },
            transactions = snapshot.transactions.map {
                TransactionDto(
                    id = it.id,
                    occurredAt = it.occurredAt,
                    payee = it.payee,
                    note = it.note,
                    kind = it.kind.name,
                    createdAt = it.createdAt,
                    deletedAt = it.deletedAt,
                )
            },
            postings = snapshot.postings.map {
                PostingDto(
                    id = it.id,
                    txnId = it.txnId,
                    accountId = it.accountId,
                    amountMinor = it.amountMinor,
                    currency = it.currency,
                    fxRate = it.fxRate,
                )
            },
        )
    }

    private suspend fun applyPayload(backup: BackupFile): BackupFile {
        val accounts = backup.accounts.map {
            AccountEntity(
                id = it.id,
                name = it.name,
                type = runCatching { AccountType.valueOf(it.type) }.getOrDefault(AccountType.CASH),
                parentId = it.parentId,
                currency = it.currency,
                sortOrder = it.sortOrder,
                archived = it.archived,
                creditLimit = it.creditLimit,
                billDay = it.billDay,
                dueDay = it.dueDay,
            )
        }
        val transactions = backup.transactions.map {
            TransactionEntity(
                id = it.id,
                occurredAt = it.occurredAt,
                payee = it.payee,
                note = it.note,
                kind = runCatching { TxnKind.valueOf(it.kind) }.getOrDefault(TxnKind.EXPENSE),
                createdAt = it.createdAt,
                deletedAt = it.deletedAt,
            )
        }
        val postings = backup.postings.map {
            PostingEntity(
                id = it.id,
                txnId = it.txnId,
                accountId = it.accountId,
                amountMinor = it.amountMinor,
                currency = it.currency,
                fxRate = it.fxRate,
            )
        }
        repository.replaceAll(accounts, transactions, postings)
        return backup
    }

    private fun prune(keep: Int = 7) {
        val files = dir.listFiles()?.sortedByDescending { it.name } ?: return
        files.drop(keep).forEach { it.delete() }
    }
}
