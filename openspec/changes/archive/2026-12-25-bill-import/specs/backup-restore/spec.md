# Spec Delta

## ADDED Requirements

### Requirement: Bill import metadata, batches, and account mappings are preserved across backup and restore
The system SHALL include transaction import provenance (`source`, `externalId`, `importBatchId`), import batch history, and saved payment-method account mappings in exported JSON backups, restore them atomically when present, and remain backward-compatible with older backups that omit these fields.

#### Scenario: Round-trip backup and restore preserves deduplication and account mappings
- **WHEN** a user imports an Alipay or WeChat bill, exports a JSON backup, and restores from that backup
- **THEN** all transaction provenance fields, import batches, and saved payment-method account mappings are restored, and re-importing the same bill continues to skip already-imported order numbers

#### Scenario: Restoring an older backup without bill import fields
- **WHEN** a user restores a valid version-1 JSON backup created before bill import was introduced
- **THEN** accounts, transactions, postings, and net worth snapshots restore cleanly with import provenance defaulting to null and import batches and account mappings defaulting to empty
