## Purpose

A party of up to nine players: how it begins, who may join and leave, who leads it. Sharing loot and experience, matching rooms and the command channel are not covered here.

## ADDED Requirements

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

Only the leader SHALL invite into a party, dismiss a member and name the next leader. Every member can leave.

#### Scenario: A member tries

- **WHEN** a member who does not lead asks the server to dismiss another one
- **THEN** the party stays as it is

### Requirement: A vote on the loot is of those who are in the party

A vote on another distribution of loot SHALL end without a change when somebody joins or leaves the party before it is decided.

#### Scenario: Somebody agrees and leaves

- **WHEN** a member agrees to another distribution and leaves before the others have answered
- **THEN** the vote ends, and the party shares loot as before
