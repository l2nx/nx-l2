## Purpose

Where a click on the ground leads a player when something stands in between, and when the walk begins. The way is looked for beside the world, so nobody waits for the way of somebody else.
How monsters and summons find their way is the table of `docs/specs/001-project-design.md` §7. Walking by keys, swimming and flying look for no way and are not part of it.

Parent: `game/character`

## ADDED Requirements

### Requirement: A click leads around an obstacle

The server SHALL lead a player who clicks on the ground straight to the place when the straight way is open, around the obstacle when a way leads there, and as far as the straight way is open when none does.

#### Scenario: Nothing in between

- **WHEN** a player clicks on a place and nothing stands in between
- **THEN** the walk begins at once, without a search

#### Scenario: A wall in between

- **WHEN** a wall stands between the player and the place, and a way leads around it
- **THEN** the player walks around the wall to the place

#### Scenario: No way

- **WHEN** no way leads to the place
- **THEN** the player walks towards it and stops before the obstacle

### Requirement: The newest click counts

While the way of a click is looked for, a newer click SHALL replace it. The player MUST NOT set off to the place of the older one.

#### Scenario: Two clicks

- **WHEN** a player clicks behind a wall and then on another place before the walk has begun
- **THEN** the player walks to the second place and never towards the first

#### Scenario: Still on the walk before

- **WHEN** a player who walks clicks behind a wall
- **THEN** the player goes on along the walk before, up to its next turn, until the new way is known, and takes it from where it is by then

### Requirement: A walk nobody wants any more does not begin

A walk whose way was looked for SHALL NOT begin when the player meanwhile stopped, was teleported, died, sat down, left the game or began an attack or a cast that takes time. A toggle and a skill without a time to cast let it begin.

#### Scenario: Teleported meanwhile

- **WHEN** a player clicks behind a wall and is teleported before the way is known
- **THEN** the player stands at the place it was teleported to

#### Scenario: A cast meanwhile

- **WHEN** a player clicks behind a wall and begins a cast that takes time before the way is known
- **THEN** the cast goes on and no walk begins

### Requirement: A door counts as it is when the player comes to it

A closed door or a fence SHALL stop a player before it, also when it closed while the way was looked for or during the walk.

#### Scenario: The gate closes meanwhile

- **WHEN** a player clicks behind an open gate, and it closes before the way is known
- **THEN** the player walks up to the gate and stops before it

### Requirement: Nobody waits for the way of somebody else

The world SHALL go on while ways are looked for. A player has at most one click that waits for its way, and may ask for five ways at once and two a second after that. When 256 clicks wait already, a click SHALL be answered at
once: the player walks as far as the straight way is open.

#### Scenario: Many at once

- **WHEN** 100 players click behind a wall at the same moment
- **THEN** hits, casts and walks of everybody else go on as without these clicks

#### Scenario: Too many wait

- **WHEN** 256 clicks wait and another player clicks behind a wall
- **THEN** that player walks towards the place at once and stops before the wall

### Requirement: A click is always answered

A click whose way could not be looked for because of an error SHALL be treated as one without a way.

#### Scenario: The search fails

- **WHEN** a player clicks behind a wall and the search fails
- **THEN** the player walks towards the place and stops before the wall
- **AND** the next click is searched as usual
