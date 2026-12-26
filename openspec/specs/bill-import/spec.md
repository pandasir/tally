# bill-import Specification

## Purpose

Defines offline import of official Alipay and WeChat Pay bill files into Tally's double-entry ledger, covering archive/spreadsheet extraction, semantic mapping, account and category resolution, deduplication, interactive preview, atomic persistence, and batch undo.

## Requirements

### Requirement: Official Alipay and WeChat bill formats are parsed offline
The system SHALL detect and parse official Alipay (`.csv` in GB18030/GBK or UTF-8) and WeChat Pay (`.xlsx` and UTF-8 `.csv`) bill exports locally without network access, and SHALL support extracting bills directly from plain or password-protected `.zip` archives.

#### Scenario: Importing a password-protected bill ZIP archive
- **WHEN** a user selects a password-protected `.zip` file exported from Alipay or WeChat Pay
- **THEN** the system prompts for the archive password, extracts the enclosed `.csv` or `.xlsx` bill file on success, and automatically detects the bill source

#### Scenario: Entering an incorrect ZIP password
- **WHEN** a user enters an incorrect password for an encrypted `.zip` archive
- **THEN** the system reports an invalid-password error and allows the user to retry without leaving temporary files or mutating ledger data

#### Scenario: Selecting an unsupported or unrecognized file
- **WHEN** a user selects a file whose format or table header does not match Alipay or WeChat Pay bill schemas
- **THEN** the system rejects the file with a clear error message and leaves existing ledger data untouched

### Requirement: Parsed bill rows map to double-entry ledger semantics
The system SHALL normalize parsed rows into double-entry candidates (`EXPENSE`, `INCOME`, or `TRANSFER`), automatically excluding closed or failed transactions, identifying well-known internal fund transfers, and flagging refunds or ambiguous non-income/expense rows for user confirmation.

#### Scenario: Closed or failed transactions are ignored
- **WHEN** a bill contains rows whose transaction status indicates a closed or failed order (such as `交易关闭`)
- **THEN** those rows are excluded from importable transactions and counted in the ignored summary

#### Scenario: Well-known internal fund transfers map to transfer transactions
- **WHEN** a bill contains a non-income/expense (`不计收支`) row representing a recognized internal transfer (such as Yu'ebao transfer, Lingqiantong transfer, Huabei repayment, credit card repayment, or wallet top-up/withdrawal) with identifiable source and destination accounts
- **THEN** the system classifies the row as a `TRANSFER` between the corresponding fund accounts

#### Scenario: Refund or ambiguous rows require user confirmation
- **WHEN** a bill contains a refunded transaction or an unrecognized `不计收支` row
- **THEN** the system flags it as needing confirmation in the preview list so the user can inspect, adjust, or skip it before committing

### Requirement: Payment methods and categories are resolved with persistent account mappings
The system SHALL resolve each row's payment method to an active fund account using saved mappings first and name matching second, SHALL prompt the user to bind or create accounts for any unrecognized payment methods before final confirmation, and SHALL persist confirmed bindings for future imports.

#### Scenario: Resolving an unrecognized payment method
- **WHEN** a parsed bill contains a payment method string (such as `招商银行信用卡(1234)`) that has no saved mapping and no exact active account match
- **THEN** the system presents the deduplicated list of unrecognized payment methods so the user can bind each to an existing active fund account or create a new account, and saves those bindings for subsequent imports

#### Scenario: Subsequent import reuses saved payment-method mappings
- **WHEN** the user later imports another bill from the same source containing a previously bound payment method
- **THEN** the system automatically maps it to the previously chosen active account without prompting again

#### Scenario: Category assignment falls back safely
- **WHEN** a bill row's platform category or merchant description does not match any built-in category rule
- **THEN** the system assigns the fallback `其他` category of the corresponding direction (`EXPENSE` or `INCOME`) and allows the user to change it in preview

### Requirement: Two-tier deduplication prevents duplicate ledger entries
The system SHALL skip rows whose `(source, externalId)` already exists in the ledger and SHALL flag rows that match an existing non-deleted transaction by identical amount within ±5 minutes as suspected duplicates.

#### Scenario: Re-importing an overlapping bill period
- **WHEN** a user imports a bill containing rows whose `(source, externalId)` were already imported in an active batch
- **THEN** those rows are automatically marked as exact duplicates and skipped so no duplicate transactions are created

#### Scenario: Detecting a suspected duplicate of a manual transaction
- **WHEN** a parsed row has a new order number but matches an existing non-deleted transaction with the same minor-unit amount and timestamp within ±5 minutes
- **THEN** the row is marked as a suspected duplicate and deselected by default in preview, while allowing the user to manually re-select it if it is a distinct purchase

### Requirement: Bill import preview and atomic persistence
The system SHALL present a reviewable preview with summary counts and per-row editing before writing anything to the database, and SHALL persist all selected transactions, postings, account mappings, and the import batch record within a single atomic database transaction.

#### Scenario: Editing and committing selected preview rows
- **WHEN** the user reviews the preview list, adjusts a row's category or selection state, and confirms import
- **THEN** only the selected rows are inserted as balanced zero-sum double-entry transactions inside one database transaction, and the current day's net worth snapshot is refreshed

#### Scenario: Database failure mid-import rolls back completely
- **WHEN** an error occurs while writing imported transactions or postings to the database
- **THEN** the transaction rolls back completely, no partial transactions or batch records are persisted, and the previous ledger state remains intact

### Requirement: Imported batches can be undone cleanly
The system SHALL record each completed import as a batch visible in settings and SHALL allow the user to undo an active batch by atomically hard-deleting all transactions belonging to that batch, marking the batch as undone, and refreshing the net worth snapshot.

#### Scenario: Undoing an import batch and re-importing the same bill
- **WHEN** a user taps undo on a completed import batch
- **THEN** all transactions and postings created by that batch are physically removed, the batch is marked as undone, net worth is recalculated, and re-importing the same bill file treats its order numbers as fresh rather than duplicates

### Requirement: All import batches remain visible and undoable in Settings
The system SHALL allow users to view the complete history of bill import batches (not capped at the five most recent batches) so older active batches can still be undone cleanly.

#### Scenario: Viewing and undoing an older import batch
- **WHEN** more than five import batches exist and the user expands the batch history in Settings
- **THEN** batches beyond the fifth are listed and active older batches offer the undo action

### Requirement: Saved payment-method account mappings can be viewed, rebound, and deleted
The system SHALL provide a payment-method mapping management screen reachable from Settings listing all saved mappings with their source platform, raw payment-method name, and target account, allowing users to rebind a mapping to another active fund account or delete it.

#### Scenario: Rebinding a misbound payment-method mapping
- **WHEN** a user selects a saved mapping, chooses a different active fund account, and confirms
- **THEN** the mapping is updated persistently so subsequent imports from that platform resolve to the newly chosen account

#### Scenario: Deleting a saved payment-method mapping
- **WHEN** a user deletes a saved mapping and confirms
- **THEN** the mapping is removed from local storage so subsequent imports containing that payment-method name prompt the user to bind it again
