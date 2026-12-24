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
