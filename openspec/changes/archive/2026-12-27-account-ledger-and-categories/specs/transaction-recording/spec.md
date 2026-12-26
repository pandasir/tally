# Spec Delta

## ADDED Requirements

### Requirement: Archived categories are excluded from new recording pickers
The system SHALL exclude archived expense and income categories when recording new transactions, while preserving an already-bound archived category when editing an existing transaction.

#### Scenario: Recording after archiving a category
- **WHEN** an expense category is archived and the user opens the recording screen in expense mode
- **THEN** the archived category is omitted from the category grid

#### Scenario: Editing a transaction that uses an archived category
- **WHEN** a user opens an existing transaction whose category was later archived
- **THEN** that bound archived category remains selected and savable while editing the transaction

### Requirement: Recording supports preselected transfer destination accounts
The system SHALL accept an optional preselected destination account when opening transaction recording in transfer mode, automatically choosing a distinct active source account if needed.

#### Scenario: Opening transfer mode for credit card repayment
- **WHEN** recording opens in transfer mode with a credit card destination ID
- **THEN** the transfer destination is set to that credit card and the transfer source defaults to a different active fund account
