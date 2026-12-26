# Tasks

The groups 1 and 2 are independent of each other. Group 3 needs both. Group 4 comes last.

Starts when these are on main: 9.2 of `nx-l2-870-quest-repairs`, group 4 of `nx-l2-384-dungeons` (`closeOnceEmpty`), 1.1 of `nx-l2-384-dungeons-3` (`Pack`) and 4.1 of `nx-l2-384-area-scripts` (`HellboundLoader`).

It shares no file with the open tasks of `nx-l2-384-energy-seeds` and `nx-l2-384-heart-of-infinity` and can run beside them.

Every converted script: the outcomes are read from the old class before it is replaced, and the script is broken once on purpose: a test turns red for that reason (design §8).

## 1. The two floors

- [ ] 1.1 `BossFloors` on the script API in place of `DemonPrinceFloor` and `RankuFloor`, with a test of its own. The four pages of the devices and the cubics name it, the two refusals stand once; the two floors leave
      `HellboundLoader` and `EntryOfAPartyTest` (design §6)

## 2. The core

- [ ] 2.1 `CoreNaia` on the script API in a folder of its own, with a test of its own that takes over the two cases of the spores. The elpy, the spores and everything only they used leave the old `TowerOfNaia`, and nothing
      else does (design §5)

## 3. The tower

- [ ] 3.1 `Pack.standing`, with its case in `PackTest` (design §2)
- [ ] 3.2 `TowerOfNaia` on the script API: the lock and the rooms; its test asks it by clicks, links, blows, kills and time; its line leaves `HellboundLoader` (design §3, §4)

## 4. On the merged tree, after groups 1 to 3

- [ ] 4.1 The two scenes of the tower in `ReflectionScenes` ask the scripts by their links; outcomes unchanged
- [ ] 4.2 The architecture tests of `chronicles/high-five/boot`: the three old scripts leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES`
      are set to the numbers found
- [ ] 4.3 The server starts with the three scripts (`boot:test`), and the stored date of the elpy is read under its old name
- [ ] 4.4 `docs/runbooks/script-conversion.md`: `Pack.standing` beside `Pack` in the table "Old and new"
