# Members of a clan for both clients

## Why

- Coming into a clan, leaving it and being expelled are packets of the High Five client. A client of protocol 557 cannot join a clan and sees no window of one.
- Whoever leaves is taken out of two rows, of the clan and of the character, each with its own save. A server that dies between the two leaves a subunit led by somebody who is no member, or a clan that has expelled and may take in at once.
- Every change of level, reputation or residence is sent to all members at once. A siege makes such changes by the hundred, and a clan has up to 220 members.

## What Changes

- Inviting, answering, leaving, expelling and opening the window are commands of the slice `clan`; what the clients see are view events, for both protocols.
- Whoever leaves or is expelled is stored together with the clan, also when they are not in the game.
- Changes of the clan and of its members are told once for a pass of the world.

## Impact

- **Code:** `clan` gets commands, events, `ClanRules`, `ClanWindows` and `ClanDepartures`. Castles, forts, clan halls and quests report a change instead of sending a packet.
- **Players:** a player of the 557 client can be in a clan. The High Five client gets the same packets, several changes of one moment as one.
- **Data, API, other repositories:** none.

## Out of scope

- Names and crests of other clans, ranks and subunits, wars, alliances, the growth of a clan: deliveries of their own.
- The recruitment, contribution and bonuses of the 557 client, which High Five does not have.
