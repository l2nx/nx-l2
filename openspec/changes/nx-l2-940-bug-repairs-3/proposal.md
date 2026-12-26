# Five more bugs are repaired

## Why

Five bugs, found while reading the code. None of them was played:

- an instance keeps deleted NPCs on its list, so a search finds one that is long gone (l2nx/nx-l2#940);
- in the necropolis of quest 196 Anakim and Lilith speak each other's lines, and their battle never ends (l2nx/nx-l2#926);
- who registers for the next match of Kratei's Cube while one runs is thrown out with its players and loses the registration
  (l2nx/nx-l2#927);
- the end of Kratei's Cube moves and rewards everybody in one pass of the world loop (l2nx/nx-l2#928);
- the doors of the Seed of Destruction open after the first kill of Tiat, not when the seed opens (l2nx/nx-l2#935).

## What Changes

- Instances: an NPC that is gone and does not come back leaves the list of its instance. Two scripts learn that a search may find nobody, and
  two others stop remembering Elcadia by themselves.
- Quest 196: Anakim speaks for Einhasad and Lilith for Shilen. Their battle ends with the film after the fourth sealing device.
- Kratei's Cube: who is registered for the next match is kept apart from who plays the running one.
- Kratei's Cube: the end of a match goes in portions, a player at a time.
- Seed of Destruction: the doors open with the kill that opens the seed.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each area. No capability holds these rules yet, and the repairs add no
> rule: they make the server do what its own code, data and pages say. Not validated by a human.

## Impact

- **Code:** `chronicles/high-five/server` (`Npc`, `KrateiArena`, `KrateiCubePlayer`, `KrateisCubeManager`, `KrateisMatchManager`,
  `SeedOfDestructionManager`), `chronicles/high-five/scripts` (`Kamaloka`, `MithrilMine`, `SSQLibraryOfSages`, `SSQMonasteryOfSilence`,
  `SSQDisciplesNecropolisPast`), each with its test.
- **Data, API, database schema, settings, other repositories:** none.
- **Order:** each repair comes after the change that touches the same file: `nx-l2-384-dungeons` (`Kamaloka`), `nx-l2-384-dungeons-2` (the
  library, the monastery, the necropolis) and `nx-l2-900-bug-repairs` (`KrateiArena`).
- **Another change is corrected with it:** in `nx-l2-384-gracia-halls` the run remembers that Cohemenes has come, instead of finding him on the list after he
  is gone (design §1).

## Out of scope

- An NPC that is only taken out of sight (`decayMe`), as the buffers of the Olympiad are, stays on the list.
- How the doors of the Seed of Destruction stand after a start of the server: as the data say, whatever the stage is.
- How many may register for an arena of Kratei's Cube.
- Everything else the scripts named here do.
