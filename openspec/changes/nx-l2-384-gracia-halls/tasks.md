# Tasks

The groups 1 and 2 are independent of each other. Group 3 needs both, group 4 needs 3, group 5 needs 1, 2 and 4, group 6 needs 5. Group 7 comes last. The groups 3 to 6 share
`GraciaLoader`, and 3 and 5 share `RunsSideBySideTest`: they never run at the same time.

From the change `nx-l2-384-dungeons-3` its common code (1.1 and 1.2) and its steam corridor (group 4) go first: `Pack` and `ReflectionScope.age` come from there, and it edits
`ReflectionScope` and `RunsSideBySideTest` too. 1.3 follows 7.1 of `nx-l2-384-dungeons-2`, which edits the same file of NPCs.

Every converted script: the outcomes are read from the old class before it is replaced, and the script is broken once on purpose: a test turns red for that reason (design §9).

## 1. What stands in the halls

- [ ] 1.1 The templates of the two Halls of Suffering: five rooms, the twins, Tepios (design §3), with a test over the shipped files
- [ ] 1.2 The templates of the two Halls of Erosion: undead, wards, symbols, coffins, tumors and seeds, in the same test
- [ ] 1.3 The wards 18667 and 18668 cannot move, by their data (design §3), in the same test

## 2. The common code

- [ ] 2.1 `Death.fall`, `getUp` and `killFallen` (design §2)
- [ ] 2.2 `NpcAi.hate` with a number is public (design §2); the test of the Hall of Suffering pins it (3.2)
- [ ] 2.3 `ReflectionScope.findAll`

## 3. The Hall of Suffering

- [ ] 3.1 `SufferingCourse` reckons the chest from the time of the run and keeps it on Tepios (design §4)
- [ ] 3.2 `HallOfSuffering` with its two rows replaces the two classes, with a test of its own; the fight ends with the death of both twins (l2nx/nx-l2#939). Two pages of the Mouth of Ekimus call it; its
      cases leave `RunsSideBySideTest`

## 4. The destroyed tumors

- [ ] 4.1 `DestroyedTumors` on the script API, with a test of its own over all four halls (design §7)
- [ ] 4.2 `ReflectionScope.parameter` goes: nobody reads it since 3.1

## 5. The attack on the Hall of Erosion

- [ ] 5.1 `TumorHalls`, with a test of its own (design §5)
- [ ] 5.2 `HallOfErosionAttack` on the script API, with a test of its own; its cases leave `RunsSideBySideTest` (design §6)

## 6. The defence of the Hall of Erosion

- [ ] 6.1 `HallOfErosionDefence` on the script API; its test asks the script by talks, kills and time (design §6)

## 7. On the merged tree, after groups 1 to 6

- [ ] 7.1 The scenes of the Hall of Erosion in `GraciaScenes` ask the scripts by a talk; outcomes unchanged
- [ ] 7.2 A scene that opens each of the four halls once: the NPCs and groups the scripts name are there. In the Hall of Suffering the twins fall, get up and die
- [ ] 7.3 The architecture tests of `chronicles/high-five/boot`: the five scripts leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and
      `SINGLE_WRITER_TYPES` are set to the numbers found
- [ ] 7.4 `docs/runbooks/script-conversion.md`: the new methods of design §2 in the table "Old and new"
- [ ] 7.5 The server starts with the four scripts (`boot:test`)
