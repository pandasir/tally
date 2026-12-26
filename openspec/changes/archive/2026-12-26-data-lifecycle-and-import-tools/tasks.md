# Tasks

## 1. Data Layer, Repository & Backup File Restore

- [x] 1.1 Extend `app/src/main/java/com/tally/data/db/Daos.kt` with `TransactionDao.observeDeleted()`, `TransactionDao.clearDeleted()`, `PostingDao.observeDeleted()`, `AccountImportMappingDao.observeAll()`, `AccountImportMappingDao.upsert(item)`, and `AccountImportMappingDao.delete(source, rawMethodName)`. Verify compilation with `./gradlew :app:compileDebugKotlin`.
- [x] 1.2 Extend `app/src/main/java/com/tally/data/repo/LedgerRepository.kt` with `deletedSnapshot` flow, `hardDelete(txnId)`, `emptyRecycleBin()`, `accountImportMappings` flow, `rebindAccountImportMapping(...)`, and `deleteAccountImportMapping(...)` (refreshing today's net worth snapshot on destructive recycle-bin mutations). Add `BackupManager.importFromFile(file: File)` in `app/src/main/java/com/tally/data/backup/BackupManager.kt` reusing existing JSON validation and atomic replace. Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 2. Recycle Bin & Payment-Method Mapping Screens

- [x] 2.1 Create `app/src/main/java/com/tally/ui/settings/RecycleBinViewModel.kt` and `RecycleBinScreen.kt` displaying soft-deleted transactions ordered by `deletedAt DESC` with restore, permanent single delete (confirmed), and empty recycle bin (confirmed) actions. Verify compilation with `./gradlew :app:compileDebugKotlin`.
- [x] 2.2 Create `app/src/main/java/com/tally/ui/importing/ImportMappingsViewModel.kt` and `ImportMappingsScreen.kt` listing saved payment-method mappings grouped/labeled by platform source, indicating archived target accounts, allowing rebinding to an active fund account via picker dialog, and deleting mappings with confirmation. Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 3. Archived Accounts & Settings Upgrades

- [x] 3.1 Update `app/src/main/java/com/tally/ui/accounts/AccountsViewModel.kt` and `AccountsScreen.kt` to expose archived fund accounts with historical displayed balance in a collapsible `已归档账户` section (shown only when non-empty) and a `恢复` action calling `archiveAccount(id, false)`. Add unit test `app/src/test/java/com/tally/ui/accounts/AccountsArchivedTest.kt` verifying archived account filtering and displayed liability sign handling. Verify with `./gradlew :app:testDebugUnitTest --tests "com.tally.ui.accounts.AccountsArchivedTest"`.
- [x] 3.2 Update `app/src/main/java/com/tally/ui/settings/SettingsViewModel.kt` and `SettingsScreen.kt` to add live recycle-bin entry with deleted count, payment-method mapping manager entry, expandable full import batch history (removing the `take(5)` dead-end), and tappable local auto-backup rows offering **Restore** (with destructive confirmation via `BackupManager.importFromFile`) or **Share** (via `FileProvider`). Register `RecycleBinViewModel`, `ImportMappingsViewModel`, `Routes.RECYCLE_BIN`, and `Routes.IMPORT_MAPPINGS` in `AppContainer.kt` and `AppNav.kt`. Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 4. Integration Verification

- [x] 4.1 Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` and verify all existing and new unit tests pass and the debug APK builds cleanly without warnings from new/modified files.

## Workflow follow-up

- Archive the change with `/openspec-archive-change` after implementation and review are complete.
