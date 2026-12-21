package com.tally.domain

import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.PostingEntity
import com.tally.data.db.TransactionEntity

// ---------------------------------------------------------------- 金额

/**
 * 把分格式化成 "1,234.56"。全程 Long，不碰 Double。
 */
fun formatMinor(minor: Long): String {
    val negative = minor < 0
    val abs = if (minor == Long.MIN_VALUE) Long.MAX_VALUE else if (negative) -minor else minor
    val yuan = abs / 100
    val cents = abs % 100
    val grouped = yuan.toString()
        .reversed()
        .chunked(3)
        .joinToString(",")
        .reversed()
    return buildString {
        if (negative) append('-')
        append(grouped)
        append('.')
        append(cents.toString().padStart(2, '0'))
    }
}

fun formatMinorNoSymbol(minor: Long): String = formatMinor(minor)

/** 编辑框用：不带千分位，如 1234.56 */
fun plainMinor(minor: Long): String {
    val negative = minor < 0
    val abs = if (negative) -minor else minor
    val yuan = abs / 100
    val cents = abs % 100
    return buildString {
        if (negative) append('-')
        append(yuan)
        append('.')
        append(cents.toString().padStart(2, '0'))
    }
}

/** 输入框文本 -> 分。保留两位小数，多余截断。 */
fun parseDecimalToMinor(raw: String): Long? {
    val text = raw.trim()
    if (text.isEmpty() || text == ".") return null
    val parts = text.split('.')
    if (parts.size > 2) return null
    val intPart = parts[0].ifEmpty { "0" }
    if (intPart.any { !it.isDigit() }) return null
    val fracRaw = if (parts.size == 2) parts[1] else ""
    if (fracRaw.any { !it.isDigit() }) return null
    val frac = fracRaw.padEnd(2, '0').take(2)
    val intValue = intPart.toLongOrNull() ?: return null
    return intValue * 100 + frac.toLong()
}

/**
 * 键盘上的简单算式，例如 "12.5+3" -> 1550。
 * 只做同优先级左到右加减，够用即可。
 */
fun evaluateExpression(expr: String): Long? {
    if (expr.isBlank()) return null
    var total = 0L
    var sign = 1L
    var parsed = false
    val buffer = StringBuilder()

    fun flush(): Boolean {
        if (buffer.isEmpty()) return true
        val value = parseDecimalToMinor(buffer.toString()) ?: return false
        total += sign * value
        parsed = true
        buffer.clear()
        return true
    }

    for (ch in expr) {
        when (ch) {
            '+', '-' -> {
                if (!flush()) return null
                sign = if (ch == '-') -1 else 1
            }
            else -> buffer.append(ch)
        }
    }
    if (!flush()) return null
    return if (parsed) total else null
}

// ---------------------------------------------------------------- 账务

data class NetWorth(val assets: Long, val liabilities: Long) {
    val net: Long get() = assets - liabilities
}

data class PeriodSummary(val expense: Long, val income: Long)

/** 账户原始余额 = 该账户所有分录求和。资产为正表示有钱，负债为负表示欠钱。 */
fun balancesOf(postings: List<PostingEntity>): Map<Long, Long> =
    postings.groupBy { it.accountId }
        .mapValues { (_, list) -> list.sumOf { it.amountMinor } }

/** 负债账户展示时取反：raw -1000 -> 欠款 10.00 */
fun displayAmount(account: AccountEntity, raw: Long): Long =
    if (account.type.isLiability) -raw else raw

fun netWorthOf(accounts: List<AccountEntity>, balances: Map<Long, Long>): NetWorth {
    var assets = 0L
    var liabilities = 0L
    for (account in accounts) {
        if (account.archived) continue
        val raw = balances[account.id] ?: 0L
        when {
            account.type.isAsset -> assets += raw
            account.type.isLiability -> liabilities += -raw
        }
    }
    return NetWorth(assets = assets, liabilities = liabilities)
}

/** 区间收支。只看未删除交易，且只统计 EXPENSE / INCOME 类型账户的分录。 */
fun summarize(
    accounts: List<AccountEntity>,
    transactions: List<TransactionEntity>,
    postings: List<PostingEntity>,
    fromInclusive: Long,
    toExclusive: Long,
): PeriodSummary {
    val included = transactions
        .filter { it.deletedAt == null && it.occurredAt >= fromInclusive && it.occurredAt < toExclusive }
        .mapTo(HashSet()) { it.id }
    val typeById = accounts.associate { it.id to it.type }

    var expense = 0L
    var income = 0L
    for (posting in postings) {
        if (posting.txnId !in included) continue
        when (typeById[posting.accountId]) {
            AccountType.EXPENSE -> expense += posting.amountMinor
            AccountType.INCOME -> income += -posting.amountMinor
            else -> Unit
        }
    }
    return PeriodSummary(expense = expense, income = income)
}
