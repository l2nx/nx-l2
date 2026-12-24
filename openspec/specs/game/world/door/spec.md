# game/world/door Specification

## Purpose

What can be done to a door, a castle gate among them: blows, skills and repair. Who may attack one and when it opens are not covered here. How a blow is decided is in `game/combat/attack`, how a skill is cast in `game/combat/cast`.

Parent: `game/world`

## Requirements

### Requirement: A damaged door stays damaged

A door SHALL NOT get HP back by itself. It SHALL have its HP again only when it is put up anew.

#### Scenario: A pause in a siege

- **WHEN** attackers leave a gate at half of its HP for an hour and the siege goes on
- **THEN** the gate has half of its HP

### Requirement: A door takes damage and no effect of a creature

A skill SHALL be able to damage a door, to open one it is made for, and to show a hidden one. No heal, no buff, no debuff and no change of its place SHALL have an effect on a door.

#### Scenario: A debuff on a gate

- **WHEN** a player casts a skill at a gate that does damage and slows its target
- **THEN** the gate takes the damage, and nothing else happens to it

### Requirement: An area skill is aimed at a gate

The server SHALL let a skill that hits an area be aimed at a gate that may be attacked, and SHALL count the gate among those it hits.

#### Scenario: The cannon of a siege

- **WHEN** a Swoop Cannon in a siege is ordered to fire at a gate
- **THEN** the gate takes the damage
