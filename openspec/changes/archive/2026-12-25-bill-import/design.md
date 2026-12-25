# Design

## Context

See `proposal.md` for motivation and scope. Tally is an offline-only Android Jetpack Compose app using Room (`AppDatabase`, currently version 1) for double-entry bookkeeping (`accounts`, `transactions`, `postings`, `net_worth_snapshots`), `kotlinx.serialization` for JSON backups (`BackupManager`, `BackupValidator`), and manual DI (`AppContainer`). The app has no network permission and keeps APK dependencies minimal.

## Goals / Non-Goals

**Goals:**
- Support offline extraction and parsing of official Alipay (`.csv`, encrypted `.zip`) and WeChat Pay (`.xlsx`, `.csv`, encrypted `.zip`) bill files.
- Map bill rows cleanly into Tally's zero-sum double-entry model (`TransactionEntity` + 2 `PostingEntity` rows) using the existing `payee` and `note` fields.
- Guarantee idempotent re-imports via `(source, externalId)` unique indexing and safe rollback via batch-level undo.
- Preserve existing user data with a non-destructive Room `Migration(1, 2)` and backward-compatible JSON backup/restore.

**Non-Goals:**
- Real-time notification/accessibility auto-bookkeeping or cloud sync.
- Importing third-party bank statements or multi-currency FX conversion (V1 targets CNY Alipay/WeChat bills).
- Editing historical transactions after import beyond existing app features (batch undo covers bulk correction).

## Decisions

### 1. Lightweight Archive & Spreadsheet Parsing (No Apache POI)
- **Decision**: Use `net.lingala.zip4j:zip4j` (~150 KB, zero transitive deps) for plain and password-protected `.zip` archives (handles both ZipCrypto and AES). Implement a minimal `.xlsx` reader directly on `java.util.zip.ZipInputStream` + Android `XmlPullParser` reading `xl/sharedStrings.xml` and `xl/worksheets/sheet1.xml` (inline strings, shared strings, and numeric cells).
- **Rationale**: Apache POI adds >15 MB and multidex/method-count bloat for a single flat table read. WeChat's `.xlsx` exports are simple single-sheet tabular files where a ~120-line streaming XML parser is fast, memory-safe, and easy to unit-test.
- **Alternatives considered**: Apache POI (too heavy); requiring users to manually unzip and convert to CSV (poor mobile UX).

### 2. Database Schema & Room Migration (v1 -> v2)
- **Decision**:
  - Add three nullable columns to `transactions`: `source TEXT`, `externalId TEXT`, `importBatchId INTEGER`. Create a `UNIQUE` index on `(source, externalId)` and a non-unique index on `importBatchId`. (SQLite treats `NULL` values as distinct in `UNIQUE` indexes, so manual transactions with `NULL` provenance never collide.)
  - Add `import_batches` table: `id`, `source`, `fileName`, `importedAt`, `importedCount`, `skippedCount`, `undoneAt`.
  - Add `account_import_mappings` table: composite PK `(source, rawMethodName)`, `accountId` (with `FOREIGN KEY` to `accounts(id) ON DELETE CASCADE`), `updatedAt`.
  - Provide explicit `Migration(1, 2)` in `AppDatabase.build()` (no `fallbackToDestructiveMigration`).
- **Rationale**: Storing `source` + `externalId` directly on `transactions` enforces deduplication at the database constraint level and makes batch hard-delete (`DELETE FROM transactions WHERE importBatchId = :batchId`, cascading to `postings`) automatically free up order numbers for re-import.
- **Alternatives considered**: Separate `import_records` table (adds join/sync overhead and can drift from `transactions`).

### 3. Semantic Mapping & Double-Entry Classification
- **Decision**: Structure the import pipeline under `com.tally.data.importing`:
  1. `BillFileExtractor`: Inspects extension/magic bytes; handles `.zip` (detects encryption, requests password via UI state, extracts first `.csv`/`.xlsx` entry into memory/stream without leaving temp files), `.xlsx` (streaming XML rows), and `.csv` (charset detection: UTF-8 BOM / valid UTF-8 vs `GB18030` fallback, RFC-4180 quote-aware line splitting).
  2. `AlipayBillParser` & `WeChatBillParser`: Scan for known header signatures (`交易时间,交易分类,交易对方...` vs `交易时间,交易类型,交易对方...`), skip metadata/summary preamble, normalize timestamps (`Asia/Shanghai` -> epoch millis), amounts (`Money.parseMinor`), direction, status, trade number, payment method, payee, and note.
  3. `BillMapper`:
     - Filters closed/failed statuses (`交易关闭`, `已关闭`, `支付失败`).
     - Classifies direction:
       - `支出` -> `EXPENSE`
       - `收入` -> `INCOME`
       - `不计收支` / `/` -> inspects counterparty/type/method for well-known internal transfers (`余额宝`, `零钱通`, `零钱充值`, `零钱提现`, `花呗还款`, `信用卡还款`, `银行卡转账`) and maps to `TRANSFER` when both endpoints resolve; otherwise marks `NEEDS_REVIEW` (unchecked by default).
       - Refund statuses (`退款成功`, `已全额退款`, `已部分退款`) -> marks `NEEDS_REVIEW` with default reverse-entry suggestion so users can confirm.
     - Resolves accounts: saved `account_import_mappings` -> normalized active account name match (e.g., `零钱` -> `微信零钱`, `花呗` -> `花呗`) -> `UNRESOLVED` (triggers Account Mapping step).
     - Resolves categories: Alipay category lookup table + merchant/item keyword rules -> fallback `其他`.
     - Deduplication: checks existing `(source, externalId)` set (`EXACT_DUPLICATE`, auto-skipped) and existing non-deleted transactions matching `amountMinor` within ±5 minutes (`SUSPECTED_DUPLICATE`, unchecked by default).
- **Rationale**: Pure Kotlin data classes and deterministic mappers allow comprehensive JVM unit tests in `app/src/test` without Android framework dependencies.

### 4. Batch Undo Semantics
- **Decision**: Undoing a batch executes inside `db.withTransaction`: hard-deletes `transactions` with `importBatchId = :id` (cascading to `postings`), sets `undoneAt = now` on `import_batches`, and calls `refreshTodaySnapshot()`.
- **Rationale**: Hard-deleting the batch's transactions removes their `(source, externalId)` entries so the user can immediately fix mappings and re-import the same bill file without hitting unique constraint conflicts.

### 5. Backup Compatibility
- **Decision**: Keep `BackupFile.version = 1` (or accept `1..2` with optional fields defaulting to `null`/`emptyList()`). Add optional `source`, `externalId`, `importBatchId` to `TransactionDto`, and optional `importBatches` and `accountImportMappings` lists to `BackupFile`. Update `BackupValidator` to validate foreign-key references for batches and mappings when present while accepting older backups without those fields.
- **Rationale**: Seamless round-trip preservation without breaking existing exported backups.

### 6. UI Architecture
- **Decision**: Add a "账单导入" card in `SettingsScreen` (launch import + list recent batches with "撤销" action and confirmation dialog). Add route `Routes.BILL_IMPORT` in `AppNav.kt` hosting `BillImportScreen` + `BillImportViewModel` with a clean state machine:
  `Idle/PickFile -> PasswordPrompt (if encrypted ZIP) -> AccountMapping (if unresolved methods) -> Preview (summary + filter chips + row editor sheet) -> Committing -> Result`.
- **Rationale**: Reuses RikkaUI components and Tally's existing single-activity Compose navigation without cluttering the main bottom bar.

## Risks / Trade-offs

- **[Alipay/WeChat format drift]** Official export columns or header wording occasionally change across app updates -> **Mitigation**: Locate columns dynamically by header name (with aliases) rather than hardcoded indices, and cover real-world header variants in unit tests.
- **[Shared payment methods without card suffix]** Some bill rows have blank or generic payment methods (e.g., `/` on WeChat red packets) -> **Mitigation**: Default blank WeChat payment method to `微信零钱` and blank Alipay payment method to `支付宝余额` when present, otherwise surface in Account Mapping step.
- **[Cross-platform double counting]** If a user later imports bank statements alongside WeChat/Alipay, card-funded payments could overlap -> **Mitigation**: Out of scope for V1; fuzzy ±5 min duplicate detection already provides a safety net if similar manual entries exist.
- **[Large bills / memory]** A full-year bill may contain 2,000–5,000 rows -> **Mitigation**: Stream-parse files on `Dispatchers.IO`, keep preview list in `LazyColumn`, and commit in a single Room transaction.

## Migration Plan

1. Export Room v2 schema (`app/schemas/com.tally.data.db.AppDatabase/2.json`) via KSP during build.
2. Register `MIGRATION_1_2` in `AppDatabase.build(context)` to `ALTER TABLE transactions`, create indices, and `CREATE TABLE` for `import_batches` and `account_import_mappings`.
3. Verify migration and backup compatibility with unit tests before release; rollback of an imported batch is built directly into the UI via batch undo.
