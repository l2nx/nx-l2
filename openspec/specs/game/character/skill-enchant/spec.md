# game/character/skill-enchant Specification

## Purpose

Enchanting a skill of a character along its enchant routes: who can do it, the four kinds, what each costs and how it ends. Learning a skill and enchanting items are not covered here.

Parent: `game/character`

## Requirements

### Requirement: Only a learned skill is enchanted

The server SHALL let a character after its third class transfer, from level 76 on, enchant a skill it has learned, not one that an item or a transformation gives. It SHALL refuse all four kinds alike while the character fights, casts, is transformed, is on board of a vehicle, sells buffs, or has a private store or an exchange open. Every refusal SHALL be answered.

#### Scenario: Buffs for sale

- **WHEN** a player who sells buffs asks to change the route of a skill
- **THEN** nothing changes, and they are told that it is not possible now

### Requirement: Each kind ends in its own way

| Kind | Success | Failure |
| --- | --- | --- |
| normal | one step on | the skill loses every enchant |
| safe, for a higher price | one step on | nothing changes |
| untrain | one step back, always | none |
| route change | the same step of another route, or up to three steps lower, always | none |

The server SHALL offer these four kinds and no other.

#### Scenario: A safe enchant fails

- **WHEN** a safe enchant of a skill at +5 fails
- **THEN** the skill is still at +5, and the price is paid

#### Scenario: The route is changed at the first step

- **WHEN** a player changes the route of a skill at +1
- **THEN** the skill is at +1 of the other route

### Requirement: A step that does not exist is refused

The server SHALL refuse a step behind the last one of a route, and one that is not the next, before anything is paid, and SHALL show no price for it.

#### Scenario: The end of a route

- **WHEN** a player asks for one step more after the last one
- **THEN** the skill keeps its enchant, and nothing is paid

### Requirement: The price is paid as a whole

The server SHALL take SP, adena and, where one is needed, the book together, or nothing of it. Untraining SHALL give 80 % of the SP of the step back and still cost adena and, by the settings, a book.

#### Scenario: Without the book

- **WHEN** a player has SP and adena for a safe enchant and no book
- **THEN** nothing is taken, and they are told that something is missing
