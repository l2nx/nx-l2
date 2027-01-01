# Tasks

Group 1 comes first. The groups 2 to 6 are independent of each other; 2.2 needs 2.1, 5.2 needs 5.1, and 6.1, 6.2 and 6.3 follow one another. Group 7 comes last.

Every converted script: the outcomes are read from the old class before it is replaced, `main` goes, and the script is broken once on purpose: a test turns red for that reason (design §10).

## 1. The common code

- [ ] 1.1 `Movements.teleportNear` with a spread, `Death.wound` for any creature, `Speech.wonder`, each with its case in the test of its class (design §2)
- [ ] 1.2 `Items.use`, with its cases in `ItemsTest`; `Bag` of the test fixtures remembers what was used (design §2)

## 2. Bosses that wait for an hour

- [ ] 2.1 The fact `DayNightChanged` in place of `OnDayNightChange`, and `EilhalderVonHellmann` on the script API with a test of its own; his case leaves `ReadyForTheNextTest`;
      `docs/public/en/feature-map/spawn.md` names the fact (design §2, §6)
- [ ] 2.2 The facts `CastleSiegeBegan` and `CastleSiegeEnded` in place of the two old events, and `Venom` on the script API with a test of its own; his case leaves `ReadyForTheNextTest`
      (design §2, §5)

## 3. The Pagan Temple

- [ ] 3.1 `AndreasVanHalter` on the script API, with a test of its own that takes over the case of `BlowThatKillsTest`, which goes (design §4)

## 4. The Four Sepulchers

- [ ] 4.1 The 16 effect zones get their ids, `SepulcherRooms` reads the file of the rooms, with a test over the shipped files (design §3)
- [ ] 4.2 `FourSepulchers` on the script API; its test asks it by clicks, links, kills and time (design §3)

## 5. The Primeval Isle

- [ ] 5.1 `PrimevalIsle` on the script API; its test takes over the case of `RunsAfterALogoutTest`, and its case that calls `onSpellFinished` by hand goes (design §7)
- [ ] 5.2 A wounded tyrannosaur rages: Berserk at 60 and at 30 % of its HP, and the chances of its skills by it; needs 5.1 (design §7, "The rage of a tyrannosaur")

## 6. The Steel Citadel

- [ ] 6.1 `SteelCitadelRoof` on the script API in a folder of its own, with a test of its own; the pillar stands in the spawn data. Darion, the pillar and the doors of the roof leave the old
      `TullyWorkshop`, but for its question whether Darion is alive (design §8)
- [ ] 6.2 `TullyDetonator` on the script API in a folder of its own, with its pages and a test of its own that takes over the cases of the ghosts. Everything only it used leaves the old
      `TullyWorkshop` (design §8)
- [ ] 6.3 `TullyWorkshop` on the script API; its test asks it by clicks, links, blows, kills and time; its line leaves `HellboundLoader` (design §8)

## 7. On the merged tree, after groups 1 to 6

- [ ] 7.1 The scenes of the Four Sepulchers and of Tully's Workshop in `ReflectionScenes` ask the scripts by a talk, a click or a link, the medals by `TullyDetonator`; outcomes unchanged
- [ ] 7.2 The architecture tests of `chronicles/high-five/boot`: the six old scripts leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines,
      `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the numbers found. In `ServerTextArchitectureTest` the line without words is that of `chat.Speech`, no longer that of
      `PrimevalIsle`
- [ ] 7.3 The server starts with the eight scripts (`boot:test`); the stored status of Venom is read under its old name, his castle and that of the Dungeon Gatekeeper is Rune
- [ ] 7.4 `docs/runbooks/script-conversion.md`: the new methods and facts of design §2 in the table "Old and new"
