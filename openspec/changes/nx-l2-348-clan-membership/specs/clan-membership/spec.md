## Purpose

Who is in a clan: how somebody comes in, leaves and is expelled, and what the members see of their clan. The rights of a rank, wars, alliances and the growth of a clan are not part of it.

## ADDED Requirements

### Requirement: A player joins by an accepted invitation

The server SHALL bring a player into a clan only when they accept the invitation of a member whose rank may invite, and only when nothing stands against it at the moment of the answer: a penalty of the clan or of the player, another clan, a full or a missing subunit, the level and the class for the academy.

#### Scenario: The right is gone

- **WHEN** a player accepts an invitation and the inviter has lost the right to invite meanwhile
- **THEN** the player is in no clan, and is told that the invitation is no longer valid

### Requirement: Whoever leaves is gone from the clan and from the character at once

The server SHALL store the departure of a member in the clan and in the character together, whether they leave or are expelled, in the game or not. After a crash the member is in both or in neither.

#### Scenario: Expelled while away

- **WHEN** an officer expels a member who is not in the game and the server dies at any moment after that
- **THEN** the member either is in the clan as before, without a penalty for anybody, or is in no clan, and both penalties run

#### Scenario: The clan changes before the departure is stored

- **WHEN** the right of the officer is taken away, or the clan is dissolved, while the expulsion waits for another write
- **THEN** the expulsion leaves no trace

### Requirement: Leaving has a price

The server SHALL keep a player who has left or was expelled from joining a clan, and a clan that has expelled from taking anybody in, for the configured number of days. A member of the academy gets no such penalty. The leader can neither leave nor be expelled, and nobody can during a fight.

#### Scenario: The leader

- **WHEN** the leader of a clan wants to leave it
- **THEN** they stay, and are told that a leader cannot

### Requirement: Members see their clan as it is

The server SHALL show the members their clan and tell them when it or a member changes. Changes of one moment are told once.

#### Scenario: Many changes at once

- **WHEN** the reputation of a clan changes a hundred times in one pass of the world
- **THEN** each member in the game is told once, with the last value
