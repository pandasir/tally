package com.tally.data.importing

import com.tally.domain.parseDecimalToMinor
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val SHANGHAI_ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

private val DATE_FORMATS = listOf(
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.US),
    DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss", Locale.US),
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US),
    DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm", Locale.US),
)

internal fun parseBillTimestamp(raw: String): Long? {
    val cleaned = raw.cleanCell()
    if (cleaned.isEmpty()) return null
    for (fmt in DATE_FORMATS) {
        val dt = runCatching { LocalDateTime.parse(cleaned, fmt) }.getOrNull()
        if (dt != null) {
            return dt.atZone(SHANGHAI_ZONE).toInstant().toEpochMilli()
        }
    }
    return null
}

internal fun parseBillAmountMinor(raw: String): Long? {
    val cleaned = raw.cleanCell()
        .removePrefix("¥")
        .removePrefix("￥")
        .replace(",", "")
        .trim()
    val parsed = parseDecimalToMinor(cleaned) ?: return null
    val positive = abs(parsed)
    return positive.takeIf { it > 0L }
}

internal fun String.cleanCell(): String =
    trim().trim('\t', '\uFEFF', '\u00A0').trim()

internal fun String.cleanPlaceholder(): String {
    val c = cleanCell()
    return if (c == "/" || c == "-" || c == "--") "" else c
}

private fun List<String>.col(indices: Map<String, Int>, vararg names: String): String {
    for (name in names) {
        val idx = indices[name]
        if (idx != null && idx < size) {
            return this[idx].cleanCell()
        }
    }
    return ""
}

object AlipayBillParser {

    fun parseOrNull(rows: List<List<String>>): ParsedBill? {
        val headerIdx = rows.indexOfFirst { row ->
            val headers = row.map { it.cleanCell() }
            headers.contains("交易时间") && (headers.contains("交易订单号") || headers.contains("交易号"))
        }
        if (headerIdx < 0) return null

        val headerMap = rows[headerIdx]
            .mapIndexed { idx, name -> name.cleanCell() to idx }
            .toMap()

        val parsed = mutableListOf<RawBillRow>()
        for (i in (headerIdx + 1) until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            val timeRaw = row.col(headerMap, "交易时间")
            val occurredAt = parseBillTimestamp(timeRaw) ?: continue
            val amountMinor = parseBillAmountMinor(row.col(headerMap, "金额", "金额（元）", "金额(元)")) ?: continue

            val dirText = row.col(headerMap, "收/支")
            val direction = when {
                dirText.contains("支出") -> RawDirection.EXPENSE
                dirText.contains("收入") -> RawDirection.INCOME
                else -> RawDirection.NEUTRAL
            }

            parsed.add(
                RawBillRow(
                    source = BillSource.ALIPAY,
                    occurredAt = occurredAt,
                    direction = direction,
                    amountMinor = amountMinor,
                    categoryText = row.col(headerMap, "交易分类").cleanPlaceholder(),
                    payee = row.col(headerMap, "交易对方").cleanPlaceholder(),
                    product = row.col(headerMap, "商品说明", "商品名称").cleanPlaceholder(),
                    paymentMethod = row.col(headerMap, "收/付款方式", "付款方式").cleanPlaceholder(),
                    status = row.col(headerMap, "交易状态").cleanPlaceholder(),
                    externalId = row.col(headerMap, "交易订单号", "交易号").cleanPlaceholder(),
                    remark = row.col(headerMap, "备注").cleanPlaceholder(),
                ),
            )
        }
        return ParsedBill(BillSource.ALIPAY, parsed)
    }
}

object WeChatBillParser {

    fun parseOrNull(rows: List<List<String>>): ParsedBill? {
        val headerIdx = rows.indexOfFirst { row ->
            val headers = row.map { it.cleanCell() }
            headers.contains("交易时间") && headers.contains("交易单号")
        }
        if (headerIdx < 0) return null

        val headerMap = rows[headerIdx]
            .mapIndexed { idx, name -> name.cleanCell() to idx }
            .toMap()

        val parsed = mutableListOf<RawBillRow>()
        for (i in (headerIdx + 1) until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue
            val timeRaw = row.col(headerMap, "交易时间")
            val occurredAt = parseBillTimestamp(timeRaw) ?: continue
            val amountMinor = parseBillAmountMinor(row.col(headerMap, "金额(元)", "金额（元）", "金额")) ?: continue

            val dirText = row.col(headerMap, "收/支")
            val direction = when {
                dirText.contains("支出") -> RawDirection.EXPENSE
                dirText.contains("收入") -> RawDirection.INCOME
                else -> RawDirection.NEUTRAL
            }

            parsed.add(
                RawBillRow(
                    source = BillSource.WECHAT,
                    occurredAt = occurredAt,
                    direction = direction,
                    amountMinor = amountMinor,
                    categoryText = row.col(headerMap, "交易类型").cleanPlaceholder(),
                    payee = row.col(headerMap, "交易对方").cleanPlaceholder(),
                    product = row.col(headerMap, "商品").cleanPlaceholder(),
                    paymentMethod = row.col(headerMap, "支付方式").cleanPlaceholder(),
                    status = row.col(headerMap, "当前状态").cleanPlaceholder(),
                    externalId = row.col(headerMap, "交易单号").cleanPlaceholder(),
                    remark = row.col(headerMap, "备注").cleanPlaceholder(),
                ),
            )
        }
        return ParsedBill(BillSource.WECHAT, parsed)
    }
}

object BillParserRegistry {
    fun parse(rows: List<List<String>>): ParsedBill {
        AlipayBillParser.parseOrNull(rows)?.let { return it }
        WeChatBillParser.parseOrNull(rows)?.let { return it }
        throw IllegalArgumentException("无法识别的账单格式，请选择支付宝或微信导出的官方账单")
    }
}
