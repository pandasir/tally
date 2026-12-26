# Proposal

## Why

Tally currently opens the account edit form directly when tapping an account—giving users no way to inspect a single account's balance history, credit card bill info, and transaction ledger or trigger a one-tap credit card repayment—and expense/income categories are still fixed to the initial seed list with no UI to add, rename, reorder, or archive categories. Completing these two workflows finishes the P1/P2 roadmap without changing the database schema or backup format.

## What Changes

- **Account detail / single-account ledger (`AccountDetailScreen` / `AccountDetailViewModel`)**:
  - Tapping an active asset or liability account on `AccountsScreen` opens a dedicated account detail page (`account_detail?accountId={accountId}`) instead of jumping directly to the edit form.
  - Displays account name, displayed balance (or credit card debt, available limit, bill/due day, and utilization bar), period inflow/outflow summary, and that account's transactions grouped by day (tapping any transaction opens edit/detail view).
  - Provides header action to edit the account (`AccountEditScreen`), and for liability accounts (e.g., credit cards, Huabei, Baitiao), provides a **还款** button that opens `RecordScreen` in `TRANSFER` mode with that liability account preselected as the destination (`toAccountId`).
- **One-tap repayment preselection (`RecordScreen` / `RecordViewModel` / `AppNav`)**:
  - Extend `Routes.RECORD_ROUTE` with optional `toAccountId` query parameter so launching transfer mode from a liability account pre-fills the transfer destination cleanly while choosing a distinct active source account.
- **Category management (`CategoriesScreen` / `CategoriesViewModel`)**:
  - Add a `分类管理` entry in `SettingsScreen`.
  - Allow switching between `支出` (`EXPENSE`) and `收入` (`INCOME`) categories, adding new categories, renaming existing categories, reordering categories via move-up/move-down actions (updating `sortOrder` atomically), and archiving/restoring categories (never hard-deleting categories that have history).
  - Update `RecordUiState` category pickers to exclude archived categories when creating new transactions while preserving a currently bound archived category when editing an existing transaction.
- Keep Room schema and JSON backup format unchanged.

## Capabilities

### New Capabilities
- `category-management`: Creating, renaming, reordering, archiving, and restoring expense and income categories while preserving historical transactions and statistics.

### Modified Capabilities
- `account-management`: Add an account detail and single-account ledger view with edit access and a one-tap repayment action for liability accounts.
- `transaction-recording`: Exclude archived categories from new recording pickers (while preserving bound archived categories in edit mode) and support preselecting a transfer destination account.

## Impact

- **Repository (`app/src/main/java/com/tally/data/repo/LedgerRepository.kt`)**: Add `swapCategorySortOrder(...)` / `reorderCategories(...)` helper for atomic `sortOrder` updates.
- **Account Detail (`app/src/main/java/com/tally/ui/accounts/`)**: Add `AccountDetailViewModel.kt` and `AccountDetailScreen.kt`; update `AccountsScreen.kt` to open detail on tap (plus quick `还款` button on liability cards).
- **Categories (`app/src/main/java/com/tally/ui/categories/`)**: Add `CategoriesViewModel.kt` and `CategoriesScreen.kt`; add entry point in `SettingsScreen.kt`.
- **Recording (`app/src/main/java/com/tally/ui/record/RecordViewModel.kt`)**: Filter archived categories in `fromOptions`/`toOptions` (preserving bound archived category in edit mode) and add `setTransferTarget(toAccountId)`.
- **Navigation (`AppNav.kt`, `AppContainer.kt`)**: Add `Routes.ACCOUNT_DETAIL_ROUTE`, `Routes.CATEGORIES`, optional `toAccountId` on `Routes.RECORD_ROUTE`, and register new ViewModels.
- **No schema migration, no backup format change, and no new dependencies.**
