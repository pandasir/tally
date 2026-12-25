package com.tally.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** 账户类型。支出 / 收入分类也是账户，这样转账、还款、报销都能退化成同一件事。 */
enum class AccountType {
    CASH, BANK, CREDIT, INVEST, RECEIVABLE, EXPENSE, INCOME,

    /** 虚拟权益账户，只用于给「余额调整」做对手方，不出现在账户列表和收支统计里 */
    EQUITY;

    val isAsset: Boolean
        get() = this == CASH || this == BANK || this == INVEST || this == RECEIVABLE

    val isLiability: Boolean
        get() = this == CREDIT

    val isFundAccount: Boolean
        get() = isAsset || isLiability

    val isCategory: Boolean
        get() = this == EXPENSE || this == INCOME
}

enum class TxnKind { EXPENSE, INCOME, TRANSFER, ADJUST }

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: AccountType,
    val parentId: Long? = null,
    val currency: String = "CNY",
    val sortOrder: Int = 0,
    val archived: Boolean = false,
    /** 信用卡额度，单位：分 */
    val creditLimit: Long? = null,
    val billDay: Int? = null,
    val dueDay: Int? = null,
)

@Entity(
    tableName = "transactions",
    indices = [
        Index("occurredAt"),
        Index(value = ["source", "externalId"], unique = true),
        Index("importBatchId"),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val occurredAt: Long,
    val payee: String? = null,
    val note: String? = null,
    val kind: TxnKind,
    val createdAt: Long = System.currentTimeMillis(),
    /** 软删除：回收站 */
    val deletedAt: Long? = null,
    /** 导入来源：ALIPAY / WECHAT，手动记账为 null */
    val source: String? = null,
    /** 外部交易订单号，与 source 联合唯一用于幂等去重 */
    val externalId: String? = null,
    /** 所属导入批次，用于一键撤销 */
    val importBatchId: Long? = null,
)

/**
 * 一条分录。同一 txnId 下 amountMinor 求和恒为 0。
 * 资产账户 raw > 0 表示有钱；负债账户 raw < 0 表示欠钱。
 */
@Entity(
    tableName = "postings",
    foreignKeys = [
        ForeignKey(
            entity = TransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["txnId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
        ),
    ],
    indices = [Index("txnId"), Index("accountId")],
)
data class PostingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val txnId: Long,
    val accountId: Long,
    /** 有符号，单位：分 */
    val amountMinor: Long,
    val currency: String = "CNY",
    val fxRate: Double? = null,
)

@Entity(tableName = "net_worth_snapshots")
data class NetWorthSnapshotEntity(
    @PrimaryKey val date: String,
    val assetsMinor: Long,
    val liabilitiesMinor: Long,
)

@Entity(tableName = "import_batches")
data class ImportBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val source: String,
    val fileName: String,
    val importedAt: Long = System.currentTimeMillis(),
    val importedCount: Int,
    val skippedCount: Int,
    val undoneAt: Long? = null,
)

@Entity(
    tableName = "account_import_mappings",
    primaryKeys = ["source", "rawMethodName"],
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("accountId")],
)
data class AccountImportMappingEntity(
    val source: String,
    val rawMethodName: String,
    val accountId: Long,
    val updatedAt: Long = System.currentTimeMillis(),
)
