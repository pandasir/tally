# Spec Delta

## ADDED Requirements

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
