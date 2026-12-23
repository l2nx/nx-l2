# The leader of a clan, founding and dissolving it

## Why

- Whoever led a clan keeps the first rank after somebody else has taken over: entering the game as the leader overwrites their own rank.
- A clan restored without its leader cannot be given a new one: the command of a game master fails.
- Naming a new leader, founding a clan and dissolving it are spread over the village master, the daily reset, `Clan` and `ClanTable`.

## What Changes

- The rank of the leader follows from leading the clan and is stored nowhere. Who leads is one column of the clan.
- A clan without a leader can be given one.
- Naming, withdrawing and changing the leader are in the slice `clan`.
- So are founding a clan and dissolving it.
- A clan is stored in one commit with the membership of its founder: a crash left one without members before, which kept its name for ever.
- A player of the 557 client gives titles; a game master with it looks into a clan.

## Impact

- **Code:** `clan` gets `ClanLeadership`, `ClanFounding` and `ClanDissolution`; the village master, the daily reset and the commands of game masters call it.
- **Players:** a former leader has the rank they had before.
- **Data, API, other repositories:** none.

## Out of scope

- The dialogs of the village master: both clients have them already.
