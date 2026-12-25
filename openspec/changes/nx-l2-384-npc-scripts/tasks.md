# Tasks

The groups 1 and 2 are independent of each other. Task 3.3 needs group 2, task 4.1 needs group 2, task 4.2 needs the groups 1 and 2, task 5.1
needs group 1. The tasks 3.1 and 3.2 need nothing, task 5.2 comes after group 2, which changes `Speech` too. Group 2 and task 5.3 build on
`Spawns` and `ReflectionScope` as the change `nx-l2-384-dungeons` leaves them. Group 6 comes last. Every
converted script: the outcomes are read from the old class before it is replaced, `main` goes, and the script is broken once on purpose: a
test turns red for that reason (design §12).

## 1. Folders of their own

- [x] 1.1 `git mv` of `ai/others/VarkaKetra.java` to `ai/others/VarkaKetra/` and of `ai/others/Servitors/SinEater.java` to `ai/others/SinEater/`,
      with nothing but the package lines changed, as a commit of its own. The path of `VarkaKetra` in
      `docs/public/en/feature-map/region.md` goes with it: `FeatureMapPathsTest` checks it

## 2. Scripts hear of summons

- [ ] 2.1 `SummonHooks`, `SummonDeath` and `ScriptRegistration.summon`, with `SummonHooksTest` and the fixture `SummonPlay` (design §2, §12)
- [ ] 2.2 `Speech.sayBySummon(Summon, NpcStringId)` and `Spawns.dismiss(Summon)` (design §2)

## 3. Three NPCs go to their quests

- [ ] 3.1 Quest 24 hears whom the vampire Dorian sees; `Dorian` goes (design §3). `LostItemsTest` and the test of quest 23 make this quest too
      and pass it a `Speech`
- [ ] 3.2 Quest 65 answers for Katenar; his four pages move into its folder, the link on one of them names the quest, `Katenar` goes (design §4)
- [ ] 3.3 Quest 230 hears of a lost duel; `Servitors` goes. The slip of the condition stays (design §5)

## 4. Two summons

- [ ] 4.1 `DivineBeast` on the script API, with a test of its own: one row of looks for a player, however often the beast appears (design §6)
- [ ] 4.2 `SinEater` on the script API, with a test of its own: every line at its border (design §7)

## 5. The tribes, the gatekeepers and Sirra

- [ ] 5.1 `VarkaKetra` on the script API, a row for each tribe, with a test of its own (design §8)
- [ ] 5.2 `Speech.shoutInRegion` with `SpeechTest`, the walk of `World` from any object, and `CastleTeleporter` on the script API, with a test of
      its own (design §2, §9)
- [ ] 5.3 `ReflectionScope.status` with its case in `ReflectionScopeTest`, and `Sirra` on the script API, with a test of its own
      (design §2, §10)

## 6. On the merged tree, after groups 1 to 5

- [ ] 6.1 The architecture tests of `chronicles/high-five/boot`: the eight scripts leave the frozen list of old scripts and any other of
      `archunit-store` they stand in; `MOST_VIOLATIONS` goes down by as many lines, `STATIC_LOOKUPS` and `SINGLE_WRITER_TYPES` are set to the
      numbers found
- [ ] 6.2 `ScriptRules.TAKE_AND_GIVE_BY_THEMSELVES` loses `Dorian`, `Servitors` and `VarkaKetra`; in `PlayerWalkArchitectureTest`
      `chat.Speech` takes the place of `CastleTeleporter` (design §13)
- [ ] 6.3 `docs/specs/015-script-api.md` names `on.summon` beside `on.npc`; the table "Old and new" of `docs/runbooks/script-conversion.md`:
      `addSummonSpawnId`, `addSummonTalkId` and a listener for the death of a summon are `on.summon(..)`, `summon.say(..)` is
      `speech.sayBySummon`, `summon.unSummon(owner)` is `spawns.dismiss(summon)`
- [ ] 6.4 The server starts with the five scripts and without the three (`boot:test`)
