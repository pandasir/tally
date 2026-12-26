# Spec Delta

## ADDED Requirements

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
