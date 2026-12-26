# backup-restore Specification

## Purpose

Defines full-ledger JSON backup export and atomic, validated restoration so users can safely back up and recover accounts, transactions, postings, and net worth snapshots without risking data loss.

## Requirements

### Requirement: Backup restoration is atomic
The system SHALL clear existing ledger data and insert imported backup data within a single database transaction so that any failure during restoration rolls back completely and preserves the previous ledger state.

#### Scenario: Restoration fails mid-import
- **WHEN** an import operation encounters a database error while inserting imported records
- **THEN** the transaction is rolled back and all pre-existing accounts, transactions, postings, and snapshots remain intact

### Requirement: Backup payloads are validated before mutating local data
The system SHALL validate the decoded backup payload before clearing or writing any database tables, rejecting unsupported schema versions, empty account lists, unknown account or transaction types, broken foreign-key references, and transactions whose postings do not sum to zero.

#### Scenario: Importing an empty or malformed JSON object
- **WHEN** a user selects a JSON file containing `{}` or an empty account list
- **THEN** the system rejects the import with an error message and leaves existing ledger data untouched

#### Scenario: Importing a backup with unbalanced postings or missing account references
- **WHEN** a user selects a backup file containing a transaction whose postings do not sum to zero or a posting referencing a non-existent account or transaction
- **THEN** the system rejects the import with an error message and leaves existing ledger data untouched

#### Scenario: Importing a backup with an unknown account or transaction kind
- **WHEN** a user selects a backup file containing an unrecognized account type or transaction kind string
- **THEN** the system rejects the import instead of silently coercing it to a fallback type

### Requirement: Net worth snapshots and system equity account are preserved across backup and restore
The system SHALL include net worth snapshots in exported JSON backups, restore them when present while remaining compatible with older backups that omit them, and ensure the system equity account exists after restoration.

#### Scenario: Round-trip backup and restore with net worth snapshots
- **WHEN** a user exports a backup and later restores it
- **THEN** all accounts, transactions, postings, and net worth snapshots are restored, and balance adjustments remain functional

#### Scenario: Restoring an older backup without snapshots or equity account
- **WHEN** a user imports a valid version-1 backup file that omits the snapshots field and has no equity account
- **THEN** the accounts, transactions, and postings are restored cleanly, snapshots default to empty, and the system creates the equity account automatically

### Requirement: Bill import metadata, batches, and account mappings are preserved across backup and restore
The system SHALL include transaction import provenance (`source`, `externalId`, `importBatchId`), import batch history, and saved payment-method account mappings in exported JSON backups, restore them atomically when present, and remain backward-compatible with older backups that omit these fields.

#### Scenario: Round-trip backup and restore preserves deduplication and account mappings
- **WHEN** a user imports an Alipay or WeChat bill, exports a JSON backup, and restores from that backup
- **THEN** all transaction provenance fields, import batches, and saved payment-method account mappings are restored, and re-importing the same bill continues to skip already-imported order numbers

#### Scenario: Restoring an older backup without bill import fields
- **WHEN** a user restores a valid version-1 JSON backup created before bill import was introduced
- **THEN** accounts, transactions, postings, and net worth snapshots restore cleanly with import provenance defaulting to null and import batches and account mappings defaulting to empty

### Requirement: Local automatic backups can be restored or shared directly from Settings
The system SHALL allow users to tap any local automatic backup file listed in Settings to either restore the ledger from that file (after explicit destructive confirmation and full payload validation) or share/export the JSON file via the system share sheet.

#### Scenario: Restoring from a local automatic backup file
- **WHEN** a user taps a local backup row in Settings, selects restore, and confirms replacement
- **THEN** the system validates the JSON payload and atomically replaces the ledger with that backup's contents

#### Scenario: Sharing a local automatic backup file
- **WHEN** a user taps a local backup row in Settings and chooses share
- **THEN** the system launches the share chooser with that backup file granted temporary read permission
