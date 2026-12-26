# Proposal

## Why

Users currently cannot inspect or edit recorded transactions (tapping a row in Detail does nothing, so mistakes require deleting and re-entering), cannot enter or search payee and note fields that already exist in the database and bill imports, cannot type subtraction (`-`) on the recording keypad, and cannot filter the Detail ledger by month, type, account, or category. Completing these workflows—and linking category rows in the Statistics screen directly into filtered Detail results—makes daily recording, bill-import verification, and spending review cohesive without altering the database schema.

## What Changes

- **Keypad & metadata during recording (`RecordScreen` / `RecordViewModel`)**:
  - Add a subtraction (`-`) key to the custom numeric keypad alongside `+` so both addition and subtraction expressions work from the UI.
  - Expose optional `payee` (merchant) and `note` input fields during recording and editing.
- **Edit existing transactions (`RecordScreen` / `RecordViewModel` / `LedgerRepository`)**:
  - Support opening `record?kind={kind}&txnId={txnId}` in edit mode, prefilling the existing transaction's kind, amount, source/destination accounts, date, payee, and note.
  - Save edits atomically inside a single database transaction by updating metadata and replacing postings with balanced zero-sum entries while preserving bill-import provenance (`source`, `externalId`, `importBatchId`), then refreshing today's net worth snapshot.
  - Allow inspecting read-only import provenance (platform source and external order ID) and deleting the transaction from edit/detail mode; balance adjustment (`ADJUST`) entries remain viewable in detail/delete form rather than being rewritten into `EXPENSE`/`INCOME`/`TRANSFER`.
- **Transaction display, search & multi-dimensional filters (`TxnFormat`, `DetailViewModel`, `DetailScreen`)**:
  - Show `payee` / `note` context in transaction list rows and include both fields in keyword search.
  - Add month navigation (with an "all time" toggle), period income/expense subtotals (excluding transfers, balance adjustments, and soft-deleted transactions), and filter chips/sheet for transaction kind, fund account, and category with one-tap clear.
  - Open transaction detail/edit when tapping a row on both `DetailScreen` and `HomeScreen` recent transactions.
- **Statistics category drill-down (`StatsScreen` → `DetailScreen`)**:
  - Tapping a category row in `StatsScreen`'s breakdown card opens the Detail screen pre-filtered to that period (month or year), direction (`EXPENSE` or `INCOME`), and category.
- Keep Room schema and JSON backup format unchanged.

## Capabilities

### New Capabilities
- `transaction-browsing`: Viewing transaction details (including import provenance), displaying and searching payee/note metadata, filtering transactions by period, kind, account, and category, showing operating income/expense subtotals, and accepting deep-linked filter presets.

### Modified Capabilities
- `transaction-recording`: Add subtraction key input, optional payee/note entry, and atomic editing of existing non-adjustment transactions while preserving import provenance.
- `stats-analytics`: Add category row drill-down from the statistics breakdown card to the pre-filtered transaction detail view.

## Impact

- **Database / Repository (`app/src/main/java/com/tally/data/db/Daos.kt`, `app/src/main/java/com/tally/data/repo/LedgerRepository.kt`)**: Add `TransactionDao.update(...)` and `LedgerRepository.updateTransaction(...)` (atomic update + posting replacement preserving provenance) plus `loadTransactionDetail(txnId)`.
- **Formatting & Components (`app/src/main/java/com/tally/ui/components/TxnFormat.kt`, `Common.kt`)**: Carry `payee`, `note`, `source`, `externalId` in `TxnRow`, surface compact secondary metadata in `TxnListItem`, and expose `onClick`.
- **Recording / Editing (`app/src/main/java/com/tally/ui/record/`)**: Add `-` key, payee/note inputs, edit-mode loading/saving, import provenance badge, and delete button.
- **Detail & Filtering (`app/src/main/java/com/tally/ui/detail/`)**: New pure filter/subtotal helpers, month/all-time switcher, filter bar/sheet (kind, account, category), payee/note search, and row tap navigation.
- **Stats & Navigation (`app/src/main/java/com/tally/ui/stats/`, `HomeScreen.kt`, `AppNav.kt`)**: Add filter-sharing/route arguments for Detail drill-down, wire Home recent-row taps, and register `txnId` edit parameter on `Routes.RECORD_ROUTE`.
- **No schema migration, no backup format change, and no new dependencies.**
