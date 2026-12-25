# Alliances of clans for both clients

## Why

- Inviting a clan into an alliance, answering, leaving, expelling, dissolving and the window of the alliance are packets of the High Five client. A clan led by a player of the 557 client can neither enter an alliance nor leave one.
- The end of an alliance changes every clan of it, each with its own save. A server that dies between them leaves a clan in an alliance that is gone.
- A penalty of more than 24 days is lost: its length in milliseconds does not fit the number it is kept in.

## What Changes

- The six packets become commands of the slice `clan`; what the clients see are view events, for both protocols.
- An alliance that is dissolved, and a clan that is expelled, are stored in one commit with every clan it changes.
- The clan window of every member shows the alliance at once, and all members of a clan that founds an alliance are seen with it.
- A clan that joins is stored together with the leading one, so none is left in an alliance that was never stored.
- An alliance ends for all of its clans when a game master dissolves the one that leads it.
- A clan cannot join while it is at war with the leading one, whichever of the two declared it.
- Members see at once who is an ally and who is not any more.
- Whoever has invited a clan reads that the clan has joined, not that a friend was added.
- The rules of alliances leave `Clan` for `Alliances`.

## Impact

- **Code:** `clan` gets `Alliances`, six commands and two events; six packets of the High Five client and `ClanInfo` go.
- **Players:** a player of the 557 client takes a clan into an alliance and out of it, and sees the alliance.
- **Data, API, other repositories:** none.

## Out of scope

- Founding an alliance from the window of the 557 client: a village master founds it, as in High Five.
- The crest of an alliance, which has its own capability.
