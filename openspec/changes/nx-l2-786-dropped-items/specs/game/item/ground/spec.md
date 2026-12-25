## Purpose

Items that lie in the world: how long they lie there, what survives a restart of the server, and how many a character may leave behind. What a monster drops and who may take it first is not covered here, nor are cursed weapons, mercenary tickets and flags, which have rules of their own.

Parent: `game/item`

## ADDED Requirements

### Requirement: What a player lays down survives a restart

The server SHALL keep an item that a character or its pet has dropped or that a death has taken from it, where it lies, also over a restart. After a crash the item SHALL be there once: on the ground or in the bag it came from, never in both and never in neither.
The drops of monsters SHALL survive a restart only when `l2nx.loot.ground.monster-loot-saved` is on.

#### Scenario: A restart

- **WHEN** a character drops a sword, leaves the game, and the server restarts
- **THEN** the sword lies where it was dropped, and anybody may take it

#### Scenario: A crash before the save

- **WHEN** a character drops a sword and the server is killed before anything of it is saved
- **THEN** the sword is in the bag of the character and not on the ground

#### Scenario: What a monster left

- **WHEN** a monster has dropped a sword, `l2nx.loot.ground.monster-loot-saved` is off, and the server restarts
- **THEN** the sword is gone

### Requirement: What a player lays down vanishes after its time

The server SHALL take away what a character has laid down once `l2nx.loot.ground.laid-down-lifetime` of real time has passed, 7 days out of the box, whether the server ran or not. With `0` it SHALL lie there until somebody takes it. Templates of `ListOfProtectedItems` SHALL never be taken away.

#### Scenario: The time runs while the server is down

- **WHEN** a character drops a sword and the server is down from the second to the eighth day
- **THEN** the sword is not there any more

#### Scenario: A restart does not begin the time anew

- **WHEN** a sword has lain for six days and the server restarts
- **THEN** it vanishes one day later

### Requirement: Players leave only so much behind

A character SHALL drop nothing more while `l2nx.loot.ground.most-per-character` things that it has laid down lie in the world, 1,000 out of the box, and nobody SHALL drop anything into a region, a square of 2,048, where `l2nx.loot.ground.most-per-region` things of players lie, 250 out of the box. The server SHALL say why and change nothing.

> 🤖 Machine decision, 2026-12-24: 1,000 of a character and 250 in a region, instead of no limit. Not validated by a human.

#### Scenario: One too many

- **WHEN** 1,000 things of a character lie in the world and it drops one more
- **THEN** the item stays in its bag and the character is told why

#### Scenario: A full place

- **WHEN** 250 things of several characters lie in a region and another character drops something there
- **THEN** it is refused, and can drop it in the next region

### Requirement: What counts towards a limit is what lies there

A thing SHALL count from the moment it is laid down until somebody takes it or it vanishes, also over a new login of the character and a restart of the server. Each room of an instance SHALL count for itself. With `0` a limit SHALL be off.

#### Scenario: A new login does not help

- **WHEN** a character with 1,000 things in the world leaves the game, comes back and drops one more
- **THEN** it is refused

#### Scenario: Somebody takes one

- **WHEN** another character takes one of the 1,000 things
- **THEN** the first one can drop one more

### Requirement: What nobody could keep vanishes soon

What a death takes SHALL fall down also where no more may be laid down; there it SHALL vanish after the time of what a monster drops, and the dead SHALL be told so. Loot that a full bag has no room for SHALL stay the monster's and count towards no limit.

> 🤖 Machine decision, 2026-12-24: beyond a limit what a death takes lies there for the time of a monster's drop, instead of staying in the bag or lying for a week. Not validated by a human.

#### Scenario: A death in a full place

- **WHEN** a death takes a sword from a character where 250 things lie
- **THEN** the sword falls down, the character is told in how many minutes it vanishes, and anybody may take it until then

### Requirement: Whoever arrives sees what lies there in turns

The server SHALL show a client the characters around it before the things on the ground, each the nearest first, a part in each interval. What falls down while others still wait SHALL be shown at once. What is taken before its turn SHALL never be shown.

#### Scenario: A full market

- **WHEN** a character enters a place where 2,000 things lie
- **THEN** it sees the characters first, then the things from near to far
