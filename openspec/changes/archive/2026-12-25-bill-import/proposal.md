# Proposal

## Why

Manual entry for every daily expense is tedious when most personal spending in China happens through Alipay and WeChat Pay. Adding local, offline bill import lets users bulk-import their official Alipay and WeChat transaction exports into Tally's double-entry ledger with automatic mapping, deduplication, and safe rollback.

## What Changes

- Add an offline bill import workflow supporting Alipay (`.csv`, password-protected `.zip`) and WeChat Pay (`.xlsx`, `.csv`, password-protected `.zip`) official bill exports without requiring network permissions.
- Map parsed bill rows into double-entry transactions (`EXPENSE`, `INCOME`, and well-known internal `TRANSFER` flows such as Yu'ebao, Lingqiantong, Huabei repayment, and credit card repayment), while filtering out closed/failed orders and highlighting refunds or ambiguous entries for user confirmation.
- Persist payment-method-to-account mappings locally and provide an interactive account-binding step for unrecognized payment methods (supporting binding to existing accounts or creating new ones) plus built-in category/merchant keyword rules.
- Implement two-tier deduplication: exact idempotent skipping by `(source, externalId)` order number, and fuzzy duplicate warnings for manual entries matching the same amount within ±5 minutes.
- Provide a preview-and-confirm UI flow before atomically writing imported transactions in a single database transaction, and track import batches so users can undo an entire batch (hard-deleting its transactions so the same bill can be re-imported cleanly).
- Migrate Room database from v1 to v2 with non-destructive schema migration, and extend JSON backup/restore to preserve import provenance, import batches, and saved account mappings while staying backward-compatible with existing v1 backups.

## Capabilities

### New Capabilities
- `bill-import`: Local parsing, double-entry semantic mapping, account/category resolution, deduplication, preview/confirmation, atomic persistence, and batch undo for Alipay and WeChat Pay bill exports.

### Modified Capabilities
- `backup-restore`: Preserve bill import provenance fields, import batch history, and saved payment-method account mappings across JSON backup and restore while remaining backward-compatible with older backups that omit them.

## Impact

- **Database (`app/src/main/java/com/tally/data/db/`)**: Room schema bump `v1 -> v2` with `Migration(1, 2)`, new columns on `transactions` (`source`, `externalId`, `importBatchId`) with unique index on `(source, externalId)`, plus new `import_batches` and `account_import_mappings` tables and DAOs.
- **Data / Import (`app/src/main/java/com/tally/data/importing/`)**: New package for archive/XLSX/CSV extraction, Alipay and WeChat parsers, mapping/deduplication engine, and import coordinator.
- **Backup (`app/src/main/java/com/tally/data/backup/`)**: Extend `BackupDtos`, `BackupManager`, and `BackupValidator` with optional fields for import metadata, batches, and account mappings.
- **UI & Navigation (`app/src/main/java/com/tally/ui/importing/`, `SettingsScreen.kt`, `AppNav.kt`, `AppContainer.kt`)**: Add bill import entry and recent batch undo list in Settings, plus the multi-step `BillImportScreen` route.
- **Dependencies (`gradle/libs.versions.toml`, `app/build.gradle.kts`)**: Add lightweight `net.lingala.zip4j:zip4j` for encrypted ZIP extraction (XLSX parsing will use Android's built-in `ZipInputStream` + `XmlPullParser` with zero extra dependencies).
