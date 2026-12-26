package com.tally.ui.components

import com.tally.data.db.AccountEntity
import com.tally.data.db.PostingEntity
import com.tally.data.db.TxnKind
import com.tally.data.db.TransactionEntity
import com.tally.domain.formatMinor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale
import kotlin.math.absoluteValue

/** 列表里的一行交易。 */
data class TxnRow(
    val id: Long,
    val title: String,
    val subtitle: String,
    val amountMinor: Long,
    val amountText: String,
    val kind: TxnKind,
    val occurredAt: Long,
    val dayLabel: String,
    val timeLabel: String,
    val payee: String? = null,
    val note: String? = null,
    val source: String? = null,
    val externalId: String? = null,
    val accountIds: Set<Long> = emptySet(),
)

private val dayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)
private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
private val keyFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)
private val todayFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)

private fun zoned(millis: Long) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())

fun dayLabelOf(millis: Long): String = dayFormat.format(zoned(millis))
fun timeLabelOf(millis: Long): String = timeFormat.format(zoned(millis))
fun dayKeyOf(millis: Long): String = keyFormat.format(zoned(millis))

fun buildRow(
    txn: TransactionEntity,
    postings: List<PostingEntity>,
    accountById: Map<Long, AccountEntity>,
): TxnRow {
    val inflow = postings.firstOrNull { it.amountMinor > 0 }
    val outflow = postings.firstOrNull { it.amountMinor < 0 }
    val amount = (inflow?.amountMinor ?: 0L).absoluteValue
    val inAcc = inflow?.let { accountById[it.accountId] }
    val outAcc = outflow?.let { accountById[it.accountId] }

    val title: String
    val subtitle: String
    val signed: String

    when (txn.kind) {
        TxnKind.EXPENSE -> {
            title = inAcc?.name ?: "支出"
            subtitle = outAcc?.name.orEmpty()
            signed = "-" + formatMinor(amount)
        }
        TxnKind.INCOME -> {
            title = outAcc?.name ?: "收入"
            subtitle = inAcc?.name.orEmpty()
            signed = "+" + formatMinor(amount)
        }
        TxnKind.ADJUST -> {
            val target = postings.firstOrNull { p ->
                val t = accountById[p.accountId]?.type
                t != null && (t.isAsset || t.isLiability)
            }
            title = "余额调整"
            subtitle = target?.let { accountById[it.accountId]?.name }.orEmpty()
            val delta = target?.amountMinor ?: 0L
            signed = (if (delta > 0) "+" else "-") + formatMinor(amount)
        }
        else -> {
            title = "转账"
            subtitle = listOfNotNull(outAcc?.name, inAcc?.name).joinToString(" -> ")
            signed = formatMinor(amount)
        }
    }

    return TxnRow(
        id = txn.id,
        title = title,
        subtitle = subtitle,
        amountMinor = amount,
        amountText = signed,
        kind = txn.kind,
        occurredAt = txn.occurredAt,
        dayLabel = dayLabelOf(txn.occurredAt),
        timeLabel = timeLabelOf(txn.occurredAt),
        payee = txn.payee,
        note = txn.note,
        source = txn.source,
        externalId = txn.externalId,
        accountIds = postings.mapTo(HashSet()) { it.accountId },
    )
}

// ---------------------------------------------------------------- 时间区间

fun monthRange(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
    val cal = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val from = cal.timeInMillis
    cal.add(Calendar.MONTH, 1)
    return from to cal.timeInMillis
}

fun monthLabel(now: Long = System.currentTimeMillis()): String {
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    return "${cal.get(Calendar.YEAR)}年${cal.get(Calendar.MONTH) + 1}月"
}

fun todayLabel(): String = todayFormat.format(LocalDate.now())
