# Seven more issues are repaired

## Why

Bugs found while reading the code and the data. None of them was played:

- four commands of a game master answer wrongly or not at all (l2nx/nx-l2#956);
- territory war: a second flag of a clan stays standing, the ward of a castle without an owner has no part in the war, an end is announced without
  a war, and a running war can be moved (l2nx/nx-l2#957);
- Transmog: one part of the body never changes its look, some looks are on no page, and a look whose item is gone cannot be taken off cleanly
  (l2nx/nx-l2#958);
- Transmog collects no look from a piece that came by mail (l2nx/nx-l2#959);
- Seal of the Emperor (196): a logout before the last film leaves the battle without an end, and four devices at once show the film four times
  (l2nx/nx-l2#960);
- Dark Cloud Mansion can get stuck at a wall, and four herb jars stand in one place in Nornil's Garden (l2nx/nx-l2#961);
- the Seed of Infinity may stay open a whole cycle (l2nx/nx-l2#962).

## What Changes

- Commands: `//delete_item` and `//use_item` answer with their usage. `//summon` refuses a count below 1. `//list_spawns` and `//list_positions` take
  any number of spaces. `//spawn` refuses more than one of a raid boss.
- Territory war: one flag for each clan, the last one. Every ward that stands is in the war. Without a war there is no countdown and no end, and
  the next one is planned at once. `//territory_war_time` during a war sets the date of the next one.
- Transmog: "Hair All" changes its look, each look is on a page, formal wear has a link, and a look whose item is gone is taken off like any other.
- The event for a received item is told of an item that a mail brings.
- Quest 196: the run remembers that all devices are lit. The film comes once, also after the player has come back.
- Dark Cloud Mansion: a column counts whenever it dies. Nornil's Garden: one herb jar in that place.
- Seed of Infinity: the timer comes again when it was early.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each area. No capability holds these rules yet, and the repairs add no
> rule: they make the server do what its own code, data and pages say. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/server` (`TerritoryWarManager`, `Inventory`, `PlayerInventory`, `CollectedLooks`, `PlayerHooks`, `SeedOfInfinity`),
  `chronicles/high-five/scripts` (`AdminCreateItem`, `AdminSummon`, `AdminSpawn`, `AdminTerritoryWar`, `Transmog`,
  `SSQDisciplesNecropolisPast`, `DarkCloudMansion`), each with its test.
- **Data:** three lines leave `NornilsGarden.xml`, the page `900009-01.html` gets one link.
- **Settings, API, database schema, other repositories:** none.
- **Order:** each repair comes after the change that touches the same file: `nx-l2-888-ward-and-quest-repairs` and `nx-l2-941-bug-repairs-4`
  (`TerritoryWarManager`, `AdminTerritoryWar`, `AdminSpawn`, the necropolis), `nx-l2-900-bug-repairs` and `nx-l2-915-bug-repairs-2` (`AdminCreateItem`),
  `nx-l2-870-quest-repairs` (`SeedOfInfinity`), `nx-l2-384-town-scripts` (Transmog, `PlayerHooks`), `nx-l2-384-dungeons-2` and
  `nx-l2-384-dungeons-3` (the three dungeons).

## Out of scope

- `canMove="false"` for an NPC with a walk speed of 0 (l2nx/nx-l2#962, point 3). No NPC of the data has both: the lowest walk speed beside this mark is
  1, and there the mark decides already.
- The state that a script may begin for a run while it closes (l2nx/nx-l2#962, point 2). One small object, which neither a player nor the owner of a
  server can notice.
- The event for an item that joins a stack or comes without an actor (l2nx/nx-l2#959). `PlayerHooks.itemReceived` says that it leaves these out.
- The rewriting of the territory war. It has to keep these four answers.
- Everything else the classes named here do.
