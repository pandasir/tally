package com.tally.data.backup

import android.content.Context
import android.net.Uri
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountImportMappingEntity
import com.tally.data.db.AccountType
import com.tally.data.db.ImportBatchEntity
import com.tally.data.db.NetWorthSnapshotEntity
import com.tally.data.db.PostingEntity
import com.tally.data.db.TxnKind
import com.tally.data.db.TransactionEntity
import com.tally.data.repo.LedgerRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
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

    private val stampFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.US)
    private val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.US)

    suspend fun exportToLocalFile(): File = withContext(Dispatchers.IO) {
        val payload = buildPayload()
        val file = File(dir, "tally-${stampFormat.format(LocalDateTime.now())}.json")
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

    suspend fun importFromFile(file: File): BackupFile = withContext(Dispatchers.IO) {
        val text = file.readText(Charsets.UTF_8)
        applyPayload(json.decodeFromString(BackupFile.serializer(), text))
    }

    /** 每天最多自动备份一次，保留最近 7 个文件。 */
    suspend fun autoBackupIfDue(): File? = withContext(Dispatchers.IO) {
        val today = dayFormat.format(LocalDate.now())
        val exists = dir.listFiles()?.any { it.name.startsWith("tally-$today") } == true
        if (exists) null else exportToLocalFile()
    }

    fun listBackups(): List<File> =
        dir.listFiles()?.sortedByDescending { it.name } ?: emptyList()

    private suspend fun buildPayload(): BackupFile {
        val snapshot = repository.loadAll()
        val batches = repository.loadImportBatches()
        val mappings = repository.loadAccountImportMappings()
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
                    source = it.source,
                    externalId = it.externalId,
                    importBatchId = it.importBatchId,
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
            snapshots = snapshot.history.map {
                NetWorthSnapshotDto(
                    date = it.date,
                    assetsMinor = it.assetsMinor,
                    liabilitiesMinor = it.liabilitiesMinor,
                )
            },
            importBatches = batches.map {
                ImportBatchDto(
                    id = it.id,
                    source = it.source,
                    fileName = it.fileName,
                    importedAt = it.importedAt,
                    importedCount = it.importedCount,
                    skippedCount = it.skippedCount,
                    undoneAt = it.undoneAt,
                )
            },
            accountImportMappings = mappings.map {
                AccountImportMappingDto(
                    source = it.source,
                    rawMethodName = it.rawMethodName,
                    accountId = it.accountId,
                    updatedAt = it.updatedAt,
                )
            },
        )
    }

    private suspend fun applyPayload(backup: BackupFile): BackupFile {
        val validated = BackupValidator.validateAndConvert(backup)
        repository.replaceAll(
            accounts = validated.accounts,
            transactions = validated.transactions,
            postings = validated.postings,
            snapshots = validated.snapshots,
            importBatches = validated.importBatches,
            accountImportMappings = validated.accountImportMappings,
        )
        return backup
    }

    private fun prune(keep: Int = 7) {
        val files = dir.listFiles()?.sortedByDescending { it.name } ?: return
        files.drop(keep).forEach { it.delete() }
    }
}

internal data class ValidatedBackup(
    val accounts: List<AccountEntity>,
    val transactions: List<TransactionEntity>,
    val postings: List<PostingEntity>,
    val snapshots: List<NetWorthSnapshotEntity>,
    val importBatches: List<ImportBatchEntity> = emptyList(),
    val accountImportMappings: List<AccountImportMappingEntity> = emptyList(),
)

internal object BackupValidator {
    fun validateAndConvert(backup: BackupFile): ValidatedBackup {
        require(backup.version == 1) { "不支持的备份版本：${backup.version}" }
        require(backup.accounts.isNotEmpty()) { "备份文件中没有账户数据" }

        val accountIds = HashSet<Long>(backup.accounts.size)
        val accounts = backup.accounts.map { dto ->
            require(accountIds.add(dto.id)) { "备份中存在重复的账户 ID：${dto.id}" }
            val type = runCatching { AccountType.valueOf(dto.type) }
                .getOrElse { throw IllegalArgumentException("未知的账户类型：${dto.type}") }
            AccountEntity(
                id = dto.id,
                name = dto.name,
                type = type,
                parentId = dto.parentId,
                currency = dto.currency,
                sortOrder = dto.sortOrder,
                archived = dto.archived,
                creditLimit = dto.creditLimit,
                billDay = dto.billDay,
                dueDay = dto.dueDay,
            )
        }

        val batchIds = HashSet<Long>(backup.importBatches.size)
        val importBatches = backup.importBatches.map { dto ->
            require(batchIds.add(dto.id)) { "备份中存在重复的导入批次 ID：${dto.id}" }
            require(dto.source.isNotBlank()) { "导入批次来源不能为空" }
            require(dto.fileName.isNotBlank()) { "导入批次文件名不能为空" }
            ImportBatchEntity(
                id = dto.id,
                source = dto.source,
                fileName = dto.fileName,
                importedAt = dto.importedAt,
                importedCount = dto.importedCount,
                skippedCount = dto.skippedCount,
                undoneAt = dto.undoneAt,
            )
        }

        val txnIds = HashSet<Long>(backup.transactions.size)
        val externalKeys = HashSet<Pair<String, String>>()
        val transactions = backup.transactions.map { dto ->
            require(txnIds.add(dto.id)) { "备份中存在重复的交易 ID：${dto.id}" }
            val kind = runCatching { TxnKind.valueOf(dto.kind) }
                .getOrElse { throw IllegalArgumentException("未知的交易类型：${dto.kind}") }
            if (dto.importBatchId != null) {
                require(dto.importBatchId in batchIds) { "交易 ${dto.id} 引用了不存在的导入批次：${dto.importBatchId}" }
            }
            if (dto.source != null && dto.externalId != null) {
                require(externalKeys.add(dto.source to dto.externalId)) {
                    "备份中存在重复的外部订单号：${dto.source}/${dto.externalId}"
                }
            }
            TransactionEntity(
                id = dto.id,
                occurredAt = dto.occurredAt,
                payee = dto.payee,
                note = dto.note,
                kind = kind,
                createdAt = dto.createdAt,
                deletedAt = dto.deletedAt,
                source = dto.source,
                externalId = dto.externalId,
                importBatchId = dto.importBatchId,
            )
        }

        val postings = backup.postings.map { dto ->
            require(dto.txnId in txnIds) { "分录引用了不存在的交易：${dto.txnId}" }
            require(dto.accountId in accountIds) { "分录引用了不存在的账户：${dto.accountId}" }
            PostingEntity(
                id = dto.id,
                txnId = dto.txnId,
                accountId = dto.accountId,
                amountMinor = dto.amountMinor,
                currency = dto.currency,
                fxRate = dto.fxRate,
            )
        }

        val postingsByTxn = postings.groupBy { it.txnId }
        for (txn in transactions) {
            val list = postingsByTxn[txn.id].orEmpty()
            require(list.size >= 2) { "交易 ${txn.id} 分录不足两条" }
            var sum = 0L
            for (p in list) {
                sum = try {
                    Math.addExact(sum, p.amountMinor)
                } catch (_: ArithmeticException) {
                    throw IllegalArgumentException("交易 ${txn.id} 分录金额溢出")
                }
            }
            require(sum == 0L) { "交易 ${txn.id} 分录不平衡（差额 $sum）" }
        }

        val snapshotDates = HashSet<String>(backup.snapshots.size)
        val snapshots = backup.snapshots.map { dto ->
            require(dto.date.isNotBlank()) { "净值快照日期不能为空" }
            require(snapshotDates.add(dto.date)) { "备份中存在重复的净值快照日期：${dto.date}" }
            NetWorthSnapshotEntity(
                date = dto.date,
                assetsMinor = dto.assetsMinor,
                liabilitiesMinor = dto.liabilitiesMinor,
            )
        }

        val mappingKeys = HashSet<Pair<String, String>>(backup.accountImportMappings.size)
        val accountImportMappings = backup.accountImportMappings.map { dto ->
            require(dto.source.isNotBlank()) { "账户映射来源不能为空" }
            require(dto.rawMethodName.isNotBlank()) { "账户映射支付方式名称不能为空" }
            require(dto.accountId in accountIds) { "账户映射引用了不存在的账户：${dto.accountId}" }
            require(mappingKeys.add(dto.source to dto.rawMethodName)) {
                "备份中存在重复的账户映射：${dto.source}/${dto.rawMethodName}"
            }
            AccountImportMappingEntity(
                source = dto.source,
                rawMethodName = dto.rawMethodName,
                accountId = dto.accountId,
                updatedAt = dto.updatedAt,
            )
        }

        return ValidatedBackup(
            accounts = accounts,
            transactions = transactions,
            postings = postings,
            snapshots = snapshots,
            importBatches = importBatches,
            accountImportMappings = accountImportMappings,
        )
    }
}
