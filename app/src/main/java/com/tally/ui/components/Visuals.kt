package com.tally.ui.components

import androidx.compose.ui.graphics.Color
import com.tally.data.db.AccountEntity
import com.tally.data.db.AccountType

/** 分类 / 账户的视觉标识：emoji + 主题色。 */
data class Visual(val emoji: String, val color: Color)

private val Orange = Color(0xFFFF9F5A)
private val Blue = Color(0xFF5BA8FF)
private val Pink = Color(0xFFFF7AA2)
private val Amber = Color(0xFFF2C14E)
private val Purple = Color(0xFFB48CFF)
private val Red = Color(0xFFFF6B6B)
private val Indigo = Color(0xFF7C8CFF)
private val Teal = Color(0xFF4FD1C5)
private val Green = Color(0xFF6EE7A8)
private val Gray = Color(0xFF9AA7A0)

fun categoryVisual(name: String): Visual = when (name) {
    "餐饮" -> Visual("🍜", Orange)
    "交通" -> Visual("🚇", Blue)
    "购物" -> Visual("🛍", Pink)
    "居住" -> Visual("🏠", Amber)
    "娱乐" -> Visual("🎮", Purple)
    "医疗" -> Visual("💊", Red)
    "教育" -> Visual("📚", Indigo)
    "人情" -> Visual("🎁", Color(0xFFFF8FA3))
    "其他" -> Visual("📦", Gray)
    "工资" -> Visual("💰", Green)
    "奖金" -> Visual("🏆", Amber)
    "理财收益" -> Visual("📈", Teal)
    "红包" -> Visual("🧧", Red)
    "转账" -> Visual("🔄", Blue)
    "余额调整" -> Visual("⚖️", Gray)
    else -> Visual("✨", Gray)
}

fun accountVisual(account: AccountEntity): Visual = when {
    account.name.contains("现金") -> Visual("💵", Green)
    account.name.contains("微信") -> Visual("💬", Green)
    account.name.contains("零钱通") -> Visual("📈", Teal)
    account.name.contains("支付宝") -> Visual("🔵", Blue)
    account.name.contains("余额宝") -> Visual("📊", Amber)
    account.name.contains("信用") -> Visual("💳", Purple)
    account.name.contains("花呗") -> Visual("🌸", Pink)
    account.name.contains("白条") -> Visual("🧾", Indigo)
    account.type == AccountType.BANK -> Visual("🏦", Blue)
    account.type == AccountType.CASH -> Visual("💵", Green)
    account.type == AccountType.INVEST -> Visual("📈", Teal)
    account.type == AccountType.CREDIT -> Visual("💳", Purple)
    account.type == AccountType.EXPENSE -> Visual("📦", Gray)
    account.type == AccountType.INCOME -> Visual("💰", Green)
    else -> Visual("✨", Gray)
}

/** 环形图切片颜色，按顺序取：shadcn 图表风格的黑/绿/琥珀/蓝/灰/紫/红/青。 */
val slicePalette: List<Color> = listOf(
    Color(0xFF18181B),
    Color(0xFF22C55E),
    Color(0xFFF59E0B),
    Color(0xFF3B82F6),
    Color(0xFFA1A1AA),
    Color(0xFF8B5CF6),
    Color(0xFFEF4444),
    Color(0xFF14B8A6),
)
