# game/item/pet-inventory Specification

## Purpose

The items a pet carries: what its owner sees of them, how they move between the two, and what the pet uses or picks up on order. When a pet is hungry and what it eats is not covered here; other orders are `game/chronicle/summon-order`.

Parent: `game/item`

## Requirements

### Requirement: The owner sees what the pet carries

The server SHALL tell the owner's client all items of the pet when it is shown the pet, and from then on each change once in a pass, whatever moved the item: a gift, a take, a pickup, a meal, a skill, equipment.
Before the client is shown the pet and after the pet has left it SHALL be told nothing.

#### Scenario: The pet eats of a stack

- **WHEN** a pet eats two of five meals in one pass
- **THEN** its owner's client is told once that three are left

#### Scenario: The pet is called

- **WHEN** a pet is called that was sent away with items
- **THEN** its owner's client is told all of them

### Requirement: Items move between the player and the pet

A player of either client SHALL be able to give the pet an item or a part of a stack and to take it back, also from a dead pet. The move SHALL happen whole or not at all.

The server SHALL refuse it, and tell the player, when there is no pet, the player is too fast, there is no such item or fewer of it, or, when it is taken back, the slots, the load or the adena of the player are full. An open window of an enchant scroll SHALL be closed instead of the move.

#### Scenario: The pet has eaten meanwhile

- **WHEN** a player takes back five meals and the pet has four left
- **THEN** nothing moves, the player is told that the count is wrong, and is not punished

### Requirement: Not everything is given to a pet

The server SHALL refuse to give the pet an item, and tell the player, when

- the player trades, has a store open or a karma the settings forbid to trade with;
- the pet is dead, or its slots or its load are full;
- the item is augmented, a hero's, cannot be dropped, destroyed or traded, is the control item of the pet, or lies in an enchant window.

#### Scenario: The item that calls the pet

- **WHEN** a player gives the pet the item it is called with
- **THEN** the item stays with the player, and they are told

### Requirement: The pet uses and fetches items on order

The pet SHALL eat, drink, put on or take off an item of its bag on order, when the item is for pets, its conditions hold and it is ready again, and neither the pet nor its owner is dead.
It SHALL go for an item on the ground on order, unless it is dead, out of control or starving, or the item is a posted mercenary or the flag of a fortress siege. Every refusal SHALL be told.

#### Scenario: A starving pet

- **WHEN** a player sends a starving pet to an item
- **THEN** it stays, and the player is told that the pet starves
