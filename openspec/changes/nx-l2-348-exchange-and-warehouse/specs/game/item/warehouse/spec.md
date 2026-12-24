## Purpose

Depositing items into a warehouse and withdrawing them: the own warehouse, the one of the clan and the freight of a character, at a warehouse keeper or in the fort of the clan, and sending items into the freight of another
character. How the containers are stored is not covered here.

Parent: `game/item`

## ADDED Requirements

### Requirement: The right is asked every time

The server SHALL ask at every deposit and every withdrawal, not only when the window opens, whether the character may use this warehouse now and stands at its keeper; by the settings karma forbids it. The clan warehouse needs a clan of level 1; to withdraw needs the clan
leader, or the right to the warehouse when the setting lets members withdraw.

#### Scenario: Dismissed with an open window

- **WHEN** a character has the window of the clan warehouse open, is dismissed from the clan and withdraws an item
- **THEN** the item stays in the warehouse

### Requirement: An outdated window is not punished

When a character withdraws more than the warehouse holds at that moment, the server SHALL move nothing and tell the character. It SHALL NOT punish them.

#### Scenario: The clan hall has taken its fee

- **WHEN** the clan leader has the window open, the fee of the clan hall is taken from the clan warehouse, and the leader withdraws the amount the window shows
- **THEN** nothing moves, the leader is told, and stays in the game

### Requirement: Expired items are not offered

When a window to withdraw opens, the server SHALL first remove the items whose time has run out from that warehouse, wherever the window is opened.

#### Scenario: The vault of a fort

- **WHEN** the clan warehouse holds an expired item and a member opens it at the foreman of the fort
- **THEN** the item is gone and not in the list

### Requirement: All of it or nothing

The server SHALL move everything a deposit or a withdrawal names or nothing of it, together with the fee of a deposit. It moves nothing when room, weight, the adena limit or the fee stand against it. Items
that may not be deposited are left out, and no fee is taken for them.

#### Scenario: Too heavy

- **WHEN** a character withdraws five items and could carry only four
- **THEN** all five stay in the warehouse
