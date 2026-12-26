# transaction-recording Specification

## Purpose

Defines double-entry transaction recording behavior across asset and liability accounts, including account selection, last-used defaults, amount expression parsing, and save idempotency.

## Requirements

### Requirement: Liability accounts are selectable for recording transactions
The system SHALL allow any active (non-archived) asset or liability account to be selected as the payment source for expenses, the destination for income, and either the source or destination for transfers.

#### Scenario: Record an expense paid by credit card
- **WHEN** a user selects the expense mode and opens the payment account picker
- **THEN** active liability accounts (such as credit cards, Huabei, and Baitiao) are listed alongside active asset accounts and can be saved as the payment source

#### Scenario: Record a credit card repayment as a transfer
- **WHEN** a user selects the transfer mode and opens the source and destination account pickers
- **THEN** active asset and liability accounts are selectable on both sides, allowing a transfer from a bank account to a credit card account to reduce debt

#### Scenario: Archived accounts are excluded from recording pickers
- **WHEN** an asset or liability account is archived
- **THEN** it does not appear as a selectable source or destination when recording new transactions

### Requirement: Default accounts ignore soft-deleted transactions and remain consistent on mode switches
The system SHALL determine default source and destination accounts for each transaction kind solely from active (non-deleted) transactions and active accounts, and rapid mode switches MUST NOT allow stale lookups to overwrite the currently selected mode's defaults.

#### Scenario: Soft-deleted transaction does not become the default
- **WHEN** the most recent expense transaction has been soft-deleted and the user opens or switches to expense mode
- **THEN** the default payment account and category are derived from the latest non-deleted expense transaction (or fallback active defaults if none exist)

#### Scenario: Rapid switching between transaction kinds
- **WHEN** a user switches rapidly from expense to income to transfer
- **THEN** the displayed source and destination accounts match the final selected mode (transfer) without being overwritten by earlier switches

### Requirement: Amount parsing rejects overflow and supports safe signed formatting
The system SHALL parse decimal amounts in minor units without integer overflow and reject inputs that exceed representable bounds.

#### Scenario: Excessively large decimal input is rejected
- **WHEN** a user enters a numeric string whose minor-unit representation would overflow a 64-bit signed integer
- **THEN** parsing returns invalid rather than silently wrapping to a negative or corrupted amount

### Requirement: Duplicate save submissions are prevented
The system SHALL prevent duplicate transactions from being created when a user triggers save repeatedly while a save operation is already in flight.

#### Scenario: Double-tapping save while recording
- **WHEN** a user taps the save button twice in rapid succession for a valid transaction
- **THEN** only one transaction is persisted to the ledger

### Requirement: Recording keypad supports both addition and subtraction expressions
The system SHALL provide both `+` and `-` operator keys on the custom recording keypad so users can compose and evaluate left-to-right addition and subtraction expressions without leaving the app.

#### Scenario: Entering a subtraction expression on the keypad
- **WHEN** a user enters `100`, taps `-`, enters `20.5`, and saves
- **THEN** the recorded transaction amount is `79.50` (`7950` minor units)

### Requirement: Recording and editing support optional payee and note metadata
The system SHALL allow users to enter, view, and edit optional payee (merchant) and note text when creating or editing a transaction, trimming blank values to null when persisted.

#### Scenario: Saving a transaction with payee and note
- **WHEN** a user records an expense with payee `星巴克` and note `拿铁`
- **THEN** both values are persisted with the transaction and appear when viewing or searching the transaction later

### Requirement: Existing transactions can be inspected and edited atomically
The system SHALL allow opening an existing non-deleted transaction in edit mode with its stored fields prefilled, atomically updating metadata and balanced zero-sum postings on save while preserving bill-import provenance (`source`, `externalId`, `importBatchId`), and SHALL display import source/order metadata read-only when present.

#### Scenario: Editing an imported expense preserves provenance
- **WHEN** a user opens an imported Alipay expense, changes its category, amount, and note, and taps save
- **THEN** the transaction metadata and postings are replaced atomically with a zero-sum pair, today's net worth snapshot is refreshed, and the original `source`, `externalId`, and `importBatchId` remain intact

#### Scenario: Inspecting a balance adjustment entry
- **WHEN** a user opens an existing `ADJUST` (balance adjustment) transaction from Detail
- **THEN** its account, amount, date, and note are shown read-only with a delete action, without rewriting it into an expense, income, or transfer

#### Scenario: Deleting a transaction from detail/edit view
- **WHEN** a user confirms deletion inside the transaction detail/edit screen
- **THEN** the transaction is soft-deleted, today's net worth snapshot is refreshed, and the screen closes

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
