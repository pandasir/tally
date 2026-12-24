# account-management Specification

## Purpose

Defines lifecycle and editing rules for ledger accounts, including type-boundary protection, signed balance adjustments, safe archiving of accounts with history, and duplicate save prevention.

## Requirements

### Requirement: Accounts with transaction history are archived rather than hard-deleted
The system SHALL archive an account instead of physically deleting it whenever the account has any associated transactions, preserving historical ledger entries and counterparty account balances; physical deletion SHALL only be performed when the account has no associated transactions.

#### Scenario: Removing an account that has recorded transactions
- **WHEN** a user requests to remove an account that participates in one or more transactions (including transfers with other accounts)
- **THEN** the account is marked as archived, hidden from active account lists and recording pickers, and all existing transactions and counterparty balances remain intact

#### Scenario: Deleting an account with no transactions
- **WHEN** a user requests to delete an account that has zero associated postings
- **THEN** the account is physically removed from the database

### Requirement: Existing accounts cannot switch across the asset and liability boundary
The system SHALL prevent an existing account from changing its type between an asset subtype and a liability subtype, while continuing to allow changes among asset subtypes.

#### Scenario: Editing an existing bank account
- **WHEN** a user opens the edit screen for an existing asset account (such as a bank card)
- **THEN** the user can switch it to another asset subtype (such as cash or investment) but cannot switch it to a liability type (such as credit card)

#### Scenario: Editing an existing credit card account
- **WHEN** a user opens the edit screen for an existing liability account
- **THEN** asset subtypes are not selectable for that account

### Requirement: Signed displayed balances round-trip cleanly during account editing
The system SHALL allow editing and saving an account whose displayed balance is negative (such as a credit card with overpayment or an overdrawn asset account) without failing validation, and SHALL only generate a balance adjustment when the displayed balance actually changes.

#### Scenario: Renaming a credit card with an overpayment balance
- **WHEN** a credit card has a negative displayed debt (overpayment) and the user edits only its name and taps save
- **THEN** the account name is updated successfully and no spurious balance adjustment transaction is created

#### Scenario: Adjusting an account balance to a negative value
- **WHEN** a user enters a valid negative decimal amount as the target displayed balance and saves
- **THEN** the system records a zero-sum balance adjustment against the equity account so the displayed balance matches the entered value

### Requirement: Account save prevents duplicate submissions
The system SHALL prevent duplicate account creations or duplicate balance adjustments when a user triggers save repeatedly while a save operation is already in flight.

#### Scenario: Double-tapping save while creating a new account
- **WHEN** a user taps save twice rapidly while creating a new account
- **THEN** only one account (and at most one opening balance adjustment) is created
