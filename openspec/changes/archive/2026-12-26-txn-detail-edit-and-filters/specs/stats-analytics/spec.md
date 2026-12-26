# Spec Delta

## ADDED Requirements

### Requirement: Statistics category rows drill down into filtered transaction detail
The system SHALL allow users to tap a category row in the statistics category breakdown list to navigate directly to the Detail ledger filtered to that period, direction (`EXPENSE` or `INCOME`), and category.

#### Scenario: Tapping an expense category in month mode
- **WHEN** the user views the Statistics income/expense tab for December 2026 in month mode and taps the `餐饮` expense row
- **THEN** the system navigates to Detail pre-filtered to December 2026, kind `EXPENSE`, and category `餐饮`

#### Scenario: Tapping an income category in year mode
- **WHEN** the user views the Statistics income/expense tab for 2026 in year mode with `INCOME` selected and taps the `工资` row
- **THEN** the system navigates to Detail pre-filtered to full year 2026, kind `INCOME`, and category `工资`
