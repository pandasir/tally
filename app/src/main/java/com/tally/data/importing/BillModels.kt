package com.tally.data.importing

enum class BillSource(val label: String) {
    ALIPAY("支付宝"),
    WECHAT("微信"),
}

enum class RawDirection {
    EXPENSE,
    INCOME,
    NEUTRAL,
}

data class RawBillRow(
    val source: BillSource,
    val occurredAt: Long,
    val direction: RawDirection,
    val amountMinor: Long,
    val categoryText: String,
    val payee: String,
    val product: String,
    val paymentMethod: String,
    val status: String,
    val externalId: String,
    val remark: String,
)

data class ParsedBill(
    val source: BillSource,
    val rows: List<RawBillRow>,
)
