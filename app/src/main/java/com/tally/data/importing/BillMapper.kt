package com.tally.data.importing

import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType
import com.tally.data.db.TxnKind
import kotlin.math.abs

enum class PreviewStatus {
    READY,
    NEEDS_REVIEW,
    SUSPECTED_DUPLICATE,
    EXACT_DUPLICATE,
}

data class ExistingTxnFingerprint(
    val occurredAt: Long,
    val amountMinor: Long,
)

data class ImportPreviewItem(
    val index: Int,
    val raw: RawBillRow,
    val rawMethodKey: String,
    val kind: TxnKind,
    val fromAccountId: Long?,
    val toAccountId: Long?,
    val payee: String?,
    val note: String?,
    val status: PreviewStatus,
    val statusReason: String? = null,
    val selected: Boolean,
) {
    val isCommittable: Boolean
        get() = selected &&
            status != PreviewStatus.EXACT_DUPLICATE &&
            fromAccountId != null &&
            toAccountId != null &&
            fromAccountId != toAccountId
}

data class BillMappingResult(
    val source: BillSource,
    val ignoredClosedCount: Int,
    val unresolvedMethods: List<String>,
    val items: List<ImportPreviewItem>,
)

object BillMapper {

    const val FUZZY_WINDOW_MILLIS: Long = 5L * 60L * 1000L

    private val CLOSED_STATUS_KEYWORDS = listOf("交易关闭", "已关闭", "支付失败", "已取消", "交易失败")
    private val REFUND_STATUS_KEYWORDS = listOf("退款成功", "已全额退款", "已部分退款", "已退款")

    fun map(
        bill: ParsedBill,
        accounts: List<AccountEntity>,
        savedMappings: Map<String, Long> = emptyMap(),
        userOverrides: Map<String, Long> = emptyMap(),
        existingExternalIds: Set<String> = emptySet(),
        existingFingerprints: List<ExistingTxnFingerprint> = emptyList(),
    ): BillMappingResult {
        val activeFundAccounts = accounts.filter { it.type.isFundAccount && !it.archived }
        val activeFundById = activeFundAccounts.associateBy { it.id }
        val expenseCategories = accounts.filter { it.type == AccountType.EXPENSE && !it.archived }
        val incomeCategories = accounts.filter { it.type == AccountType.INCOME && !it.archived }

        var ignoredClosed = 0
        val unresolved = LinkedHashSet<String>()
        val items = mutableListOf<ImportPreviewItem>()

        bill.rows.forEachIndexed { idx, row ->
            if (isClosedOrFailed(row.status)) {
                ignoredClosed++
                return@forEachIndexed
            }

            val methodKey = effectiveMethodName(row)
            val resolvedAccountId = resolveAccountId(
                source = bill.source,
                rawMethod = methodKey,
                activeFundAccounts = activeFundAccounts,
                activeFundById = activeFundById,
                savedMappings = savedMappings,
                userOverrides = userOverrides,
            )

            val isExactDup = row.externalId.isNotEmpty() && row.externalId in existingExternalIds
            if (!isExactDup && resolvedAccountId == null && methodKey.isNotEmpty()) {
                unresolved.add(methodKey)
            }

            val isRefund = isRefundRow(row)
            val isFuzzyDup = !isExactDup && existingFingerprints.any { fp ->
                fp.amountMinor == row.amountMinor && abs(fp.occurredAt - row.occurredAt) <= FUZZY_WINDOW_MILLIS
            }

            val mapped = classifyRow(
                row = row,
                paymentAccountId = resolvedAccountId,
                activeFundAccounts = activeFundAccounts,
                expenseCategories = expenseCategories,
                incomeCategories = incomeCategories,
                isRefund = isRefund,
            )

            val (finalStatus, finalReason, defaultSelected) = when {
                isExactDup -> Triple(PreviewStatus.EXACT_DUPLICATE, "已导入过（订单号重复）", false)
                isFuzzyDup -> Triple(PreviewStatus.SUSPECTED_DUPLICATE, "疑似与已有记录重复（±5分钟同金额）", false)
                mapped.needsReview -> Triple(PreviewStatus.NEEDS_REVIEW, mapped.reviewReason, false)
                else -> Triple(PreviewStatus.READY, null, true)
            }

            val noteText = buildNote(row)
            items.add(
                ImportPreviewItem(
                    index = idx,
                    raw = row,
                    rawMethodKey = methodKey,
                    kind = mapped.kind,
                    fromAccountId = mapped.fromAccountId,
                    toAccountId = mapped.toAccountId,
                    payee = row.payee.takeIf { it.isNotBlank() },
                    note = noteText,
                    status = finalStatus,
                    statusReason = finalReason,
                    selected = defaultSelected,
                ),
            )
        }

        return BillMappingResult(
            source = bill.source,
            ignoredClosedCount = ignoredClosed,
            unresolvedMethods = unresolved.toList(),
            items = items,
        )
    }

    private data class Classification(
        val kind: TxnKind,
        val fromAccountId: Long?,
        val toAccountId: Long?,
        val needsReview: Boolean = false,
        val reviewReason: String? = null,
    )

    private fun classifyRow(
        row: RawBillRow,
        paymentAccountId: Long?,
        activeFundAccounts: List<AccountEntity>,
        expenseCategories: List<AccountEntity>,
        incomeCategories: List<AccountEntity>,
        isRefund: Boolean,
    ): Classification {
        if (isRefund) {
            val catId = matchIncomeCategory(row, incomeCategories)
            return Classification(
                kind = TxnKind.INCOME,
                fromAccountId = catId,
                toAccountId = paymentAccountId,
                needsReview = true,
                reviewReason = "退款交易，待确认",
            )
        }

        return when (row.direction) {
            RawDirection.EXPENSE -> {
                val catId = matchExpenseCategory(row, expenseCategories)
                Classification(
                    kind = TxnKind.EXPENSE,
                    fromAccountId = paymentAccountId,
                    toAccountId = catId,
                )
            }
            RawDirection.INCOME -> {
                val catId = matchIncomeCategory(row, incomeCategories)
                Classification(
                    kind = TxnKind.INCOME,
                    fromAccountId = catId,
                    toAccountId = paymentAccountId,
                )
            }
            RawDirection.NEUTRAL -> classifyNeutralTransfer(row, paymentAccountId, activeFundAccounts)
        }
    }

    private fun classifyNeutralTransfer(
        row: RawBillRow,
        paymentAccountId: Long?,
        activeFundAccounts: List<AccountEntity>,
    ): Classification {
        val text = "${row.categoryText} ${row.payee} ${row.product} ${row.remark}"
        fun findByName(vararg names: String): Long? =
            names.firstNotNullOfOrNull { target ->
                activeFundAccounts.firstOrNull { it.name == target }?.id
            }

        val yuebaoId = findByName("余额宝")
        val lingqiantongId = findByName("零钱通")
        val wechatWalletId = findByName("微信零钱")
        val alipayWalletId = findByName("支付宝余额")
        val huabeiId = findByName("花呗")

        val pair: Pair<Long?, Long?>? = when {
            text.contains("余额宝") && (text.contains("转入") || text.contains("买入") || text.contains("充值")) ->
                paymentAccountId to yuebaoId
            text.contains("余额宝") && (text.contains("转出") || text.contains("提现") || text.contains("赎回")) ->
                yuebaoId to (paymentAccountId ?: alipayWalletId)
            text.contains("零钱通") && (text.contains("转入") || text.contains("买入")) ->
                paymentAccountId to lingqiantongId
            text.contains("零钱通") && (text.contains("转出") || text.contains("提现")) ->
                lingqiantongId to (paymentAccountId ?: wechatWalletId)
            text.contains("零钱充值") ->
                paymentAccountId to wechatWalletId
            text.contains("零钱提现") ->
                wechatWalletId to paymentAccountId
            text.contains("花呗") && text.contains("还款") ->
                paymentAccountId to huabeiId
            text.contains("信用卡") && text.contains("还款") -> {
                val creditAccounts = activeFundAccounts.filter { it.type == AccountType.CREDIT && it.name != "花呗" && it.name != "白条" }
                val matchedCredit = creditAccounts.firstOrNull { acc ->
                    val prefix = acc.name.removeSuffix("信用卡")
                    prefix.isNotEmpty() && text.contains(prefix)
                } ?: creditAccounts.singleOrNull()
                paymentAccountId to matchedCredit?.id
            }
            else -> null
        }

        if (pair != null && pair.first != null && pair.second != null && pair.first != pair.second) {
            return Classification(
                kind = TxnKind.TRANSFER,
                fromAccountId = pair.first,
                toAccountId = pair.second,
                needsReview = false,
            )
        }

        val fallbackTo = when (row.source) {
            BillSource.WECHAT -> wechatWalletId
            BillSource.ALIPAY -> alipayWalletId
        }
        return Classification(
            kind = TxnKind.TRANSFER,
            fromAccountId = paymentAccountId,
            toAccountId = fallbackTo?.takeIf { it != paymentAccountId },
            needsReview = true,
            reviewReason = "不计收支，待确认",
        )
    }

    internal fun effectiveMethodName(row: RawBillRow): String {
        val raw = row.paymentMethod.trim()
        if (raw.isNotEmpty()) return raw
        return when (row.source) {
            BillSource.WECHAT -> "微信零钱"
            BillSource.ALIPAY -> "支付宝余额"
        }
    }

    private fun resolveAccountId(
        source: BillSource,
        rawMethod: String,
        activeFundAccounts: List<AccountEntity>,
        activeFundById: Map<Long, AccountEntity>,
        savedMappings: Map<String, Long>,
        userOverrides: Map<String, Long>,
    ): Long? {
        userOverrides[rawMethod]?.takeIf { it in activeFundById }?.let { return it }
        savedMappings[rawMethod]?.takeIf { it in activeFundById }?.let { return it }

        activeFundAccounts.firstOrNull { it.name == rawMethod }?.let { return it.id }

        val aliasTarget = when (rawMethod) {
            "零钱" -> "微信零钱"
            "零钱通" -> "零钱通"
            "余额", "账户余额", "支付宝余额" -> if (source == BillSource.ALIPAY) "支付宝余额" else "微信零钱"
            "余额宝" -> "余额宝"
            "花呗", "蚂蚁花呗" -> "花呗"
            "白条", "京东白条" -> "白条"
            else -> null
        }
        if (aliasTarget != null) {
            activeFundAccounts.firstOrNull { it.name == aliasTarget }?.let { return it.id }
        }
        return null
    }

    private fun isClosedOrFailed(status: String): Boolean =
        CLOSED_STATUS_KEYWORDS.any { status.contains(it) }

    private fun isRefundRow(row: RawBillRow): Boolean =
        REFUND_STATUS_KEYWORDS.any { row.status.contains(it) }

    private fun matchExpenseCategory(row: RawBillRow, categories: List<AccountEntity>): Long? {
        val byName = categories.associateBy { it.name }
        val fallback = byName["其他"]?.id ?: categories.firstOrNull()?.id

        // 1. Alipay official category mapping
        val alipayMapped = when {
            row.categoryText.contains("餐饮") -> "餐饮"
            row.categoryText.contains("交通") || row.categoryText.contains("出行") -> "交通"
            row.categoryText.contains("服饰") || row.categoryText.contains("日用") ||
                row.categoryText.contains("数码") || row.categoryText.contains("购物") -> "购物"
            row.categoryText.contains("住房") || row.categoryText.contains("物业") ||
                row.categoryText.contains("充值缴费") -> "居住"
            row.categoryText.contains("文体") || row.categoryText.contains("休闲") ||
                row.categoryText.contains("娱乐") -> "娱乐"
            row.categoryText.contains("医疗") || row.categoryText.contains("健康") -> "医疗"
            row.categoryText.contains("教育") || row.categoryText.contains("培训") -> "教育"
            row.categoryText.contains("红包") || row.categoryText.contains("亲友") -> "人情"
            else -> null
        }
        if (alipayMapped != null) {
            byName[alipayMapped]?.let { return it.id }
        }

        // 2. Merchant / product keyword rules
        val text = "${row.payee} ${row.product} ${row.categoryText}"
        val keywordMapped = when {
            listOf("美团", "饿了么", "瑞幸", "星巴克", "肯德基", "麦当劳", "霸王茶姬", "喜茶", "蜜雪", "餐", "饭", "面", "咖啡", "奶茶", "烧烤", "火锅")
                .any { text.contains(it) } -> "餐饮"
            listOf("滴滴", "高德打车", "地铁", "公交", "铁路", "12306", "停车", "加油", "中石化", "中石油", "打车", "出行", "单车")
                .any { text.contains(it) } -> "交通"
            listOf("淘宝", "天猫", "京东", "拼多多", "盒马", "山姆", "超市", "便利店", "罗森", "全家", "7-11", "屈臣氏")
                .any { text.contains(it) } -> "购物"
            listOf("房租", "水费", "电费", "燃气", "物业", "宽带", "话费", "中国移动", "中国联通", "中国电信")
                .any { text.contains(it) } -> "居住"
            listOf("电影", "猫眼", "淘票票", "网易云", "QQ音乐", "爱奇艺", "腾讯视频", "哔哩哔哩", "Steam", "游戏", "KTV")
                .any { text.contains(it) } -> "娱乐"
            listOf("医院", "药房", "药店", "诊所", "体检", "挂号", "牙科")
                .any { text.contains(it) } -> "医疗"
            listOf("学费", "课程", "书店", "得到", "极客时间", "考试", "培训")
                .any { text.contains(it) } -> "教育"
            listOf("微信红包", "红包", "礼金", "转账")
                .any { text.contains(it) } -> "人情"
            else -> null
        }
        if (keywordMapped != null) {
            byName[keywordMapped]?.let { return it.id }
        }

        return fallback
    }

    private fun matchIncomeCategory(row: RawBillRow, categories: List<AccountEntity>): Long? {
        val byName = categories.associateBy { it.name }
        val fallback = byName["其他"]?.id ?: categories.firstOrNull()?.id
        val text = "${row.categoryText} ${row.payee} ${row.product} ${row.remark}"
        val matched = when {
            listOf("工资", "薪资", "发薪").any { text.contains(it) } -> "工资"
            listOf("奖金", "年终奖", "绩效").any { text.contains(it) } -> "奖金"
            listOf("收益", "分红", "利息", "余额宝", "零钱通").any { text.contains(it) } -> "理财收益"
            listOf("红包").any { text.contains(it) } -> "红包"
            else -> null
        }
        return matched?.let { byName[it]?.id } ?: fallback
    }

    private fun buildNote(row: RawBillRow): String? {
        val parts = listOf(row.product, row.remark)
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != row.payee }
            .distinct()
        return parts.joinToString(" · ").takeIf { it.isNotEmpty() }
    }
}
