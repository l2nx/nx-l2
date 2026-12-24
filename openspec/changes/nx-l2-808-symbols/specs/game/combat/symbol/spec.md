## Purpose

What a symbol does that a skill has put on the ground: whom it reaches, how long its effect stays and who answers for it. The skill that puts it there is a cast like any other, `game/combat/cast`.

Parent: `game/combat`

> 🤖 Machine decision, 2026-12-24: who counts as an ally, how long the curse stays and that the Anti-Summoning Field spares nobody follow the descriptions of the skills where the data were silent or said otherwise. Not validated by a human.

## ADDED Requirements

### Requirement: A symbol of help reaches the own side

A symbol that strengthens SHALL reach its owner, the owner's party, command channel, clan and alliance and whoever fights on the owner's side of a siege, with their summons, and nobody else.

#### Scenario: A stranger beside a clan mate

- **WHEN** a member of the owner's clan and a stranger stand in the area of a Symbol of Defense
- **THEN** the clan member gets its effect
- **AND** the stranger does not

### Requirement: A symbol of harm reaches enemies

A symbol that harms SHALL reach monsters and those players the owner may fight without forcing it, and SHALL spare the own side.

#### Scenario: A peaceful player

- **WHEN** a player with a PvP flag and one without stand in the area of Day of Doom
- **THEN** the one with the flag is cursed
- **AND** the peaceful one is not

#### Scenario: One side of a siege

- **WHEN** an attacker of a castle puts up Day of Doom among attackers and defenders
- **THEN** the defenders alone are cursed

### Requirement: The Anti-Summoning Field spares no servitor

The Anti-Summoning Field SHALL try to send away every servitor in its area, also those of the own side, except in a peace zone. Pets stay.

#### Scenario: The servitor of a stranger

- **WHEN** the servitor of a peaceful stranger stands in the area
- **THEN** it may be sent away
- **AND** the owner of the field gets a PvP flag

### Requirement: The effect ends outside the area

The effect of a symbol SHALL end within 7 seconds once its bearer has left the area, and whoever comes into the area SHALL get it with the next turn of the symbol.

#### Scenario: A curse

- **WHEN** a cursed player walks out of the area of Day of Doom
- **THEN** 7 seconds later the curse is gone

### Requirement: A symbol outlives its owner

A symbol SHALL go on after the death of its owner until its time is over, and a dead owner SHALL get no PvP flag for it.

#### Scenario: The owner falls

- **WHEN** the owner of a Day of Doom is dead and an enemy walks into its area
- **THEN** the enemy is cursed
- **AND** the owner has no PvP flag
