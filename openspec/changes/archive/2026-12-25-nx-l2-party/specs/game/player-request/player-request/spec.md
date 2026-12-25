## Purpose

What one player asks another for and waits for the answer to: who may ask whom, how long the question stands, and what ends it. What a request is about, and what follows from the answer, belongs to the capability it serves.

Parent: `game/player-request`

## ADDED Requirements

### Requirement: One request at a time

A player SHALL be part of at most one open request, as the one who asks or as the one who is asked, whatever it is about. The server SHALL tell an asking player whether they or the other one is busy.

#### Scenario: Asked twice

- **WHEN** a player is asked into a clan and somebody else asks them into a party before they answer
- **THEN** the second one is told that the player is busy, and the player sees one question

#### Scenario: Asking twice

- **WHEN** a player who waits for an answer asks somebody else
- **THEN** they are told that they still wait for an answer

### Requirement: An answer frees both at once

A request SHALL end with its answer, 15 seconds after it was asked, or when one of the two leaves the world. An answer that comes later, or to another request, SHALL have no effect.

#### Scenario: Declined

- **WHEN** the asked player declines
- **THEN** both can ask and be asked at once

#### Scenario: Back again

- **WHEN** the asking player leaves the world, enters it again and the other one accepts then
- **THEN** nothing happens

### Requirement: A blocked player keeps nobody busy

The server SHALL turn away a request of a player who is on the block list of the other one at once. Neither of them is busy afterwards.

#### Scenario: Asking a player who has blocked them

- **WHEN** a blocked player sends an invitation
- **THEN** they are told so, and the other one sees nothing and can be asked by others
