# recycle-bin Specification

## Purpose

Lets users review soft-deleted transactions, restore accidentally removed entries back into the active ledger, permanently delete individual entries, or empty the recycle bin while keeping net worth snapshots consistent.

## Requirements

### Requirement: Recycle bin lists soft-deleted transactions from Settings
The system SHALL show a recycle bin entry in Settings with the count of currently soft-deleted transactions, and SHALL display deleted transactions ordered from most recently deleted to oldest.

#### Scenario: Viewing soft-deleted records in the recycle bin
- **WHEN** a user deletes one or more transactions and opens the recycle bin from Settings
- **THEN** each deleted transaction is listed with its category/title, account subtitle, amount, and deletion context

### Requirement: Deleted transactions can be restored to the active ledger
The system SHALL allow restoring a soft-deleted transaction so it reappears in Detail, Home, and Statistics and recalculates today's net worth snapshot.

#### Scenario: Restoring a soft-deleted expense
- **WHEN** a user taps restore on a deleted expense inside the recycle bin
- **THEN** the transaction is cleared of its deletion timestamp, disappears from the recycle bin, reappears in active ledger views, and updates net worth and statistics

### Requirement: Deleted transactions can be permanently removed or cleared
The system SHALL allow permanently hard-deleting a single deleted transaction or emptying the entire recycle bin after explicit confirmation, cascading deletion to its postings and recalculating today's net worth snapshot.

#### Scenario: Permanently deleting one recycled transaction
- **WHEN** a user chooses permanent delete on a recycled transaction and confirms
- **THEN** the transaction and its postings are removed permanently from the database and cannot be restored

#### Scenario: Emptying the recycle bin
- **WHEN** a user taps empty recycle bin and confirms the destructive action
- **THEN** all soft-deleted transactions and their postings are removed permanently while active transactions remain untouched
