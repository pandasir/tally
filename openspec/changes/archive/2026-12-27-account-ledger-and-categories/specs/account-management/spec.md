# Spec Delta

## ADDED Requirements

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
