# Tasks

Group 1 comes first. The groups 2 and 3 are independent of each other; in group 3 the tasks follow one another. Group 4 follows on group 3, group 5 comes last, on the merged tree.

Every converted script: the outcomes are read from the old class before it is replaced, `main` goes, and the script is broken once on purpose: a test turns red for that reason (design §7).

## 1. The common code

- [x] 1.1 `Death.kill` for any creature and `Death.keepTheBody`, each with its case in `DeathTest` (design §2)

## 2. Valakas

- [x] 2.1 `Valakas` on the script API with `ValakasFilm` beside it and a test of its own: his life, the restart in each status, the film, the fight, the end (design §3)
- [x] 2.2 The way to him in the same script: Klein, the Heart of Volcano, the gatekeepers and the cubes. Nine pages move by `git mv`, `31385-01.htm` goes, the links name `Valakas`; `ValakasTeleporters` and its test go. In one commit with 2.1: the old
      teleporters start the old fight by the name of its timer (design §3)

## 3. The battle with Freya

- [x] 3.1 `CastleRuns`, `Run` with its modes and stages, and `IceHall`, with a test of the hall. Nothing uses them yet, the old script goes on (design §4, "The classes", "The hall")
- [x] 3.2 `FreyaSkills` and `Glakias`, each with a test; `GlakiasTest` pins that he forgets the hate alone, as `IceQueensCastleBattleTest` does for the old class until 3.3 (design §4)
- [x] 3.3 `IceQueensCastleBattle` on the script API: entry, Sirra, the course, the helpers, the end; its test asks it by clicks, links, blows, kills and time. `Sirra` and `SirraTest` go, her five pages move by `git mv`; `FightsToTheEndTest` goes; the
      comment in `Q10286_ReunionWithSirra` names the steps the battle sets (design §4)

## 4. What only the old script used

- [x] 4.1 `InstanceScript`, `ReflectionScope.status`, the status and the parameters of `InstanceWorld`, `addDeathId` and `playMovie` of `Quest` go, with the cases that test them; the scene that shows a film asks `Movies.play`;
      `docs/public/en/feature-map/reflection.md` names `InstanceScript` no longer (design §9)

## 5. On the merged tree, after groups 1 to 4

- [x] 5.1 The scenes of `RaidScenes` and `ReflectionScenes`: `RaidsOnValakas`, which takes over what `DeathOfValakas` asked, brings him by `callTheBoss` and asks by clicks at Klein, the Heart of Volcano and a cube; `FightWithFreya` enters at Jinia, lets time pass until everybody
      stands there, opens the door at Sirra and speaks to Kegor by links; the mate of the hero has level 82, which is asked of every member now.
      Outcomes unchanged. The branches for old bosses leave `callTheBoss`, `restartTheBoss` and the scenes (design §7)
- [x] 5.2 Two scenes with `PassWatch`: 200 players in the lair of Valakas (the film, the cubes, everybody sent out after the end and after 15 minutes without a blow); a raid of 27 with Freya (the entry, the begin of the third act, the end of an act).
      No pass takes 50 ms; the longest ones are written into design §3 and §8
- [x] 5.3 The architecture tests of `chronicles/high-five/boot`: the three old scripts and the three fields of `Valakas` leave the frozen lists in `archunit-store`; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and
      `SINGLE_WRITER_TYPES` are set to the numbers found
- [x] 5.4 The server starts with the two scripts, and Valakas is restored in each of his four statuses
- [x] 5.5 `docs/runbooks/script-conversion.md`, the table "Old and new": the two methods of design §2; its rows that name `InstanceManager.getWorld`, `world.getStatus` or `enterInstance` stay only where an old script still has them
- [ ] 5.6 The full check and the live run

## 6. Repairs

- [x] 6.1 `IceQueensCastleBattle`: Glakias who falls before the clock runs out is a won act; `Glakias` shouts and calls Breaths in an act only (design §4)
- [x] 6.2 `Valakas`: the half hour is a timer of the boss that `GrandBosses` keeps, and only the death of that one ends a raid (design §3)
