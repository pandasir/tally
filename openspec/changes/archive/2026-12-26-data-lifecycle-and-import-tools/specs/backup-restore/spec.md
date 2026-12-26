# Spec Delta

## ADDED Requirements

### Requirement: Local automatic backups can be restored or shared directly from Settings
The system SHALL allow users to tap any local automatic backup file listed in Settings to either restore the ledger from that file (after explicit destructive confirmation and full payload validation) or share/export the JSON file via the system share sheet.

#### Scenario: Restoring from a local automatic backup file
- **WHEN** a user taps a local backup row in Settings, selects restore, and confirms replacement
- **THEN** the system validates the JSON payload and atomically replaces the ledger with that backup's contents

#### Scenario: Sharing a local automatic backup file
- **WHEN** a user taps a local backup row in Settings and chooses share
- **THEN** the system launches the share chooser with that backup file granted temporary read permission
