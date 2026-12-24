# game/combat/cast Specification

## Purpose

Using a skill: its start, its launch, its end and what interrupts it. A main cast keeps the creature from acting; a side cast is that of an item skill that runs beside other actions. Whom a skill hits and what it does is not
decided here. Hits with a weapon are in `game/combat/attack`.

Parent: `game/combat`

## Requirements

### Requirement: A thing without HP is no target of a skill

The server SHALL refuse a skill that needs a target while a thing without HP is selected, such as a sign, a throne, the flag pole of a fort or a ship, before the skill costs anything, and SHALL say that the target is invalid. Only the skill that takes a fort SHALL be cast at its flag pole.

#### Scenario: A sign is selected

- **WHEN** a player selects the sign of a town and uses a skill that does damage
- **THEN** nothing is cast, and the player is told that the target is invalid

### Requirement: The flag is raised by who stays at the pole

The skill that takes a fort SHALL take effect only when its caster is still near the pole and sees it at the end of the cast.

#### Scenario: The flag is up

- **WHEN** a leader of an attacking clan ends the cast at the pole
- **THEN** the fort belongs to their clan

## Decisions

- **The flag pole is a target of the skill that takes a fort,** because the caster must still be near it and see it at the end. Rejected: the caster as the target, which would make the distance always right.
- **Only that skill gives its effects to its caster.** Rejected: the caster whenever the target is no creature, which would turn a mistake in another skill into an effect on the caster.
