# game/party/channel-matching-room Specification

## Purpose

Rooms in which the leader of a command channel looks for more parties: who may open, enter and change one, who is in it without asking, and what ends it. The channel itself is `game/party/command-channel`, rooms of a party are `game/party/matching-room`.

Parent: `game/party`

## Requirements

### Requirement: A room belongs to a channel

The leader of a command channel that has no room SHALL be able to open one with a title, a range of levels and a size of 20 to 50. Only the leader of the channel SHALL change it, expel a guest and dissolve it. When the leader opens a party room and the channel has no room yet, the room SHALL be that of the channel, of the largest size.

#### Scenario: Somebody else tries

- **WHEN** a member who does not lead the channel asks to change the room, expel somebody or dissolve it
- **THEN** the room stays as it is

#### Scenario: The second room

- **WHEN** the leader of a channel that has a room opens a party room
- **THEN** it is a room of its party

### Requirement: The leaders of the parties are in the room

As long as there is place, the leader of each party of the channel SHALL be in the room without asking, and SHALL NOT leave it nor be expelled. The leader of the channel SHALL be in it even when it is full. Being in it SHALL NOT keep anybody from being in a party room.

#### Scenario: A party comes into the channel

- **WHEN** the party of a guest comes into the channel
- **THEN** the guest is a leader of the channel's parties for everybody in the room

#### Scenario: Another leader

- **WHEN** another member becomes the leader of a party of the channel
- **THEN** the new leader is in the room and the former is not

### Requirement: Guests come and go

A player SHALL enter from the list when it is in no party or leads one without a channel, its level fits and the room has a place; otherwise it SHALL be told that it may not. A guest SHALL be able to leave. A guest who joins the party of somebody else SHALL leave the room.

#### Scenario: A member of a party

- **WHEN** a player who does not lead its party asks to enter
- **THEN** it is told that it does not meet the requirements

#### Scenario: The room is gone

- **WHEN** a player enters a room that has been dissolved meanwhile
- **THEN** it is told so

### Requirement: The room ends with the channel

The room SHALL end when the leader of the channel dissolves it or the channel ends, and everybody in it SHALL be told. Rooms of the parties SHALL stay.

#### Scenario: One party is left

- **WHEN** the last but one party leaves the channel
- **THEN** the room of the channel is closed for everybody, and the party rooms of its members are as before

### Requirement: Members talk and see who leads the parties

What a member says in the chat of the room SHALL reach everybody in it and nobody else. A member SHALL be able to list who leads the parties of the channel.

#### Scenario: Somebody outside

- **WHEN** a player who is not in the room uses its chat
- **THEN** nobody hears it

## Decisions

- **The room follows the parties, by one step.** Whatever changes in a party or a channel, `ChannelRooms` compares each member with what it is now, and tells the difference. Rejected: a rule for each way into a party and out of it, of which there are nine, and a forgotten one leaves somebody in a room it does not belong to.
- **A registry of its own.** The members are of other kinds than those of a party room, nobody is invited, and the room ends with its channel and not with its last member. Shared are the settings, the search and the pages. Rejected: one class for both kinds, with a branch in almost every method.
- **A player may be in a room of each kind.** The leaders of the parties are in the room of their channel without asking and cannot leave it, and they must still be able to look for members of their party.
- **The list is a list also for a member.** The client asks for it by itself whenever the window opens; an answer with the room would hide the window of the party rooms. A member comes back to the window by entering its own room.
