# Nine more small bugs are repaired

## Why

Nine bugs, each small, found while reading the code. None of them was played:

- nobody can learn the recipe of quest 503 (l2nx/nx-l2#915);
- a lost duel of quest 230 counts against one opponent of six only (l2nx/nx-l2#916);
- another summon of the player speaks the lines of the Sin Eater (l2nx/nx-l2#917);
- who leaves the shape of the Divine Beast and calls another servitor at once loses the new one (l2nx/nx-l2#918);
- the link of the Rift Posts to the Blood Offering never works (l2nx/nx-l2#919);
- who leaves the Dimensional Rift by a Rift Post stays counted as inside a dungeon of the Seven Signs, also in a town (l2nx/nx-l2#920);
- `//create_item` enchants only the last of several pieces, and `//give_item_to_all` misses who ends at the limit of adena (l2nx/nx-l2#922);
- the announcement of a won fight names the servitor instead of its owner (l2nx/nx-l2#924);
- a spawn point that a script moves inside a dungeon leaves the dungeon (l2nx/nx-l2#925).

## What Changes

- Quest 503: a click on the recipe 14854 teaches it.
- Quest 230: the opponent that kills the servitor decides which duel is lost.
- Sin Eater: only a Sin Eater says its lines.
- Divine Beast: only the Divine Beast goes with the shape.
- Rift Posts: the link leads to the oracle of the priest the player came through.
- The way back from the rift: a player counts as inside a dungeon exactly when the place of the return lies in one.
- Game master: every piece of `//create_item` gets the enchant level, and `//give_item_to_all` counts by what arrived.
- Death of a player: both announcements name the player. The rule about the reputation of two clans is written down as it is and held by tests.
- Spawns: a moved spawn point stays in its instance.

> 🤖 Machine decision, 2026-12-25: no delta spec, instead of one for each area. No capability holds these rules yet, and the repairs add no
> rule: they make the server do what its own code, data and pages say. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/server` (`Death`, `Spawn`), `chronicles/high-five/scripts` (`Q00230_TestOfTheSummoner`, `SinEater`,
  `DivineBeast`, `OracleTeleport`, `AdminCreateItem`), each with its test.
- **Data:** one line of the item 14854.
- **API, database schema, settings, other repositories:** none.
- **Order:** each repair comes after the change that touches the same file: `nx-l2-384-npc-scripts` (quest 230, Sin Eater, Divine Beast),
  `nx-l2-384-siege-npc-scripts` (`OracleTeleport`) and `nx-l2-900-bug-repairs` (the others).

## Out of scope

- The client was not compared for the recipe of quest 503: its data stay as they are, but for the missing line.
- What a clan pays for a member killed in a war stays as it is.
- Everything else the scripts named here do.
