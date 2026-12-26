# Spec Delta

## ADDED Requirements

### Requirement: Archived accounts can be viewed and restored to active lists
The system SHALL expose archived fund accounts on the Accounts screen when any exist, displaying each archived account's historical balance and allowing the user to unarchive it back into active account lists and recording pickers.

#### Scenario: Restoring an archived account
- **WHEN** a user expands or opens the archived accounts section on the Accounts screen and taps restore on an archived bank card
- **THEN** the account's archived flag is cleared, it reappears in active asset/liability lists and recording pickers, and today's net worth snapshot is recalculated
