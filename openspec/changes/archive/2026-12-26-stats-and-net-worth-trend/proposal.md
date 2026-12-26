# Proposal

## Why

Tally currently shows only current-month expenses and a single expense-category donut on the home screen, and although it writes a daily net worth snapshot, users have no way to view historical income/expense comparisons, category breakdowns across past months or years, or net worth trends over time. Adding an offline statistics and net worth trend screen gives users meaningful financial insight directly from their existing double-entry ledger, including immediately after importing historical Alipay or WeChat bills.

## What Changes

- Add a new `StatsScreen` secondary route (`stats?tab={tab}`) while keeping the bottom glass navigation bar's symmetric `2 + (+) + 2` layout intact.
- Add navigation entry points from `HomeScreen` (tapping the expense breakdown card opens the income/expense tab; tapping the net worth card opens the net worth trend tab) and `AccountsScreen` (tapping the net worth card opens the net worth trend tab).
- Implement an **Income & Expense** statistics tab with:
  - Month and year granularity toggles plus previous/next period navigation.
  - Period summary showing total income, total expense, net balance (surplus/deficit), and daily average expense (for month mode) or monthly average expense (for year mode), excluding internal transfers, balance adjustments, and soft-deleted transactions.
  - Pure Compose `Canvas` grouped bar chart showing multi-month income vs. expense comparisons (6 months ending at the selected month in month mode; months 1–12 in year mode), with bar taps selecting the corresponding month.
  - Category breakdown reusing `DonutChart` with an `EXPENSE` / `INCOME` toggle and full ranked category list with percentage bars.
- Implement an **Assets (Net Worth Trend)** tab with:
  - Range selector: `30D`, `6M`, `1Y`, and `ALL`.
  - Daily net worth, total assets, and total liabilities time series reconstructed directly from double-entry postings (excluding soft-deleted transactions and following the existing `netWorthOf` active-account policy) so historical imports, backdated entries, and days when the app was not opened render accurately with no gaps.
  - Pure Compose `Canvas` line/area chart with metric switcher (`Net Worth`, `Assets`, `Liabilities`) and touch/drag scrubbing to inspect exact values for any date in the selected range, plus start-to-end change summary and high/low bounds.
- Add pure domain functions for periodic summaries, category rankings, multi-month trend buckets, and daily net worth reconstruction with comprehensive JUnit unit tests.
- Keep the database schema and backup format unchanged. Category drill-down into `DetailScreen` is intentionally out of scope for this change.

## Capabilities

### New Capabilities
- `stats-analytics`: Offline income/expense periodic statistics, category breakdowns, multi-month bar comparisons, and posting-derived daily net worth trend visualization with interactive inspection and navigation entry points.

### Modified Capabilities
<!-- No existing spec-level requirements are changing. -->

## Impact

- **Domain (`app/src/main/java/com/tally/domain/`)**: Add new pure analytics functions and result models (e.g., `Analytics.kt`) reusing `netWorthOf` / `AccountType` conventions; add JUnit tests in `app/src/test/java/com/tally/domain/`.
- **UI Components (`app/src/main/java/com/tally/ui/components/`)**: Add pure Compose `Canvas` bar chart and interactive line chart components styled with RikkaUI Zinc light/dark palettes; make `NetWorthCard` accept an optional `onClick` callback.
- **Stats Feature (`app/src/main/java/com/tally/ui/stats/`)**: New `StatsViewModel` (with testable pure state builders) and `StatsScreen`.
- **Navigation & Existing Screens (`AppNav.kt`, `AppContainer.kt`, `HomeScreen.kt`, `AccountsScreen.kt`)**: Register `stats?tab={tab}` route, expose `StatsViewModel` in `AppContainer`, and wire card click entry points on Home and Accounts screens.
- **Dependencies & Storage**: No new external libraries, no Room schema changes, and no backup DTO changes.
