# Proposal

## Why

A core code review of Tally's double-entry ledger uncovered critical correctness and data-safety defects: liability accounts (credit cards, Huabei, Baitiao) cannot be selected when recording expenses or repayments; backup restoration clears the database outside a transaction and without validation, risking total data loss; deleting an account with transactions hard-deletes shared transfers and corrupts counterparty balances; and editing account types or negative balances causes silent accounting errors. Fixing these now establishes reliable accounting invariants before adding further features.

## What Changes

- **Transaction recording**:
  - Allow active liability (`CREDIT`) accounts in expense payment sources, income destinations, and both sides of transfers (enabling credit card spending and repayments).
  - Read live `LedgerSnapshot` state instead of `loadAll()` when switching transaction kinds, preventing soft-deleted transactions from polluting defaults and eliminating async tab-switch race conditions.
  - Guard `RecordViewModel.save()` against duplicate submissions.
- **Account management**:
  - **BREAKING (UI behavior)**: Replace destructive deletion of accounts that have recorded transactions with archiving (`archived = true`), keeping historical postings and counterparty balances intact; allow physical deletion only when an account has zero transactions (excluding or checking all postings safely).
  - Prevent switching an existing account across the asset/liability boundary (`isAsset` ↔ `isLiability`) while still allowing edits within asset subtypes.
  - Support negative displayed balances (e.g., credit card overpayment or overdraft) cleanly in `AccountEditViewModel` and `Money.kt` round-trip parsing/formatting, and guard `save()` against duplicate submissions.
- **Backup & restore**:
  - Make `LedgerRepository.replaceAll()` atomic inside a single Room transaction so a failed import never leaves the database empty.
  - Validate imported backup payloads before mutating the database (schema version, non-empty accounts, valid enum values, foreign-key references, and zero-sum postings per transaction), include `net_worth_snapshots` in backups, and ensure the `EQUITY` system account exists after restore.
- **Core domain, concurrency, and performance**:
  - Harden `Money.kt` (`parseDecimalToMinor` overflow checks and optional leading minus sign, `plainMinor(Long.MIN_VALUE)` safety).
  - Replace shared `SimpleDateFormat` instances in `TxnFormat.kt`, `BackupManager.kt`, and `SettingsViewModel.kt` with thread-safe `java.time.format.DateTimeFormatter` (`minSdk = 26`).
  - Index postings by `txnId` lazily in `LedgerSnapshot` to reduce `postingsOf()` from O(N × M) to O(1) lookup, and refresh today's net worth snapshot after ledger mutations rather than only on cold start.

## Capabilities

### New Capabilities
- `transaction-recording`: Double-entry transaction recording across asset and liability accounts, last-used defaults, amount expression parsing, and save idempotency.
- `account-management`: Account creation, editing, type-boundary protection, balance adjustment, archiving, and safe deletion rules.
- `backup-restore`: Full ledger JSON export and atomic, validated restoration including net worth snapshots.

### Modified Capabilities
<!-- None: this project has no existing specs yet. -->

## Impact

- **Domain & Data**: `Money.kt`, `Daos.kt`, `LedgerRepository.kt`, `BackupDtos.kt`, `BackupManager.kt`, `AppContainer.kt`
- **UI & ViewModels**: `RecordViewModel.kt`, `AccountEditViewModel.kt`, `AccountEditScreen.kt`, `SettingsViewModel.kt`, `TxnFormat.kt`
- **Tests**: Expanded unit tests in `app/src/test/java/com/tally/domain/LedgerTest.kt` (and new unit tests for backup validation / recording logic)
- **Compatibility**: Backup JSON remains backward-compatible with `version = 1` files that omit `snapshots` (defaulting to an empty list).
