# Tasks

The groups come in their order; 3.1 and 3.2 need nothing of group 2. The repairs of the groups 4 and 5 are commits of their own, after the
conversion; they need 2.1, and 5.1 needs 2.2 and 4.1.

Starts when these are on main: 9.1 and 9.2 of `nx-l2-870-quest-repairs`, 4.1 of `nx-l2-940-bug-repairs-3`, the groups 1 to 6 of
`nx-l2-384-gracia-halls`, 1.1 and group 4 of `nx-l2-384-dungeons-3`, group 2 of `nx-l2-384-town-scripts`, group 4 of
`nx-l2-384-siege-npc-scripts`, and 1.1 to 1.3, 2.1, 6.1 and 6.2 of `nx-l2-17-extra-functions-go`.

The converted script: the outcomes are read from the old class before it is replaced, and the script is broken once on purpose: a test turns red
for that reason (design §9).

## 1. A folder of its own

- [ ] 1.1 `git mv` of `AI/EnergySeeds.java` and its test to `AI/EnergySeeds/`, with nothing but the package line changed, as a commit of its own.
      The import in `GraciaLoader` and the path in `docs/public/en/feature-map/region.md` go with it

## 2. The stage of the Seed of Destruction

- [ ] 2.1 The bean `SeedOfDestruction` and the fact `SeedOfDestructionStageBegan` in the slice `gracia`, with `SeedOfDestructionTest`. The doors,
      the players inside and Edric are its own; `EnergySeeds` listens to the fact. `WorldLoader` takes the bean, `SeedOfDestructionManager` is a
      shell without state until 2.2, and `SeedOfDestructionManagerTest` goes: its cases are in `SeedOfDestructionTest` (design §3)
- [ ] 2.2 The old dungeon script, `AdminGraciaSeeds` and `ShowSeedsHandler` ask the bean, `SeedOfDestructionManager` goes (design §3)

## 3. The energy seeds

- [ ] 3.1 `ScriptRegistration.runInTurn` for a piece of nobody and `Spawns.summonWithoutHome`, with cases in `ScriptsTest` and `SpawnsTest`
      (design §2)
- [ ] 3.2 The 440 places as a data file with its schema; `Seed`, `Place` and `SeedPlaces` with `SeedPlacesTest`. The file is compared with the
      tables of the old class, place by place, before they go (design §4)
- [ ] 3.3 `EnergySeeds` on the script API, its test asks it by facts, skills and time; its line leaves `GraciaLoader` (design §5)

## 4. The doors after a restart

- [ ] 4.1 A start while the seed is open opens its doors, with a test that is red before (l2nx/nx-l2#943, design §6)

## 5. The command of the game master

- [ ] 5.1 `SeedOfDestruction.begin` takes the place of `setStage`: the command opens and closes the seed as the game does, and the time of an
      opening ends that one only, with tests that are red before (l2nx/nx-l2#947, design §7)

## 6. On the merged tree, after groups 1 to 5

- [ ] 6.1 The architecture tests of `chronicles/high-five/boot`: `EnergySeeds` leaves the frozen list of old scripts and those of changing state
      in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the numbers found
- [ ] 6.2 The table "Old and new" of `docs/runbooks/script-conversion.md`: hundreds of NPCs for one fact come and go by `on.runInTurn(..)`,
      instead of `InTurns`, which no script may call; a monster made by hand is `spawns.summonWithoutHome(..)`
- [ ] 6.3 The server starts with the script and its file; the scenes of the entry into the game (`PlayerScenes`) and of the dungeon of Tiat
      (`GraciaScenes`) pass (`boot:test`)
