# game/item/warehouse Specification

## Purpose

Depositing items into a warehouse and withdrawing them: the own warehouse, the one of the clan and the freight of a character, at a warehouse keeper or in the fort of the clan, and sending items into the freight of another
character. How the containers are stored is not covered here.

Parent: `game/item`

## Requirements

### Requirement: Items are sent to another character of the account

The server SHALL send items into the freight of another character of the same account, whether that one is in the game or not, at the NPC that opened the window. It SHALL take a fee for each item and send all of them or none. An item that is worn or cannot be sent SHALL be refused.

#### Scenario: The freight of the receiver is full

- **WHEN** a player sends three items and the receiver has room for two
- **THEN** all three stay, no fee is taken, and the player is told

#### Scenario: Not one of the account

- **WHEN** a client names a character of another account
- **THEN** nothing is sent, and the player is told that there is no such character

### Requirement: A deal comes before a sending

The server SHALL refuse to send during an exchange, and by the settings to a player with karma, and SHALL say so. When the window of an enchant scroll is open, it SHALL close that window and send nothing. It SHALL punish none of these.

#### Scenario: An open enchant window

- **WHEN** a player sends items while the window of an enchant scroll is open
- **THEN** the enchant is cancelled, the items stay, and the player stays in the game
