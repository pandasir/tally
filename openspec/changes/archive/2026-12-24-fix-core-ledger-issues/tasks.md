# Tasks

## 1. Domain Money Utilities & Thread-Safe Date Formatting

- [x] 1.1 Harden `parseDecimalToMinor` (support optional leading minus sign and reject 64-bit overflow via exact arithmetic) and guard `plainMinor` against `Long.MIN_VALUE` in `app/src/main/java/com/tally/domain/Money.kt`, and add unit tests in `app/src/test/java/com/tally/domain/LedgerTest.kt` covering negative round-trip, overflow inputs, and `Long.MIN_VALUE`; verify with `./gradlew testDebugUnitTest`.
- [x] 1.2 Add `AccountType.isFundAccount` (`isAsset || isLiability`) in `app/src/main/java/com/tally/data/db/Entities.kt` and replace shared `SimpleDateFormat` instances in `app/src/main/java/com/tally/ui/components/TxnFormat.kt`, `app/src/main/java/com/tally/data/backup/BackupManager.kt`, and `app/src/main/java/com/tally/ui/settings/SettingsViewModel.kt` with `java.time.format.DateTimeFormatter`; verify with `./gradlew testDebugUnitTest`.

## 2. Repository Performance, Snapshots & Atomic Backup Restoration

- [x] 2.1 Add lazy `postingsByTxn` map in `LedgerSnapshot` (`app/src/main/java/com/tally/data/repo/LedgerRepository.kt`) so `postingsOf(txnId)` is O(1) lookup, add `deleteAll()` / `all()` / `insertAll()` DAO methods in `app/src/main/java/com/tally/data/db/Daos.kt`, and refresh today's net worth snapshot after ledger mutations (`record`, `softDelete`, `restore`, `adjustBalance`, `archiveAccount`, `replaceAll`) in `LedgerRepository` and `AppContainer.kt`; verify with `./gradlew testDebugUnitTest`.
- [x] 2.2 Make `LedgerRepository.replaceAll` atomic inside a single `db.withTransaction` (using FK-safe `DELETE FROM` instead of `db.clearAllTables()`, inserting accounts/transactions/postings/snapshots, and calling `ensureEquityAccount()`) and add `NetWorthSnapshotDto` (`snapshots` defaulting to empty list) to `app/src/main/java/com/tally/data/backup/BackupDtos.kt`; verify compilation with `./gradlew compileDebugKotlin`.
- [x] 2.3 Add pre-import payload validation in `app/src/main/java/com/tally/data/backup/BackupManager.kt` (check schema version, non-empty accounts, unique IDs, strict `AccountType`/`TxnKind` parsing, foreign-key existence, >=2 postings per transaction, and zero-sum postings) and add unit tests covering valid backups, v1 backups without snapshots, empty JSON, unknown enums, broken references, and unbalanced postings; verify with `./gradlew testDebugUnitTest`.

## 3. Transaction Recording Fixes

- [x] 3.1 Update `RecordUiState` and `RecordViewModel` (`app/src/main/java/com/tally/ui/record/RecordViewModel.kt`) to include active liability accounts via `isFundAccount` in `fromOptions`, `toOptions`, `defaultsFor`, and `matchesKind`, cache the latest live `LedgerSnapshot` so `setKind()` runs synchronously without `loadAll()` (avoiding soft-deleted defaults and async races), and add a `saving` guard in `save()` (wired to the save button in `RecordScreen.kt`); verify with `./gradlew compileDebugKotlin` and unit tests for fund account options and defaults.

## 4. Account Management Fixes

- [x] 4.1 Update `AccountEditViewModel` and `AccountEditScreen` (`app/src/main/java/com/tally/ui/accounts/AccountEditViewModel.kt`, `app/src/main/java/com/tally/ui/accounts/AccountEditScreen.kt`) to: (a) archive accounts that have recorded postings and only physically delete accounts with zero postings (updating button and dialog copy accordingly), (b) restrict existing accounts from changing type across the `isAsset` ↔ `isLiability` boundary (in both UI options and `save()`), (c) accept signed displayed balances (while keeping credit limit non-negative), and (d) add a `saving` guard against duplicate saves; verify with `./gradlew compileDebugKotlin`.

## 5. Full Build & Validation

- [x] 5.1 Run `./gradlew testDebugUnitTest assembleDebug` and verify all unit tests pass and the debug APK builds cleanly without errors.
