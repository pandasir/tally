# Tasks

## 1. Domain Analytics & Unit Tests

- [x] 1.1 Create `app/src/main/java/com/tally/domain/Analytics.kt` defining stats enums (`StatsTab`, `StatsGranularity`, `TrendRange`, `AssetMetric`), result models (`PeriodStats`, `CategoryBreakdownItem`, `MonthlyBucket`, `NetWorthPoint`, `TrendSummary`), `periodBounds(...)`, `computePeriodStats(...)`, `computeMonthlyTrend(...)`, and `buildNetWorthSeries(...)` using `java.time` and the existing `netWorthOf` active-account rules (excluding soft-deleted transactions, transfers, and adjustments from income/expense summaries). Verify compilation with `./gradlew :app:compileDebugKotlin`.
- [x] 1.2 Add `app/src/test/java/com/tally/domain/AnalyticsTest.kt` covering: transfer/adjust/soft-deleted exclusion, month vs. year bounds and average-expense denominators (current/past/empty), 6-month vs. 12-month comparison buckets, expense/income category ranking and zero-total handling, posting-derived daily net worth reconstruction (pre-range opening balance, backdated imports, final point matching `netWorthOf`, archived account exclusion, deleted txn exclusion), negative net worth values, and zero-baseline `deltaRatio == null`. Verify with `./gradlew :app:testDebugUnitTest --tests "com.tally.domain.AnalyticsTest"`.

## 2. Reusable Canvas Chart Components & Entry Card

- [x] 2.1 Add `app/src/main/java/com/tally/ui/components/GroupedBarChart.kt` drawing income vs. expense rounded bars scaled to the shared max across buckets, subtle horizontal gridlines, selected-month highlight, concise month labels, and tap hit-testing to report the tapped bucket index. Match RikkaUI Zinc light/dark palettes via `LocalTallyDark` and `positiveColor()`. Verify compilation with `./gradlew :app:compileDebugKotlin`.
- [x] 2.2 Add `app/src/main/java/com/tally/ui/components/TrendLineChart.kt` drawing a daily line/area chart supporting positive/negative/flat/all-zero scaling, a dashed zero baseline when crossing zero, start/end date labels, and horizontal drag + tap scrubbing (`detectHorizontalDragGestures` / `detectTapGestures`) reporting the nearest date index and clearing when released. Verify compilation with `./gradlew :app:compileDebugKotlin`.
- [x] 2.3 Update `app/src/main/java/com/tally/ui/components/NetWorthCard.kt` to accept an optional `onClick: (() -> Unit)? = null` callback and display a subtle trend affordance only when clickable, keeping existing non-clickable usages visually unchanged. Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 3. Stats ViewModel, Screen & Navigation

- [x] 3.1 Create `app/src/main/java/com/tally/ui/stats/StatsViewModel.kt` managing selected tab, granularity, period (`YearMonth` / year), breakdown direction (`EXPENSE` / `INCOME`), trend range, asset metric, and scrubbed point index; run snapshot-to-state aggregation on `Dispatchers.Default` via `flowOn`. Verify with pure ViewModel/state helper unit tests in `app/src/test/java/com/tally/ui/stats/StatsViewModelTest.kt` (covering tab/granularity switches, tapping a bar in year mode switching to month mode, and range/metric updates) and `./gradlew :app:testDebugUnitTest --tests "com.tally.ui.stats.StatsViewModelTest"`.
- [x] 3.2 Create `app/src/main/java/com/tally/ui/stats/StatsScreen.kt` implementing the top app bar, `收支 | 资产` segmented switcher, Income & Expense tab (month/year selector, summary card, `GroupedBarChart`, `DonutChart` + ranked category list with percentage bars and empty states), and Assets tab (range switcher, metric switcher, live scrub header displaying exact date/assets/liabilities/net worth, `TrendLineChart`, and period delta/high/low summary card). Verify compilation with `./gradlew :app:compileDebugKotlin`.
- [x] 3.3 Register `Routes.STATS_ROUTE = "stats?tab={tab}"` and `StatsViewModel` factory wiring in `app/src/main/java/com/tally/ui/AppNav.kt` and `app/src/main/java/com/tally/di/AppContainer.kt` (leaving the symmetric 4-tab bottom bar untouched). Wire `HomeScreen.kt` (`BreakdownCard` → `FLOW`, `NetWorthCard` → `ASSETS`) and `AccountsScreen.kt` (`NetWorthCard` → `ASSETS`). Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 4. Integration Verification

- [x] 4.1 Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` and verify all existing and new unit tests pass and the debug APK builds cleanly without warnings from new files.

## Workflow follow-up

- Archive the change with `/openspec-archive-change` after implementation and review are complete.
