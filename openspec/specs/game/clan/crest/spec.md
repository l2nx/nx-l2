# game/clan/crest Specification

## Purpose

The name of a clan and the pictures it and its alliance are known by: who sets them, what they are, and who sees them. Where the clients draw a crest is theirs.

Parent: `game/clan`

## Requirements

### Requirement: A crest is the picture the clients draw

The server SHALL take a crest only when it is a picture of the format and the size of its type, and SHALL keep and show it with a header the server has written. The same holds for a crest that is loaded from the database.

#### Scenario: Something else is uploaded

- **WHEN** a member with the right uploads something that is no such picture
- **THEN** the crest of the clan stays as it was, and the member is told the size a crest has

### Requirement: Whoever has the right sets the crest

The server SHALL set or remove the crest of a clan only for a member whose rank may change it, in a clan of level 3 or above that is not to be dissolved, and the crest of an alliance only for its leader. The right SHALL be asked again when the picture is stored and is to be set.

#### Scenario: The right is gone meanwhile

- **WHEN** a member loses the right between the upload and the moment the picture is stored
- **THEN** the crest of the clan stays as it was, and the new picture is deleted

### Requirement: A clan changes its crest at most every ten seconds

After a new crest the server SHALL refuse another one of the same type for the clan for ten seconds, whoever uploads it.

#### Scenario: Two officers

- **WHEN** a second officer uploads a crest within ten seconds after the first
- **THEN** it is refused, and the officer is told that this was too fast

### Requirement: Both clients show names and small crests

The server SHALL answer a client that asks for the name of a clan or for a crest, in both protocols. A crest that does not exist any more is answered as having no picture.

#### Scenario: A crest set in the other client

- **WHEN** a player of one client sets the crest of their clan
- **THEN** a player of the other client gets the same picture when it asks for it

### Requirement: A clan is never without a crest because of a crash

The server SHALL delete the picture of a replaced crest only after every clan that had it is stored with the new one.

#### Scenario: Killed after the change

- **WHEN** the server dies before the clan is stored with its new crest
- **THEN** the clan has its old crest after the start

## Decisions

1. **A crest is one kind of picture for each type:** a DDS texture compressed by DXT1, without mipmaps, 16x16 pixels for a clan, 8x16 for an alliance, 64x64 for the large one. The server checks signature, sides, compression and the exact length, writes the
   header itself and takes only the blocks of colours from the upload, where every bit is a colour. Rejected: checking the fields of the header one by one, which needs a rule for each field a client may read.
2. **The small crests are the same picture in both clients,** so a crest set in one is drawn in the other.
3. **The right is asked twice:** before the picture is stored, and again when it is and is to be set. The database gives the id of a crest, so it is stored off the loop, and the right may go meanwhile.
4. **A crest gets a new id each time.** The clients keep pictures by their id, so an id never points at another picture.
5. **The limit is for the character and for the clan,** since several members may have the right.
6. **The old row goes last:** the clans that had the crest are stored in one commit, then the row is deleted. When they cannot be stored, the next start finds a crest nobody uses and deletes it.

## Threat model

- **Attacker:** a player with the right to change a crest, or without it, whose client sends any bytes at any time.
- **They want** to put something else than a picture on the screens of all who meet their clan, to set a crest without the right, to fill the database or keep the server busy with crests.
- **Who would suffer:** everybody who sees a member of the clan, and the server.
- **Out of scope:** what a valid picture shows; a member who misuses a right their leader gave them.
- **Industry baseline:** a server that passes pictures between clients gives them one format of its own making.
