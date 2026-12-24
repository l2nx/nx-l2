## Purpose

What the client of a player knows of its quests: the list with the steps, the mark of a quest, the kills it counts, and giving a quest up. What a quest asks for and gives is not covered here.

Parent: `game/client-view`

## ADDED Requirements

### Requirement: The client knows the quests of its player

The server SHALL tell the client all started quests with their steps when the character enters the world, when a quest starts, moves to another step or ends, and when the
client asks.

#### Scenario: A step

- **WHEN** a quest moves to another step
- **THEN** the client is told the whole log, and then the mark of that quest

#### Scenario: A custom script

- **WHEN** a script that is no quest of the client keeps a state
- **THEN** it is not in the log

### Requirement: A player gives a quest up

A player SHALL be able to abandon a started quest. Its quest items are taken and its progress is forgotten, so it can be started again.

#### Scenario: A quest the player never started

- **WHEN** the client asks to abandon a quest the player never started, or a number no quest has
- **THEN** nothing happens

#### Scenario: A completed quest

- **WHEN** the client asks to abandon a quest that is completed
- **THEN** it stays completed
