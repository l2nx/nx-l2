## Purpose

The nine ranks of a clan: which rights each has, who gives a member a rank, and what the members see of it. What a right allows belongs to the capability it is used in.

Parent: `game/clan`

## ADDED Requirements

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
