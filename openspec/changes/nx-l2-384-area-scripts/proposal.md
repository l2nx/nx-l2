# Seven scripts of hunting grounds and gates on the script API

## Why

Seven small scripts under `ai/areas` still extend the old `Quest` classes (l2nx/nx-l2#384). They need no common service that does not exist
yet, so they go first; what they do is buried in the old form:

- Timers come back as strings, and what a monster has done already is a bare number on it (`scriptValue`), with another meaning for each
  kind.
- The Exploding Orc Ghost holds its enemy as an object, also after the enemy has left the game.
- The rules of joining Handy's Block Checker (a full arena, a running match, the least number of players) stand in a script, and the script
  reaches into the manager of the arenas.
- The script of the Mouth of Ekimus keeps its NPCs in a field, on the frozen list of changing state (l2nx/nx-l2#598).

## What Changes

- `KrateisCube`, `HandysBlockCheckerEvent`, `Shadai`, `SecretArea`, `EkimusMouth`, `DragonValley` and `MonasteryOfSilence` are rewritten
  under their names as `Script`. The first two move into folders of their own before that.
- The slice `minigame` gets the two rules its scripts carried: the points for a monster in Kratei's Cube, and joining an arena of the Block
  Checker (design §3, §4).
- `Scenes` gets one method: an NPC of the data appears with the animation of a summoning (design §2).

Chances, numbers, pages, lines and times stay as they are. The few things players can notice are listed in design §10.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/areas`: the seven scripts, `GraciaLoader`, `HellboundLoader`), `chronicles/high-five/server`
  (`minigame`, `script/Scenes`).
- **Data, API, database, other repositories:** none.

## Out of scope

- The other old scripts of `ai/areas`: each group has a change of its own.
- Repairing what the old scripts do oddly: this change keeps it, a repair is a change of the game with an issue of its own.
- Birth of the Seed (l2nx/nx-l2#802), whose player passes the Secret Area: the fault is in the quest.
