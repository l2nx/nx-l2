# game/chat/friend Specification

## Purpose

The confirmed link between two players: how it begins and ends, what each sees of the other, how they talk. The invitation is a `game/player-request/player-request`; the address book of the mail is not covered here.

Parent: `game/chat`

## Requirements

### Requirement: A friendship is of both or of neither

Two characters SHALL be friends of each other or not at all, in the game and after a restart. It begins when the invited one accepts and ends when one of them ends it, also while the other one is not in the game.

#### Scenario: The server dies in between

- **WHEN** the server dies at any moment while a friendship begins or ends
- **THEN** after the start both have the friend or neither has

#### Scenario: The friend is away

- **WHEN** a player ends a friendship while the friend is not in the game
- **THEN** the friend does not have the player on the list when they enter

#### Scenario: A deleted character

- **WHEN** a character is deleted
- **THEN** it is on no friend list any more, also of those who are in the game

### Requirement: Friends know who is in the game

A friend SHALL learn when a player enters or leaves the game. The window of friends SHALL show the level and the class of every friend to clients that have a place for them, also of those who are away. A game master who is invisible is away for friends, and comes or goes when they show up or hide.

#### Scenario: Asking twice

- **WHEN** a client asks for the window again before the first answer has come
- **THEN** the server reads the database once

#### Scenario: A hidden game master

- **WHEN** an invisible game master enters or leaves the game
- **THEN** no friend is told, and the window of friends shows them as away

### Requirement: Private messages reach friends only

The server SHALL pass a private message on only to a player who has the sender as a friend. The bans and the limits of the chat hold for it.

#### Scenario: A stranger writes

- **WHEN** a client sends a private message to a player who is no friend
- **THEN** that player sees nothing, and the sender is told that they are not in the game

## Decisions

- **A friendship has two rows, one for each side, and both commit together.** Rejected: one row for a pair, which both characters would write; a repair at the start of the server, which hides the loss until then.
- **It ends in the database first:** both are held, one statement deletes both rows, and then the memory of whoever is loaded follows. Rejected: linking the row of an absent friend to the save of the player; whoever leaves in between keeps their side.
- **One query for all absent friends,** none while another one runs and none when all are there: only the database has their level and class.

## Out of scope

- The contact list, an address book of the mail.
- The memo and the details of a friend in the 557 client.

## Threat model

A player with a changed client who sends any packet at any time, to be somebody's friend without a yes, to read who is in the game without being a friend, to flood a friend or the database. Out of scope: a friend who writes what the other does not want to read; the friendship can be ended.
