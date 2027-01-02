# Design

## 1. Where things stand

777 classes implement `script.Script`. None extends the old `mechanics.script.Quest` or its child `Script`; the only class that still does is `LongTimeEvent`, for its name and for `addSpawn`. The frozen list of old scripts is empty. So `ScriptEngine.executeScriptList` finds nothing to run, `ScriptManager` stages an empty load, `OldScriptEvents.enter` walks over an empty map, and no old timer is ever started.

What is alive in those classes is three things that are no engine: **the quest** (its number, name, title and items), **how far a player is in it**, and **the calendar of an event**. They get a place of their own, and then the rest goes.

## 2. What goes, and who used it

| Part | Production code that uses it | Tests | What takes its place |
| --- | --- | --- | --- |
| `Quest`, the base class: constructor with a number, `add..Id`, `set..Id`, `on..`, `notify..`, `register..`, annotations, dialogs, about a hundred static helpers | `LongTimeEvent` | `ScriptHookBenchmark`, `QuestTest`, `QuestPartyTest` | nothing; the script API has each of them already |
| `Quest`, the quest itself | `Quests`, `QuestRegistration`, `QuestProgress`, `QuestLog`, `QuestWindow`, `QuestTalks`, `DimensionalRift`, `AdminQuest`, `AdminShowQuests` | about 50 | `quest.Quest` (§3) |
| `Quest.addSpawn` | `LongTimeEvent`, `FishFights`, `KrateiArena` | 7 files of scenes | `Spawns.spawn` |
| `Quest.getNoQuestMsg`, `getAlreadyCompletedMsg` | `Talk`, `Click`, `QuestWindow`, `QuestTalks` | none | `Talk.showNothingHere(player, npc)`; the second one is private in `QuestTalks` (§4) |
| `QuestState`, `State`, `QuestType` | the slice `quest`; `VillageMaster`, `VillageMasterKamael`, `SkillLearning`, `Subclasses`, `DimensionalRift`, `AdminShowQuests`; the scripts `Jinia`, `Kier`, `Asamah`, `Tunatun`, `FourSepulchers` | about 70 | `quest.model.QuestState`, `QuestStage`, `QuestProgress` (§3); callers ask `Quests` or `QuestLog` |
| `QuestOfTheLog` | `Quests`, `QuestLog` | none | the flag `abandonable` of a quest |
| `QuestTimers`, `QuestTimer`, `PlayerTimers`, `timers.*` | `Quest`; two lists in `Npc`, one in `Player`; `AdminQuest` shows them | `NpcTest`, `PlayerTest`, one scene, the recorder | nothing; the script API has `Timers` |
| `QuestListeners`, `ListenerRegisterType`, nine annotations, three kinds of listeners | `Quest`, `AdminQuest` | `ScriptScenes`, `QuestWindowTest` | nothing |
| `ScriptManager`: the load in stages, scripts by name, `checkNotStaging` | `WorldLoader`; 14 places that add something | 5 files | nothing (§7) |
| `ScriptManager`: quests by name and number | `Quests`, `QuestLog`, `QuestWindow`, `QuestState`, `DimensionalRift`, two admin commands | about 70 | `Quests` keeps them (§4) |
| `Loop.refuseTimers`, `acceptTimers` | `ScriptManager` | `LoopSchedulingTest` | nothing |
| `ScriptEngine.executeScriptList`, `ScriptCatalog.scripts` with a `main` | `ScriptManager` | `ScriptCatalogTest` | nothing; `executeScript` stays for the two lists of handlers |
| `OldScriptEvents`, `LastScriptNpc`, `WorldFacts.current` | `FollowScriptLinkHandler`, `PlayerWorldEntry`, `NpcClick`, `Guard`, `Quest` | 2 files, the recorder | nothing |
| `Script` of the old kind | `LongTimeEvent` | `ScriptManagerTest` | nothing |
| `LongTimeEvent`, `EventPeriod` | `Events`, `EventRegistration`, `EventDropManager` | 4 files | `event.WorldEvent`, `event.EventPeriod` (§5) |
| `QuestSound` | 17 scripts, the effect `Sow`, `CaptchaManager` | 5 files | each script names the file it plays (§2.1) |
| `OnKillNotifyTask` | nobody | none | nothing |
| `Npc.scriptValue`, `NpcVariables` | `Spawn` clears them, nobody writes one | `NpcTest`, the recorder | nothing; the script API has `ScriptState` |
| 8 events of the server, 2 marks among the event types, the ranks of listeners | raised, heard by nobody | `ListenersContainerTest` | nothing (§8) |
| `l2nx.development.log-quests`, `log-scripts` | `ScriptManager`, for old scripts alone | none | nothing (§9) |

Data: nothing of the datapack names a class of the engine. `config/Scripts.xml` keeps its meaning: it leaves scripts out by folder or file, whatever they are written for.

`AdminVitality` has a `main` that makes an object and throws it away. It goes with the scan that could have run it.

### 2.1 The sounds

`QuestSound` names sound files of the client. Of its 42 constants in use 36 have one user, and about 40 files write the name of a file themselves already: `new SoundPlayed("ItemSound.quest_middle")`. The list goes. Who plays a sound names its file, in a constant of its own where it plays it more than once; the sounds of every quest (accepted, next step, finished, item found, given up) are private constants of `Quests` and `QuestProgress`, which play them.

> 🤖 Machine decision, 2027-01-02: no list of sounds. A name that one script uses says nothing to the others, and a list would be the second way beside `SoundPlayed`. Not validated by a human.

## 3. The quest in the slice `quest`

Three classes, none of which knows a script.

**`quest.Quest`**, final, made by `Quests` alone:

| Field | Was | Meaning |
| --- | --- | --- |
| `id` | `id` | the number the client knows |
| `name` | `name` | what links and stored rows call it |
| `titledAs` | `titledAs` | whose title the list of an NPC shows; above 10,000 the client counts 5,000 less, as in `getNpcStringId` |
| `abandonable` | the class `QuestOfTheLog` | whether the player may give it up |
| `daily` | the set `Quests.daily` | whether it may be done again after 6:30 |
| `items` | `registeredItemIds` | what leaves the bag with its end |

`items` and `daily` are set while its script registers, by package-private methods, and not after the start.

Not taken over: `customQuest` with its branches, since `setCustom` has no caller; `getPath`; the check for a number of 1 to 19,999, which told quests from scripts. All that is in the registry now is a quest, and every number lies in that range.

**`quest.QuestStage`**: `CREATED`, `STARTED`, `COMPLETED`, each with the word its row holds: `Start`, `Started`, `Completed`. An unknown word is `CREATED`, as today.

**`quest.model.QuestState`** is plain data, in the component `QuestStates` as today:

| Field | Meaning |
| --- | --- |
| `quest` | the quest itself. Today its name, and a search at each question |
| `stage` | |
| `storedStage` | what the row of the stage holds, `null` while none is written. A quest that was begun "for now" differs here |
| `values` | the other rows by name, as text, `cond` with the step among them |

**`QuestProgress`** stays the one way to ask and to change. What `QuestState` did with a player goes into it, and with the end of a quest `Items.takeAll(player, quest.items)`. It keeps an `Items` in a constant, as the old `Quest` does, since `QuestLog` and `QuestEdits` are static.

The step is read from `cond` whenever somebody asks, 0 for a quest that is not started. Today a number is kept beside the text and has to follow it at four places; to read one or two digits costs a kill nothing.

| Old `QuestState` | Now |
| --- | --- |
| `setState(state, saveInDb)` | `enter(stage, stored)`, package-private: nothing when it is there already, else the stage, the stored stage, the log for the client |
| `set(name, value)`, `setCond(step)` | `write(name, value)`, package-private. Of `cond`, when the step is another one, it also keeps the mask of skipped steps, then the log for the client, then the mark |
| `setInternal` | only for rows that are read: it tells nobody |
| `startQuest`, `exitQuest` in four forms, `setRestartTime`, `isNowAvailable` | `start`, `finish`, `finishQuietly`, `finishRepeatable`, `drop`, `mayBegin`, which call them today |
| `getInt`, `get`, `isSet` | `get(QuestCounter)`, `knows`, `isAbout` |
| `remembers`, `memoState` in four methods, `setCond(step, sound)`, `unset` | `unset` is for the game master (§3.1); the others have no caller |

The body of each is moved, not written anew: the order in which the client is told, the mask with its highest bit, the empty text for no value, and the values that are emptied only after the log was told.

**What is stored does not change.** A row of `character_quests` is (character, quest name, name, content). A quest has the row `<state>` once a stage was stored, and one row for each value, `cond`, `__compltdStateFlags` and `restartTime` among them, with `NULL` for an empty text. Rows of a quest the server does not know are kept or dropped by `l2nx.quest.forgets-unknown`, and until the log is opened a save writes the rows as they were read. Values under old names, such as `memoState` of a quest that was begun before its conversion, stay until the quest ends.

> 🤖 Machine decision, 2027-01-02: the values stay texts by name, instead of a number for the step, a mask and a date as fields of their own. They are what the rows hold, and a second form beside them would need a translation in both directions for nothing. Not validated by a human.

### 3.1 The game master

`AdminShowQuests` (`//charquestmenu`, `//setcharquest`) changes what scripts may not: any value by its name, a stage without the quest itself. It gets **`quest.QuestEdits`**, static methods for commands that are no beans, so that `QuestProgress` does not have to offer these to scripts:

| Method | Order | Does |
| --- | --- | --- |
| `nameOf(questId)` | every order with a number | the name, `null` for none |
| `begin(player, questId)` | `state CREATE` | a new state, started, at step 1 |
| `complete(player, questId)` | `state CC` | a new state, completed: the quest items go, without a sound; a daily one may begin again from 6:30 |
| `end(player, quest, forgets)` | `state COMPLETED 1`, and `0` or no last word | as a script would end it, without a sound: with `1` it may begin again at once, else it stays completed, a daily one until 6:30; nothing for a quest that is not started |
| `delete(player, quest)` | `state DELETE` | ends it and takes it out of the log |
| `write(player, quest, name, value)`, `erase(player, quest, name)` | a value, `delete` | as `QuestProgress.write`, but nothing under the name `<state>`: the stage has the orders above; `erase` tells nobody but the log |
| `stageOf(player, quest)`, `valueOf(player, quest, name)` | the page and the log of deeds | |

All but `end` tell the client the log and the mark of the step afterwards, as `showLog` does. The button "Create & Complete" is `CC`.

An order for a quest the player does not have ends in an exception today. `QuestEdits` does nothing then, and the page opens.

## 4. Where the quests are kept

**`Quests` is the registry,** the bean that scripts define their quests with already. It holds them by name, in the order they came; a second one of the same name takes the place of the first. Search by number walks over them: only a player who gives a quest up and a game master ask that way.

**It knows the NPCs.** Today `QuestRegistration` leaves a `DummyEventListener` of the type `ON_NPC_QUEST_START` or `ON_NPC_TALK` at the template of the NPC, and `QuestWindow` and `AdminQuest` read the owners of the listeners. Instead `Quests` has two maps from the number of an NPC to its quests: where a quest begins, and where it talks. `QuestWindow.list` offers the same quests in the same order, by number, then by name: those one can help with, those that talk here and that the player has, those that begin here.

**`Quests.current()`** is a static way to the bean for what is no bean: `QuestLog.open` at the entry of a player, `QuestLog.abandon`, `QuestEdits` and `AdminQuest`. `EventStarts` and `GraciaSeeds` have the same.

> 🤖 Machine decision, 2027-01-02: one static way to the bean, with a TODO that names the commands, instead of a registry of its own as a singleton. It replaces some 20 calls of `ScriptManager.getInstance()`. Not validated by a human.

**Questions of code outside the slice:**

| Who | Asks today | Then |
| --- | --- | --- |
| `VillageMaster`, `VillageMasterKamael` | `getQuestState(name)`, `isCompleted` | `QuestLog.isCompleted(player, name)` |
| `SkillLearning` | the same | `skill.QuestsDone`, an interface that `Quests` implements: the slice `skill` may not know `quest`, as with `ClanTeaching` |
| `Subclasses` | `exitQuest(true)` of Q00422 | `QuestLog.drop(player, name)`: nothing for a quest that is not started |
| `OracleTeleport`, `QuestWindow` | the size of `startedBy` | `QuestLog.countStarted(player)` |
| `Asamah` | `isCompleted` | `quests.of(player, X.class).isCompleted()` |
| `Jinia`, `Kier` | `isCond(n)`, `isCompleted` | `isAtStep(n, ..)`, `isCompleted()`. In play a step other than 0 exists only in a started quest (the exception: §9, game masters) |
| `Kier` | there is a state and it is not completed | `isStarted()` |
| `Tunatun`, `FourSepulchers` | there is a state | `isInTheLog()`, new: there is a state, whatever its stage; a quest that was given up, or that can be repeated and has ended, has none |
| `Q00236`, `Q10295`, `Q10296` | `new Quests()` in a static method for another script | the other script hands its `Quests` in |

`new Quests()` in a script works only because all of them share `ScriptManager`. With the quests in the bean it would be empty, so these go first (task 1.4).

**The page of an NPC that has nothing** is `data/html/noquest.htm`. `Talk.showNothingHere(player, npc)` opens it for `Talk`, `Click` and `QuestWindow`. The texts in the code for a missing page go: both pages are in the datapack.

## 5. An event of the calendar

`LongTimeEvent` becomes **`event.WorldEvent`**, the name of the glossary (`world-event`), and `EventPeriod` moves beside it, both by `git mv`. It loses its superclass and nothing else: `Events.define` makes it, `on.whenLoaded` lets it look at the date, `EventDropManager` keeps its drops by it, `WorldEvent.Begun` tells its begin.

- `onActivate` is `start`, package-private, as are the questions only `EventRegistration` asks. `ScriptScenes` lies in another package and calls it today: it runs what the script has registered for the start instead, the first entry of `starts`, which it reads already. The load reads the file in the constructor, so `FileReadRules` no longer has to take a method `onActivate` for a load.
- `addSpawn` is `Spawns.spawn` in the open world with `scheduleDespawn(millisToEventEnd)` after it. An NPC that cannot come was a warning and `null`; now it is the exception of `Spawns`, which ends the piece of mass work it runs in and is logged there. The others come as before.
- `addSpawn` gave no time to leave when that time was 0 or less. The same question stays.

`FishFights` and `KrateiArena` keep a `Spawns` in a constant, as the old `Quest` did: neither is a bean. A monster of the sea that cannot come was `null` too, and the next line failed.

## 6. The dimensional rift

`DimensionalRift` looks for the quest 635 by its number, begins it for each member of the party and ends it in the waiting room. Instead it tells two facts of the slice `sevensigns`, `RiftEntered(Player)` and `RiftLeft(Player)`, and `Q00635_IntoTheDimensionalRift` listens:

- `RiftEntered`: `if (progress.mayBegin()) progress.start()`, with the sound of a quest that is taken. `start` becomes public for it.
- `RiftLeft`: at step 1 `progress.finishRepeatable()`.
- The entry into the game: a started one is dropped without a sound. Nobody enters the game inside the rift, so this is for who was in it when the server stopped.

The facts are published where the quest was changed: before the teleport of each player into the first room, and after the teleport into the waiting room. Who leaves early, by a scroll, to a village or out of the party, while the others go on, is told of at that moment, once. A `WorldFact` reaches the scripts within the call, so the client hears of the quest and of the teleport in the same order.

> 🤖 Machine decision, 2027-01-02: the quest listens to the rift, instead of the rift asking `Quests` for the number 635. It is how the territory war and the tutorial do it. Not validated by a human.

## 7. One load

`ScriptManager.loadAllScripts(scripts::load)` stages the old scripts, hands the names they took to `ScriptLoader.load`, registers and activates them. With none of them `WorldLoader` calls `scripts.load()` itself. The order of the start stays:

1. `MasterHandler`
2. `scripts.load()`: every script is created, sorted by the name of its class, and registers; a mistake of any of them stops the start
3. `TerritoryWarManager.takeUp()`
4. `scripts.start()`: every script reacts, by the number of its quest and then by name, and then each runs its `whenLoaded`
5. Hellbound, the spawns of the datapack and all that follows

- `ScriptLoader.load` loses the names of the old scripts. Two scripts of one name are still a mistake, in `Scripts.register`.
- `ScriptEngine` keeps `executeScript` for `MasterHandler` and `EffectMasterHandler`, the exclusions, the folder of a script and the list of the scripts, `newScripts` under the name `scripts`. `ScriptCatalog` has one list, and no longer looks for a `main`.
- `checkNotStaging` guarded 14 places against a script that spawns or registers from its constructor while others are not there yet. Today it can refuse nothing: no old script is ever staged, and it was never on for the new ones. So its 14 calls go with the two methods of the loop, `refuseTimers` and `acceptTimers`.
- Spec 003 and the page `zero-tick-engine` say that a constructor which spawns or schedules fails the start. That was true of the old scripts alone; both describe the load of today from now on.
- The start logs how many scripts it has loaded, and no longer "0 scripts" of the old kind and the quests apart.

## 8. The events of the server

The bus stays: `EventDispatcher`, `ListenersContainer`, `Containers.Global` (the jail) and `Containers.Players`, and every event a hook of the script API, an effect or a manager listens to.

**Gone, because nobody listens:** `ON_CASTLE_SIEGE_OWNER_CHANGE`, `ON_FORT_SIEGE_FINISH`, `ON_ITEM_BYPASS_EVENT`, `ON_NPC_CAN_BE_SEEN`, `ON_NPC_EVENT_RECEIVED`, `ON_PLAYER_SKILL_LEARN`, `ON_PLAYER_PROFESSION_CANCEL`, `ON_DAILY_RESET`, each with its record and the lines that raise it; `ON_NPC_QUEST_START` and `ON_NPC_TALK`, which were marks (§4). With them go:

- `Npc.broadcastEvent`, `Npc.sendScriptEvent` and `Npc.isVisibleFor`, which only asked or raised them. Who sees an NPC is then the rule of `WorldObject`, which was the answer all along;
- `Containers.Npcs` and `Containers.Monsters`, to which nobody adds, with their branches in `Creature`;
- the superclass `ListenersContainer` of `AbstractResidence`;
- the classes an `EventType` names, with their two methods, and in `EventDispatcher` the methods without a caller.

An item whose link names a script and an event did nothing without a listener, and does nothing now.

**The answer of a listener.** A rank (`priority`), `override` and `abort` were for the annotations and functions of old scripts. Every listener has rank 0 and no answer uses the two flags, so listeners stay in the order they came, and the first answer that is given counts. `AbstractEventReturn` goes, `TerminateReturn` is a record with one value, `executeEvent` and `notifyEvent` lose the class of the answer. This touches 27 tests of scripts by one argument each and is the last task (4.2), so that it can be left out without harm.

## 9. What anybody notices

**Players:** nothing. One difference can only be made by a changed client: a link that opens the talk of a quest that exists in the log alone (territory war) is answered by the page of an NPC that has nothing, instead of by nothing. No page offers such a link, and a link nobody offered is refused before that.

**Game masters:** `//show_quests` shows the same quests of an NPC. `//quest_info` shows number, name, NPCs and items. "Descr", "Path", "Events" and "Timers" go: since the conversion they showed the same for every quest. `//setcharquest`: §3.1. A quest that an order has left neither started nor completed (a step written into one that is not started) counts for `Kier` and `Jinia` as not begun, where `Kier` greeted the player as one who is on it.

**The owner of a server:** `l2nx.development.log-quests` and `log-scripts` have done nothing since the last script was converted. They go, and a file that still sets one stops the start with its name, as every unknown setting does. The two lines of `moved-settings.txt` for the old `Development.ini` say "no setting any more". Scripts of one's own that extend the old `Quest` no longer compile. Whoever leaves out quests in `config/Scripts.xml` and keeps the scripts that ask for them: `Kier`, `Jinia`, `Asamah`, `Tunatun` and the entrance of the Four Sepulchers then fail with a line in the log, as the 28 scripts that ask `Quests` do already, and no longer take the quest for one never begun.

## 10. Recording, runbook, spec

- **`recordQuests` stays.** It plays a quest as a player does and writes the answers down, so it compares two versions of any quest, not only an old script with its conversion, as `recordWorn` does for items. It loses what it knew of old scripts: their timers, their talk, the events read from a `switch`, the number of an NPC. The form of its plans and lines stays, or the comparison of this change would be worth nothing.

  > 🤖 Machine decision, 2027-01-02: the recorder is kept and made smaller, instead of being deleted with the conversion it was built for. Not validated by a human.

- **It sees the quest log from now on** (task 0.1, before anything else). Its client drops `QuestLogShown` and `QuestMarked` today, so the one thing this change could do to both clients would not show in any record. It writes both down in the order they come, for the player and for the second one of a party. Beside the records it writes `quests.txt`, one line for each quest of the server, whichever were asked for: number, name, number of the title, daily, whether the player may give it up, items, the NPCs where it begins and where it talks.

  > 🤖 Machine decision, 2027-01-02: the recorder is widened before the first record, instead of leaving the quest log to the unit tests alone. Not validated by a human.

- **`docs/runbooks/script-conversion.md`** is of no use as it is: there is nothing to convert. It becomes `script-change.md` by `git mv`, "How to change a script and prove that nothing else has changed": the models to copy from, record, change, play again, explain the differences, what the record does not see, and the mistakes that are about the script API. The table "Old and new" and "What the API itself changes" go: their left half is the engine that is gone, and a reader would learn it from there.

  > 🤖 Machine decision, 2027-01-02: the table goes, instead of moving to a page for those who bring scripts of L2J Mobius along. It stays in the history of the repository. Not validated by a human.

- **Spec 015** tells of the API as it is: §1 in the past tense, without the numbers of files; §8 without the steps of the delivery, but with every machine decision about a quest that stands there, since those are still open; §9 goes, its points are done.
- **Rules.** `ScriptRules` loses `NO_NEW_SCRIPT_OF_THE_OLD_API`: the compiler refuses a class that extends what does not exist. The rules about changing fields ask for `script.Script` alone. `ComponentRules` forbids a component to know a `Script`, where it named the old `Quest`.

## 11. The order

1. **What lives gets its own place,** on today's engine (group 1). Each task takes one user away from it.
2. **The tests stop naming it** (group 2), still on today's engine. So the tests that judge the exchange are written and green before it, and the exchange changes none of their expectations.
3. **The engine goes** (group 3), from the outside in: the route of events, the load, the base class down to the quest, then the quest with its registry, and last how far a player is in it.
4. **What only the engine needed goes** (group 4).

Before all of them the recorder learns to see the quest log (group 0).

The one big step is cut in three, so that what can lose the progress of a player is read alone:

- `quest-shell` (3.3) only deletes and leaves an old `Quest` of about 80 lines;
- `quest-entry` (3.4) exchanges that one and `ScriptManager` for `quest.Quest` in `Quests`. The old `QuestState` stays, and holds the quest instead of its name;
- `quest-state` (3.5) exchanges `QuestState`: some 20 files, and the only ones with a rule in them are `QuestProgress`, `QuestLog` and `QuestTable`.

## 12. What can go wrong, and what shows it

| Risk | Where | How it is kept, and proved |
| --- | --- | --- |
| a stored row changes its form, or a quest forgets its step | 3.5 | `QuestLogTest` and `QuestProgressTest` compare rows, not objects, since 2.1, and spell each row out (`<state>`, `Started`, `__compltdStateFlags`, the number of the mask): what the old server has stored the new one has to read. New cases there before the exchange: each way to end, the daily date, a quest begun "for now", the same after the player has left and come back, when its step is stored without a stage, the mask when a step is skipped, when the next is taken and when it goes back, a value that is no number. `CharacterLoopJdbcTest` saves and loads on a real database |
| the client is told in another order, once more or once less | 1.5, 3.5 | the records hold log and mark in their order since 0.1. The same tests verify the sounds too: log before mark, sound last; an end tells the log once, giving up twice |
| an event comes a pass earlier or later | 1.5, 4.1 | no call between `notifyEvent` and `notifyEventAsync` is changed. A fact is told within the call, as the rift did |
| a script spawns before others listen | 3.2 | the order of §7 is the one of today. `ScriptLoaderTest` has the order of `react` and `start`; the started server shows the rest |
| a listener found by reflection or by its owner is no longer found | 1.1, 1.8, 2.8, 2.9 | the places are known: `QuestWindow`, `AdminQuest`, `QuestPlan` by the owner; `ScriptScenes` by the field `arg$1` and the dates of the event and by the maps of `ScriptManager`; `QuestRecorder` by the field `timers`. Each has its task |
| a quest is missing in the list of an NPC | 1.8, 3.4 | `quests.txt` of every quest; `QuestWindowTest` with real registrations instead of mocked listeners: begins here, talks here, can help, both, none; the order by number |
| two `Quests` in one test, and the play asks the wrong one | 2.2 to 2.5 | a test has one; 14 files with more get a field. A wrong one fails with the name of the quest it does not know |
| a deleted event had a listener after all | 4.1 | an enum value that somebody names does not compile. Listeners are added by the enum alone |
| a spawn that failed quietly now throws | 1.1, 1.6 | §5; the NPCs of all events and of the cube are in the datapack, and the start checks those of the events |
| a class is left without a user | all | `UsedTypeArchitectureTest` names it |

**The comparison.** After task 0.1 `recordQuests` plays twelve quests, one or two of each kind: 3 (short), 70 (a saga), 118 and 123 (one helps the other), 146 (title of another), 230 (long), 334 and 454 (helpers, daily), 421 (remembers an item), 464 (begun by an item, daily), 503 (a clan), 10286 (an instance). The same plans are played again twice: on the tree with groups 1 and 2, where nothing but the recorder and the edges have changed, and on the merged tree. **The folders are equal;** there is no difference with a reason. The first replay tells a slip of the recorder from one of the engine.

**What it does not see,** and what does: the recorder asks the script, not the window of the NPC, and begins each case at a state it makes itself.

| Not in a record | Checked by |
| --- | --- |
| the list of an NPC, the fortieth quest, the full bag | `QuestWindowTest`, `quests.txt`, the real client (5.5) |
| rows written and read, the entry, a quest the server does not know | `QuestLogTest`, `CharacterLoopJdbcTest`, 5.4 |
| a quest given up in the log, the quests that exist in the log alone | `QuestLogTest`, `QuestProgressTest`, `TerritoryWarQuestsTest` |
| the order of a sound among the other events, the date of a daily quest | `QuestProgressTest` |
| the orders of a game master | `QuestEditsTest`, recorded against the old classes in 1.7 |
| the order in which scripts, spawns and facts come at the start | `ScriptLoaderTest`, the started server |

> 🤖 Machine decision, 2027-01-02: twelve quests, instead of all of about 500, which would play for hours. What the exchange touches is the same code for each of them, and what differs from quest to quest stands in `quests.txt`. Not validated by a human.

## 13. Cost on the world loop

Less. A question to a quest no longer searches a registry by name, an entry no longer walks a map of scripts, an NPC that leaves and a player who leaves no longer walk three lists of timers, a look at an NPC no longer asks for listeners. Two maps of numbers are read when somebody opens the quests of an NPC. Nothing new runs by itself, and nothing grows with the players online.

## Open questions

None.
