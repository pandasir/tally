# Tasks

## 1. Dependencies & Database Migration (Room v1 -> v2)

- [x] 1.1 Add `net.lingala.zip4j:zip4j` to `gradle/libs.versions.toml` and `app/build.gradle.kts`, and verify `./gradlew :app:compileDebugKotlin` succeeds.
- [x] 1.2 Extend `TransactionEntity` with nullable `source`, `externalId`, and `importBatchId` columns (plus unique index on `(source, externalId)` and index on `importBatchId`), add `ImportBatchEntity` (`import_batches`) and `AccountImportMappingEntity` (`account_import_mappings`) in `Entities.kt`, add corresponding DAO methods in `Daos.kt`, and bump `AppDatabase` to version 2 with explicit `MIGRATION_1_2`. Verify KSP generates `app/schemas/com.tally.data.db.AppDatabase/2.json` and `./gradlew :app:compileDebugKotlin` succeeds.
- [x] 1.3 Add repository methods in `LedgerRepository` for atomic bill batch insertion (inserting `ImportBatchEntity`, balanced `TransactionEntity` + `PostingEntity` pairs, upserting `AccountImportMappingEntity`, and calling `refreshTodaySnapshot()`), querying active/undone import batches, querying saved account mappings, and atomic batch undo (hard-deleting transactions by `importBatchId`, setting `undoneAt`, and refreshing today's snapshot). Verify with unit/DAO tests and `./gradlew :app:testDebugUnitTest`.

## 2. Backup Compatibility

- [x] 2.1 Extend `BackupDtos.kt`, `BackupManager.kt`, and `BackupValidator` with optional transaction provenance fields (`source`, `externalId`, `importBatchId`) and optional `importBatches` / `accountImportMappings` collections while preserving compatibility with existing v1 backups that omit them. Update `LedgerRepository.replaceAll()` to restore batches and mappings atomically. Verify with unit tests in `BackupValidatorTest` covering both v1-legacy payloads and round-trip payloads with bill import metadata via `./gradlew :app:testDebugUnitTest`.

## 3. Offline Bill Extraction & Parsing (`com.tally.data.importing`)

- [x] 3.1 Implement `BillFileExtractor` supporting `.csv` (UTF-8 BOM / valid UTF-8 with `GB18030` fallback and RFC-4180 quote-aware parsing), lightweight `.xlsx` extraction (`ZipInputStream` + `XmlPullParser` for `sharedStrings.xml` and `sheet1.xml`), and plain/password-protected `.zip` extraction via `zip4j` with explicit password-required and wrong-password error states. Verify with unit tests covering GB18030 CSV, UTF-8 CSV, minimal XLSX, and encrypted ZIP (correct and wrong password) via `./gradlew :app:testDebugUnitTest`.
- [x] 3.2 Implement `AlipayBillParser` and `WeChatBillParser` with dynamic header detection, preamble skipping, timestamp/amount normalization (`Money.parseMinor`), whitespace trimming, and unified `RawBillRow` output, plus an auto-detecting `BillParserRegistry`. Verify with unit tests using representative Alipay CSV and WeChat XLSX/CSV fixtures (including closed orders, refunds, and unrecognized files) via `./gradlew :app:testDebugUnitTest`.

## 4. Semantic Mapping, Rules & Deduplication

- [x] 4.1 Implement `BillMapper` to filter closed/failed rows, classify `EXPENSE` / `INCOME` / recognized internal `TRANSFER` flows (Yu'ebao, Lingqiantong, Huabei repayment, credit card repayment, wallet top-up/withdrawal) vs `NEEDS_REVIEW` rows (refunds and unknown `不计收支`), resolve payment methods via saved `account_import_mappings` and normalized active account name matching (collecting deduplicated unresolved methods), and resolve categories via Alipay category table + merchant keyword rules with `其他` fallback. Verify with unit tests covering all classification and mapping branches via `./gradlew :app:testDebugUnitTest`.
- [x] 4.2 Add two-tier deduplication to `BillMapper`: exact skipping when `(source, externalId)` already exists in the ledger, and suspected-duplicate flagging (default unchecked) when a new row matches an existing non-deleted transaction with the same `amountMinor` within ±5 minutes. Verify with unit tests for exact re-import, ±5 minute boundary fuzzy matches, and post-undo re-import via `./gradlew :app:testDebugUnitTest`.

## 5. Import UI, Batch Undo & Navigation

- [x] 5.1 Implement `BillImportViewModel` and wire it in `AppContainer.kt` with the multi-step state machine (`PickFile -> PasswordPrompt -> AccountMapping -> Preview -> Committing -> Result`), supporting inline account creation during account mapping, preview filtering (`全部` / `待导入` / `需确认` / `已跳过`), per-row category/account/selection edits, and atomic commit. Verify state transitions and commit/error handling with ViewModel unit tests via `./gradlew :app:testDebugUnitTest`.
- [x] 5.2 Build `BillImportScreen` using RikkaUI components and register `Routes.BILL_IMPORT` in `AppNav.kt`. Verify `./gradlew :app:assembleDebug` succeeds with no Compose compilation warnings or errors.
- [x] 5.3 Update `SettingsViewModel` and `SettingsScreen` to add a "账单导入" card with an entry button to `Routes.BILL_IMPORT` and a list of recent import batches with confirmation-gated one-tap "撤销" (undo) action. Verify `./gradlew :app:assembleDebug` succeeds.

## 6. End-to-End Verification

- [x] 6.1 Run full unit test suite (`./gradlew :app:testDebugUnitTest`) and debug APK build (`./gradlew :app:assembleDebug`), and validate OpenSpec change conformance (`openspec validate bill-import`) to confirm all specs, migration schemas, tests, and build outputs pass cleanly.
