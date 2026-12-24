## Purpose

What can be done to a door, a castle gate among them: blows, skills, repair and strengthening. Who may attack one and when it opens are not covered here. How a blow is decided is in `game/combat/attack`, how a skill is cast in `game/combat/cast`.

Parent: `game/world`

## ADDED Requirements

### Requirement: A damaged door stays damaged

A door SHALL NOT get HP back by itself.

#### Scenario: A pause in a siege

- **WHEN** attackers leave a gate at half of its HP for an hour and the siege goes on
- **THEN** the gate has half of its HP

### Requirement: Gates and walls are whole for the next siege

When a siege or a war of the territories begins, the gates and walls of the castle, the fort or the siegable hall SHALL be closed and have all of their HP, what was bought for them included.

#### Scenario: Damaged and not broken

- **WHEN** a siege ends while a gate has a third of its HP
- **THEN** the gate has all of its HP when the next siege begins

### Requirement: Only broken gates are put up in the middle of a siege

When a castle changes its owner during a siege, the server SHALL put up its broken gates and walls with half of their HP and leave the others as they are.

#### Scenario: The castle falls

- **WHEN** attackers take a castle whose outer gate is broken and whose inner gate is damaged
- **THEN** the outer gate stands with half of its HP, and the inner gate is as damaged as before

### Requirement: The owner commands the castle only in peace

During a siege of a castle and during a war of the territories the server SHALL let its owner neither open nor close a gate through the chamberlain, nor buy stronger gates or traps, nor send strangers out of the castle. The owner SHALL be told that this is not possible now.

#### Scenario: A war of the territories

- **WHEN** the owner asks the chamberlain for stronger gates during a war of the territories
- **THEN** nothing is sold, and the owner is told that this is not possible now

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
