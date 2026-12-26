# Design

## Context

See `proposal.md` for motivation and scope. Relevant current-state constraints:
- `AccountEntity` already includes `sortOrder` and `archived`, and `AccountDao.observeAll()` already orders by `sortOrder, id`.
- `AccountEditScreen` already handles editing name, type, balance, credit limit, bill/due days, and safe archiving/deletion.
- `RecordScreen` / `RecordViewModel` already handle `txnId` editing and preserving bound archived fund accounts — extending the same `bound` predicate to categories is clean and uniform.
- `Routes.RECORD_ROUTE` already accepts `kind` and `txnId`; adding optional `toAccountId` (`defaultValue = 0L`) enables zero-boilerplate one-tap credit card repayment.

## Goals / Non-Goals

**Goals:**
- Provide instant per-account balance, inflow/outflow, and ledger inspection without polluting `DetailScreen` state.
- Make credit card repayment a single tap from either `AccountsScreen` or `AccountDetailScreen`.
- Support full category customization (add, rename, reorder, archive/restore) with zero schema migrations.

**Non-Goals:**
- No hard deletion of categories (archiving guarantees historical ledger integrity and keeps `LedgerRepository` safe).
- No custom emoji picker in this change (existing `categoryVisual(name)` maps known names and falls back gracefully).
- No bill-cycle date range calculation on credit cards beyond displaying configured bill/due days and lifetime/all-time account inflow/outflow.

## Decisions

### 1. Account Detail reuses `LedgerRepository.snapshot` & pure builder
- **Choice**: Add `buildAccountDetailUiState(accountId, snapshot)` in `AccountDetailViewModel.kt`:
  - Computes displayed balance via `displayAmount(account, raw)`.
  - For credit accounts, computes `availableMinor = creditLimit - shown` and `usedRatio`.
  - Filters `snapshot.transactions` to those where `accountId` appears in the transaction's postings.
  - Computes `totalInflow` (sum of positive postings on `accountId`) and `totalOutflow` (sum of `-negative` postings on `accountId`) across non-deleted transactions.
  - Groups matching rows by day using `dayKeyOf`, reusing `TxnListItem` with click opening `Routes.record(txnId = row.id)`.
- **Navigation**: `AccountsScreen` card tap → `Routes.accountDetail(accountId)`. Inside `AccountDetailScreen`, header has an `编辑` button → `Routes.accountEdit(accountId)`; if liability account, displays a `还款` button → `Routes.record(kind = TxnKind.TRANSFER, toAccountId = accountId)`. Also show a compact `还款` action button inside `LiabilityCard` on `AccountsScreen`.

### 2. Preselected transfer target in `RecordViewModel`
- **Choice**: Add `setTransferTarget(toAccountId: Long)` on `RecordViewModel`:
  - Guards via a `presetApplied` flag so `repository.snapshot` doesn't overwrite it later.
  - Sets `kind = TxnKind.TRANSFER`, `toId = toAccountId`, and picks `fromId` from the latest active transfer's distinct source account or the first active asset/fund account whose `id != toAccountId`.
  - Wait: also verify `fromOptions`/`toOptions` filter archived categories cleanly:
    `private fun categorySelectable(account: AccountEntity, expected: AccountType): Boolean = account.type == expected && (!account.archived || (isEditMode && (account.id == fromId || account.id == toId)))`
    And in `resolveDefaultsFor`, only pick non-archived categories (`!it.archived`)!

### 3. Category management & atomic reorder
- **Choice**: Add `LedgerRepository.moveCategory(type, categoryId, delta)` (or `saveCategoryOrder(orderedIds: List<Long>)` inside `db.withTransaction` updating `sortOrder = index` for all active categories of that direction). Using `saveCategoryOrder` guarantees no duplicate `sortOrder` ties after adding or moving items!
- `CategoriesScreen` (`Routes.CATEGORIES`, entry from `SettingsScreen`):
  - `支出 | 收入` segmented bar.
  - Active category list with `↑` / `↓` reorder buttons, tap/button to rename via dialog, and `归档` button (with guard: refuse archiving the last remaining active category of a direction so recording pickers are never empty!).
  - Floating or top `+ 新增` button opening a create dialog (trim name, reject empty, check duplicate active name within same direction).
  - Collapsible `已归档分类（N）` card with `恢复` action.

### 4. Preserving `AccountEditScreen` back-stack hygiene
- When deleting/archiving an account from `AccountEditScreen` opened via `AccountDetailScreen`: `AccountDetailScreen` checks if `account == null` or `account.archived` and renders a clean fallback ("账户不存在或已归档") with a Back button (no crash!).

## Risks / Trade-offs

- **Archiving the last active category of a direction** → Prevented in `CategoriesViewModel` with a clear validation message so `RecordScreen` always has at least one selectable category.
- **Duplicate `sortOrder` on seed categories vs new categories** → New categories receive `maxSortOrder + 1`; reordering rewrites contiguous `0..N-1` indices inside one transaction.
- **Renaming a category used by `categoryVisual(name)`** → Historical records update their displayed name cleanly; unrecognized names automatically use the default badge emoji without error.
