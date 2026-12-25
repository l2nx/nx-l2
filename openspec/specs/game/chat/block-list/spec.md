# game/chat/block-list Specification

## Purpose

Whom a player does not want to hear: who can be put on the list, what the list keeps away, and the refusal of everybody at once. What a blocked player is told belongs to the chat, the mail and the requests.

Parent: `game/chat`

## Requirements

### Requirement: A blocked player does not reach the one who blocked them

The server SHALL keep the messages, the mail and the requests of a player away from everybody who has them on their block list. A player who refuses all messages is treated as if everybody were on it, until they take it back or leave the game. Private messages of friends still reach them.

#### Scenario: Everybody refused

- **WHEN** a player refuses all messages and another one invites them
- **THEN** the invitation does not open, and the player's own list stays as it was

### Requirement: The block list holds up to 128 names of others

The server SHALL refuse to block the player themselves, a game master, a friend, a name nobody has and a 129th player. A player who is blocked while in the game is told so. A client that shows the list as a window gets it again after every change.

#### Scenario: Blocking a friend

- **WHEN** a player blocks somebody from their friend list
- **THEN** nothing is blocked, and the player is told that this one is a friend

#### Scenario: A deleted character

- **WHEN** a blocked character is deleted
- **THEN** it is on no block list any more

## Decisions

- **The block list is a slice of its own,** below requests, chat, mail and friends, which all ask it. In the slice of the friends it would close a circle. That a friend cannot be blocked is said by the friends, as an obstacle.
- **One command for the one packet of both clients,** with the action in it.

## Threat model

A player with a changed client who sends any packet at any time, to reach somebody who has blocked them or to flood the database.
