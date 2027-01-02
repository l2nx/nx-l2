# Tasks

After task 0.1, on the tree without any other, the twelve quests of design §12 are recorded and the folder is kept:

`./gradlew :chronicles:high-five:boot:recordQuests "-Pquest.names=Q(00003|00070|00118|00123|00146|00230|00334|00421|00454|00464|00503|10286)_.*"`

After every task the tree compiles, tests and benchmarks included, and the light tests of what it touched are green. A file that moves does so by `git mv`, in a commit before the one that changes it. In brackets: what a task needs.

On the tree with groups 1 and 2 the same plans are played again (`"-Pquest.plans=<the kept folder>"`), beside the work on 3.1 and 3.2: the two folders are equal but for the time in `summary.txt`. Task 3.4 begins after that.

A slip of a quest or of a command that is found on the way is kept and filed as an issue of its own.

## 0. The proof comes first

- [x] 0.1 The recorder writes down `QuestLogShown` and `QuestMarked` in the order they come, for the player and for the second one of a party, and `quests.txt` with one line for each quest of the server (design §10). Played twice on the same tree, the folders are equal

## 1. What lives gets its own place, on today's engine

Independent of each other but for the brackets.

- [x] 1.1 `LongTimeEvent` and `EventPeriod` become `event.WorldEvent` and `event.EventPeriod`, without a superclass, with `Spawns` for their NPCs; `ScriptScenes` and `ServerTextArchitectureTest` name the new class, `event.md` and `drop.md` of the feature map too (design §5)
- [x] 1.2 `QuestSound` goes: who plays a sound names the file of the client in `SoundPlayed`, the same file as before (design §2.1)
- [x] 1.3 `QuestLog.isCompleted`, `drop` and `countStarted`, with their cases in `QuestLogTest`; `QuestProgress.isInTheLog`, and its `start` is public. The two village masters, `SkillLearning` and `Subclasses` ask the log (design §4)
- [x] 1.4 `Tunatun`, `Jinia`, `Kier`, `Asamah`, `FourSepulchers` and `OracleTeleport` ask `Quests` and `QuestLog`; `Q00236`, `Q10295` and `Q10296` take the `Quests` of the script that asks them. `Tunatun`, `Jinia` and `Asamah` get a test first, against today's questions: never begun, started at each step they name, completed (1.3)
- [x] 1.5 `RiftEntered` and `RiftLeft`, and `Q00635_IntoTheDimensionalRift` that listens to them, with a test of its own: a fresh player, one who is on the quest already, one who leaves (design §6) (1.3)
- [x] 1.6 `FishFights` and `KrateiArena` spawn by `Spawns`; a case for the monster of the sea, which turns to the player, and one for the watchers at the start of a match and at their change, which are two kinds (design §5)
- [x] 1.7 `QuestStage` and `QuestEdits`, and `AdminShowQuests` goes through them. `QuestEditsTest` pins each order of design §3.1 by the rows and by what the client is told; what it expects is taken from the command as it is before the change
- [x] 1.8 `Quests` knows the quests of each NPC and has `current()`; `QuestRegistration`, `QuestWindow` and `AdminQuest` use that; `Talk.showNothingHere`. `QuestWindowTest` registers real quests, `AdminQuestTest` is new (design §4, §9) (1.3)

## 2. The tests stop naming the engine, still on today's engine

No expectation changes. Where a test cannot say what it means without an old class, `QuestPlay` gets the method.

- [x] 2.1 `QuestPlay` in the test fixtures: a quest at a step, completed, its step, its items, a value, and a quest without a script; `ScriptPlay` goes through it. `QuestLogTest`, `QuestProgressTest`, `QuestTalkTest`, `CharacterLoopJdbcTest` and the benchmark `CharacterFixture` name quests by `Quests`, and get the cases of design §12 about rows and about what the client is told.
      `QuestPartyTest` becomes `quest.PartyDrawTest` on `PartyDraw`, the case of `QuestStateTest` about the step after the end moves to `QuestProgressTest` (1.3, 1.8)
- [x] 2.2 The tests of scripts, the helpers and courses: `LordPlay`, `PailakaStage`, the dungeons, those that play several quests. One `Quests` in a field for each test. `QuestFields` and the test helper `QuestProgress`, which nobody uses, go (2.1, 1.4)
- [x] 2.3 The same for the quests 1 to 299 (2.1, 1.2)
- [x] 2.4 The same for the quests 300 to 599 (2.1)
- [x] 2.5 The same for the quests from 600 on (2.1, 1.4)
- [x] 2.6 `ReflectionScenes` takes `Quests` and `Spawns` from the context; the branches for a Seer Ugoros of the old engine go
- [x] 2.7 The same for `PlayerScenes`, `GraciaScenes`, `CombatScenes`, `WorldScenes` and `HighFiveApplicationTest`; the scene `timerOfAQuest_shouldEnd_whenItsPlayerLeaves` goes, `TimersTest` has it for the timers there are
- [x] 2.8 The same for `RaidScenes`, `SiegeScenes` and `ScriptScenes`; `everyZoneThatAScriptWaitsFor_shouldBeInTheDatapack` goes, since an unknown zone is a mistake of the script and stops the start (1.1)
- [x] 2.9 The recorder knows one kind of script: no old timers, no old talk, no events read from the source, no number of an NPC; the quests and their NPCs come from `Quests`. The form of plans and lines stays (design §10) (0.1, 1.7, 1.8, 2.1)

## 3. The engine goes

One after the other.

- [x] 3.1 The route to the old scripts: `OldScriptEvents`, `LastScriptNpc`, `WorldFacts.current`, and what calls them in `FollowScriptLinkHandler`, `PlayerWorldEntry`, `NpcClick`, `Guard` and `QuestWindow` (1.2, 1.8, 2.9)
- [x] 3.2 One load: `WorldLoader` calls `ScriptLoader.load()`; the staging with its 14 guards, `refuseTimers` and `acceptTimers` of the loop, the scan for a `main`, the `main` of `AdminVitality`, the old `Script`, `log-quests` and `log-scripts` with their lines in `settings.md` and `moved-settings.txt` (design §7, §9) (2.8, 2.9, 3.1)
- [x] 3.3 The old `Quest` is down to the quest: number, name, title, items and its state. Its timers, listeners, annotations, `OnKillNotifyTask`, the lists in `Npc` and `Player`, the two marks of `EventType`, the old half of `ScriptHookBenchmark`; `quest.md` and `ai.md` of the feature map (1.1, 1.2, 1.6, 1.8, 2.1 to 2.9, 3.2)
- [x] 3.4 `quest.Quest`, and `Quests` keeps them: the old `Quest`, `QuestOfTheLog` and `ScriptManager` are gone. The old `QuestState` holds the quest instead of its name. `ScriptRules`, `ScriptArchitectureTest` and `ComponentRules` ask for `script.Script`; `quest.md` of the feature map (design §3, §4) (1.4, 1.5, 1.7, 3.3)
- [x] 3.5 `quest.model.QuestState`, and the work of the old one in `QuestProgress`; `mechanics/script` is gone, and so is `Player.getQuestState`; `quest.md` and `server.md` of the feature map (design §3, §12) (3.4)

In 3.4 and 3.5 no expectation of a test changes: a test that has to be changed for more than an import is a finding.

## 4. What only the engine needed

- [x] 4.1 Eight events that nobody listens to, with the lines that raise them, `Npc.broadcastEvent`, `sendScriptEvent` and `isVisibleFor`, `Containers.Npcs` and `Monsters`, the classes named by `EventType`; `ListenersContainerTest` plays with another event. `Npc.scriptValue` and `NpcVariables`, which nobody writes, with what clears them in `Spawn` and `Npc` (design §8) (3.3)
- [x] 4.2 The answer of a listener is `TerminateReturn` alone, without a rank, `override` and `abort`; the case of `ListenersContainerTest` about `abort` goes, and one says that of two answers the first counts (design §8) (3.5, 4.1)

## 5. On the merged tree, after groups 1 to 4

- [x] 5.1 The twelve quests are played again with the plans of the kept folder (`"-Pquest.plans=<the kept folder>"`): the run recorded all twelve, and the two folders are equal but for the time in `summary.txt`, `quests.txt` among the files. A difference is looked for by playing the quest on the commits of 3.3, 3.4 and 3.5
- [x] 5.2 The architecture tests of `chronicles/high-five/boot`: the empty list of old scripts leaves `archunit-store` with its line in `stored.rules`, the six lines of `Quest` and `LongTimeEvent` leave the list of changing fields; `MOST_VIOLATIONS`, `STATIC_LOOKUPS`, `SINGLE_WRITER_TYPES` and the limits of `EntityFacadeSizeTest` are set to the numbers found
- [x] 5.3 The architecture tests of `architecture`: `OnKillNotifyTask` leaves the frozen list of `UsedTypeArchitectureTest`, and no new type is named there
- [x] 5.4 The server starts with the shipped files (`boot:test`), and once by hand with `l2nx.development.without-quests`, where a character with quests enters, leaves and keeps its rows. Among the scenes: `//setcharquest` with each of its orders, a dungeon whose quest goes on, a raid with its quest, an event that begins, `FirstStepsOfANewcomer`. `CharacterLoopJdbcTest`, `AccountPremiumAggregateWriteTest` and `ClanHallSiegeAggregateWriteTest` with their database
- [x] 5.5 With the real client of High Five: take a quest at an NPC that has several, give it up, complete a short one, a daily one twice; leave the game and come back in the middle of one. The list, the steps and the mark are those of before. Played on 2027-01-02; the button that gives a quest up was not reached by hand, `QuestLogTest` covers what it does
- [x] 5.6 `docs/runbooks/script-conversion.md` becomes `script-change.md`, with the links to it (design §10)
- [x] 5.7 Spec 015 as in design §10. Spec 001, how the server finds scripts: no `main`, and the folder comes from `ScriptEngine`. Spec 003: in the execution part the line about scripts that load staged (§7.3), in the wiring part the line about `Quest` and the limit of 1,000 lines. The page `zero-tick-engine` in both languages: the same line about the load. Spec 012 §3.4 and §3.6 and spec 014 §5: no old script and no `OldScriptEvents`, and `QuestProgress` in place of `QuestState`
- [x] 5.8 The glossary in both languages: `quest`, `quest-state` and `world-event` name the classes of nx-l2, and so does `script`, beside those of the other servers
- [x] 5.9 `mechanics.script`, `LongTimeEvent`, `ScriptManager` and `QuestState` are found in no file but the history of changes and what the feature map and the glossary say of other servers
