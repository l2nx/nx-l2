## Why

The client tells a clan of two waits the server did not keep: seven days between two requests for the dissolution of a clan (l2nx/nx-l2#865), and five days after a war before the next one between the same clans (l2nx/nx-l2#866).

## What Changes

- A request for the dissolution of a clan is refused until the configured time after the previous request is over, also when that one was taken back.
- A war between two clans cannot be declared by either of them until the configured time after the end of the last one is over.
- Both waits are stored with the clan and outlive a restart.
- The page of the clan master counts the seven days from the previous request, as the message of the client does.

## Impact

- `ClanDissolution`, `ClanWars`, `DeclareWarHandler`, `ClanTable`, `Clan`; settings `l2nx.clan.dissolution-again-after` and `l2nx.clan.war-again-after`.
- The baseline of the game database: `clans.dissolution_ban_ends_at` and `clan_wars.truce_ends_at`. A new database is needed.

## Out of scope

- The loss of reputation for refusing a war, which messages of the client name too: this server has no refusal of a war.
