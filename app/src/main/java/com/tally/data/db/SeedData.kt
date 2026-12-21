package com.tally.data.db

/**
 * 首次启动写入的默认账户表。
 * 资产 / 负债 / 分类统一建模为 account，分类只是 type 不同的账户。
 */
object SeedData {

    val accounts: List<AccountEntity> = buildList {
        var order = 0

        // 资产
        add(AccountEntity(id = 1, name = "现金", type = AccountType.CASH, sortOrder = order++))
        add(AccountEntity(id = 2, name = "微信零钱", type = AccountType.BANK, sortOrder = order++))
        add(AccountEntity(id = 3, name = "零钱通", type = AccountType.INVEST, sortOrder = order++))
        add(AccountEntity(id = 4, name = "支付宝余额", type = AccountType.BANK, sortOrder = order++))
        add(AccountEntity(id = 5, name = "余额宝", type = AccountType.INVEST, sortOrder = order++))
        add(AccountEntity(id = 6, name = "招行储蓄卡", type = AccountType.BANK, sortOrder = order++))
        add(AccountEntity(id = 7, name = "工行储蓄卡", type = AccountType.BANK, sortOrder = order++))

        // 负债
        add(
            AccountEntity(
                id = 10,
                name = "招行信用卡",
                type = AccountType.CREDIT,
                sortOrder = order++,
                creditLimit = 5_000_000L, // 5 万元
                billDay = 5,
                dueDay = 23,
            ),
        )
        add(AccountEntity(id = 11, name = "花呗", type = AccountType.CREDIT, sortOrder = order++))
        add(AccountEntity(id = 12, name = "白条", type = AccountType.CREDIT, sortOrder = order++))

        // 系统账户：余额调整的对手方，不在界面上展示
        add(
            AccountEntity(
                id = 900,
                name = "余额调整",
                type = AccountType.EQUITY,
                sortOrder = 999,
            ),
        )

        // 支出分类
        val expense = listOf("餐饮", "交通", "购物", "居住", "娱乐", "医疗", "教育", "人情", "其他")
        expense.forEachIndexed { i, name ->
            add(
                AccountEntity(
                    id = 100L + i,
                    name = name,
                    type = AccountType.EXPENSE,
                    sortOrder = i,
                ),
            )
        }

        // 收入分类
        val income = listOf("工资", "奖金", "理财收益", "红包", "其他")
        income.forEachIndexed { i, name ->
            add(
                AccountEntity(
                    id = 200L + i,
                    name = name,
                    type = AccountType.INCOME,
                    sortOrder = i,
                ),
            )
        }
    }
}
