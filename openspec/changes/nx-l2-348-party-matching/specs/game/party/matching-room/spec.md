## Purpose

Rooms in which players look for a party: who may open, enter and change one, what ends it, and who is listed as looking for a party. The party itself is `game/party/party`; what one player asks another is `game/player-request/player-request`. Rooms for command channels are not covered.

Parent: `game/party`

## ADDED Requirements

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

A player who joins the party of somebody in a room SHALL come into that room when it has a place and the player is in no other. A player who leaves the party by its own choice SHALL leave the room. When the owner hands over the leadership of the party to a member of the room, the room SHALL be handed over too.

#### Scenario: The room of somebody else

- **WHEN** the leadership of a party changes while its members are in a room that another player owns
- **THEN** the owner of the room stays the same

### Requirement: Lists come in pages

The rooms SHALL be listed by region and, if the player wants, only for its level; the players who look for a party by level, and for the 557 client also by class and name. A page SHALL show what there is at that moment, no entry SHALL be on two pages, and a page behind the end SHALL be empty.

#### Scenario: Rooms close meanwhile

- **WHEN** rooms are dissolved while a player leafs through the list, and the page it asks for is now behind the end
- **THEN** the page is empty and tells how many rooms there are

#### Scenario: Who is listed

- **WHEN** a player without a party and a room opens the list of rooms
- **THEN** owners find it among those who look for a party until it closes the list, enters a room, joins a party or leaves the game
