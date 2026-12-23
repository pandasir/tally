# Tally · 记账

单设备、纯本地的 Android 记账 App。单式交互，复式存储。

## 现在能做什么

- 记一笔：支出 / 收入 / 转账，数字键盘支持 `12.5+3` 这种算式
- 账户：资产（现金、银行卡、零钱、余额宝）+ 负债（信用卡、花呗、白条）
- 账户管理：账户页右上角「+」新增（现金/银行卡/理财/信用卡/应收款），点账户行编辑；可直接改余额（生成「余额调整」记录，对手方是权益账户，不计入收支），信用卡可配额度/账单日/还款日，可删除账户
- 信用卡显示可用额度、账单日、还款日
- 首页：本月收支 + 净资产 + 最近记录
- 明细：按日分组、搜索、长按删除（软删除）
- 备份：每天首次打开自动备份，保留 7 份；可导出 JSON 分享；可从文件恢复
- 桌面快捷方式：长按应用图标，直接进「记支出 / 记收入 / 记转账」

## 没做（也暂时不做）

云同步、多设备、行情 API、预算、多币种汇率、导入支付宝/微信账单、自动记账。

## UI 设计

RikkaUI（shadcn/ui 风）极简白底 + 黑色主色 + 少量玻璃，跟随系统深浅色切换。

- 色板：Zinc 中性灰阶，纯白底 + 近黑主色 + 细灰描边；深色为近黑底 + 近白主色；收入绿、负债红，图表只保留少量彩色
- 组件：RikkaUI 0.3.0（foundation + components），主题入口 `TallyTheme`，颜色 Token 来自 `RikkaPalettes.ZincLight / ZincDark`
- 玻璃只用在三处：背景极淡雾光、悬浮玻璃底栏（Haze 真实背景模糊）、净资产磨砂卡片（`FrostedCard`）；其余卡片保持白底细边
- 底栏：悬浮胶囊玻璃条，首页 / 明细 / 中间黑色「+」/ 账户 / 设置，选中项为黑底白图标（深色下反转为白底黑图标）
- 首页：大标题 + 净资产磨砂卡 → 本月支出 / 收入双卡 → 支出构成环形图 → 最近记录
- 记账页：分段切换支出 / 收入 / 转账、分类方块网格（5 列）、自定义键盘（支持算式）、黑色通栏保存按钮
- 明细：RikkaUI 搜索框 + 按日分组细边卡片，长按删除
- 账户：磨砂净资产卡 + 资产列表 + 信用卡额度进度条；新增 / 编辑账户页同步为同一套风格

界面预览见 `docs/ui-hybrid/overview.jpg`。

## 关键设计

| 决策 | 结论 |
|---|---|
| 记账模型 | UI 只暴露「支出 / 收入 / 转账」，落库是 postings 复式分录，`txnId` 下求和恒为 0 |
| 分类 | 分类就是 `EXPENSE` / `INCOME` 类型的账户，所以转账、还款、报销都是同一种东西 |
| 金额 | `Long` 存分，全程不碰 `Double` |
| 主键 | `Long` 自增（没有同步，不需要 UUID） |
| 删除 | 软删除 `deletedAt`，可做回收站 |
| 备份 | 全量 JSON，恢复 = 清空后整体替换，无合并逻辑 |
| 投资 | 手动填市值（转账到投资账户），不接行情 |

### 分录约定

```
支出 50 餐饮（招行）     餐饮 +50      招行 -50
收入 10000 工资          招行 +10000   工资 -10000
还信用卡 3000            信用卡 +3000  招行 -3000     (不进收支表)
买基金 10000             基金 +10000   招行 -10000    (不进收支表)
```

资产账户 `raw > 0` 表示有钱；负债账户 `raw < 0` 表示欠钱。
净资产 = Σ资产 raw + Σ负债 raw。

## 工程结构

```
app/src/main/java/com/tally/
├── data/
│   ├── db/        Entities / Daos / AppDatabase / SeedData
│   ├── repo/      LedgerRepository（唯一的写入口）
│   └── backup/    BackupManager（JSON 导出、恢复）
├── domain/        Money.kt：金额解析、余额、净资产、收支统计（纯函数，有单测）
├── ui/            home / record / detail / accounts / settings
│   ├── theme/     TallyTheme：RikkaUI Zinc 明暗主题 + 状态色
│   └── components/ TallyCard / FrostedCard / HybridBackground / DonutChart 等
├── di/            AppContainer（手写依赖注入，没有 Hilt）
└── MainActivity.kt
```

## 构建

```bash
./gradlew :app:assembleDebug
# 产物 app/build/outputs/apk/debug/app-debug.apk
```

需要 Android SDK（`local.properties` 里的 `sdk.dir`，compileSdk 37）和 JDK 17+。

主要依赖：Kotlin 2.4.20、AGP 9.4.1、Gradle 9.8、Compose BOM 2026.09.00、Material 3 1.5.0（仅作底层兜底）、RikkaUI 0.3.0、Haze 2.0.1。

## 安装到手机

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

或者把 APK 传到手机手动安装（允许未知来源）。

**签名**：`keystore/tally.jks` 是固定的个人签名，**不要丢**。
换电脑后继续用同一个 keystore，才能覆盖升级而不丢数据。丢了 keystore 只能卸载重装。

## 测试

```bash
./gradlew :app:testDebugUnitTest
```

覆盖：金额格式化/解析、算式求值、分录平衡、净资产、转账不计收支、软删除过滤、时间区间。

## 数据在哪

- 数据库：应用私有目录 `tally.db`
- 自动备份：应用私有目录 `backups/tally-YYYYMMDD-HHmmss.json`，保留 7 份
- 手动备份：设置页「备份并导出」，可发到微信文件传输助手 / 网盘

卸载应用会清空私有目录，重要数据先导出。

## 已知边界

- 改数据库 schema 后没有迁移脚本，直接重建库会清空数据，需先导出再恢复
- 明细页暂不支持编辑，只能删除后重记
- 小白条/花呗的账单日、还款日需要手动在种子数据里补
