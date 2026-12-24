# game/item/augmentation Specification

## Purpose

Putting options on a weapon or a piece of jewelry with a life stone, and taking them off again: which item and which stone go together, what it costs, and who serves the player. What an option does is not covered here.

Parent: `game/item`

## Requirements

### Requirement: The item and the life stone fit each other

The server SHALL augment only a weapon, a ring, an earring or a necklace of grade C or above that has no options yet. It SHALL refuse a fishing rod, an item of a hero, one that lasts for a time only, a common one, and by the settings a PvP item. The life stone SHALL be one for this kind of item, and the player SHALL have the level the stone asks for.

#### Scenario: Augmented already

- **WHEN** a player puts an augmented weapon into the window
- **THEN** they are told that it cannot be augmented again, and pay nothing

#### Scenario: A stone for a higher level

- **WHEN** a player takes a life stone for level 80 and is level 76
- **THEN** the stone is refused

### Requirement: A roll is paid and applied at once

A roll SHALL take one life stone and the gemstones of the item's grade and put the options on in the same step, for every client: nothing waits for a confirmation. When something of the price is missing, nothing SHALL change. An item the player wears SHALL be taken off.

#### Scenario: Too few gemstones

- **WHEN** a player rolls with a life stone and without enough gemstones
- **THEN** they are told that the augmentation failed, and keep the stone and the gemstones

#### Scenario: Another result

- **WHEN** a player does not like the options they got
- **THEN** they take them off first and roll again with another stone

### Requirement: Options are taken off for adena

The server SHALL take the options off an item for a price in adena that depends on its grade. When the player cannot pay, the options SHALL stay.

#### Scenario: Paid

- **WHEN** a player pays for the removal
- **THEN** the item has no options and can be augmented again

### Requirement: A blacksmith is near

A roll and a removal SHALL need a blacksmith near who offers it, whether or not the player has talked to one: a client may have the window open without a dialog. Without one the server SHALL refuse and say so.

#### Scenario: Walked away

- **WHEN** a player opens the window at a blacksmith, walks away and rolls
- **THEN** nothing is taken, and they are told that no blacksmith is near

### Requirement: A busy player does not augment

The server SHALL refuse a roll and a removal alike while the player has a private store or an exchange open, is dead, paralyzed or sitting, fishes, enchants an item or holds a cursed weapon. Every request SHALL be answered, a refused one with its reason.

#### Scenario: Taking options off while fishing

- **WHEN** a player who fishes asks to have the options taken off
- **THEN** the options stay, and the player is told that this is not possible while fishing

## Decisions

- **The rule of High Five holds for both clients:** a roll is applied at once, and a second one needs a removal first.
- **The blacksmith is looked for near the player,** not remembered from the last dialog: the 557 client may have the window open without one.
