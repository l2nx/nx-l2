# game/clan/alliance Specification

## Purpose

Alliances of clans: how one is founded and dissolved, how a clan comes into one and leaves it, and what its members see of it.

Parent: `game/clan`

## Requirements

### Requirement: The leader of an alliance invites the leader of a clan

The server SHALL take a clan into an alliance only when the leader of the clan accepts the invitation of the leader of the leading clan. It SHALL check the rules both before it asks and after the answer: the clan is in no alliance and has no penalty for leaving one, the leading clan has not expelled a clan lately, the two are not at war and not in one siege, and the alliance has room.

#### Scenario: A war between the question and the answer

- **WHEN** the leading clan declares war on the invited one before its leader accepts
- **THEN** the clan stays out, and both leaders are told so

#### Scenario: Accepted

- **WHEN** the leader of a clan accepts
- **THEN** the clan has the name and the crest of the alliance, and its members see that in their clan window at once

### Requirement: Only leaders take a clan out of an alliance

The server SHALL let the leader of a clan take it out, the leader of the leading clan expel another clan, and only the latter dissolve the alliance. The leading clan SHALL NOT leave its own alliance. A penalty SHALL last as many days as the server is set to.

#### Scenario: Another clan's leader dissolves

- **WHEN** the leader of a clan that does not lead the alliance asks to dissolve it
- **THEN** nothing changes, and they are told who may

### Requirement: Clans that change together are stored together

The server SHALL store a clan that joins with the leading one, a dissolved alliance, and an expelled clan with the penalty of the leading one, each in one commit.

#### Scenario: The leading clan is dissolved

- **WHEN** a game master dissolves the clan that leads an alliance
- **THEN** the alliance is over for all of its clans, in one commit

#### Scenario: Killed in between

- **WHEN** the server dies at any moment while an alliance is dissolved
- **THEN** after the start all of its clans are in it, or none is

## Decisions

- **An alliance is the id of the clan that leads it,** with a name and a crest in every clan of it. Rejected: an entity of its own; nothing of it outlives its clans.
- **One class has the rules and the changes,** for the packets of both clients and for the village master, so none of them can forget a rule.
- **An invited clan is asked about twice,** before the question and after the answer: a war, a penalty or a full alliance may have come between.
- **What changes several clans is one linked move.** The crest goes first, while the clans are still in the alliance, and its row is deleted only after that commit.

## Out of scope

- Founding an alliance from the window of the 557 client: a village master founds it, as in High Five.

## Threat model

A player with a changed client who sends any packet at any time, to take a clan into an alliance or out of one without leading it, to avoid a penalty, or to keep a clan in an alliance that is over. Out of scope: a leader who misuses the right they have.
