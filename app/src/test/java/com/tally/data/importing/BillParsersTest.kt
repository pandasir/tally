package com.tally.data.importing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BillParsersTest {

    @Test
    fun `parses Alipay bill with preamble, trailing tabs, and mixed directions`() {
        val rows = listOf(
            listOf("支付宝交易记录明细查询"),
            listOf("账号:[test@example.com]"),
            listOf("---------------------------------"),
            listOf("交易时间", "交易分类", "交易对方", "对方账号", "商品说明", "收/支", "金额", "收/付款方式", "交易状态", "交易订单号", "商家订单号", "备注"),
            listOf("2026-12-01 12:30:00 ", "餐饮美食", "瑞幸咖啡", "/", "生椰拿铁", "支出", "19.90", "花呗", "交易成功", "202612010001\t", "/", ""),
            listOf("2026-12-02 09:00:00", "投资理财", "余额宝", "/", "转入余额宝", "不计收支", "500.00", "招商银行储蓄卡(1234)", "交易成功", "202612020002\t", "/", ""),
            listOf("2026-12-03 18:00:00", "日用百货", "某店铺", "/", "取消订单", "支出", "88.00", "花呗", "交易关闭", "202612030003\t", "/", ""),
        )

        val parsed = BillParserRegistry.parse(rows)
        assertEquals(BillSource.ALIPAY, parsed.source)
        assertEquals(3, parsed.rows.size)

        val first = parsed.rows[0]
        assertEquals(RawDirection.EXPENSE, first.direction)
        assertEquals(1990L, first.amountMinor)
        assertEquals("瑞幸咖啡", first.payee)
        assertEquals("花呗", first.paymentMethod)
        assertEquals("202612010001", first.externalId)

        val second = parsed.rows[1]
        assertEquals(RawDirection.NEUTRAL, second.direction)
        assertEquals(50_000L, second.amountMinor)
    }

    @Test
    fun `parses WeChat bill with currency symbol and slash placeholders`() {
        val rows = listOf(
            listOf("微信支付账单明细"),
            listOf("----------------------微信支付账单明细列表--------------------"),
            listOf("交易时间", "交易类型", "交易对方", "商品", "收/支", "金额(元)", "支付方式", "当前状态", "交易单号", "商户单号", "备注"),
            listOf("2026-12-05 19:15:20", "商户消费", "美团外卖", "晚餐", "支出", "¥36.50", "零钱", "支付成功", "420000123456\t", "/", "/"),
            listOf("2026-12-06 08:00:00", "微信红包", "张三", "/", "收入", "¥100.00", "/", "已存入零钱", "420000654321\t", "/", "生日快乐"),
        )

        val parsed = BillParserRegistry.parse(rows)
        assertEquals(BillSource.WECHAT, parsed.source)
        assertEquals(2, parsed.rows.size)

        assertEquals(3650L, parsed.rows[0].amountMinor)
        assertEquals(RawDirection.EXPENSE, parsed.rows[0].direction)
        assertEquals("零钱", parsed.rows[0].paymentMethod)
        assertEquals("420000123456", parsed.rows[0].externalId)

        assertEquals(10_000L, parsed.rows[1].amountMinor)
        assertEquals(RawDirection.INCOME, parsed.rows[1].direction)
        assertEquals("", parsed.rows[1].paymentMethod)
        assertEquals("生日快乐", parsed.rows[1].remark)
    }

    @Test
    fun `rejects unrecognized table header`() {
        val rows = listOf(
            listOf("Date", "Description", "Amount"),
            listOf("2026-12-01", "Coffee", "5.00"),
        )
        assertThrows(IllegalArgumentException::class.java) {
            BillParserRegistry.parse(rows)
        }
    }
}
