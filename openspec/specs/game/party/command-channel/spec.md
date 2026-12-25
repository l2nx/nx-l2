# game/party/command-channel Specification

## Purpose

A command channel joins several parties under one leader: who may form it, how a party comes in and goes, what ends it, and what its members see of it. How it shares loot and experience is not covered. The party is `game/party/party`; what one player asks another is `game/player-request/player-request`.

Parent: `game/party`

## Requirements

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

### Requirement: The leadership of the channel goes with its party

When another member becomes the leader of the party that leads the channel, or that leader is disconnected, the new leader of the party SHALL lead the channel, and everybody in it is told. The new leader SHALL bring further parties in as the former did, without a right of its own.

#### Scenario: The guide of the former leader

- **WHEN** a leader has formed the channel with a guide, is disconnected, and the next leader of its party invites another party
- **THEN** the party can come in, and no guide is taken

#### Scenario: The leader leaves its party

- **WHEN** the leader of the channel leaves its party by its own choice, and the server is set so that a party ends then
- **THEN** the party disperses and the channel ends

### Requirement: A channel has at least two parties

A channel SHALL end when its leader dissolves it, when one party is left, or when the party of its leader disperses or leaves it. Everybody in it SHALL be told once, however many parties there are.

#### Scenario: The second last party leaves

- **WHEN** one of two parties leaves the channel
- **THEN** the channel ends for the other one too

#### Scenario: The party of the leader leaves

- **WHEN** the leader of a channel of three parties takes its party out of it
- **THEN** the channel ends for all three

### Requirement: Members see the channel whatever client they play

Everybody in the channel SHALL be told when a party comes or goes, and SHALL be able to see its parties and who is in each of them, but not in a party of another channel.

#### Scenario: A party of another channel

- **WHEN** a player asks for the members of a party that is not in its channel
- **THEN** it gets no answer

## Decisions

- **The right is asked for once, when the channel is formed.** Its leader takes further parties in without it, whoever that is by then. The guide is spent at the forming, so asking again would leave a channel of two parties for ever, and a channel would stop growing when its leader loses the connection. Rejected: asking at each invitation, as before; a right that belongs to the one who formed the channel.
- **The checks come first, then the guide, then the channel,** in one step of the world: nobody loses a guide without a channel.
- **One method says why not,** for the invitation and for the answer: what is asked first is asked again.
- **The end of a channel is one message for each player.** Parties taken out one by one told all the others of each; with 250 parties that held the world for 87 ms, now 3.
