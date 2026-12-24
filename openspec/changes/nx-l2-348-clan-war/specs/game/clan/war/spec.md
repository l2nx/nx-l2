## Purpose

Wars between two clans, declared by one or by both: how one begins and ends, and what the members see of it. What a war changes in a fight and for the reputation belongs to the capabilities of those.

Parent: `game/clan`

## ADDED Requirements

### Requirement: A clan declares war on another one

The server SHALL let a member with the right to it declare war on another clan by its name, when both clans are of level 3 or above, have the configured number of members and are not in one alliance. Nobody of the other clan has to agree.

#### Scenario: A clan that is too small

- **WHEN** war is declared on a clan with too few members
- **THEN** there is no war, and who has asked is told why

### Requirement: A war ends for both clans at once

The server SHALL end a war at the word of a member with the right to it in the clan that has declared it, on both sides, also when both have declared it, and SHALL store both clans together. It SHALL NOT end while a member of that clan is in a fight.

#### Scenario: Killed after the end

- **WHEN** both clans have declared the war, one ends it, and the server dies at any moment after that
- **THEN** after the start both are at war with each other as before, or neither is

#### Scenario: A member fights

- **WHEN** a member of the clan is in a fight
- **THEN** the war goes on, and who has asked is told why

### Requirement: Members see the wars of their clan

The server SHALL show the members of a clan the wars it has declared and those declared against it, in both protocols, and SHALL tell the members of both clans when one begins or ends.

#### Scenario: Declared by both

- **WHEN** two clans have declared war on each other
- **THEN** each finds the other one in both of its lists
