<div align="center">

# Tally

**单式交互，复式存储。**

一款纯本地、无网络权限的 Android 记账应用。<br>
用简单的「支出 / 收入 / 转账」操作，记录一本准确、可备份的个人账本。

[![Version](https://img.shields.io/badge/version-0.1.0-181717)](https://github.com/pandasir/tally)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.20-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Local First](https://img.shields.io/badge/Local_First-181717)](#数据与隐私)

[功能特性](#功能特性) · [界面预览](#界面预览) · [快速开始](#快速开始) · [技术架构](#技术架构) · [贡献指南](#贡献指南)

<img src="docs/ui-hybrid/overview.jpg" alt="Tally 界面预览：首页、记账、明细、账户和设置" width="100%">

</div>

## 简介

Tally 为单设备、纯本地的个人记账场景而设计。它不依赖账号、云服务或第三方行情接口，也不要求网络权限；所有账目均保存在设备上，并可通过 JSON 文件完整备份与恢复。

界面只呈现容易理解的记账操作，底层则采用复式分录：每笔交易借贷平衡，转账、信用卡还款和投资买入不会被误算为收入或支出。

## 功能特性

- **快速记账**：支持支出、收入和转账，自定义数字键盘可输入 `12.5+3` 等加减算式。
- **账户管理**：覆盖现金、银行卡、理财、信用卡和应收款，支持新增、编辑、删除及余额调整。
- **信用卡管理**：展示可用额度，并可配置信用额度、账单日和还款日。
- **收支概览**：首页汇总本月收入、支出、净资产、支出构成和最近记录。
- **交易明细**：按日期分组展示，支持搜索分类或账户，长按可软删除记录。
- **资产负债**：统一查看资产、负债与净资产，投资账户可手动维护市值。
- **本地备份**：每天首次打开自动备份，保留最近 7 份；支持导出和恢复完整 JSON。
- **桌面快捷方式**：长按应用图标，可直接进入记支出、记收入或记转账。
- **深色模式**：跟随系统切换明暗主题，适配 RikkaUI Zinc 色板与玻璃质感组件。

## 界面预览

| 浅色主题 | 深色主题 |
| --- | --- |
| ![Tally 浅色首页](docs/ui-hybrid/home.png) | ![Tally 深色首页](docs/ui-hybrid/dark-home.png) |

界面以 Zinc 中性色为基础，浅色主题使用白底、近黑主色与细灰描边，深色主题自动反转对比。玻璃效果仅用于背景雾光、悬浮底栏和净资产卡片，保持信息清晰与视觉克制。

## 快速开始

### 环境要求

- JDK 17 或更高版本
- Android SDK，支持 `compileSdk 37`
- 运行设备需为 Android 8.0（API 26）或更高版本
- 无需单独安装 Gradle，项目已提供 Gradle Wrapper

### 克隆与构建

```bash
git clone https://github.com/pandasir/tally.git
cd tally
./gradlew :app:assembleDebug
```

Windows 用户可执行：

```bat
gradlew.bat :app:assembleDebug
```

构建产物位于：

```text
app/build/outputs/apk/debug/app-debug.apk
```

也可以使用 Android Studio 打开项目根目录，等待 Gradle 同步完成后运行 `app`。如果本机未自动识别 Android SDK，请在 `local.properties` 中配置：

```properties
sdk.dir=/path/to/Android/sdk
```

### 安装到设备

开启开发者选项和 USB 调试后，通过 ADB 安装：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

也可以将 APK 传输到手机，在允许安装未知来源应用后手动安装。

签名文件与密码不会提交到仓库。本地需要固定签名时，复制示例配置并填写真实信息：

```bash
cp keystore.properties.example keystore.properties
```

默认从 `keystore/tally.jks` 读取签名文件，也可以在 `keystore.properties` 中修改路径。未配置时，Debug 构建使用 Android 默认调试签名，Release 构建不配置签名。

> [!IMPORTANT]
> 请妥善保管并备份自己的签名文件。继续使用同一签名才能覆盖升级并保留应用数据；签名丢失后，通常只能卸载再安装，而卸载会清除应用私有数据。

## 使用指南

### 记一笔

1. 点击底部导航栏中央的「+」。
2. 选择支出、收入或转账。
3. 选择分类与账户，输入金额；键盘支持从左到右计算的加减算式。
4. 点击「保存」完成记录。

### 管理账户

在「账户」页点击右上角「+」新增账户，点击已有账户可编辑。直接修改余额会生成一条「余额调整」记录，其对手方为虚拟权益账户，不计入收入或支出。

### 备份与恢复

在「设置」页选择：

- **备份并导出**：生成完整 JSON 备份，并通过系统分享面板保存或发送。
- **从文件恢复**：选择之前导出的 JSON 文件并恢复账本。

> [!WARNING]
> 恢复会清空当前数据并整体替换，不会与现有账本合并。恢复前请先导出当前数据。

## 技术架构

### 技术栈

| 领域 | 技术 |
| --- | --- |
| 语言与构建 | Kotlin 2.4.20、AGP 9.4.1、Gradle 9.8、JDK 17 |
| UI | Jetpack Compose、Material 3、RikkaUI 0.3.0、Haze 2.0.1 |
| 导航与状态 | Navigation Compose、ViewModel、Kotlin Coroutines |
| 本地存储 | Room、DataStore Preferences |
| 备份格式 | Kotlinx Serialization JSON |
| 依赖管理 | 手写 `AppContainer`，无 Hilt |
| 测试 | JUnit 4 |

### 工程结构

```text
app/src/main/java/com/tally/
├── data/
│   ├── db/          # Entities、DAOs、AppDatabase、SeedData
│   ├── repo/        # LedgerRepository：账本统一写入口
│   └── backup/      # BackupManager：JSON 备份、恢复与清理
├── domain/          # 金额、余额、净资产和收支统计等纯函数
├── ui/
│   ├── home/        # 首页与月度概览
│   ├── record/      # 支出、收入和转账
│   ├── detail/      # 明细搜索与按日分组
│   ├── accounts/    # 账户列表与编辑
│   ├── settings/    # 备份、恢复与关于
│   ├── theme/       # RikkaUI Zinc 明暗主题
│   └── components/  # 卡片、玻璃背景、环形图等通用组件
├── di/              # AppContainer：手动依赖注入
└── MainActivity.kt
```

核心调用关系：

```text
Compose UI → ViewModel → LedgerRepository → Room
                             ↑
                       BackupManager → JSON
```

金额与账务统计集中在 `domain/Money.kt`，不依赖 Android UI，便于独立测试。

## 记账模型

Tally 将支出和收入分类也建模为账户。因此，普通消费、转账、还款、报销与投资买入都可以使用同一种分录结构表达。

每条交易包含一组 postings，同一 `txnId` 下所有分录金额之和恒为 `0`：

| 操作 | 分录示例 | 收支统计 |
| --- | --- | --- |
| 招行卡支出 ¥50 餐饮 | 餐饮 `+50`，招行 `-50` | 计入支出 |
| 工资收入 ¥10,000 | 招行 `+10000`，工资 `-10000` | 计入收入 |
| 招行还信用卡 ¥3,000 | 信用卡 `+3000`，招行 `-3000` | 不计入收支 |
| 买入基金 ¥10,000 | 基金 `+10000`，招行 `-10000` | 不计入收支 |

关键约定：

- 金额使用 `Long` 以「分」存储，避免浮点金额误差。
- 资产账户 `raw > 0` 表示持有资产；负债账户 `raw < 0` 表示欠款。
- 净资产计算公式为 `Σ 资产 raw + Σ 负债 raw`。
- 主键使用 `Long` 自增；当前没有多设备同步，因此不引入 UUID。
- 删除采用 `deletedAt` 软删除，为后续回收站能力保留空间。

## 数据与隐私

- 应用未声明网络权限，账目不会由 Tally 上传到服务器。
- Room 数据库位于应用私有目录，数据库名为 `tally.db`。
- 自动备份位于应用私有目录的 `backups/` 下，文件名格式为 `tally-YYYYMMDD-HHmmss.json`。
- 自动备份每天最多生成一次，仅保留最近 7 份。
- 手动备份可分享至文件传输助手、网盘或其他存储位置。

> [!CAUTION]
> 卸载应用会清除其私有目录中的数据库和自动备份。卸载、清除数据或更换设备前，请务必手动导出重要账本。

## 测试

运行全部本地单元测试：

```bash
./gradlew :app:testDebugUnitTest
```

当前测试覆盖：

- 金额格式化与小数解析
- 键盘加减算式求值
- 分录平衡
- 净资产与负债计算
- 转账不计入收支
- 软删除记录过滤
- 收支统计时间区间

## 已知限制

- 当前不提供数据库 schema 迁移脚本；涉及 schema 变更的开发或升级前，请先导出备份。直接重建数据库会清空数据。
- 明细页暂不支持编辑交易，只能删除后重新记录。
- 白条、花呗等账户的账单日和还款日需要在种子数据中手动补充。

## 路线图

Tally 当前专注于单设备、本地记账。以下能力暂不在项目范围内：

- 云同步与多设备支持
- 多币种与实时汇率
- 第三方行情 API
- 预算管理
- 支付宝、微信账单导入
- 自动记账

## 贡献指南

欢迎通过 Issue 反馈问题或提交 Pull Request 改进项目。

1. Fork 本仓库并创建功能分支。
2. 保持现有 Kotlin 代码风格与项目架构。
3. 为金额、分录和统计逻辑补充相应单元测试。
4. 运行 `./gradlew :app:testDebugUnitTest` 和 `./gradlew :app:assembleDebug`。
5. 提交清晰的变更说明；涉及 UI 或数据格式时，请同步更新相关文档。

## 许可证

本项目暂未指定开源许可证。
