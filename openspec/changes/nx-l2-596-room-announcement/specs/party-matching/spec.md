## ADDED Requirements

### Requirement: The owner announces its room to everybody online

The owner of a party room that is not full SHALL be able to announce it to everybody online, once a minute, unless it may not shout. One announcement SHALL go out in five seconds and twelve at most SHALL wait; whoever is too early or too many SHALL be told to try again later. Who ignores the owner SHALL NOT read it.

#### Scenario: Too early

- **WHEN** the owner announces a room again within a minute, also after a new login
- **THEN** nobody reads it, and the owner is told

#### Scenario: Another owner

- **WHEN** the owner leaves the room while its announcement waits
- **THEN** it does not go out

#### Scenario: A player of High Five

- **WHEN** a room is announced
- **THEN** a player with a High Five client reads a shout of the owner with the title, the levels and the places, in the language of the reader
