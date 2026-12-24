# game/item/enchant Specification

## Purpose

Raising the enchant level of an item with an enchant scroll: what goes into the window, how an enchant can end and what it costs. Attributes are `game/item/attribute`, enchanted skills are `game/character/skill-enchant`.

Parent: `game/item`

## Requirements

### Requirement: An enchant ends in one of four ways

A success SHALL raise the enchant level by one. What a failure does SHALL depend on the scroll:

| Scroll | After a failure |
| --- | --- |
| safe | the item keeps its level |
| blessed | the level is 0 |
| any other | the item is destroyed, and the player gets crystals if it can be crystallized |

A worn item whose level falls to 0 or that is destroyed SHALL be taken off.

#### Scenario: A blessed scroll

- **WHEN** an enchant of a +5 weapon with a blessed scroll fails
- **THEN** the weapon is +0 and in the inventory

#### Scenario: An ordinary scroll

- **WHEN** an enchant of a +5 weapon with an ordinary scroll fails
- **THEN** the weapon is gone, and the player has crystals of its grade

### Requirement: A refused enchant costs nothing

The server SHALL decide whether an enchant is possible before it takes anything, and SHALL then take one scroll and the support item, if there is one. The scroll SHALL be one for this item, and the support item SHALL fit both. A refused enchant SHALL close the window and SHALL NOT be punished.

#### Scenario: Before the bar is full

- **WHEN** a client of High Five asks for the enchant before the bar in its window is full
- **THEN** the enchant is cancelled, and the player keeps the scroll and stays in the game

#### Scenario: A store is open

- **WHEN** a player opens a private store and asks for the enchant from a window that is still open
- **THEN** nothing is enchanted, and they are told why

### Requirement: The next enchant without another use of the scroll

Where the window of a client stays open after an enchant, the server SHALL enchant the next item with the same scrolls. It SHALL then ask of the player what using the scroll asks for, and half a second between two enchants.

#### Scenario: Stunned in between

- **WHEN** a player of the 557 client is stunned after one enchant and asks for the next one
- **THEN** it is refused, and no scroll is taken

## Out of scope

- The windows only the 557 client has: a series of enchants, points, joining two items.
