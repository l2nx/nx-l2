## Purpose

Who is in a clan: how somebody comes in, leaves and is expelled, and what the members see of their clan. The rights of a rank, wars, alliances and the growth of a clan are not part of it.

Parent: `game/clan`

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

### Requirement: A dissolved clan has no members at once

A clan that is dissolved SHALL lose all its members in one moment, so that nobody begins anything in its name any more. Nobody gets a penalty for it but the leader, who may not found a clan for the configured number of days.

#### Scenario: A member acts while the clan is dissolved

- **WHEN** a former member invites, declares war, registers for a siege or stores an item for the clan before its rows are deleted
- **THEN** they are treated as a player without a clan, and nothing is stored

### Requirement: Dissolving a clan does not stop the world

What the members lose with a dissolved clan, skills and the items it allowed, SHALL be worked off within the budget of the mass work. After that its residences are free and the items of its warehouse are destroyed, which nobody gets; its row goes last.

#### Scenario: Many clans at once

- **WHEN** the time of several clans has run out while the server was down
- **THEN** all of them are dissolved, and no pass of the world takes longer than its budget

#### Scenario: Killed in the middle

- **WHEN** the server dies after some of the members were stored without the clan
- **THEN** the clan is still to be dissolved after the start, and is
