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

## Decisions

7. **The component keeps which warehouse is open, not the container.** The container is looked up when something is done, so a player without a clan has no clan warehouse, and `Player.setClan` need
   not know about it.
8. **Rights are asked at every deposit and withdrawal,** by the rules that open the window. Whoever may look may not always withdraw: by default only the leader does. The window stays open on the client for as long as it likes, and a member can be dismissed meanwhile.
9. **An outdated window is no cheating.** The clan hall takes its fee and other members withdraw while the window is open. Nothing moves, and the player is told.
10. **A slice of its own, not a part of `item`.** The window needs the rights of a clan and the freight, and `item` must not know a clan. The containers stay in `item`. This changes the module
   table of [spec 003](../../../../../docs/specs/003-engine-core/wiring-layout.md#4-layout).
11. **The sorted list of High Five stays in its adapter.** The order is a matter of the window; the event carries the items.
12. **Opening a warehouse ends an exchange,** so `warehouse` calls `exchange`. The client does not tell when it closes the window, so "a warehouse is open" cannot be one of the conditions of decision 2.

## Threat model

The attacker is a player with a changed client who sends any packet at any time and may work together with the partner. The attacker wants an item twice, an item of a clan that has dismissed them, or a
partner who confirms something else than they saw. The world loop runs one command at a time, and the items of both sides move in one commit, so a crash leaves all of it or nothing. Out of
scope: persuading a partner to confirm a bad deal.
