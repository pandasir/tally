# Design

## Context

See `proposal.md` for motivation and scope. Relevant current-state constraints:
- The project uses Jetpack Compose + Material 3 + RikkaUI Zinc light/dark palettes (`LocalTallyDark`, `positiveColor()`, `negativeColor()`, `tallyChartPalette()`) with zero third-party charting libraries (`DonutChart.kt` is hand-drawn with Compose `Canvas`).
- `LedgerRepository.snapshot` already streams active (`deletedAt IS NULL`) `transactions` and `postings`, plus all `accounts`.
- `domain/Money.kt` holds pure Long-minor-unit ledger helpers (`netWorthOf`, `summarize`, `balancesOf`, `formatMinor`) with no Android UI dependency, making unit testing fast and isolated.
- `AppContainer.kt` wires ViewModels manually via `ViewModelProvider.Factory`.
- `AppNav.kt` uses a symmetric `2 + (+) + 2` glass bottom bar (`HOME`, `DETAIL`, `+`, `ACCOUNTS`, `SETTINGS`), and only shows the bottom bar when `currentRoute` is one of those four tabs.
- `net_worth_snapshots` is only updated for `LocalDate.now()` by `refreshTodaySnapshot()` and must remain untouched to keep Room schema and backup compatibility intact.

## Goals / Non-Goals

**Goals:**
- Provide accurate, gap-free historical net worth, asset, and liability curves immediately after bill imports, backdated entries, edits, or batch undos.
- Keep all aggregation and time-series math in pure Kotlin functions under `domain/` with comprehensive JUnit tests.
- Match Tally's minimalist Zinc visual aesthetic and dark-mode adaptation using pure Compose `Canvas` charts with lightweight touch interaction.
- Keep the bottom navigation bar untouched and avoid schema or dependency changes.

**Non-Goals:**
- No Room schema migration, no changes to `net_worth_snapshots`, and no changes to JSON backup DTOs.
- No third-party charting library dependencies.
- No category drill-down navigation into `DetailScreen` (no changes to `DetailScreen` / `DetailViewModel`).
- No account-level ledger view or changes to the existing `netWorthOf` rule for archived accounts.

## Decisions

### 1. Reconstruct daily net worth from double-entry postings instead of reading `net_worth_snapshots`
- **Choice**: Add a pure `buildNetWorthSeries(...)` function in `domain/Analytics.kt` that filters active (`deletedAt == null`) transactions, maps each transaction's `occurredAt` to a `LocalDate` in the provided `ZoneId` (default `ZoneId.systemDefault()`), sorts postings chronologically (or aggregates daily deltas per account type), and walks day-by-day through `today` accumulating active asset and liability totals.
- **Why**: Every `posting` carries its signed `amountMinor` and parent `occurredAt`. Aggregating daily deltas (`assetDelta`, `liabilityDelta`) for active non-archived fund accounts matches `netWorthOf(accounts, balances)` identically in `O(T + P + D)` time, works immediately for newly imported historical bills and backdated records, and guarantees the final point equals the Home/Accounts net worth.
- **Alternatives considered**:
  - Reading `net_worth_snapshots`: leaves gaps for days the app was not opened and shows only 1 point after importing a full year of bills.
  - Backfilling `net_worth_snapshots` in SQLite: adds redundant derived state that would constantly need invalidation on delete/undo/restore.
- **Exact accounting rule**: Only accounts where `!account.archived` and `account.type.isAsset` or `account.type.isLiability` contribute to daily deltas (matching `netWorthOf` in `domain/Money.kt`). Asset deltas add `posting.amountMinor` directly; liability deltas add `-posting.amountMinor`. Pre-range postings (before `rangeStart`) are folded into the starting cumulative balance so the curve starts at the true opening net worth rather than `0`.

### 2. Secondary route with initial tab query parameter (`stats?tab={tab}`)
- **Choice**: Add `Routes.STATS_ROUTE = "stats?tab={tab}"` and helper `Routes.stats(tab: StatsTab = StatsTab.FLOW)` in `AppNav.kt`. Because `tabs` only lists the four root tabs, the glass bottom bar hides automatically on `StatsScreen`.
- **Entry points**:
  - `HomeScreen`: make `BreakdownCard` clickable (plus subtle `统计 →` hint label) to navigate to `Routes.stats(StatsTab.FLOW)`; pass `onClick` to `NetWorthCard` to navigate to `Routes.stats(StatsTab.ASSETS)`.
  - `AccountsScreen`: pass `onClick` to `NetWorthCard` to navigate to `Routes.stats(StatsTab.ASSETS)`.
- **Alternatives considered**: Replacing a bottom tab (`SETTINGS`) with `STATS` was rejected to preserve existing navigation habits and keep the bottom bar change-free.

### 3. Pure Compose `Canvas` charts with clean interaction models
- **Choice**: Build two reusable components in `app/src/main/java/com/tally/ui/components/`:
  - `GroupedBarChart`: renders side-by-side income (`positiveColor()`) and expense (`colors.primary`) rounded bars scaled to the shared max across buckets, subtle horizontal gridlines, selected-bucket highlight, concise axis labels (`12月` / `1月`…), and tap hit-testing by horizontal slot to select a month.
  - `TrendLineChart`: renders a smooth/crisp polyline with subtle vertical gradient fill, dashed zero baseline when values span negative and positive, dynamic Y-axis padding (safe for flat lines and all-zero series), and `pointerInput` tap/drag scrubbing returning the nearest date index via callback so the parent header displays that day's exact values.
- **Why**: Keeps APK size small, stays 100% consistent with `DonutChart.kt` and `RikkaTheme` dark/light mode, and gives full control over typography and `tnum` alignment.

### 4. Pure state builders & off-main-thread calculation for large ledgers
- **Choice**: Place all analytics data structures and pure builders in `domain/Analytics.kt` (accepting explicit `ZoneId` and `LocalDate` parameters for deterministic JUnit testing):
  - `StatsGranularity` (`MONTH`, `YEAR`), `StatsTab` (`FLOW`, `ASSETS`), `TrendRange` (`DAYS_30`, `MONTHS_6`, `YEAR_1`, `ALL`), `AssetMetric` (`NET_WORTH`, `ASSETS`, `LIABILITIES`).
  - `PeriodBounds` / `periodBounds(year, month, granularity, zoneId)`.
  - `computePeriodStats(...)` → `PeriodSummary` (`income`, `expense`, `balance`, `avgExpense`) + ranked `CategoryBreakdownItem` lists for both `EXPENSE` and `INCOME`.
    - Average denominator: for the current calendar month use `today.dayOfMonth.coerceAtLeast(1)`; for past months use `YearMonth.lengthOfMonth()`; for future months use `YearMonth.lengthOfMonth()` (yields `0` when empty). For years: use `today.monthValue` for the current year, else `12`.
  - `computeMonthlyTrend(...)` → 6 consecutive months ending at the selected month (in `MONTH` mode) or months 1..12 of the selected year (in `YEAR` mode).
  - `buildNetWorthSeries(...)` → dense daily `NetWorthPoint(date, assets, liabilities)` list plus `TrendSummary(start, end, delta, deltaRatioOrNull, min, max)`.
    - For `ALL` range, start at the earliest active transaction date (or `today` if no transactions exist); clamp `end = today`.
    - `deltaRatio`: `(end - start) / abs(start)` only when `start != 0L`; otherwise `null` (rendered as `--` to avoid misleading `∞%` or division by zero).
- **Performance**: Run the `combine(repository.snapshot, uiSelection)` mapping on `Dispatchers.Default` via `.flowOn(Dispatchers.Default)` in `StatsViewModel` so even a ledger with thousands of imported transactions never drops frames during scrubbing or switching.

### 5. `StatsScreen` layout & navigation hygiene
- Reuse `KindSegmented`-style segmented controls for `收支 | 资产`, `按月 | 按年`, `支出 | 收入`, `近30天 | 近6月 | 近1年 | 全部`, and `净资产 | 总资产 | 总负债`.
- Match `HomeScreen` / `AccountEditScreen` spacing (`20.dp` horizontal padding, `TallyCard`, `TallyDivider`, `tabular numerals`).
- Display an explicit hint/subtle chevron on `NetWorthCard` only when `onClick != null`, keeping it clean if ever reused without navigation.
- On `BreakdownCard` in `HomeScreen`, keep existing layout intact and add a small `统计 →` affordance next to or replacing the right-side text cleanly (preserve `日均 ¥xx` while making the whole card clickable with a subtle trailing cue).

### 6. Guarding against `Calendar` / timezone flakiness
- Use `java.time` (`LocalDate`, `YearMonth`, `ZoneId`) exclusively in `Analytics.kt` rather than `java.util.Calendar`. Android `minSdk` is 26, so `java.time` is natively available with zero desugaring.

## Risks / Trade-offs

- **Archived accounts with non-zero balances** → Because `netWorthOf` skips `account.archived`, archiving a funded account shifts historical net worth as well as current net worth. Keeping both paths on the exact same rule avoids confusing discrepancies between Home and Stats; if the archiving accounting rule changes later, both update together.
- **Very long `ALL` range (e.g., 5+ years = 1,800+ daily points)** → Drawing 1,800 `Path` segments on a phone canvas is still fast, though we can downsample the visual path if `points.size > 240` while keeping the underlying daily array intact for accurate min/max/scrubbing (actually, let's keep exact points up to ~400 and stride-sample with endpoints preserved only if needed; keep it simple and verify).
- **Scrubbing inside `LazyColumn` vertical scroll** → Use horizontal drag gesture (`detectHorizontalDragGestures` + `detectTapGestures`) inside `TrendLineChart` so vertical page scrolling remains responsive while horizontal dragging smoothly scrubs dates.
- **Percentage change from negative/zero baseline** → Using `delta / abs(start)` when `start != 0L` avoids sign confusion (e.g., improving from `-100` to `-50` is `+50%`), and returning `null` when `start == 0L` prevents division by zero.

## Open Questions

None — all scope, data-source, navigation, and interaction decisions are resolved.
