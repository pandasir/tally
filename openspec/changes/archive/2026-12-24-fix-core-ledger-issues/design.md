# Design

## Context

See `proposal.md` for motivation. Tally is a single-device, offline-only Android app (`minSdk = 26`, Kotlin + Jetpack Compose + Room + Kotlinx Serialization) built around a double-entry ledger (`accounts`, `transactions`, `postings`, `net_worth_snapshots`). All reactive UI screens observe a single `LedgerRepository.snapshot` `Flow<LedgerSnapshot>` that combines all four Room tables in memory.

Because `minSdk = 26`, `java.time` (`Instant`, `LocalDate`, `ZoneId`, `DateTimeFormatter`) is natively available without desugaring.

## Goals / Non-Goals

**Goals:**
- Enforce double-entry accounting invariants across UI, ViewModel, Repository, and Backup layers.
- Ensure backup restoration is all-or-nothing and rejects malformed/corrupted payloads before touching the database.
- Eliminate concurrency hazards (`SimpleDateFormat`, async tab-switch race, duplicate save taps) and O(N × M) posting lookups.
- Keep backup JSON schema backward-compatible with existing `version = 1` files.

**Non-Goals:**
- Adding an "Archived Accounts" management/unarchive screen (can be a follow-up change; archived accounts remain in the database and historical transaction details still resolve their names).
- Changing the Room database schema version or adding new tables/columns.
- Adding transaction note UI or multi-currency FX conversion.

## Decisions

### 1. Fund accounts (`isAsset || isLiability`) in recording and synchronous `setKind`
- **Decision**: Introduce a helper property `AccountType.isFundAccount` (`isAsset || isLiability`) and use it in `RecordUiState.fromOptions`, `RecordUiState.toOptions`, `RecordViewModel.defaultsFor`, and `RecordViewModel.matchesKind`. Cache the latest `LedgerSnapshot` observed from `repository.snapshot` inside `RecordViewModel` so `setKind()` computes defaults synchronously from live (already non-deleted) data without calling `repository.loadAll()`.
- **Rationale**: Eliminates both the soft-deleted pollution bug (`txnDao.all()` includes soft-deleted rows) and the async race condition when tapping tabs rapidly, while enabling credit card expenses and repayments.
- **Alternative considered**: Filtering `deletedAt == null` inside `setKind()` with a cancellable `Job`. Rejected because `RecordViewModel` already collects `repository.snapshot`, making an extra full-database query unnecessary.

### 2. Archive accounts with history; restrict cross-boundary type changes
- **Decision**:
  - In `AccountEditViewModel` / `AccountEditScreen`: when `hasRecords == true` (checked against all postings referencing the account so soft-deleted transactions don't hit foreign-key violations), present and execute **归档账户** (`repository.archiveAccount(id, true)`) instead of physical deletion. Only accounts with zero postings allow physical deletion (`accountDao.deleteById(id)`).
  - In `AccountEditScreen` / `AccountEditViewModel`: for existing accounts (`!isNew`), restrict selectable types to the same polarity group (asset accounts can switch among `CASH`/`BANK`/`INVEST`/`RECEIVABLE`; `CREDIT` accounts cannot switch to an asset type). Enforce this check in `AccountEditViewModel.save()` as well.
  - Allow negative displayed balances in `AccountEditViewModel.save()` (removing `if (balance < 0) return fail(...)`), while keeping credit limit non-negative.
- **Rationale**: Preserves double-entry integrity—deleting an account involved in a transfer can never silently alter the counterparty account's balance, and flipping polarity can never invert historical postings.
- **Alternative considered**: Allowing force-delete with a warning. Rejected because corrupting other accounts' balances violates core ledger trustworthiness.

### 3. Atomic, pre-validated backup restore with snapshot support
- **Decision**:
  - Add `val snapshots: List<NetWorthSnapshotDto> = emptyList()` to `BackupFile` (keeping `version = 1` and defaulting to empty list so older backups deserialize cleanly).
  - Add a pure validation step `BackupValidator` (or method on `BackupManager`) that runs **before** any DB write and verifies:
    1. `backup.version == 1`
    2. `backup.accounts.isNotEmpty()` and unique account IDs
    3. Strict `AccountType.valueOf` and `TxnKind.valueOf` (no silent fallback)
    4. Unique transaction IDs; every posting's `txnId` and `accountId` exist in the backup
    5. Every transaction's postings sum to `0L` (using overflow-safe summation) and each transaction has at least 2 postings
  - Replace `db.clearAllTables()` + `db.withTransaction` in `LedgerRepository.replaceAll()` with explicit DAO deletes (`deleteAll()` on postings, transactions, snapshots, accounts in FK-safe order) **inside** a single `db.withTransaction { ... }` block, followed by inserting accounts, transactions, postings, snapshots, and calling `ensureEquityAccount()`.
- **Rationale**: Room's `clearAllTables()` runs outside `withTransaction` (and resets sqlite_sequence / executes its own transaction), whereas `DELETE FROM` inside `db.withTransaction` guarantees full SQLite rollback if any insert fails.
- **Alternative considered**: Staging to a separate SQLite file and swapping files. Overkill for a local single-user DB when a single SQLite transaction already provides full ACID atomicity.

### 4. Overflow-safe `Money.kt` with signed round-trip
- **Decision**:
  - Update `parseDecimalToMinor(raw: String, allowNegative: Boolean = false)` (or accept optional leading `-` directly in `parseDecimalToMinor` and guard `amount > 0` where positive-only is needed—note `evaluateExpression` splits on `-` before calling `parseDecimalToMinor`, so supporting optional leading `-` in `parseDecimalToMinor` is safe and makes `plainMinor` ↔ `parseDecimalToMinor` symmetric).
  - Use `Math.multiplyExact(intValue, 100L)` and `Math.addExact(...)` (catching `ArithmeticException` → `null`) so oversized strings return `null` instead of overflowing.
  - Handle `Long.MIN_VALUE` safely in `plainMinor` (matching `formatMinor`) or format using unsigned/safe division.
- **Rationale**: Prevents silent integer wrap-around on user input and fixes the round-trip mismatch when editing an account with a negative displayed balance.

### 5. Thread-safe formatting, O(1) posting lookup, save locks, and snapshot refresh
- **Decision**:
  - Replace all shared `SimpleDateFormat` instances in `TxnFormat.kt`, `BackupManager.kt`, and `SettingsViewModel.kt` with immutable `java.time.format.DateTimeFormatter` + `Instant.ofEpochMilli(...).atZone(ZoneId.systemDefault())`.
  - Add `private val postingsByTxn: Map<Long, List<PostingEntity>> by lazy { postings.groupBy { it.txnId } }` to `LedgerSnapshot` and implement `postingsOf(txnId)` as `postingsByTxn[txnId].orEmpty()`.
  - Add `saving: Boolean = false` to `RecordUiState` and `AccountEditUiState`, disabling the save button and ignoring re-entrant `save()` calls while in flight (resetting `saving = false` on failure).
  - Trigger a lightweight today-snapshot upsert inside `LedgerRepository` after ledger-mutating operations (`record`, `softDelete`, `restore`, `adjustBalance`, `archiveAccount`, `replaceAll`) so `net_worth_snapshots` stays current even when the user never restarts the app.
- **Rationale**: All are small, self-contained improvements with zero external dependency cost and high reliability/performance payoff.

## Risks / Trade-offs

- **[Risk] Existing backups with unknown enum values or malformed postings will now be rejected** → **Mitigation**: Return a clear, user-readable error message explaining why the backup was rejected, and keep the user's current database untouched.
- **[Risk] Users who previously expected "Delete Account" to wipe an account with history will now see "归档账户"** → **Mitigation**: Update the button label and confirmation dialog copy in `AccountEditScreen` to clearly explain that archiving hides the account while preserving historical records and other accounts' balances.
- **[Risk] Refreshing today's net worth snapshot on every mutation adds one lightweight SQLite upsert** → **Mitigation**: Computing balances in SQLite (`PostingDao`) or from current accounts/postings inside the repository is negligible for a single-user ledger and keeps daily snapshots accurate.
