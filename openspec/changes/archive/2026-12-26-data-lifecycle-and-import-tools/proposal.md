# Proposal

## Why

Tally already supports soft-deleting transactions, archiving accounts with history, keeping 7 local automatic JSON backups, persisting bill-import batches, and saving payment-method account mappings—but users cannot recover soft-deleted transactions, view or unarchive archived accounts, restore or share a specific local auto-backup, undo import batches older than the latest 5, or fix a misbound payment-method mapping. Exposing these data-lifecycle and import-maintenance workflows closes the loop on safe personal bookkeeping without changing the database schema or backup format.

## What Changes

- **Recycle bin (`RecycleBinScreen` / `RecycleBinViewModel` / `LedgerRepository`)**:
  - Add a recycle bin entry in `SettingsScreen` (showing current deleted count).
  - Observe and list all soft-deleted transactions (`deletedAt IS NOT NULL`) ordered by deletion time descending.
  - Support restoring a single transaction back to active state, permanently hard-deleting a single transaction (with confirmation), and emptying the recycle bin (with confirmation), refreshing today's net worth snapshot after every mutation.
- **Archived accounts management (`AccountsScreen` / `ArchivedAccountsScreen` or section)**:
  - Add an entry to view archived fund accounts (hidden from active lists) alongside their historical displayed balance and an action to restore (unarchive) each account back to active lists and recording pickers.
- **Actionable local automatic backups (`SettingsScreen` / `SettingsViewModel` / `BackupManager`)**:
  - Add `BackupManager.importFromFile(file: File)` reusing the existing validated atomic restore flow.
  - Allow tapping any local auto-backup row in `SettingsScreen` to either **Restore** (with a clear destructive replacement confirmation dialog) or **Share/Export** via `FileProvider`.
- **Full import batch history & payment-method mapping manager (`SettingsScreen` / `ImportMappingsScreen`)**:
  - Allow expanding/viewing all import batches in `SettingsScreen` (removing the `take(5)` dead-end so older active batches can still be undone).
  - Add an `ImportMappingsScreen` reachable from Settings to list all saved `account_import_mappings` grouped/labeled by platform source (`ALIPAY` / `WECHAT`), rebind any mapping to another active fund account, or delete a mapping so future imports prompt again.
- Keep Room schema and JSON backup format unchanged.

## Capabilities

### New Capabilities
- `recycle-bin`: Browsing soft-deleted transactions, restoring them to the active ledger, permanently deleting individual entries, and emptying the recycle bin while keeping net worth snapshots synchronized.

### Modified Capabilities
- `account-management`: Add viewing archived fund accounts and restoring (unarchiving) them into active lists and pickers.
- `backup-restore`: Add direct restoration (with confirmation and existing validation) and sharing from the local automatic backup list in Settings.
- `bill-import`: Remove the 5-batch visibility cap so older active batches remain undoable, and add viewing, rebinding, and deleting saved payment-method account mappings.

## Impact

- **Database / Repository (`Daos.kt`, `LedgerRepository.kt`, `BackupManager.kt`)**:
  - Add `TransactionDao.observeDeleted()`, `TransactionDao.clearDeleted()`, `AccountImportMappingDao.observeAll()`, `AccountImportMappingDao.upsert(item)`, and `AccountImportMappingDao.delete(source, rawMethodName)`.
  - Add `LedgerRepository.deletedTransactions`, `hardDelete(txnId)`, `emptyRecycleBin()`, `observeAccountImportMappings()`, `rebindAccountImportMapping(...)`, and `deleteAccountImportMapping(...)`.
  - Add `BackupManager.importFromFile(file: File)`.
- **UI & Navigation (`ui/settings/`, `ui/accounts/`, `ui/importing/`, `AppNav.kt`, `AppContainer.kt`)**:
  - Add `RecycleBinScreen` / `RecycleBinViewModel` (`Routes.RECYCLE_BIN`), `ImportMappingsScreen` / `ImportMappingsViewModel` (`Routes.IMPORT_MAPPINGS`), and archived-accounts viewing/unarchiving UI in `AccountsScreen`.
  - Update `SettingsScreen` / `SettingsViewModel` for recycle bin entry (with count), mapping manager entry, full batch list expansion, and local backup restore/share actions.
- **No schema migration, no backup format change, and no new dependencies.**
