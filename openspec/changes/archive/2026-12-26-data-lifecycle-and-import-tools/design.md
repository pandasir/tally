# Design

## Context

See `proposal.md` for motivation and scope. Relevant current-state constraints:
- `TransactionDao` already has `restore(id)` and `hardDelete(id)`; `PostingEntity` uses `onDelete = ForeignKey.CASCADE` on `txnId`, so hard-deleting a transaction removes its postings automatically.
- `AccountDao.setArchived(id, archived)` and `LedgerRepository.archiveAccount(id, archived)` already exist and refresh today's net worth snapshot.
- `BackupManager` already validates JSON payloads and executes `repository.replaceAll(...)` atomically via `importFrom(uri)`.
- `SettingsScreen` already lists `state.backups` (files in `filesDir/backups/`, shared via `FileProvider` with `${packageName}.files`) and `state.importBatches` (currently capped via `.take(5)`).
- `AccountImportMappingEntity` uses composite primary key `(source, rawMethodName)` with foreign key to `accounts.id`.

## Goals / Non-Goals

**Goals:**
- Expose existing soft-delete, archive, backup, batch, and mapping capabilities cleanly with explicit confirmations on destructive actions.
- Keep all mutations atomic and followed by `refreshTodaySnapshot()` where balances/net worth change.
- Zero Room schema changes and zero backup DTO changes.

**Non-Goals:**
- No automatic recycle-bin TTL purge job (users empty manually).
- No multi-file merge on backup restore (stays full validated replace).
- No account detail/ledger view or category management CRUD (reserved for Change 3).

## Decisions

### 1. Recycle bin queries & `LedgerRepository` methods
- **Choice**: Add `TransactionDao.observeDeleted()` (`WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC, id DESC`), `TransactionDao.clearDeleted()` (`DELETE FROM transactions WHERE deletedAt IS NOT NULL`), and `PostingDao.observeAllIncludingDeleted()` (Wait: actually `LedgerRepository` already has `PostingDao.all()` or we can add `PostingDao.observeDeleted()` joining `transactions WHERE t.deletedAt IS NOT NULL` so the active `snapshot` flow stays lean!).
- Adding `PostingDao.observeDeleted()` ensures the main `LedgerRepository.snapshot` never carries recycled postings.
- `LedgerRepository.deletedSnapshot` combines `accountDao.observeAll()`, `txnDao.observeDeleted()`, and `postingDao.observeDeleted()` so `RecycleBinScreen` renders full `TxnRow` items with category/account/amount/payee/note immediately and updates live.
- Add `LedgerRepository.hardDelete(txnId)` and `LedgerRepository.emptyRecycleBin()` (both call `refreshTodaySnapshot()`).

### 2. Archived accounts section directly inside `AccountsScreen`
- **Choice**: Extend `AccountsUiState` with `archived: List<AccountRow>` (all `account.type.isFundAccount && account.archived` accounts, computing historical displayed balance from `snapshot.balances`). Wait — double check `LedgerRepository.snapshot`: `postingDao.observeAll()` includes ALL postings belonging to non-deleted transactions, **including** postings of archived accounts! So `snapshot.balances[account.id]` already holds the exact historical balance!
- Display a collapsible card at the bottom of `AccountsScreen` (`已归档账户（N）`, collapsed by default) only when `state.archived.isNotEmpty()`. Expanding shows each archived account with its displayed balance and a `恢复` button that calls `viewModel.restoreAccount(id)` (`repository.archiveAccount(id, false)`).
- **Why**: Keeps navigation minimal without adding another screen just for a usually short list.

### 3. Local automatic backup actions via action dialog
- **Choice**: Add `BackupManager.importFromFile(file: File)` decoding UTF-8 text and calling the existing `applyPayload(...)` (same validation & atomic restore as `importFrom(uri)`).
- Tapping any backup item in `SettingsScreen` opens a clean `Dialog` showing the timestamp & size with two buttons: **从此备份恢复** (opens a secondary destructive confirmation `AlertDialog` warning that current data will be replaced) and **分享导出** (uses the existing `FileProvider` `ACTION_SEND` chooser).
- Note: also fix `SettingsUiState.backups` size formatting (`< 1 KB` when under 1024 bytes instead of showing `0 KB` — minor polish while touching that line? Actually keep it strictly `file.length() / 1024` or safe `maxOf(1L, ...)` only if helpful; `maxOf(1, (file.length() + 512) / 1024)` is tiny and clearer).

### 4. Expandable import batch history & `ImportMappingsScreen`
- **Choice**: In `SettingsScreen`, show the first 5 batches by default, plus an `展开全部（共 N 条）` / `收起` toggle button when `state.importBatches.size > 5` so the card stays tidy while every older batch remains reachable and undoable.
- Add `Routes.IMPORT_MAPPINGS` (`import_mappings`) with `ImportMappingsViewModel` and `ImportMappingsScreen`:
  - Uses `AccountImportMappingDao.observeAll()`, `AccountImportMappingDao.upsert(item)`, and `AccountImportMappingDao.delete(source, rawMethodName)`.
  - Lists saved mappings with platform badge (`支付宝` / `微信`), raw payment method name, and current bound account name (highlighting if the bound account is archived).
  - Tapping a mapping opens an active fund-account picker dialog to rebind; a delete action (with confirmation) removes the mapping.

### 5. `SettingsScreen` navigation & `AppContainer`
- Register `RecycleBinViewModel` and `ImportMappingsViewModel` in `AppContainer.viewModelFactory`, and add `Routes.RECYCLE_BIN` and `Routes.IMPORT_MAPPINGS` in `AppNav.kt` (bottom bar automatically hides on both secondary routes).
- Observe `deletedCount` in `SettingsViewModel` so the Recycle Bin row displays a live count badge.

## Risks / Trade-offs

- **Permanently deleting a transaction with `source`/`externalId`** → Expected behavior: hard-deleting frees the `(source, externalId)` uniqueness constraint, same as batch undo.
- **Unarchiving an account immediately alters current net worth if it has a non-zero balance** → Matches `netWorthOf` rule (which excludes archived accounts); `archiveAccount(id, false)` already refreshes today's snapshot.
- **Rebinding an import mapping only affects future imports** → Surface a concise helper caption on `ImportMappingsScreen` clarifying that existing imported transactions are not rewritten.
