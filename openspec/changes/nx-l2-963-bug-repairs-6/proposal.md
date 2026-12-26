# Commands, the territory war, two small faults and two instances are repaired

## Why

Bugs found while reading the code and the data. None of them was played:

- commands of a game master bring a second raid boss, change a running territory war without a word, or never show their usage, and the countdown of a
  territory war always says "2 hours" (l2nx/nx-l2#963);
- Transmog puts a look on the wrong part of the body, and 98 recipes say nothing (l2nx/nx-l2#964);
- Seal of the Emperor (196): a logout during the last film loses the way back, and another film can swallow the last one (l2nx/nx-l2#965);
- territory war: the death of an outpost makes the war forget the flag of the clan (l2nx/nx-l2#966);
- Baylor becomes invincible without a limit (l2nx/nx-l2#967), and his run can close in the middle of the scene (l2nx/nx-l2#968).

## What Changes

- Commands: `//spawnat` and `//circlespawn` refuse a raid boss that is there already, as `//spawn` does, and more than one of a kind.
  `//territory_war_start` says when a war is on. `//create_item`, `//create_coin`, `//give_item_target` and `//give_item_to_all` answer with their usage.
  `//summon` takes any number of spaces.
- Territory war: the countdown says how long the war still lasts. The death of an outpost leaves the flag of the clan.
- Transmog: a look goes only on an item of the part it was collected for.
- The 98 recipes say that nobody knows them.
- Quest 196: the way back waits for a player who has left the game, and the last film waits for the end of another.
- Baylor: invincible twice at most, each time for its own time. A party that begins the fight late has five minutes.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each area. No capability holds these rules yet, and the repairs add no
> rule: they make the server do what its own code, data and pages say. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/server` (`TerritoryWarManager`, `SiegeFlag`, `CollectedLooks`, `Casting`, a comment in `NpcHooks`),
  `chronicles/high-five/scripts` (`AdminSpawn`, `AdminSummon`, `AdminCreateItem`, `AdminTerritoryWar`, `SSQDisciplesNecropolisPast`, `BaylorsLair`), each with
  its test.
- **Data:** 98 items in ten files get the handler of the recipes.
- **Database schema:** none.
- **Settings, API, other repositories:** none.
- **Order:** each repair comes after the changes that touch the same file: `nx-l2-895-code-quality-rules` and `nx-l2-888-ward-and-quest-repairs`
  (`AdminSpawn`, `TerritoryWarManager`), `nx-l2-900-bug-repairs` and `nx-l2-915-bug-repairs-2` (`AdminCreateItem`, the test of the recipe items),
  `nx-l2-384-town-scripts` (`CollectedLooks`), `nx-l2-384-siege-npc-scripts` (`NpcHooks`), `nx-l2-384-dungeons-2` and `nx-l2-384-dungeons-3` (the two
  dungeons), `nx-l2-940-bug-repairs-3`, `nx-l2-941-bug-repairs-4` and `nx-l2-956-bug-repairs-5` (nearly all of them).

## Out of scope

- l2nx/nx-l2#969, the ward of a castle without an owner that is missing after a restart in a war: a rare case that is not worth a change of the schema now.
- The second supporter of Pailaka (l2nx/nx-l2#964): Latana would have to die within the second in which she is replaced, with 60,000 points of health, and the
  second supporter has nothing to give.
- A raid boss that its manager does not know: a game master can still bring it again, one with each command.
- What other scripts would do if they were told of a cast of an NPC on itself (design §5.1).
- The outpost that a game master has killed stays the outpost of its territory. The issue names only the flag.
- `//create_coin` with an unknown name and a count, which says nothing.
- Everything else the classes named here do.
