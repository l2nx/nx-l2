# Twelve more bugs are repaired

## Why

Bugs found while reading the code and the data. None of them was played:

- a territory that loses its clan in the war is not cleaned up at the end, and three more slips around the end of the war (l2nx/nx-l2#941);
- nobody gets what the saved kindred of Fafurion leaves when the killer of the Dark Water Dragon has left the game (l2nx/nx-l2#942);
- Kratei's Cube: an arena takes more players than its data allow (l2nx/nx-l2#944), a player can stand on the lists of two arenas
  (l2nx/nx-l2#948), and the start moves everybody in one pass of the world loop (l2nx/nx-l2#949);
- two recipes share one item, and sixteen items with the handler of the recipes teach nothing and say nothing (l2nx/nx-l2#945);
- who enters a dungeon after its run has closed is teleported into an instance that is gone (l2nx/nx-l2#946);
- three settings let a script wait longer than a day, and then its event never comes (l2nx/nx-l2#951);
- a trap that is deleted keeps its timer (l2nx/nx-l2#952);
- who has left a dungeon is still teleported to its coordinates in the open world (l2nx/nx-l2#953);
- Pailaka, Injured Dragon: the fight goes on after the death of Latana and outside the dungeon (l2nx/nx-l2#954);
- a teleport list answers an unknown place with an exception (l2nx/nx-l2#955).

## What Changes

- Territory war: the end cleans up every territory that was in the war. A war that is moved away closes the channel of the territories.
  `//territory_war_end` does nothing without a war. Who carries a ward and has no territory is told that the outpost is no target.
- Dark Water Dragon: the drop goes to the killer, or to the first of the party of that moment who is still in the game.
- Kratei's Cube: one player, one arena. The registration ends when the arena is full. The start goes in portions, a player at a time, and
  the match begins when the last one is in.
- Recipes: one recipe for the Pata (60%), the one with the double product. A recipe nobody knows says so. A blueprint is no recipe.
- Dungeons: whose turn comes after the run has closed stays outside. Nobody is taken back into a run they have left.
- Latana: her fight ends with her death or when the player has left. The camera goes with its film, whoever is still there.
- Settings: five waits have an upper bound, and the start of the server names the one that is beyond it.
- Traps and teleport lists: a deleted trap has no timer; an unknown place is answered with the warning that is there already.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each area. No capability holds these rules yet, and the repairs add no
> rule: they make the server do what its own code, data and pages say. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/server` (`TerritoryWarManager`, `KrateiArena`, the Entrance Manager `KrateisCubeManager`, `ReflectionEntry`,
  `RaidBossSettings`, `GraciaSettings`, `Trap`, `TeleportHolder`), `chronicles/high-five/scripts` (`TerritoryWarSuperClass`,
  `AdminTerritoryWar`, `DarkWaterDragon`, `Recipes`, `ScriptText`, `SSQDisciplesNecropolisPast`, `PailakaSongOfIceAndFire`, `PailakaInjuredDragon`), each with
  its test.
- **Data:** `Recipes.xml` loses the recipe 138, the item 3038 loses its handler, one new text in the four languages.
- **Settings:** the five of design §7 are refused beyond their bound; the defaults stay. The page of the settings names the bounds.
- **API, database schema, other repositories:** none.
- **Order:** each repair comes after the change that touches the same file: `nx-l2-900-bug-repairs` and `nx-l2-940-bug-repairs-3`
  (`KrateiArena`, the necropolis), `nx-l2-888-ward-and-quest-repairs` (`TerritoryWarManager`), `nx-l2-915-bug-repairs-2` (the test of the recipe items),
  `nx-l2-384-dungeons`, `nx-l2-384-dungeons-2` and `nx-l2-384-dungeons-3` (the entry and the three dungeons).

## Out of scope

- The rewriting of the territory war. It has to keep these four answers.
- The recipes of the fifteen Icarus items: no data hold them.
- The spawn of the watchers and the doors at the start of Kratei's Cube: their number is fixed by the data.
- How long the film with Latana is shown to a player who has left her dungeon.
- Everything else the classes named here do.
