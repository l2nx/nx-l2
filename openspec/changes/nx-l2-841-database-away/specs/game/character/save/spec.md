## Purpose

What the server keeps in memory reaches the database behind the game: when it is saved, what a failure costs, and what players meet while the database does not answer.

Parent: `game/character`

## ADDED Requirements

### Requirement: The game goes on without the database

The server SHALL let everybody who is in the game play on while the database does not answer. No pass of the world waits for the database.

#### Scenario: A silent database

- **WHEN** the database keeps its connections and answers nothing for 90 s
- **THEN** a player who is in the game still gets an item at once
- **AND** nobody is thrown out

#### Scenario: The database is back

- **WHEN** the database answers again
- **THEN** all that has changed meanwhile is stored within one save window and 10 s
- **AND** no item is stored twice and none is missing

### Requirement: An entry ends within a limit

The server SHALL close the connection of a client that waits to enter the game, to see its characters or to create one when the database has answered nobody in the lobby for 10 s. It SHALL NOT close
it because others are served first.

#### Scenario: The database is silent and nobody knows yet

- **WHEN** a client chooses a character and the database does not answer
- **THEN** its connection is closed after 10 s
- **AND** the character does not come into the world later

#### Scenario: Back before the exit is stored

- **WHEN** a player has left, the save of the exit has not gone through, and the player chooses the character again
- **THEN** the character is not loaded from the stored rows
- **AND** the client is refused 10 s after its choice

#### Scenario: Everybody comes at once

- **WHEN** 2,000 clients choose a character in one moment and the database answers
- **THEN** all of them come into the world and no connection is closed

### Requirement: A database known to be away refuses at once

While the server knows that the database does not answer, it SHALL refuse an entry and the creation of a character at once and leave the client among its characters. A client that asks for the list of them is disconnected. It SHALL ask for the database once every 5 s and start no save meanwhile.

#### Scenario: An entry while the database is away

- **WHEN** a client chooses a character, a save has failed for want of a connection and the question after it had no answer
- **THEN** it gets a page that says so within a second
- **AND** it can choose again

#### Scenario: A thousand players

- **WHEN** 1,000 players have something to save and the database is away
- **THEN** one question every 5 s goes to the database

### Requirement: An entry does not wait behind the saves

The server SHALL read a character that enters without waiting for the saves of others to begin.

#### Scenario: A slow database

- **WHEN** every thread that saves is busy and more saves wait
- **THEN** a character that enters is read at once
