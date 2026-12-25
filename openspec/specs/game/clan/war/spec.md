# game/clan/war Specification

## Purpose

Wars between two clans, declared by one or by both: how one begins and ends, and what the members see of it. What a war changes in a fight and for the reputation belongs to the capabilities of those.

Parent: `game/clan`

## Requirements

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

### Requirement: Two clans keep a truce after a war
When a war has ended, the server SHALL refuse a declaration between the two clans, whichever of them makes it and whichever had declared the last war, until the configured time after the end is over. The refusal SHALL be the message of the client that names the other clan. The truce SHALL be stored with the clans and outlive a restart. It SHALL end with either of the two clans.

#### Scenario: The other clan declares

- **WHEN** a clan has ended the war it had declared, and on the same day the other clan declares one on it
- **THEN** the declaration is refused and nothing begins

#### Scenario: The truce is over

- **WHEN** the configured time after the end of the war is over and one of the clans declares war
- **THEN** the war begins, also when the server was restarted meanwhile

## Decisions

- **A clan keeps the wars it has declared,** one row for each, and knows from the others who has declared one against it. So a declaration changes one clan; the end changes both when both had declared it, and is one linked move.
- **Ending a war is one command,** and surrendering is the same with another message to who asks.
- **Only the members of the two clans are told,** each in its turn: a war changes nothing a crowd around them sees. Rejected: the whole window, which has nothing about a war but the mark that there is one.

## Out of scope

- The points of a war and its states by time in the 557 client: High Five has neither.
- Surrender in the 557 client: what its packet holds is not known.

## Threat model

A player with a changed client who sends any packet at any time, to put their clan into a war, or out of one, without the right, or to flood two clans. Out of scope: an officer who misuses a right their leader gave them.
