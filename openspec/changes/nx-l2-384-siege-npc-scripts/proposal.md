# The manor managers, the merchants of the fortresses, the oracles and the siege guards on the script API

## Why

Four more scripts under `ai/others` still extend the old `Quest` classes (l2nx/nx-l2#384):

- The Manor Managers and the merchants before the fortresses are windows into the manor and the siege. Both ask singletons and answer by a
  switch over texts.
- `OracleTeleport` keeps the place to return to as the index of a list, in a quest that is none.
- `SiegeGuards` lies between the folders of other scripts.

## What Changes

- All four are rewritten under their names as `Script`. `SiegeGuards` moves into a folder of its own before that.
- `NpcHooks` gets a method for the menu of the manor, and `Talk` the page of an NPC that has nothing to say (design §2).

Chances, numbers, places, lines and times stay as they are. What a player can notice is in design §7: who stands in the
Dimensional Rift or at an oracle during the update returns to a random place.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/others`: the four scripts and their tests), `chronicles/high-five/server` (`script`).
- **Data, API, database, other repositories:** none.

## Out of scope

- `TerritoryManagers` and `MercenaryCaptain`: both wait for the rewrite of the territory war, which has a design of its own.
- `Minigame`: it is converted later, in a change of its own.
- The sieges and the manor themselves: no class of theirs changes.
- `CastleChamberlain` and the other old scripts of `ai/others`: each group has a change of its own.
- Repairing what the old scripts do oddly: this change keeps it, a repair is a change of the game with an issue of its own.
