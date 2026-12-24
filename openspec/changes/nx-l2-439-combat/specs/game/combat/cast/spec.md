## Purpose

Using a skill: its start, its launch, its end and what interrupts it. A main cast keeps the creature from acting; a side cast is that of an item skill that runs beside other actions. Whom a skill hits and what it does is not
decided here. Hits with a weapon are in `game/combat/attack`.

Parent: `game/combat`

## ADDED Requirements

### Requirement: A cast ends once

The server SHALL end every cast exactly once, as finished, cancelled by the caster or interrupted, and SHALL tell everybody who sees the caster when it was cancelled or interrupted.

#### Scenario: A stun

- **WHEN** a character is stunned in the middle of a cast
- **THEN** the cast is interrupted and the skill does not hit
- **AND** everybody who sees the character is told that the cast has ended

### Requirement: A side cast stops neither an attack nor a walk

The server SHALL let a creature go on attacking and walking while a side cast runs.

#### Scenario: Attack during a side cast

- **WHEN** a character that attacks a monster uses an item skill with a cast time of 4 seconds
- **THEN** it goes on with the next swing while the skill is cast

#### Scenario: Arrival during a side cast

- **WHEN** a character reaches the target it walks to while a side cast runs
- **THEN** it attacks the target

### Requirement: An item skill does not wait for another one

While a side cast runs, the server SHALL carry out an item skill without a cast time at once, and SHALL refuse one with a cast time before its item is spent.

#### Scenario: A potion

- **WHEN** a character drinks a potion while a scroll is being cast beside its other actions
- **THEN** the potion works at once and the scroll goes on

#### Scenario: A second scroll

- **WHEN** a character uses a second scroll with a cast time while the first is being cast
- **THEN** the second one is refused and stays in the inventory

### Requirement: A skill on the ground hits the point it was cast at

The server SHALL keep the point of a ground skill with its cast, and SHALL show it with that cast only.

#### Scenario: The next skill

- **WHEN** a character casts a skill on a monster after one on the ground
- **THEN** the second cast is shown without a point on the ground

### Requirement: A skill at a crowd hits its targets in turns

When a skill hits more than 20 targets, the server SHALL decide at once whom it hits and SHALL then hit them one after another, the nearest first, without holding up the world. A target whose turn comes later SHALL be hit wherever
it has walked and even if the caster has died since, and SHALL be spared if it has died, been teleported, or reached a peace zone from a playable caster, or if the caster has left the game.

#### Scenario: The boss dies first

- **WHEN** a boss hits a crowd and dies before the turn of the last one
- **THEN** the last one still takes the damage

#### Scenario: A logout

- **WHEN** a player who was hit leaves the game before its turn
- **THEN** it takes the damage before it leaves

### Requirement: A client knows its cooldowns

The server SHALL tell a client which of its skills are on cooldown, with the whole and the remaining time, when the character enters the world and when the client asks.

#### Scenario: Back in the game

- **WHEN** a character enters the world with a skill whose cooldown has 5 minutes left
- **THEN** its client shows the skill as unavailable for 5 minutes

### Requirement: A player gets rid of its own effects

The server SHALL take an effect off when the player clicks its icon, on the player itself and on its summon, unless the effect that is there is a debuff, a transformation, cannot be dispelled, stays after death, or is a dance and the server does not
allow it. The level a client names SHALL NOT matter.

#### Scenario: A debuff

- **WHEN** a client asks to take a debuff off
- **THEN** the debuff stays

#### Scenario: Somebody else

- **WHEN** a client asks to take an effect off another player
- **THEN** nothing happens
