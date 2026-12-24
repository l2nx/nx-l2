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

## Decisions

- **Who leads is one column of the clan,** so a change of the leader is one row, and a crash leaves the old one or the new one. Rejected: the first rank stored with the character, the same fact in three rows.
- **What a leader gains or loses in the game follows when they are in it:** siege skills, clan skills, items only a leader may wear. Who enters later gets it by entering.

## Threat model

A player with a changed client who sends any dialog command at any time, to lead a clan or to make somebody lead it. Out of scope: a leader who names the wrong one.
