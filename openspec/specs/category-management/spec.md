# category-management Specification

## Purpose

Lets users customize expense and income categories by adding new categories, renaming existing ones, reordering display order, and archiving or restoring categories without breaking historical ledger records or statistics.

## Requirements

### Requirement: Users can create and rename expense and income categories
The system SHALL provide a category management screen reachable from Settings where users can switch between expense and income categories, add new non-empty categories, and rename existing categories without changing their historical links.

#### Scenario: Creating a new expense category
- **WHEN** a user opens category management, selects expense, enters `宠物`, and confirms
- **THEN** the new `宠物` category is saved, appears in the category list, and becomes selectable when recording new expenses

#### Scenario: Renaming an existing category preserves history
- **WHEN** a user renames `餐饮` to `吃喝`
- **THEN** historical transactions and statistics referencing that category ID reflect the updated name `吃喝`

### Requirement: Categories can be reordered persistently
The system SHALL allow users to move active categories up or down inside their direction (`EXPENSE` or `INCOME`) and persist the resulting order so recording pickers and category lists reflect the new sequence.

#### Scenario: Moving a category up in the order
- **WHEN** a user moves the second expense category up one slot
- **THEN** its sort order swaps with the first category and the new order persists across restarts

### Requirement: Categories with history are archived instead of deleted
The system SHALL archive categories rather than hard-deleting them, keeping historical transactions and statistics intact while hiding archived categories from new recording pickers, and SHALL allow restoring archived categories later.

#### Scenario: Archiving and restoring a category
- **WHEN** a user archives a category and later taps restore in the archived categories section
- **THEN** the category is hidden from new recording pickers while archived, remains visible on historical records and statistics, and returns to pickers once restored
