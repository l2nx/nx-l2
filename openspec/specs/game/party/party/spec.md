# game/party/party Specification

## Purpose

A party of up to nine players: how it begins, who may join and leave, who leads it, what its members see of each other. Sharing loot and experience, matching rooms and the command channel are not covered here.

Parent: `game/party`

## Requirements

### Requirement: The answer obeys the rules of the invitation

The server SHALL ask for the same conditions when an invited player accepts as when the invitation is sent. When one of them does not hold any more, nobody joins: the inviter is told why, and the invited player that the invitation is no longer valid.

#### Scenario: Something has changed since

- **WHEN** a player accepts an invitation while one of the two is where none may join a party
- **THEN** nobody joins, the inviter gets the reason, and the invited player learns that the invitation is no longer valid

#### Scenario: The last place

- **WHEN** the ninth place of the party is taken before an invited player accepts
- **THEN** both are told that the party is full

### Requirement: An invitation leads into the party it was sent for

An accepted invitation SHALL lead only into the party its sender led when it was sent and still leads. When that party is gone and its sender is in no other, a new party SHALL begin that shares loot as the invitation said.

#### Scenario: Another leader

- **WHEN** the leader invites a player, makes another member the leader, and the player accepts
- **THEN** the player does not join

#### Scenario: The party is gone

- **WHEN** the party of the inviter ends before the answer and the invited player accepts
- **THEN** both form a new party with the distribution of loot shown in the invitation

### Requirement: Only the leader changes the party

Only the leader SHALL invite into a party, dismiss a member, name the next leader and propose another distribution of loot. Every member can leave.

#### Scenario: A member tries

- **WHEN** a member who does not lead asks the server to dismiss another one
- **THEN** the party stays as it is

### Requirement: A vote on the loot is of those who are in the party

A vote on another distribution of loot SHALL end without a change when somebody joins or leaves the party, or another member becomes the leader, before it is decided.

#### Scenario: Somebody agrees and leaves

- **WHEN** a member agrees to another distribution and leaves before the others have answered
- **THEN** the vote ends, and the party shares loot as before

### Requirement: Members see each other whatever client they play

Every member SHALL see who else is in the party, their bars, level, class and effects, their summons, and where they are on the map. A member of a client of protocol 557 and one of High Five see the same in the same party.

#### Scenario: Somebody joins

- **WHEN** a player joins a party with players of both clients
- **THEN** the player sees all the others, and each of the others sees the player

#### Scenario: A member is hurt

- **WHEN** the bars of a member move
- **THEN** the others see it no more often than once in the interval of the replication

## Decisions

- **One rule for the invitation and the answer,** asked at the moment somebody joins. The invitation names the party it leads to: an inviter who is in another party by now brings nobody into it.
- **A changed member is told by the replication,** at most once in its interval and only when a bar has moved: one event for all members, one frame for each protocol. Rejected: a timer of the party, a second calculation of the same thing.

## Threat model

A player with a changed client who sends any packet at any time, and two of them together, to get into a party whose leader has not asked them or a party where none may be. Out of scope: a leader who invites whom the other members do not want.
