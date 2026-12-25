# Tasks

The groups 2, 3, 4, 6, 7 and 9 need group 1; the groups 5, 8 and 10 do not. The groups 3 and 4 also need the shared test of 2.1. Otherwise the groups
are independent of each other. Group 11 comes last. Every converted script: the outcomes are read from the old class before it is replaced, `main` goes, and the script is broken once on purpose: a test turns red for that
reason (design §15).

## 1. The common code

- [ ] 1.1 `enterTogether` asks for the place of each who enters, from the state of the run found once (design §2)
- [ ] 1.2 `ReflectionScope.hideDoor`
- [ ] 1.3 `Scenes.hide`, `show` and `takeFightingPose`
- [ ] 1.4 `Speech.whisper` takes parameters
- [ ] 1.5 `docs/runbooks/script-conversion.md`: the new methods in the table "Old and new", and `teleToLocation(x, y, z, true)` inside a reflection, which is
      `movements.teleport` and not `teleportNear`

## 2. The prisons of the castles

- [ ] 2.1 The cases of the castle, of Zaken and of Nornil's Garden leave `RunsAfterALogoutTest`; the groups 2, 3 and 4 play them in tests of their own
- [ ] 2.2 `FortContracts.answerOf`, with a test
- [ ] 2.3 `CastleDungeon` on the script API, with a test of its own; `InstanceTermsTest` knows `enterTogether` as a lock (design §4)

## 3. Zaken

- [ ] 3.1 `CavernOfThePirateCaptain` on the script API, with a test of its own that compares every room and candle with the old arrays (design §5)

## 4. Nornil's Garden

- [ ] 4.1 The template: minutes, time empty, no `removeBuffs`, the first guard and the four ambushes, with a test over the shipped file (design §6)
- [ ] 4.2 `NornilsGarden` on the script API, with a test of its own

## 5. The visit to Mother Nornil

- [ ] 5.1 `NornilsGardenQuest` on the script API, with a test of its own (design §7)

## 6. The temple of quest 128

- [ ] 6.1 `PailakaSongOfIceAndFire` on the script API, with a test of its own (design §8)

## 7. The way to Latana

- [ ] 7.1 `lethalable="false"` in the data of Latana (18660)
- [ ] 7.2 `PailakaInjuredDragon` on the script API, with a test of its own; the case of Latana leaves `FightsToTheEndTest` for it (design §9)

## 8. The tent, the hideout and the library

The first click on their NPCs opens the page `<npc id>.html` (design §3, l2nx/nx-l2#921).

- [ ] 8.1 `SSQElcadiasTent` on the script API; its test asks the script by a talk (design §10)
- [ ] 8.2 `SSQHideoutOfTheDawn` on the script API, with a test of its own
- [ ] 8.3 `SSQLibraryOfSages` on the script API, with a test of its own

## 9. The Necropolis of the past

- [ ] 9.1 `SSQDisciplesNecropolisPast` on the script API, with a test of its own; the seven who fight stand in the template (design §11)

## 10. The monastery of the Seven Signs quests

- [ ] 10.1 `SSQMonasteryOfSilence` on the script API, with a test of its own; the first click on its four devices opens their page (design §3, §12,
      l2nx/nx-l2#921)

## 11. On the merged tree, after groups 1 to 10

- [ ] 11.1 The scenes of Nornil's Garden and of the monastery in `ReflectionScenes` ask the scripts through their links; outcomes unchanged
- [ ] 11.2 A scene that opens each of the eleven dungeons once: the NPCs, doors and groups the scripts name are there
- [ ] 11.3 The architecture tests of `chronicles/high-five/boot`: the eleven scripts leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes down by as many
      lines, `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the numbers found; `SSQDisciplesNecropolisPast` leaves the list of scripts that take and give by themselves in
      `ScriptRules`
- [ ] 11.4 The server starts with the eleven scripts (`boot:test`)
