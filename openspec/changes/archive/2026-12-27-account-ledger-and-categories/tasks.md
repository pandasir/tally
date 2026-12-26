# Tasks

## 1. Repository & Recording Updates

- [x] 1.1 Add atomic `saveCategoryOrder(orderedIds: List<Long>)` and `createCategory(name: String, type: AccountType)` helpers in `app/src/main/java/com/tally/data/repo/LedgerRepository.kt`, and `AccountDao.updateSortOrder(id, sortOrder)` in `app/src/main/java/com/tally/data/db/Daos.kt`. Verify compilation with `./gradlew :app:compileDebugKotlin`.
- [x] 1.2 Update `app/src/main/java/com/tally/ui/record/RecordViewModel.kt` to exclude archived categories from new recording pickers (while preserving a currently bound archived category in edit mode and excluding archived categories from defaults) and add `setTransferTarget(toAccountId: Long)` for one-tap repayments. Extend `app/src/test/java/com/tally/ui/record/RecordUiStateTest.kt` to cover archived category filtering and edit-mode preservation. Verify with `./gradlew :app:testDebugUnitTest --tests "com.tally.ui.record.RecordUiStateTest"`.

## 2. Account Detail Ledger & Repayment Shortcut

- [x] 2.1 Create `app/src/main/java/com/tally/ui/accounts/AccountDetailViewModel.kt` (with pure `buildAccountDetailUiState(...)`) and `AccountDetailScreen.kt` displaying displayed balance, credit card limit/available/bill/due days, inflow/outflow summary, day-grouped account transactions (tapping opens edit/detail), edit button, and repayment button for liability accounts. Add `app/src/test/java/com/tally/ui/accounts/AccountDetailTest.kt` verifying per-account filtering and inflow/outflow calculation. Verify with `./gradlew :app:testDebugUnitTest --tests "com.tally.ui.accounts.AccountDetailTest"`.
- [x] 2.2 Update `app/src/main/java/com/tally/ui/accounts/AccountsScreen.kt` so tapping an account opens `AccountDetailScreen` and liability cards include a quick `还款` button. Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 3. Category Management Screen & Navigation

- [x] 3.1 Create `app/src/main/java/com/tally/ui/categories/CategoriesViewModel.kt` and `CategoriesScreen.kt` supporting `支出 | 收入` switching, adding categories (rejecting blank/duplicate names), renaming, reordering up/down, archiving (blocking archiving the last remaining active category), and restoring archived categories in a collapsible section. Verify compilation with `./gradlew :app:compileDebugKotlin`.
- [x] 3.2 Add `分类管理` entry in `SettingsScreen.kt`, register `AccountDetailViewModel`, `CategoriesViewModel`, `Routes.ACCOUNT_DETAIL_ROUTE`, `Routes.CATEGORIES`, and optional `toAccountId` on `Routes.RECORD_ROUTE` in `AppContainer.kt` and `AppNav.kt`. Verify compilation with `./gradlew :app:compileDebugKotlin`.

## 4. Integration Verification

- [x] 4.1 Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` and verify all existing and new unit tests pass and the debug APK builds cleanly without warnings from new/modified files.

## Workflow follow-up

- Archive the change with `/openspec-archive-change` after implementation and review are complete.
