## Purpose

The yes-or-no window by which the server asks a player for a consent: to a resurrection, to being summoned, to opening a gate, to a proposal. What follows from a "yes" belongs to whoever asked. Here the server asks; what one player asks of
another (a party, a deal, a clan) is `player-request`.

## ADDED Requirements

### Requirement: An answer counts once, for the question asked

The server SHALL act on an answer only when it comes from the character that was asked, belongs to a question that is open, and comes in the time the question gave. It SHALL act on the first answer only.

#### Scenario: Answered twice

- **WHEN** a client answers the same question twice with "yes"
- **THEN** the second answer does nothing

#### Scenario: Too late

- **WHEN** a client accepts a summon after its time has run out
- **THEN** the character stays where it is

#### Scenario: Nobody asked

- **WHEN** a client answers a question that was never put to its character
- **THEN** nothing happens

### Requirement: One question does not push away another of a different kind

The server SHALL keep questions of different kinds open beside each other.

#### Scenario: A summon during a resurrection

- **WHEN** a dead character that was offered a resurrection is asked whether it wants to be summoned
- **THEN** it can still accept the resurrection
