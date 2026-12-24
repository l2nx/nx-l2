## Purpose

The yes-or-no window by which the server asks a player for a consent: to a resurrection, to being summoned, to opening a gate, to a proposal. What follows from a "yes" belongs to whoever asked. Here the server asks; what one player asks of
another (a party, a deal, a clan) is `game/player-request/player-request`.

Parent: `game/player-request`

## ADDED Requirements

### Requirement: An answer counts once, for the question asked

The server SHALL act on an answer only when it comes from the character that was asked, belongs to a question that is open, and comes in the time the question gave. It SHALL act on the first answer only. An answer up to 5 seconds late still counts: it was on its way when the window closed.

#### Scenario: Answered twice

- **WHEN** a client answers the same question twice with "yes"
- **THEN** the second answer does nothing

#### Scenario: Too late

- **WHEN** a client accepts a summon more than 5 seconds after its time has run out
- **THEN** the character stays where it is

#### Scenario: Nobody asked

- **WHEN** a client answers a question that was never put to its character
- **THEN** nothing happens

### Requirement: An answer belongs to the very question it was given to

The server SHALL give each question it puts to a player a number of its own and SHALL take an answer only for the question whose number it carries, also when several have the same text.

#### Scenario: Two windows with the same text

- **WHEN** a player who was asked whether to go on trading offline gets a proposal of marriage and answers "yes" to one of them
- **THEN** only that question is answered
- **AND** the other one can still be answered

#### Scenario: A window that a newer question has replaced

- **WHEN** a player answers a question after the same asker has put a newer one to it
- **THEN** nothing happens, and the newer one can still be answered

### Requirement: One question of each asker is open at a time

The server SHALL let a newer question take the place of an open one of the same asker, and SHALL keep the questions of different askers open beside each other.

#### Scenario: A summon beside a proposal

- **WHEN** a player who was asked for its hand is asked whether it wants to be summoned
- **THEN** it can still answer both

#### Scenario: Two summoners

- **WHEN** a second player offers to summon somebody who has not answered the first
- **THEN** only the second offer can be accepted
