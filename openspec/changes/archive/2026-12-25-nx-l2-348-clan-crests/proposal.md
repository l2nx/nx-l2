# Names and crests of clans for both clients

## Why

- The names of other clans and the crests of clans and alliances are packets of the High Five client. A client of protocol 557 sees neither.
- A crest is a picture a player gives the server and everybody else gets from it. What it is, who may set it and how often belongs into one place.

## What Changes

- The name of a clan and the crests of a clan and an alliance are asked for and set by commands of the slice `clan`; what the clients see are view events, for both protocols.
- A crest is kept as the picture the clients draw. The server writes its header.
- A clan rests for ten seconds after a new crest, whoever of its members sets it.
- The row of a replaced crest goes after the clans are stored with the new one.

## Impact

- **Code:** `clan` gets `CrestPicture`, `CrestUploads`, three commands and two events; seven packets of the High Five client go.
- **Players:** a player of the 557 client sees and sets the names and small crests.
- **Data, API, other repositories:** none.

## Out of scope

- The large clan emblem of the 557 client, another picture that comes in parts: [#535](https://github.com/l2nx/nx-l2/issues/535). The large crest of High Five stays with that client.
