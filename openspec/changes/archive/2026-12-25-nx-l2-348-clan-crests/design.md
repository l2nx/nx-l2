# Design: names and crests of clans

1. **A crest is one kind of picture for each type:** a DDS texture compressed by DXT1, without mipmaps, 16x16 pixels for a clan, 8x16 for an alliance, 64x64 for the large one. The server checks signature, sides, compression and the exact length, writes the
   header itself and takes only the blocks of colours from the upload, where every bit is a colour. Rejected: checking the fields of the header one by one, which needs a rule for each field a client may read.
2. **The small crests are the same picture in both clients,** so a crest set in one is drawn in the other.
3. **The right is asked twice:** before the picture is stored, and again when it is and is to be set. The database gives the id of a crest, so it is stored off the loop, and the right may go meanwhile.
4. **A crest gets a new id each time.** The clients keep pictures by their id, so an id never points at another picture.
5. **The limit is for the character and for the clan,** since several members may have the right.
6. **The old row goes last:** the clans that had the crest are stored in one commit, then the row is deleted. When they cannot be stored, the next start finds a crest nobody uses and deletes it.

| Commands                   | View events              |
| -------------------------- | ------------------------ |
| `AskClanName`              | `ClanNamed`              |
| `AskCrest`, `UploadCrest`  | `CrestShown`             |

## What is standard

Components, commands and view events of spec 003, linked saves of its persistence chapter. The format is read with `ByteBuffer`; no library, since nothing is decoded.

## Threat model

- **Attacker:** a player with the right to change a crest, or without it, whose client sends any bytes at any time.
- **They want** to put something else than a picture on the screens of all who meet their clan, to set a crest without the right, to fill the database or keep the server busy with crests.
- **Who would suffer:** everybody who sees a member of the clan, and the server.
- **Out of scope:** what a valid picture shows; a member who misuses a right their leader gave them.
- **Industry baseline:** a server that passes pictures between clients gives them one format of its own making.

## Open questions

None.
