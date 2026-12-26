# Design

## Context

See `proposal.md` for motivation and scope. Relevant current-state constraints:
- `TransactionEntity` already stores `payee`, `note`, `source`, `externalId`, and `importBatchId`; no schema change is required.
- `PostingDao` already provides `deleteByTxn(txnId)` and `insertAll(items)`, and `TransactionDao` provides `byId`, `softDelete`, and `restore`, needing only `update(item: TransactionEntity)`.
- `RecordScreen` uses a fixed bottom custom keypad (`Keypad`) that currently has `.`, `0`, `+` in the bottom row — adding `-` fits cleanly into a 4-column or compact right-side operator layout without pushing the Save button off small screens.
- `AppNav` routes `DETAIL` as a root bottom-bar tab with `saveState = true` / `restoreState = true`. Passing complex filter presets through a lightweight `MutableStateFlow<DetailFilterPreset?>` held in `AppNav` (mirroring the existing `shortcutKind` pattern) avoids fragile string serialization and works seamlessly when `DETAIL` is already in the back stack.

## Goals / Non-Goals

**Goals:**
- Unify creating and editing transactions on `RecordScreen` with minimal code duplication.
- Preserve double-entry balance invariants and bill-import provenance (`source`, `externalId`, `importBatchId`) across every edit.
- Keep `DetailScreen` filtering and subtotal calculations in pure Kotlin functions for deterministic unit testing.
- Make `StatsScreen` category drill-down feel instantaneous and cleanly reusable for future account-ledger links.

**Non-Goals:**
- No Room schema migration or backup DTO changes.
- No recycle bin, archived-account UI, or local-backup restore UI (covered by Change 2).
- No account-detail page or category management CRUD (covered by Change 3).

## Decisions

### 1. Atomic edit path in `LedgerRepository`
- **Choice**: Add `TransactionDao.update(item: TransactionEntity)` and `LedgerRepository.updateTransaction(...)` (plus `loadTransactionDetail(txnId)` returning `TransactionEntity` + `List<PostingEntity>`). Inside `db.withTransaction`:
  - Fetch the existing transaction; fail cleanly if missing, soft-deleted, or `kind == TxnKind.ADJUST`.
  - Update only `occurredAt`, `kind`, `payee` (trimmed, blank → `null`), and `note` (trimmed, blank → `null`) via `existing.copy(...)`, preserving `id`, `createdAt`, `deletedAt`, `source`, `externalId`, and `importBatchId`.
  - Verify `amountMinor > 0`, `fromAccountId != toAccountId`, and balanced sum `0L`; call `postingDao.deleteByTxn(txnId)` and `postingDao.insertAll(...)`.
  - Call `refreshTodaySnapshot()` after the transaction commits.
- **Why**: Preserves exact foreign keys, import deduplication uniqueness `(source, externalId)`, and batch undo links (`importBatchId`) while keeping postings guaranteed balanced.
- **Alternatives considered**: Soft-deleting and inserting a replacement transaction was rejected because it breaks `externalId` uniqueness and detaches `importBatchId`.

### 2. Reuse `RecordScreen` for both creation and editing (`record?kind={kind}&txnId={txnId}`)
- **Choice**: Add optional `txnId: Long = 0L` query parameter to `Routes.RECORD_ROUTE`.
  - When `txnId == 0L`: existing create flow (prefill defaults from latest active transaction).
  - When `txnId > 0L`: load the transaction and its postings once (`loadedTxnId` guard prevents recomposition/snapshot emissions from overwriting in-progress edits).
    - If `kind == TxnKind.ADJUST`: render a clean read-only detail view showing target account, signed amount, date, note, and a destructive Delete button (with confirmation dialog).
    - Otherwise: prefill `kind`, `expression` (`plainMinor(amountMinor)`), `fromId`, `toId`, `occurredAt`, `payee`, `note`, plus read-only import provenance banner if `source != null`. Show a Delete action in the header (with confirmation dialog) that calls `repository.softDelete(txnId)` and closes.
- **Keypad & metadata layout on small screens**:
  - Put `payee` and `note` inside a compact single-row trigger chip (`备注 / 商户` showing preview text when non-empty) that opens a clean input dialog — OR compact inline inputs in the scrollable middle area so the keypad and Save button stay anchored on-screen without crowding (matches commit `d312fbf`'s small-screen guarantee!). Opening a compact edit dialog for `payee` + `note` keeps the fast-recording keypad height untouched AND guarantees zero layout push on short screens.
  - Keypad bottom row: keep clean 4-key layout `[ . ][ 0 ][ + ][ - ]` (each `Modifier.weight(1f)`), keeping keypad height identical to today (`4` rows × `48.dp`).
  - Guard against archived accounts during edit: if an edited transaction references an archived fund account, still include that currently-selected account in the picker display/save validation so editing only the note or amount succeeds cleanly.

### 3. Pure filter & subtotal engine for `DetailViewModel`
- **Choice**: Define `DetailPeriodMode` (`MONTH`, `YEAR`, `ALL`), `DetailFilter(periodMode, yearMonth, kind, accountId, categoryId, query)`, and pure `filterTransactions(...)` / `computeDetailSubtotal(...)` in `app/src/main/java/com/tally/ui/detail/DetailViewModel.kt` (or `DetailFilter.kt`).
  - Default `DetailFilter` opens on the current calendar month (`DetailPeriodMode.MONTH`, `YearMonth.now()`) with no kind/account/category restriction. Wait: check whether defaulting to **current month** could surprise users who just installed with older imported bills — even better: keep `DetailPeriodMode.MONTH` with `< 2026年12月 >` and a one-tap `全部` chip right next to it, OR default to `ALL` only if current month is empty? Actually, deterministic `DetailPeriodMode.MONTH` (or `ALL` with clear month stepper!) — let's think: right now `DetailScreen` shows **ALL** transactions (`全部流水`). Changing the default to hide older months silently could look like data vanished if someone imported bills from last month! So defaulting to `ALL` with one-tap `本月` / `< 2026年12月 >` stepper preserves backward visibility AND supports month/year browsing cleanly!
  - Subtotals (`incomeMinor`, `expenseMinor`) sum only visible non-deleted `EXPENSE` / `INCOME` transactions (excluding `TRANSFER` and `ADJUST`).
  - Search matches case-insensitively across `title`, `subtitle`, `payee`, and `note`.
  - Filtering by `accountId` matches transactions where **any** posting uses that fund account; filtering by `categoryId` matches transactions where **any** posting uses that category account.

### 4. Lightweight preset handoff for Stats → Detail drill-down
- **Choice**: Hold a `MutableStateFlow<DetailFilter?>` (`pendingDetailFilter`) in `AppNav.kt` (matching `shortcutKind` in `MainActivity.kt`).
  - When `StatsScreen` taps a category row (`onOpenCategoryDetail(yearMonth, granularity, kind, categoryId)`), `AppNav` sets `pendingDetailFilter`, navigates to `Routes.DETAIL` (`launchSingleTop = true`, preserving bottom bar selection), and `DetailScreen`'s `LaunchedEffect` applies the preset once via `viewModel.applyFilter(preset)` and clears `pendingDetailFilter`.
- **Why**: Avoids encoding 5 nullable query args into the bottom-tab route (`detail?...`), which would break `tabs.any { it.route == currentRoute }` matching and `saveState/restoreState`!

### 5. `TxnRow` metadata display
- Extend `TxnRow` with `payee: String?`, `note: String?`, `source: String?`, `externalId: String?`.
- In `TxnListItem`: show `account` subtitle on line 2, appending concise `payee` / `note` (e.g., `招行储蓄卡 · 星巴克 · 12:30`) with `maxLines = 1, overflow = TextOverflow.Ellipsis` so list height stays compact and scannable.
- Add an optional `onClick` to `TxnListItem` and wire it in both `HomeScreen` and `DetailScreen` (retaining long-press delete confirm on `DetailScreen`).

## Risks / Trade-offs

- **Editing an imported transaction's amount breaks parity with original bill** → Acceptable and expected when users re-categorize or fix a cash/partial split; keeping `source`, `externalId`, and `importBatchId` intact ensures re-importing the same bill still deduplicates and batch undo still removes it cleanly.
- **Editing a transaction referencing an archived account** → Resolved by allowing the currently bound archived account in `fromOptions`/`toOptions` when `txnId > 0L` so users can update notes/amounts without being forced to switch accounts.
- **Small screen height on `RecordScreen`** → Solved by using a compact dialog trigger chip for `payee`/`note` and keeping the 4-row keypad height unchanged (`48.dp`).
- **Default `DetailScreen` period (`ALL`) showing large imported histories** → Existing `LazyColumn` already groups by day with keyed items; adding month/year chips lets users narrow immediately while never hiding older entries on first open.
