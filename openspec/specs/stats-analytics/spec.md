# stats-analytics Specification

## Purpose

Provides offline income and expense statistics, category breakdowns, multi-month comparison charts, and posting-derived daily net worth trends directly from Tally's local double-entry ledger.

## Requirements

### Requirement: Statistics screen opens from Home and Accounts without altering the bottom bar
The system SHALL expose a secondary statistics destination with an income/expense tab and a net worth trend tab while preserving the four-tab symmetric bottom navigation bar with the centered add button.

#### Scenario: Opening income and expense statistics from Home
- **WHEN** a user taps the expense breakdown card (or its statistics link) on the Home screen
- **THEN** the system navigates to the statistics screen with the income/expense tab selected

#### Scenario: Opening net worth trend from Home or Accounts
- **WHEN** a user taps the net worth card on either the Home screen or the Accounts screen
- **THEN** the system navigates to the statistics screen with the net worth trend tab selected

### Requirement: Periodic income and expense summaries exclude non-operating ledger entries
The system SHALL compute period income, expense, net balance (income minus expense), and average expense for any selected calendar month or year using only non-deleted transactions classified as income or expense, excluding internal transfers and balance adjustments.

#### Scenario: Month summary with transfers, adjustments, and deleted entries
- **WHEN** a selected month contains expense entries, income entries, a credit card repayment transfer, a balance adjustment, and a soft-deleted expense
- **THEN** only active income and expense entries contribute to the period income, expense, net balance, and daily average expense

#### Scenario: Switching between month and year granularity
- **WHEN** a user toggles between month mode and year mode or steps to a previous or next period
- **THEN** the summary figures update to reflect the selected calendar month or full calendar year, using daily average expense for months and monthly average expense for years

#### Scenario: Empty period displays zeroed summary safely
- **WHEN** a selected month or year has no active income or expense transactions
- **THEN** income, expense, net balance, and average expense display as zero without errors

### Requirement: Multi-month comparison chart allows interactive month selection
The system SHALL display a grouped bar chart comparing monthly income and expense totals for the six months ending at the selected month in month mode, and for all twelve months of the selected year in year mode.

#### Scenario: Inspecting a six-month comparison in month mode
- **WHEN** the user views the income/expense tab in month mode for a selected month
- **THEN** the chart renders six consecutive monthly buckets ending at that month, with income and expense bars scaled to the shared maximum across those buckets

#### Scenario: Selecting a month by tapping its bar group
- **WHEN** the user taps a monthly bar group inside the comparison chart
- **THEN** the active period switches to that tapped month (entering month mode if currently in year mode) and refreshes the summary and category breakdown

### Requirement: Category breakdown ranks active income and expense categories
The system SHALL display a donut chart and ranked category list for the selected period, allowing the user to switch between expense categories and income categories.

#### Scenario: Switching breakdown between expense and income
- **WHEN** the user switches the category breakdown toggle from expense to income
- **THEN** the donut chart and ranked list update to show income categories ordered from highest to lowest amount with percentage shares summing consistently against total period income

#### Scenario: Period with no entries for the selected direction
- **WHEN** the selected period has zero total spending (or zero total income when income is selected)
- **THEN** the breakdown shows an empty-state placeholder instead of dividing by zero or displaying stale categories

### Requirement: Daily net worth trend is reconstructed from double-entry postings
The system SHALL compute daily net worth, total assets, and total liabilities time series directly from active double-entry postings ordered chronologically through the current date, matching the active-account net worth rule used on the Home screen.

#### Scenario: Importing historical bills populates past trend dates immediately
- **WHEN** a user imports historical transactions covering past months (even without prior daily snapshots) and opens the net worth trend tab
- **THEN** every day across the selected range displays the cumulative assets, liabilities, and net worth implied by postings up to the end of that day

#### Scenario: Trend endpoint matches current Home net worth
- **WHEN** the net worth trend finishes computing for any range
- **THEN** the final point (today) equals the current net worth, total assets, and total liabilities shown on the Home and Accounts screens

#### Scenario: Deleting or undoing transactions updates historical trend points
- **WHEN** a user soft-deletes a past transaction or undoes an imported bill batch and reopens the trend tab
- **THEN** the affected dates and subsequent points recalculate to exclude the removed postings

### Requirement: Net worth trend supports range selection, metric switching, and point inspection
The system SHALL allow users to view the net worth trend across `30D`, `6M`, `1Y`, and `ALL` ranges, switch the plotted metric among net worth, total assets, and total liabilities, and inspect exact values for any date by touching or dragging on the chart.

#### Scenario: Switching range and metric
- **WHEN** the user changes the time range or switches the plotted metric to total assets or total liabilities
- **THEN** the chart, start-to-end change amount, percentage change (when well-defined), and high/low bounds update to match the selected range and metric

#### Scenario: Handling zero baseline or negative net worth
- **WHEN** a range starts at zero value or contains negative net worth values
- **THEN** the chart plots negative values accurately with clear scaling and omits division-by-zero percentage figures

#### Scenario: Scrubbing along the trend chart
- **WHEN** the user touches or drags across the trend line chart
- **THEN** the view highlights the nearest date point and displays that date's exact net worth, total assets, and total liabilities until the gesture ends or selection is cleared

### Requirement: Statistics category rows drill down into filtered transaction detail
The system SHALL allow users to tap a category row in the statistics category breakdown list to navigate directly to the Detail ledger filtered to that period, direction (`EXPENSE` or `INCOME`), and category.

#### Scenario: Tapping an expense category in month mode
- **WHEN** the user views the Statistics income/expense tab for December 2026 in month mode and taps the `餐饮` expense row
- **THEN** the system navigates to Detail pre-filtered to December 2026, kind `EXPENSE`, and category `餐饮`

#### Scenario: Tapping an income category in year mode
- **WHEN** the user views the Statistics income/expense tab for 2026 in year mode with `INCOME` selected and taps the `工资` row
- **THEN** the system navigates to Detail pre-filtered to full year 2026, kind `INCOME`, and category `工资`
