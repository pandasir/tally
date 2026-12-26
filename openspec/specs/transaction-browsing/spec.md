# transaction-browsing Specification

## Purpose

Allows users to browse, search, filter, inspect, and summarize recorded ledger transactions across time periods, transaction types, accounts, categories, payees, and notes, including deep-linked filter presets from statistics.

## Requirements

### Requirement: Transaction rows surface payee and note metadata and open details on tap
The system SHALL display available payee or note context on transaction rows in both the Detail ledger and Home recent list, and tapping a row SHALL open that transaction's detail and edit view.

#### Scenario: Viewing an imported or annotated transaction row
- **WHEN** a transaction has a payee or note value
- **THEN** the list row displays a concise secondary summary including that metadata alongside the account subtitle

#### Scenario: Opening a transaction from Home or Detail
- **WHEN** a user taps a transaction row on the Home screen or Detail screen
- **THEN** the system opens the transaction detail/edit screen for that transaction ID

### Requirement: Detail search matches titles, accounts, payees, and notes
The system SHALL match keyword search queries case-insensitively against a transaction's category/title, account names, payee, and note fields.

#### Scenario: Searching by merchant or note keyword
- **WHEN** a user types a keyword that appears only in a transaction's payee or note
- **THEN** the matching transaction appears in the filtered list while non-matching transactions are excluded

### Requirement: Detail supports period navigation and multi-dimensional filtering
The system SHALL allow users to filter the Detail ledger by period (single calendar month, full calendar year, or all time), transaction kind, fund account, and category, and SHALL offer a quick action to clear active filters.

#### Scenario: Stepping between months or switching to all time
- **WHEN** a user steps to a previous or next month or toggles the period selector to all time
- **THEN** the list updates immediately to show only transactions falling inside that period

#### Scenario: Combining account, kind, and category filters
- **WHEN** a user selects a specific transaction kind, fund account, or category filter
- **THEN** only non-deleted transactions matching all active filters are displayed

#### Scenario: Clearing active filters
- **WHEN** a user clears active filters
- **THEN** kind, account, and category constraints are reset and the default period list is restored

### Requirement: Detail displays operating income and expense subtotals for the filtered result
The system SHALL compute and display income and expense subtotals for the currently visible transactions using only active expense and income entries, excluding internal transfers and balance adjustments.

#### Scenario: Filtered view contains transfers and balance adjustments
- **WHEN** the active Detail view includes expense entries, income entries, a transfer, and a balance adjustment
- **THEN** the displayed income and expense subtotals sum only the visible income and expense transactions

### Requirement: Detail accepts filter presets from other screens
The system SHALL apply incoming filter presets (period, transaction kind, and category) when navigating to Detail from another screen such as Statistics.

#### Scenario: Drilling down from Statistics into Detail
- **WHEN** the user opens Detail via a category drill-down preset carrying a month or year, direction, and category
- **THEN** Detail switches to that period and activates the matching kind and category filters
