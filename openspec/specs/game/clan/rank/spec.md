# game/clan/rank Specification

## Purpose

The nine ranks of a clan: which rights each has, who gives a member a rank, and what the members see of it. What a right allows belongs to the capability it is used in.

Parent: `game/clan`

## Requirements

### Requirement: The leader decides what a rank may do

The server SHALL let only the leader of a clan set the rights of its ranks, and SHALL keep only rights that exist. The rank of the academy SHALL have no more than the warehouse and the doors of the clan hall and the castle.

#### Scenario: Another member tries

- **WHEN** a member who is not the leader sets the rights of a rank
- **THEN** the rank keeps its rights

### Requirement: A rank is given within the own rights

The server SHALL let a member with the right to manage ranks give a member a rank only when they have every right of that rank and every right the member has now. The leader and the members of the academy keep their rank.

#### Scenario: A rank with more rights

- **WHEN** a member who manages ranks gives somebody, or themselves, a rank with a right they do not have
- **THEN** nothing changes, and they are told that they may not

### Requirement: Members see ranks and members

The server SHALL show every member of a clan its ranks, the rights of a rank, the rank of a member, and the title, the subunit and the sponsor or apprentice of a member, in both protocols.

#### Scenario: A member away from the game

- **WHEN** a member asks for one who is not in the game
- **THEN** they are shown as they were when they left

## Decisions

1. **Each command asks for the right where it changes something,** by `Player.hasAccess`, which goes by the rank of this moment. A change is made in one place, so there is no class of rules beside it.
2. **Nobody gives or takes more than they have:** a member who manages ranks moves others, and themselves, only between ranks whose rights are within their own, and leaves alone who has more. The rights of a rank are set by the leader alone.
3. **Members change subunits only by an exchange,** so no subunit grows beyond its size. The academy is joined by an invitation and left by a graduation, never by an exchange.
4. **Two members who change together are stored together,** wherever the two are: both are held, the rules are asked again, and one transaction writes both rows (`HeldRows`, which the expulsion of an absent member and the end of a friendship use too). Rejected: a linked move when both are in the game and a hold otherwise, two ways for one thing.
5. **What the client shows of a member answers everybody in the clan:** it is what the window of the clan is for.

## Threat model

A player with a changed client who sends any packet at any time. They want more rights in their clan than the leader gave them, or to disturb the order of a clan they are in. Out of scope: an officer who misuses a right their leader gave them.
