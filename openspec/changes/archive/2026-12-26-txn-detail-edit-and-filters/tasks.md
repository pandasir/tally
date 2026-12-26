# Tasks

## 1. Repository & Transaction Row Metadata

- [x] 1.1 Add `TransactionDao.update(item: TransactionEntity)` in `app/src/main/java/com/tally/data/db/Daos.kt`, plus `loadTransactionDetail(txnId)` and atomic `updateTransaction(...)` in `app/src/main/java/com/tally/data/repo/LedgerRepository.kt` (updating metadata via `existing.copy(...)` to preserve `source`, `externalId`, `importBatchId`, replacing postings with a balanced zero-sum pair, rejecting missing/deleted/`ADJUST` entries, and refreshing today's net worth snapshot). Also accept optional `payee` on `record(...)`. Verify compilation with `./gradlew :app:compileDebugKotlin`.
- [x] 1.2 Extend `TxnRow` and `buildRow(...)` in `app/src/main/java/com/tally/ui/components/TxnFormat.kt` to carry `payee`, `note`, `source`, and `externalId`, and update `TxnListItem` in `app/src/main/java/com/tally/ui/components/Common.kt` to show concise payee/note metadata alongside the account subtitle. Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 2. Recording Keypad, Payee/Note & Edit Mode

- [x] 2.1 Update `app/src/main/java/com/tally/ui/record/RecordViewModel.kt` to support `payee`, `txnId` edit-mode loading (`loadTransaction` guarded so snapshot updates do not overwrite edits), read-only `ADJUST` inspection, `source`/`externalId` provenance state, keeping archived accounts selectable when already bound to an edited transaction, calling `repository.updateTransaction(...)` on edit save, and `delete()` soft-deleting the edited transaction. Update `app/src/test/java/com/tally/ui/record/RecordUiStateTest.kt` to cover subtraction expressions, edit-mode state flags, archived-account preservation during edit, and payee/note trimming. Verify with `./gradlew :app:testDebugUnitTest --tests "com.tally.ui.record.RecordUiStateTest"`.
- [x] 2.2 Update `app/src/main/java/com/tally/ui/record/RecordScreen.kt` to add the `-` key on the keypad bottom row (`[ . ][ 0 ][ + ][ - ]`), a compact `商户 / 备注` trigger chip opening an input dialog (preserving keypad & Save button anchoring on small screens), an edit-mode header delete button with confirmation dialog, a read-only import provenance banner when `source != null`, and a read-only `ADJUST` detail view with delete action. Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 3. Detail Multi-Dimensional Filtering & Subtotals

- [x] 3.1 Implement `DetailPeriodMode` (`ALL`, `MONTH`, `YEAR`), `DetailFilter`, and pure `filterDetailRows(...)` / `computeDetailSubtotal(...)` helpers in `app/src/main/java/com/tally/ui/detail/DetailViewModel.kt` (matching title, account names, `payee`, and `note` case-insensitively; filtering by period, kind, accountId, categoryId; excluding `TRANSFER` and `ADJUST` from operating subtotals; supporting `applyFilter(preset)` and `clearFilters()`). Add `app/src/test/java/com/tally/ui/detail/DetailFilterTest.kt` covering all filter dimensions, keyword search on payee/note, subtotal exclusion of transfers/adjustments, and clearing filters. Verify with `./gradlew :app:testDebugUnitTest --tests "com.tally.ui.detail.DetailFilterTest"`.
- [x] 3.2 Update `app/src/main/java/com/tally/ui/detail/DetailScreen.kt` to add period controls (`全部` / `按月` / `按年` + prev/next stepper), compact operating income/expense subtotal card, filter chips + picker dialog for kind/account/category with one-tap clear, row click opening edit/detail view, and retained long-press soft-delete dialog. Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 4. Navigation & Statistics Drill-Down

- [x] 4.1 Update `app/src/main/java/com/tally/ui/AppNav.kt` to add optional `txnId` query parameter to `Routes.RECORD_ROUTE` (`record?kind={kind}&txnId={txnId}`) and manage a `pendingDetailFilter: MutableStateFlow<DetailFilter?>` preset handoff into `DETAIL` without breaking the 4-tab bottom bar state preservation. Wire row tap callbacks in `HomeScreen.kt` and `DetailScreen.kt`, and wire category row taps in `StatsScreen.kt` (`BreakdownSectionCard`) to navigate to `DETAIL` pre-filtered to the active month/year, direction, and category. Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 5. Integration Verification

- [x] 5.1 Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` and verify all unit tests pass and the debug APK builds cleanly without warnings from modified/new files.

## Workflow follow-up

- Archive the change with `/openspec-archive-change` after implementation and review are complete.
