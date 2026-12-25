# game/player-request/player-request Specification

## Purpose

What one player asks another for and waits for the answer to: who may ask whom, how long the question stands, and what ends it. What a request is about, and what follows from the answer, belongs to the capability it serves.

Parent: `game/player-request`

## Requirements

### Requirement: An open request keeps nobody from acting

An open request SHALL keep neither the asking nor the asked player from anything but another request.

#### Scenario: Asked in a fight

- **WHEN** a player who fights is asked for a duel, a friendship or an exchange
- **THEN** they go on attacking, and use automatic shots and social actions as before

#### Scenario: Items while an exchange is asked for

- **WHEN** a player who is asked for an exchange drops, destroys or enchants an item before they answer
- **THEN** they can, and the window that opens afterwards shows what they have then

### Requirement: The answer obeys the rules of the request

The server SHALL ask again when a request is accepted whether it is still allowed; for a couple gesture only whether the two are near each other. When it is not, nothing begins, and the accepting player learns that the request is no longer valid or why.

#### Scenario: The room has another owner

- **WHEN** a player accepts an invitation into a matching room whose owner is not the inviter any more
- **THEN** the player does not enter it

#### Scenario: One of the two leads no party any more

- **WHEN** an invitation into a command channel is accepted after one of the two has handed over the lead of their party
- **THEN** neither party joins a channel

### Requirement: Requests are limited

The server SHALL let one client ask eight times at once and then once in 3 seconds, whatever it asks for: eight is a whole party. Only a question that really opens counts. A player who was declined SHALL NOT ask the same player for anything for
10 seconds.

#### Scenario: A leader invites a party

- **WHEN** a leader invites eight players one after another, and each accepts
- **THEN** no invitation is refused for its haste

#### Scenario: A gesture while walking

- **WHEN** a player asks for a couple gesture while they walk
- **THEN** both are free until the walk ends and the other one sees the question

#### Scenario: Asking again after a refusal

- **WHEN** a player is declined and asks the same player again at once, for the same or for something else
- **THEN** the other one sees nothing, and the asking player is told to wait

#### Scenario: The one who declined asks

- **WHEN** the player who has declined asks the other one
- **THEN** the request opens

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

## Decisions

- **A request is a record of the slice it belongs to,** and its type says what it is about. Rejected: an enum of kinds, which knows every slice and cannot carry what was offered.
- **Both players carry the open request,** with the other one and the time it ends, which is looked at when somebody asks. Rejected: one table in a manager, which has to be cleaned by hand.
- **Whoever leaves the world ends the request:** the same character may be back within the time, and has asked for nothing.
- **An open request blocks nothing, not even deals with items.** What happens to an item while a question is open does no harm: the window reads the items when it opens, and an offer is checked again at the end. Rejected: keeping both from their items, because anybody nearby can ask again and again.
- **One limit for all requests.** Rejected: a limit for each kind, which a changed client would use up one after another.
- **A refusal is remembered by the player who declined,** for 10 seconds. Rejected: the block list for it, which a player has to fill by hand and which lasts.

## Out of scope

- Questions the server itself asks a player, a resurrection or a summons.

## Threat model

A player with a changed client who sends any packet at any time, two of them together, and somebody who asks again and again to keep another player from acting.
