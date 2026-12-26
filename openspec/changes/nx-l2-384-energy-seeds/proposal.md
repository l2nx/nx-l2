# The energy seeds of Gracia on the script API, and two repairs of the Seed of Destruction

## Why

`EnergySeeds` still extends the old `Quest` classes (l2nx/nx-l2#384). What it is gets lost in what it carries:

- 1,450 of its 1,971 lines are tables of places, one place in up to five lines of code.
- It is a script and a part of the server at once: `SeedOfDestructionManager` calls it by its name and by the names of two events, and the doors
  of the Seed of Destruction hang on those calls. The Seed of Infinity left that behind: its stage is a bean, and a fact tells who asked for it.
- What stands in the seeds is remembered in two static maps.

Two bugs come from the same split. They are repaired once the stage has one owner:

- after a restart while the Seed of Destruction is open its gates stay shut (l2nx/nx-l2#943);
- `//set_sodstate` changes the stage and nothing else: neither the doors nor the energy seeds nor the players inside follow, and the time of an
  earlier opening runs on (l2nx/nx-l2#947).

## What Changes

- The slice `gracia` gets the bean `SeedOfDestruction` and the fact `SeedOfDestructionStageBegan`, as it has `SeedOfInfinity` and
  `SeedOfInfinityStageBegan`. The doors, the players inside and Edric belong to the bean. `SeedOfDestructionManager` goes.
- `EnergySeeds` is written for the script API, in a folder of its own.
- The 440 places move into a data file of the script, with a schema.
- The script API gets two small methods: a script brings hundreds of NPCs in turns, and summons a monster that belongs to no place (design §2).
- A server that starts while the Seed of Destruction is open opens its doors (design §6).
- `//set_sodstate` opens and closes the seed as the game does (design §7).

The conversion changes no chance, number, place, line or time. What the two repairs change is in design §6 and §7.

## Impact

- **Code:** `chronicles/high-five/server` (`gracia`, `script`, `world/spawn`, `residence/command`,
  `WorldLoader`), `chronicles/high-five/scripts`
  (`ai/areas/Gracia`, the command `AdminGraciaSeeds`).
- **Data:** one new file and its schema. No other file changes.
- **API, database, settings, other repositories:** none. The stored state of the seeds stays as it is.
- **Order:** it starts when the changes that touch the same files are on main; they are named in tasks.md.

## Out of scope

- The dungeon of Tiat, the script `SeedOfDestruction`: it asks the bean instead of the manager, and stays an old script. It has a change of its
  own.
- The defence of the Seed of Destruction, its third stage: the server does not have it.
- What is missing in the open Seed of Infinity (l2nx/nx-l2#614).
