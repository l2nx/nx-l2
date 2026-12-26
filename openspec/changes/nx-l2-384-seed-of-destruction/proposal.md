# The dungeon of Tiat and the battles against the Mounted Troops on the script API

## Why

The dungeon of the Seed of Destruction and the four battles of quest 693 still extend the old `Quest` classes (l2nx/nx-l2#384). What they are is hard to see in what they carry:

- 600 of the 1,485 lines of `SeedOfDestruction` are tables of places, 130 more are getters and setters of one run.
- The course of a run is a number from 0 to 9 that is changed at many places, partly by `+1`; what a number means has to be worked out.
- The dungeon brings more than 200 NPCs in one pass, twice in a run.
- A line on the screen is written once for each receiver (l2nx/nx-l2#361).
- `MountedTroop` is one script in five classes. It marks the victory through the names of three variables of the quest, and the entry of a party is written out once more.

## What Changes

- `SeedOfDestruction` is rewritten under its name as `Script`, with named stages. What stands in the fortress moves into the instance template.
- `MountedTroop` becomes one `Script` with four rows; its four subclasses go. The quest and the battle share the names of their three numbers.
- The common code gets two small methods: an NPC that notices who moves silently, and doors that players may break in one run (design §2).
- The NPCs of the two large stages come group by group.
- The kill of Tiat counts for the seed with her death, not only with the news of it.

Who may enter, what stands where, chances, numbers, places, lines and times stay as they are. What little is different is in design §6.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/areas/Gracia`, quest 693), `chronicles/high-five/server` (`world/spawn/Spawns`, `reflection/ReflectionScope`).
- **Data:** the instance template 110 and four pages of quest 693. No new file format.
- **API, database, settings, other repositories:** none.
- **Order:** it starts when the changes it stands on are on main; they are named in tasks.md.

## Out of scope

- The stage of the seed, its doors in the open world and `//set_sodstate`: `nx-l2-384-energy-seeds` brings them, and they are used as they are.
- What the old scripts do oddly: this change keeps it, a repair is a change of the game with an issue of its own.
- Tiat herself in a fight: her skills and her immunity to sleep are data.
