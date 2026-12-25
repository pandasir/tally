package com.tally.data.backup

import kotlinx.serialization.Serializable

@Serializable
data class BackupFile(
    val version: Int = 1,
    val exportedAt: Long = 0L,
    val accounts: List<AccountDto> = emptyList(),
    val transactions: List<TransactionDto> = emptyList(),
    val postings: List<PostingDto> = emptyList(),
    val snapshots: List<NetWorthSnapshotDto> = emptyList(),
    val importBatches: List<ImportBatchDto> = emptyList(),
    val accountImportMappings: List<AccountImportMappingDto> = emptyList(),
)

@Serializable
data class AccountDto(
    val id: Long,
    val name: String,
    val type: String,
    val parentId: Long? = null,
    val currency: String = "CNY",
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    val creditLimit: Long? = null,
    val billDay: Int? = null,
    val dueDay: Int? = null,
)

@Serializable
data class TransactionDto(
    val id: Long,
    val occurredAt: Long,
    val payee: String? = null,
    val note: String? = null,
    val kind: String,
    val createdAt: Long = 0L,
    val deletedAt: Long? = null,
    val source: String? = null,
    val externalId: String? = null,
    val importBatchId: Long? = null,
)

@Serializable
data class PostingDto(
    val id: Long = 0L,
    val txnId: Long,
    val accountId: Long,
    val amountMinor: Long,
    val currency: String = "CNY",
    val fxRate: Double? = null,
)

@Serializable
data class NetWorthSnapshotDto(
    val date: String,
    val assetsMinor: Long,
    val liabilitiesMinor: Long,
)

@Serializable
data class ImportBatchDto(
    val id: Long,
    val source: String,
    val fileName: String,
    val importedAt: Long,
    val importedCount: Int,
    val skippedCount: Int,
    val undoneAt: Long? = null,
)

@Serializable
data class AccountImportMappingDto(
    val source: String,
    val rawMethodName: String,
    val accountId: Long,
    val updatedAt: Long = 0L,
)
