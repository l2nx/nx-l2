# game/item/attribute Specification

## Purpose

Attributes on weapons and armor: putting them on with attribute stones and having an NPC take them off. How much an attribute does in a fight is not covered here. Enchanting with a scroll is `game/item/enchant`.

Parent: `game/item`

## Requirements

### Requirement: An item takes only what its kind allows

A weapon SHALL carry one attribute. A piece of armor SHALL carry up to three, never two opposite ones, and the stone SHALL give it the defence against the attribute opposite to its own. An item that can have no attribute, and one that has no room for this one, SHALL be refused without a punishment and without a loss.

#### Scenario: A second attribute on a weapon

- **WHEN** a player uses a water stone on a weapon with fire
- **THEN** the weapon keeps fire, and the player is told that another attribute is there already

### Requirement: Stones are used up to the first failure

The server SHALL use one stone after another until one fails, the item has the most this kind of stone can give, or as many are used as the client has named. It SHALL take exactly the used ones, a failed one too. A client of High Five uses one at a time.

#### Scenario: The third one fails

- **WHEN** a player of the 557 client names ten stones and the third one fails
- **THEN** the power of two stones is added, three stones are gone and seven are left

#### Scenario: The most is reached

- **WHEN** the item reaches the most after four of ten stones
- **THEN** six stones are left

### Requirement: Not during a deal

The server SHALL refuse stones while a private store of the player is open. During an exchange it SHALL refuse them and cancel the exchange.

#### Scenario: During an exchange

- **WHEN** a player uses a stone on an item while an exchange is open
- **THEN** the exchange is cancelled, and no stone is taken

### Requirement: An NPC takes an attribute off

The server SHALL take one attribute off an item of grade S or above for adena, at the NPC that opened the window. The other attributes of the item SHALL stay. Without enough adena nothing SHALL change, and the player SHALL be told.

#### Scenario: One of three

- **WHEN** a player has one of the three attributes of a piece of armor taken off
- **THEN** the other two are still there
