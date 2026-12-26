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

### Requirement: Archived accounts can be viewed and restored to active lists
The system SHALL expose archived fund accounts on the Accounts screen when any exist, displaying each archived account's historical balance and allowing the user to unarchive it back into active account lists and recording pickers.

#### Scenario: Restoring an archived account
- **WHEN** a user expands or opens the archived accounts section on the Accounts screen and taps restore on an archived bank card
- **THEN** the account's archived flag is cleared, it reappears in active asset/liability lists and recording pickers, and today's net worth snapshot is recalculated

### Requirement: Account detail displays balance metadata and single-account transactions
The system SHALL open a dedicated account detail screen when a user taps an active account card on the Accounts screen, showing its displayed balance (and credit card limit, available credit, and bill/due days for liability accounts), period inflow/outflow summary, transactions involving that account grouped by day, and an action to edit the account.

#### Scenario: Inspecting a bank account's ledger
- **WHEN** a user taps an active bank account on the Accounts screen
- **THEN** the account detail screen displays its balance, total inflow/outflow, and only non-deleted transactions referencing that account, with tapping a row opening transaction detail/edit

### Requirement: Liability accounts provide a one-tap repayment shortcut
The system SHALL provide a repayment action on liability accounts (both in the Accounts list card and inside the account detail screen) that opens transaction recording in transfer mode with that liability account preselected as the destination.

#### Scenario: Triggering one-tap credit card repayment
- **WHEN** a user taps repay on a credit card account
- **THEN** the recording screen opens in transfer mode with that credit card selected as the transfer destination and a distinct active fund account selected as the transfer source
