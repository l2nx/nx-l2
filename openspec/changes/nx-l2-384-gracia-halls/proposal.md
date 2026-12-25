# The Halls of Suffering and Erosion on the script API

## Why

Five scripts of the Seed of Infinity still extend the old `Quest` classes (l2nx/nx-l2#384): the attack and the defence of the Hall of Suffering, the
attack and the defence of the Hall of Erosion, and the destroyed tumors a party travels through. What they are is hard to see:

- The two Halls of Suffering are one script written twice: 95 of 645 lines differ, and nearly all of them are places.
- The two Halls of Erosion share their entry, their 57 undead, the way through a tumor and half of what a tumor does, each in a copy of its own.
- How many tumors are destroyed is kept in a text map under the name "tag", counted up and down in three places and read by another script.
- The hall hands the chest it has earned to the quest through the same map under the same name.
- A run of the Hall of Suffering can get stuck: when the second twin dies shortly before the first would get up again, that one gets up after its
  own death, the victory is not noticed, and Tepios never comes (l2nx/nx-l2#939).

## What Changes

- One script `HallOfSuffering` with two rows replaces two classes. Two pages of the Mouth of Ekimus name it.
- `HallOfErosionAttack`, `HallOfErosionDefence` and `DestroyedTumors` are rewritten under their names as `Script`.
- What stands in a hall moves into its instance template. That a ward stands still becomes a mark of its data, as for the tumors and the coffins.
- What the halls with tumors share is one bean, `TumorHalls`: who may enter with how many, the wards, what becomes of a tumor and the way through
  one. The two Hearts of Infinity can use it when they are converted.
- `Death` learns to let an NPC fall and get up again. `NpcAi` adds as much hate as a script says, without an order to attack. `ReflectionScope` finds the NPCs of a run by their ids and loses
  the text map (design §2).
- The fight with the twins ends with their death, so a victory always counts (design §4, l2nx/nx-l2#939).

Who may enter, what stands where, chances, times, lines and prizes stay as they are. What a player can notice is listed in design §8.

## Impact

- **Code:** `chronicles/high-five/scripts` (`ai/areas/Gracia`, `quests/suffering`, `quests/seeddefence`, quest 696), `chronicles/high-five/server`
  (`world/combat`, `world/ai`, `reflection`).
- **Data:** four instance templates, two pages of the Mouth of Ekimus, one file of NPCs (the two wards). No new file format.
- **API, database, other repositories:** none.

## Out of scope

- The two Hearts of Infinity, the Seed of Destruction and the energy seeds: each has a change of its own.
- `Marches`, which leads the undead to the Seeds of Life: it is used as it is.
- Repairing what else the old scripts do oddly: this change keeps it, a repair is a change of the game with an issue of its own.
