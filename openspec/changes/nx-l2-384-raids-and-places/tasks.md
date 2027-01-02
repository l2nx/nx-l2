# Tasks

Group 1 comes first. The groups 2 to 6 are independent of each other; 2.2 needs 2.1, 5.2 needs 5.1, and 6.1, 6.2 and 6.3 follow one another. Group 7 follows on all of them, group 8 comes last.

Every converted script: the outcomes are read from the old class before it is replaced, `main` goes, and the script is broken once on purpose: a test turns red for that reason (design §10).

## 1. The common code

- [x] 1.1 `Movements.teleportNear` with a spread, `Death.wound` for any creature, `Speech.wonder`, each with its case in the test of its class (design §2)
- [x] 1.2 `Items.use`, with its cases in `ItemsTest`; `Bag` of the test fixtures remembers what was used (design §2)

## 2. Bosses that wait for an hour

- [x] 2.1 The fact `DayNightChanged` in place of `OnDayNightChange`, and `EilhalderVonHellmann` on the script API with a test of its own; his case leaves `ReadyForTheNextTest`;
      `docs/public/en/feature-map/spawn.md` names the fact (design §2, §6)
- [x] 2.2 The facts `CastleSiegeBegan` and `CastleSiegeEnded` in place of the two old events, and `Venom` on the script API with a test of its own; his case leaves `ReadyForTheNextTest`
      (design §2, §5)

## 3. The Pagan Temple

- [x] 3.1 `AndreasVanHalter` on the script API, with a test of its own that takes over the case of `BlowThatKillsTest`, which goes (design §4)

## 4. The Four Sepulchers

- [x] 4.1 The 16 effect zones get their ids, `SepulcherRooms` reads the file of the rooms, with a test over the shipped files (design §3)
- [x] 4.2 `FourSepulchers` on the script API; its test asks it by clicks, links, kills and time (design §3)

## 5. The Primeval Isle

- [x] 5.1 `PrimevalIsle` on the script API; its test takes over the case of `RunsAfterALogoutTest`, and its case that calls `onSpellFinished` by hand goes (design §7)
- [x] 5.2 A wounded tyrannosaur rages: Berserk at 60 and at 30 % of its HP, and the chances of its skills by it; needs 5.1 (design §7, "The rage of a tyrannosaur")

## 6. The Steel Citadel

- [x] 6.1 `SteelCitadelRoof` on the script API in a folder of its own, with a test of its own; the pillar stands in the spawn data. Darion, the pillar and the doors of the roof leave the old
      `TullyWorkshop`, but for its question whether Darion is alive (design §8)
- [x] 6.2 `TullyDetonator` on the script API in a folder of its own, with its pages and a test of its own that takes over the cases of the ghosts. Everything only it used leaves the old
      `TullyWorkshop` (design §8)
- [x] 6.3 `TullyWorkshop` on the script API; its test asks it by clicks, links, blows, kills and time; its line leaves `HellboundLoader` (design §8)

## 7. On the merged tree, after groups 1 to 6

- [x] 7.1 The scenes of the Four Sepulchers and of Tully's Workshop in `ReflectionScenes` ask the scripts by a talk, a click or a link, the medals by `TullyDetonator`; outcomes unchanged.
      Two more measure the longest pass while the fifth room, the treasury and the 7th floor fill: at most 50 ms
- [x] 7.2 The architecture tests of `chronicles/high-five/boot`: the six old scripts leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines,
      `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the numbers found. In `ServerTextArchitectureTest` the line without words is that of `chat.Speech`, no longer that of
      `PrimevalIsle`
- [ ] 7.3 The server starts with the eight scripts (`boot:test`); the stored status of Venom is read under its old name, his castle and that of the Dungeon Gatekeeper is Rune
- [x] 7.4 `docs/runbooks/script-conversion.md`: the new methods and facts of design §2 in the table "Old and new"

## 8. By the pages and the data, each in a commit of its own (design §9)

- [x] 8.1 `TullyDetonator`: a contraption that is out of order waits for its minute
- [x] 8.2 `TullyDetonator`: a contraption gives its medal once it works
- [x] 8.3 `TullyDetonator`: the tombstone takes the medals it asks for
- [x] 8.4 `TullyWorkshop`: the agent of the challengers blesses a party, at the word of its leader
- [x] 8.5 `FourSepulchers`: four members near the statue open a tomb
- [x] 8.6 `PrimevalIsle`: a dinosaur struck on the run stops for its haste
