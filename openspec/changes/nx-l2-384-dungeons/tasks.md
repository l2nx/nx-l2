# Tasks

Groups 1, 2 and 3 are independent of each other. Group 4 needs 1 for its code and 3 to work on a server. Group 5 comes last.
Group 6 needs `closeOnceEmpty` of group 4 and touches no file of the others.
A script is broken once on purpose: a test turns red for that reason (design §8).

## 1. The common entry

- [ ] 1.1 `EntryRule.noneLocked(int... templates)`: a member locked for any of them is named to the group, an ended lock keeps nobody out
      (design §2)
- [ ] 1.2 `ReflectionEntry`: `WHITELIST` takes buffs, triggered effects, toggles and debuffs of player and summon, and leaves the listed skills,
      dances and what lasts through death
- [ ] 1.3 `ReflectionScope.hasRun`, `lockAfter` and `clear`; a test that `lockAfter` still locks after the reflection has closed
- [ ] 1.4 `Spawns.neverBringBack`
- [ ] 1.5 `docs/runbooks/script-conversion.md`: the new methods in the table "Old and new"

## 2. Jinia's hideouts

- [ ] 2.1 `JiniaGuildHideout` with its four rows replaces the four classes; the test of the hideouts leaves `RunsAfterALogoutTest` for the test of
      the script, which holds every step of each quest and the one after the last (design §4)
- [ ] 2.2 The eight pages of Rafforty call the new script; the comments of the four quests name it

## 3. The templates

- [ ] 3.1 The eleven halls of Kamaloka: minutes, time empty, effects that stay, boss (design §3), with a test over all eleven files
- [ ] 3.2 The eight labyrinths: the same and the groups of their rooms, the small boss and the way out, with a test over all eight files
- [ ] 3.3 The eleven of Rim Kamaloka: minutes, time empty, Kanabions and rewarder, with a test over all eleven files

## 4. The scripts

- [ ] 4.1 `Kamaloka`: rows, kinds and entry (design §5): refusals in their order, the lock over the kind, who comes back
- [ ] 4.2 `Kamaloka`: the rooms, the skills on the boss, the way out, the end; one hall and the labyrinths of level 29 and 83 played in the test,
      every row compared with the old arrays
- [ ] 4.3 `RimGrade`: every grade at its borders, no grade below 10 Kanabions
- [ ] 4.4 `RimKamaloka`: rows, entry, price, hunt, end and prize (design §6): every chance at its borders, all 55 prizes; `InstanceTermsTest` knows
      `lockAfter` as a lock
- [ ] 4.5 The six pages of the Pathfinder Worker with a place for the price

## 5. On the started server, after groups 1 to 4

- [ ] 5.1 The recorded scenes (commit d4d4b49207) in `ReflectionScenes` and `RecordedFight`, played once against the old scripts
- [ ] 5.2 The scenes of the three dungeons ask the scripts through their links, each captain with its own; outcomes unchanged
- [ ] 5.3 A scene that opens every hall, every labyrinth and every Rim Kamaloka once: the NPCs the script names stand there
- [ ] 5.4 The six old scripts leave the frozen list in `archunit-store`, and the ceiling of `FrozenStoreTest` goes down by as many lines
- [ ] 5.5 The pages `GradeS.htm` to `GradeF.htm` go (design §6)
- [ ] 5.6 `docs/specs/017-game-rules.md`: the run of the day of the three kinds and when it is taken; `docs/public/en/feature-map/reflection.md`: one
      script for the hideouts

## 6. A finished run closes with its last player (l2nx/nx-l2#899), after group 4

- [ ] 6.1 The quests 128, 129, 144 and 727 and `SufferingCourse` call `ReflectionScope.closeOnceEmpty` where they end a run, each with a
      test that fails without the call (design §10)
