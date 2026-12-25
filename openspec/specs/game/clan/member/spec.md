# game/clan/member Specification

## Purpose

Who is in a clan: how somebody comes in, leaves and is expelled, and what the members see of their clan. The rights of a rank, wars, alliances and the growth of a clan are not part of it.

Parent: `game/clan`

## Requirements

### Requirement: The leader hands the clan over

The server SHALL let only the leader name another member who follows them, and SHALL refuse a member of the academy. The change SHALL be one save, whether the two are in the game or not. A former leader SHALL have the rank they had before they led.

#### Scenario: The named member is away

- **WHEN** the time of the change comes and the named member is not in the game
- **THEN** they lead the clan, and have the rights of the leader when they enter

#### Scenario: The named member has left

- **WHEN** the named member leaves the clan before the change
- **THEN** the clan keeps its leader, and nobody is named any more

#### Scenario: Killed in between

- **WHEN** the server dies while the leader changes
- **THEN** after the start one of the two leads the clan, and the other has their own rank

### Requirement: Titles are given by right

The server SHALL let a member with the right to it give a title to a member of their clan who is in the game, from clan level 3 on. A noble SHALL be able to change their own without a clan.

#### Scenario: Without the right

- **WHEN** a member without the right names another member and a title
- **THEN** nothing changes, and they are told so

### Requirement: A clan is stored with its founder

The server SHALL store a new clan and the membership of its founder in one commit, and SHALL show the clan to nobody before it. Until then the founder SHALL be able to join no other clan.

#### Scenario: Killed in between

- **WHEN** the server dies at any moment while a clan is founded
- **THEN** after the start there is a clan led by its founder, or no clan and a free name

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

### Requirement: A clan asks for its dissolution again only after a wait
The server SHALL refuse a request for the dissolution of a clan until the configured time after the previous request is over, also when the leader has taken that one back. A refused request SHALL NOT cost the leader experience. The wait SHALL count from the previous request, not from the day it was taken back, and SHALL outlive a restart.

#### Scenario: Asked again after taking it back

- **WHEN** the leader takes a request back on its sixth day and asks again at once, with a wait of seven days
- **THEN** the request is refused with the message of the client, costs nothing, and the clan stays

#### Scenario: The wait is over

- **WHEN** seven days after the first request are over and the leader asks again
- **THEN** the clan is to be dissolved after the configured time

## Decisions

- **Who leads is one column of the clan,** so a change of the leader is one row, and a crash leaves the old one or the new one. Rejected: the first rank stored with the character, the same fact in three rows.
- **What a leader gains or loses in the game follows when they are in it:** siege skills, clan skills, items only a leader may wear. Who enters later gets it by entering.
- **Clan and character change together only when somebody leaves:** a member in the world in a linked move, one who is away under a hold of both, in one transaction. Rejected: linking the row of the absent character to the save of the clan; whoever enters in between comes with the old row.
- **The clan is saved right after that transaction,** so that the write-behind learns of it. Rejected: telling it the row from memory, which may have changed meanwhile and would then be lost.
- **A member on the loading screen is disconnected before it is expelled.** Rejected: waiting, which lets a member refuse to be expelled.
- **Changes are told once for a pass,** at its end, each clan, member and whole window as a piece of the mass work. Rejected: a timer, which shows them later for no gain.
- **`Player.hasAccess` alone asks for a right,** by the rank of this moment. `ClanRules` holds only what stands against joining, leaving and expelling.

## Out of scope

- The recruitment, contribution and bonuses of the 557 client, which High Five does not have.

## Threat model

A player with a changed client who sends any dialog command at any time, to lead a clan or to make somebody lead it. Out of scope: a leader who names the wrong one. The same player may want to be in a clan without a yes, to expel without the right, to keep somebody else's character from being saved or from entering, or to flood a clan: the right is asked before anybody is held, and invitations, expulsions and the window have their limits. Out of scope as well: an officer who misuses a right.
