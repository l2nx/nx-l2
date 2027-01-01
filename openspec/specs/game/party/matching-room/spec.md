# game/party/matching-room Specification

## Purpose

Rooms in which players look for a party: who may open, enter and change one, what ends it, and who is listed as looking for a party. The party itself is `game/party/party`; what one player asks another is `game/player-request/player-request`. Rooms for command channels are not covered.

Parent: `game/party`

## Requirements

### Requirement: A room belongs to its owner

A player who is in no room, and who leads its party if it has one, SHALL be able to open a room with a title, a range of levels and a size of up to twelve. Only its owner SHALL change it, invite, expel a member and dissolve it. A room whose lowest level is above the highest SHALL be refused.

#### Scenario: The party comes along

- **WHEN** the leader of a party opens a room
- **THEN** the members of the party who are in no other room are in it, as far as there is place

#### Scenario: A member tries

- **WHEN** a member who is not the owner asks to change the room, invite, expel or dissolve it
- **THEN** the room stays as it is

#### Scenario: A member of the party of the owner

- **WHEN** the owner expels a member who is in its party
- **THEN** the member stays, and the owner is told why

### Requirement: A player enters one room that suits it

A player SHALL enter a room from the list, by an invitation, or by asking for any that suits. It SHALL be told why it may not: it is in a room, its level does not fit, or the room is full.

#### Scenario: Any room

- **WHEN** a player asks for any room in a region
- **THEN** it enters the oldest one there that it may enter, or is told that there is none for it

#### Scenario: The owner has changed

- **WHEN** an invited player accepts after the room has got another owner
- **THEN** it does not enter, and learns that the invitation is no longer valid

### Requirement: A room lasts as long as somebody is in it

When the owner leaves the room or the game, the member who has been in it longest SHALL become the owner. The room SHALL end when its last member leaves or its owner dissolves it. A player who has left the game SHALL be in no room and on no list.

#### Scenario: The owner leaves the game

- **WHEN** the owner of a room with other members leaves the game
- **THEN** the next member owns the room, and everybody in it is told

### Requirement: The room follows the party

A player who joins the party of somebody in a room SHALL come into that room when it has a place and the player is in no other. A player who leaves the party by its own choice SHALL leave the room; one whom the party expels, or whose party disperses, SHALL stay in it. When the owner hands over the leadership of the party to a member of the room, the room SHALL be handed over too. Everybody in the room SHALL be told when somebody in it comes into the party of the owner, or is no longer in it.

#### Scenario: The room of somebody else

- **WHEN** the leadership of a party changes while its members are in a room that another player owns
- **THEN** the owner of the room stays the same

#### Scenario: An expelled member

- **WHEN** the owner of a room expels a member of the room from the party
- **THEN** the member stays in the room, and everybody in it sees it as a guest

#### Scenario: The party disperses

- **WHEN** the party of the owner disperses while its members are in the room
- **THEN** all of them stay in the room, and everybody in it sees all but the owner as guests

#### Scenario: The owner goes out of the party and the room

- **WHEN** the owner leaves the party by its own choice, the party goes on without it, and the next owner is in that party
- **THEN** everybody in the room sees the others of the party as members of the party of the new owner

### Requirement: Lists come in pages

The rooms SHALL be listed by region and, if the player wants, only for its level; the players who look for a party by level, and for the 557 client also by class and name. A page SHALL show what there is at that moment, no entry SHALL be on two pages, and a page behind the end SHALL be empty.

#### Scenario: Rooms close meanwhile

- **WHEN** rooms are dissolved while a player leafs through the list, and the page it asks for is now behind the end
- **THEN** the page is empty and tells how many rooms there are

#### Scenario: Who is listed

- **WHEN** a player without a party and a room opens the list of rooms
- **THEN** owners find it among those who look for a party until it closes the list, enters a room, joins a party or leaves the game

### Requirement: The owner announces its room to everybody online

The owner of a party room that is not full SHALL be able to announce it to everybody online, once a minute, unless it may not shout. One announcement SHALL go out in five seconds and twelve at most SHALL wait; whoever is too early or too many SHALL be told to try again later. Who ignores the owner SHALL NOT read it.

#### Scenario: Too early

- **WHEN** the owner announces a room again within a minute, also after a new login
- **THEN** nobody reads it, and the owner is told

#### Scenario: Another owner

- **WHEN** the owner leaves the room while its announcement waits
- **THEN** it does not go out

#### Scenario: A player of High Five

- **WHEN** a room is announced
- **THEN** a player with a High Five client reads a shout of the owner with the title, the levels and the places, in the language of the reader

## Decisions

- **One after another.** Everybody reads every announcement, so the limit of a player alone is none: a hundred owners would fill the chat. One goes out in five seconds, twelve wait at most.
- **The limit is the character's,** kept in the memory of the server. Rejected: the limit of the connection, as for all other packets, which begins anew with a new login.
- **What is no longer so is passed over.** An announcement waits up to a minute; it does not go out in the name of a new owner, of one who may not speak any more, or for a room that is full or gone.
- **The receivers are taken once,** when it begins: players come and go between two portions, and a list read again would tell some twice.

- **The registry owns the rooms.** `MatchingRooms` alone changes a room and who is in it, so a room always has an owner who is in it, and ends with its last member. Rejected: rooms that are found abandoned and swept when somebody opens the list.
- **A player keeps the number of its room, not the room,** as every component keeps an id.
- **The party knows of no room.** It publishes `PartyJoined`, `PartyLeft` and `PartyLeaderChanged`; the slice listens. Rejected: calls from the party, which made the two slices depend on each other.
- **A page is a part of the list as it is now.** Rooms come and go while a player leafs, so a room can move to the page before; it is never on two pages at once. Rejected: a list kept for each player.
- **Both lists cost more of the packet limit,** and each player may ask for one a second: the server looks through everybody.
- **An invitation names the room.** Its owner may own another one by the time of the answer.
