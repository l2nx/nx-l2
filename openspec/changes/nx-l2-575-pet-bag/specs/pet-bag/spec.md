## ADDED Requirements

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

An open window of an enchant scroll is closed instead of the move. The move SHALL be refused, and the player told, in these cases:

| Refused         | When                                                                                                                                                                      |
| --------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| both directions | there is no pet, the player is too fast, there is no such item or fewer of it                                                                                             |
| giving          | the player trades, has a store open or a karma the settings forbid to trade with; the pet is dead; its slots or its load are full                                           |
| giving          | the item is augmented, a hero's, cannot be dropped, destroyed or traded, is the control item of the pet, or lies in an enchant window                                     |
| taking          | the slots, the load or the adena of the player are full                                                                                                                   |

#### Scenario: The pet has eaten meanwhile

- **WHEN** a player takes back five meals and the pet has four left
- **THEN** nothing moves, the player is told that the count is wrong, and is not punished

### Requirement: The pet uses and fetches items on order

The pet SHALL eat, drink, put on or take off an item of its bag on order, when the item is for pets, its conditions hold and it is ready again, and neither the pet nor its owner is dead.
It SHALL go for an item on the ground on order, unless it is dead, out of control or starving, or the item is a posted mercenary or the flag of a fortress siege. Every refusal SHALL be told.

#### Scenario: A starving pet

- **WHEN** a player sends a starving pet to an item
- **THEN** it stays, and the player is told that the pet starves
