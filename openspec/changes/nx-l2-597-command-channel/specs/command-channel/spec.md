## Purpose

A command channel joins several parties under one leader: who may form it, how a party comes in and goes, what ends it, and what its members see of it. How it shares loot and experience is not covered. The party is `party`; what one player asks another is `player-request`.

## ADDED Requirements

### Requirement: Forming a channel needs a right

The leader of a party SHALL be able to form a command channel with another party when it leads a clan of level 5 or higher, is a baron or higher with the skill Clan Imperium, or holds a Strategy Guide. A leader who has only the guide SHALL lose one when the channel is formed, and none at any other time.

#### Scenario: Only the guide

- **WHEN** a leader without another right invites the leader of a party, and that one accepts
- **THEN** one guide is taken and the channel is there with both parties

#### Scenario: The other says no

- **WHEN** the invited leader declines
- **THEN** no guide is taken and there is no channel

#### Scenario: The guide is gone

- **WHEN** the invited leader accepts after the last guide of the inviter is gone
- **THEN** there is no channel, and both are told

### Requirement: Only the leader of the channel changes it

Only the leader of the channel SHALL bring further parties in and dismiss one, and needs no right for it any more. The invitation SHALL go to the leader of the party, whichever of its members is named. A party SHALL be in one channel at most. The same conditions SHALL hold when the invited leader accepts.

#### Scenario: The leader of another party in the channel

- **WHEN** a leader whose party is in a channel that somebody else leads invites or dismisses a party
- **THEN** nothing changes, and it is told that it may not

### Requirement: A channel has at least two parties

A channel SHALL end when its leader dissolves it, when one party is left, or when the party of its leader disperses. Everybody in it SHALL be told once, however many parties there are.

#### Scenario: The second last party leaves

- **WHEN** one of two parties leaves the channel
- **THEN** the channel ends for the other one too

### Requirement: Members see the channel whatever client they play

Everybody in the channel SHALL be told when a party comes or goes, and SHALL be able to see its parties and who is in each of them, but not in a party of another channel.

#### Scenario: A party of another channel

- **WHEN** a player asks for the members of a party that is not in its channel
- **THEN** it gets no answer
