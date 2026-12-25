# Rewriting a script for the script API

How to move one quest, boss, instanced zone or event from `Quest` and its subclasses to `Script`. The design and its reasons are in
[spec 015](../specs/015-script-api.md); read §3 once before the first script. Models to copy from, in
`chronicles/high-five/scripts/src/main/java/app/l2nx/highfive/scripts`:

| Script | Shows |
| --- | --- |
| `quests/Q00003_WillTheSealBeBroken` | a short quest: start, talks, kills |
| `quests/Q00230_TestOfTheSummoner` | a long quest: equal parts as a table, state and timers of an NPC |
| `instances/MithrilMine` | an instanced zone that belongs to a quest |
| `events/MasterOfEnchanting` | a shop and an event with a period |
| `ai/bosses/Antharas` | an epic boss: phases, scene, restart |

## What the API itself changes

The same in every rewritten hunt, on purpose. A comparison of the records shows them again and again; anything else needs a reason of its own.

| Part | Before | Now |
| --- | --- | --- |
| who gets the trophy | often also who had only talked to the NPC (`qs != null`) | who has taken the quest |
| the killer | in some quests only within the range of a party | at any distance from the body, while in the game and in the same instance |
| a member of the party | the range measured on the ground in some quests | with the height |
| a raid of more than nine | all in one pass | player by player, settled at the death |
| the number | in some quests by the rate of quest rewards | by the rate of quest items |
| the limit | could be passed with a rate above 1 | never passed; who has it already moves on without a roll |
| a champion | in some quests without effect | raises chance and count; of several trophies by one roll only the count |
| a full bag | in some quests nothing, and no word | the trophy is given, and the player reads that the bag is full |
| the last trophy | often two sounds | `quest_middle`, once; of several kinds the last one of them all, where the old script did so |
| a completed quest | an empty answer in some quests | the NPC of the start says that it is completed |
| a link outside its step | often did its work | does nothing |

## 1. Order of work

1. **Record the old quest** before you touch it, and keep the folder:
   `./gradlew :chronicles:high-five:boot:recordQuests "-Pquest.names=Q00010_.*"`, result in `chronicles/high-five/boot/build/quest-records`.
2. **Write down what the quest is,** not what the code does: who gives it, its steps in words, what each step needs, what it pays. The
   steps become named constants.
3. **Write the new class** over the old file, same name, same package. Remove it from `QuestMasterHandler`, and its `main`. It leaves
   the frozen list of old scripts (`archunit-store`); a new script never joins it.
4. **Play the same cases:** the same command with `"-Pquest.plans=<the kept folder>"`, then compare the two folders with `diff`.
5. **Explain each difference** in one line: was, is, reason. A difference without a reason is a mistake.
6. **Test what the record does not see** (§4), break the script once to see the test fail.

**Record a whole batch in one run,** before the first rewrite and after the last: `"-Pquest.names=(Q00010|Q00011|Q00012)_.*"`. A run costs about
two minutes for the build and the start of the server, and then about 100 to 150 cases a second: half a minute for a short quest (2,800 cases),
three to four minutes for a long one (23,000). One run per quest would pay the two minutes twice for each.

**A run that did not record every quest it was asked for is red** and names them; the others are recorded all the same. Never hide its exit code in a script or
a CI step: a comparison with half a record finds nothing.

The file of the script keeps its header. A new file for what several scripts share takes the license and the copyright line of
those scripts, GPLv3 when one of them has it, and adds the L2NX line ([spec 001](../specs/001-project-design.md)).

## 2. Old and new

| Old | New |
| --- | --- |
| `addStartNpc`, race and level in `onTalk`, `startQuest` in `onEvent` | `quest.start(npc).requires(condition, refusalPage).offer(page).accept(page)` |
| pages between the offer and the answer | `.pages(...)` between `offer` and `accept` |
| `case "30141-05.html": htmltext = event` | `quest.link(npc, "30141-05.html").atStep(...).open()` |
| `switch` over the state and `isCond` in `onTalk` | one `quest.talk(npc).atStep(...)` for each step, with `.open(page)` or `.run(this::...)` |
| `getNoQuestMsg`, `getAlreadyCompletedMsg` | nothing: the scope answers |
| `setCond(2, true)`, `exitQuest(false, true)` | `progress().advanceTo(STEP)`, `progress().finish()` |
| `exitQuest(true, true)`, `exitQuest(QuestType.DAILY, true)` | `progress().finishRepeatable()`; `.daily(page)` at the start and `progress().finish()` |
| `getRandomPartyMemberState(player, step, lots, npc)` with lots other than 3 | `.byRandomMemberWithKillerLots(lots)`, the number as it was, with a condition as its second argument |
| the link of the yes also stands on a page of a later step | `.acceptAndShowAgain(page)` instead of `accept` |
| `getNpcStringId()` overridden | `quests.define(on, id, number)` |
| an offer page that depends on the player | `.offer(player -> ...)` |
| `onKill` that asks only `qs != null` | the same: a kill counts only for a started quest |
| several kinds of trophies, each with a limit, and `ITEMSOUND_QUEST_MIDDLE` only when all are there | `if (items.collectUntil(player, npc, item, n, limit, chance, this::hasAll)) progress().advanceQuietlyTo(n)` |
| two trophies of one kill with one sound | the second one by `items.collect(player, npc, item, min, max, limit, chance, false)` |
| the same without the sound: the player gave up or failed | `progress().drop()`, `progress().fail()` |
| `getNoQuestMsg` for a player who may not know of the quest yet | `.onlyFor(condition)` at the start |
| `getHtm(player, page).replace("%count%", value)` | `.open(page, Map.of("count", value))`, in a talk and in a click |
| an NPC who has handed an item over and leaves the player alone when it is lost | `quest.giveAgain(items, npc, item, STEP)` beside the talk of that NPC; only for a quest item |
| `onTalk` that only says that the quest is over (`exitQuest` and a page) | `quest.start(npc).closed(page)` |
| `startQuest` in `onTalk`: nobody is asked | `.startAtOnce(page)` instead of `offer` |
| a condition asked only when the player says yes | `.requires(...)` after `offer` |
| a page of its own in `case State.COMPLETED` | `quest.talkAfterwards(npc)`; only for some players, as who still holds the mark of a class: `quest.talkAfterwards(npc, player -> ...)` |
| `giveItems(player, sword, 1, Elementals.FIRE, 10)` | `items.give(player, sword, new Elementals(Elementals.FIRE, 10))` |
| `getItemEquipped(player, PAPERDOLL_RHAND) == SWORD` | `player.getActiveWeaponItem().getId() == SWORD` |
| `skill.applyEffects(player, player)` for a blessing | `casting.strikeEach(List.of(player), skill)` |
| `giveItemRandomly(.., chance, true)` with `setCond(n)` | `if (items.collect(.., chance)) progress().advanceQuietlyTo(n)` |
| `addEventReceivedId`, `npc.broadcastEvent("SCE_X", radius, reference)` | a record that is a `ScriptEvent`, `on.npc(..).hears(X.class, ..)`, `scriptEvents.send(npc, radius, new X(..))`; to the NPC itself: a call of a method |
| `@RegisterEvent` with `ListenerRegisterType.GLOBAL` | `on.happened(Fact.class, ..)`, the fact is a `WorldFact` of the slice; hundreds of NPCs for one fact come and go through `InTurns` |
| `addCreatureSeeId`, `addSkillSeeId`, `addRouteFinishedId`, `WalkingManager` | `on.npc(..).sees(..)`, `.skillSeen(..)`, `.routeFinished(..)`, `movements.walkRoute(..)` |
| a base class for several quests | a `@Component` beside them that registers the course, and a record with what differs |
| `memoState` that moves with the step | the step |
| other `memoState`, `getInt("ex")` | `QuestCounter`, read with `progress().get(...)` |
| `remembers("confidantId", id)`, an object id kept in a variable | `QuestSubject`, `progress().remember(...)` and `isAbout(...)`, with the id that outlives a restart |
| all who get the credit in one list, one of them drawn for the better share | `.byEveryMember().runTogether(kills -> ...)` |
| `getRandomPartyMember`, `getRandomPartyMemberState` | `.byRandomMember()`, with `checkPartyMember` as its condition; for the killer `.byKiller()`, for all `.byEveryMember()`, with the command channel (`executeForEachPlayer(.., true, true)`) `.byEveryRaidMember()`, and `.byRaidOnly(reach)` where a player without a party gets nothing |
| `giveItemRandomly(player, npc, item, n, limit, 1, true)` | `items.collect(player, npc, item, n, limit)` |
| `collectItems` in a kill: loot, which follows the rate of quest items | `items.collect(player, item, n)` |
| `giveItems`: a gift of an NPC, a key, a mark, as many as written | `items.give(player, item, n)` |
| `takeItems(player, id, -1)` | `items.takeAll(player, id)` |
| count, then take, then give | `items.exchange(player, cost, goods)`: a page for `DONE`, one for `NOT_ENOUGH`, none for `REFUSED`. With a random item `items.exchangeForOneOf(..)`, never a draw before the question about the bag |
| `giveAdena(.., true)`, `addExpAndSp` | `items.rewardAdena`, `quests.rewardExperience` |
| `startQuestTimer("NAME", ms, npc, player)` and its `case` | `timers.with(npc, player).after(Duration, code)`, or `every` |
| `cancelQuestTimer` by name | keep the `TimerScope` of the phase, `cancelAll()` |
| a second `startQuestTimer` with the name, the NPC and the player of one that still runs: it did nothing | keep the `TimerScope`, ask `isRunning()` before `after` |
| `scriptValue`, `NpcVariables`, a map by NPC | `ScriptState<T>`, a small class with named fields |
| a `busy` flag while an NPC a player has called is there | `CalledNpc`; one for each bookshelf or instance: `ScriptState<CalledNpc>`. The timer that sends it away belongs to the NPC, not to the player |
| `getVariables().getLong(...)` of the player | `CharacterValue.named("<Script>", "<value>")`, a `static final` field; several places become several numbers |
| `GlobalVariablesManager` | `ServerValue.named("<Script>", "<value>")` |
| a stored date with a timer to it | `dates.runAt(COMES_AT, instant, code)`, and in `whenLoaded` `dates.resume(COMES_AT, code)` |
| fields and `static` fields of one fight | one object for the fight, made at its begin |
| `InstanceManager.getWorld(npc)` and a check for `null` | `reflections.of(...)` in the constructor, `scope.npc(on, ..)` in `register`; its handlers run only inside |
| `npc.say`, `teleToLocation`, `doCast`, `deleteMe`, `addSpawn` | `speech`, `movements`, `casting` or `ai`, `spawns` |
| `list.add(npc)` in `onSpawn` of an NPC the script brings itself | keep what `spawns.spawn(...)` returns: `spawn` runs a pass later, when the fight may be over |
| `npc.setRunning()` | `movements.run(npc)` |
| `sendPacket(SystemMessageId.X)`, `new SystemMessage(SystemMessageId.X)` with `addInt`, `addItemName` … | `player.tell(MessageKey.X)`, `MessageShown.builder(MessageKey.X)` with `number`, `item` … and `build()` |
| `player.sendMessage("…")` for a player | a key with its text in every language file: `player.tell(ServerText.X)`, `ServerTextShown.builder(ServerText.X)` with parameters |
| `sendPacket(ActionFailed.STATIC_PACKET)` | `player.tell(ActionCancelled.INSTANCE)` |
| `broadcastPacket(new PlaySound(file))` | `scenes.in(zone).sound(file)` |
| the first number of `PlaySound` is 1: music | the event `MusicPlayed` |
| `new PlaySound(.., file, 1, id, x, y, z)`: a sound of an object | `SoundPlayedAt.musicFrom(npc, file)`, `effectFrom` when the first number is 0 |
| `new SocialAction(id, n)` | `GestureShown.of(npc, n)`, to the viewers with `Replication.emit(npc, event)` |
| `new ExShowScreenMessage(..)`, `showOnScreenMsg` | `ScreenLineShown.of(line, duration)`, with `.at(position)`, `.fading()` |
| `new SpecialCamera(..)` | `CameraMoved.of(npc, distance, yaw, pitch, travel, stay)`, with `.turning(turn, rise)`, `.inWidescreen()` |
| `new RadarControl(0, 2, x, y, z)` | `Radar.flag(player, x, y, z)`; with an arrow `Radar.mark` |
| code in `onActivate` | `on.whenLoaded(this::...)` |

## 3. Mistakes made with the first five and with the trial of 2026-12-24

- **Two registrations for one link.** A link belongs to an NPC once: name all its steps in one `atStep(..)`.
- **A kill that counts later too.** The monster a player has called may die after the quest has moved on or back; ask at which
  steps the old code still paid for it. The record shows it as a case that gives nothing any more.
- **Progress outside a handler.** In a timer ask `quests.of(player, getClass())` with the player `World.getPlayer(id)` finds: the one of
  the click may have left and come back as another object.
- **The step went back.** A task that can be repeated ran after the last step and set an earlier one. Before `advanceTo`, ask whether the
  player can be further already, and let what they hold decide the reward.
- **A value with the wrong meaning.** An old call with ten numbers was read by position. Read the constructor, not the call.
- **A name that lies.** The skills "regeneration" of Antharas slow its recovery down. Look at the data before you describe a change.
- **`>` for a price.** The old code often asks for one adena more than the price; `exchange` takes the price.
- **An event object in a timer.** Take the NPC and the player out of it first: `final Player player = talk.player();`.
- **A world object in a state class.** Keep `getObjectId()`; a test refuses the object.
- **`.htm` or `.html`.** The ending chooses the window: `.htm` is the quest window. Keep the names of the pages.
- **A change of the game hidden in the rewrite.** A bug of the old code is fixed in a commit of its own, or in the rewrite with an issue that
  says what the player saw before and sees now.
- **A condition asked in the turn, not at the death.** A raid of more than nine is answered player by player, up to seconds after the kill. Who was
  there and in the raid is settled by the choice of the credit (`byRaidOnly`), never by a question in the handler.
- **A table of rewards in a `HashMap`.** With rising bounds it was not walked in order, and some rewards never came: use a `TreeMap`.

## 4. What the record does not see

The run fails, and still records the other quests, when a quest takes longer than an hour, when it deals in items but no case gives or takes one. A rewritten quest is
recorded without `-Pquest.plans` too: its plan comes from what the script registers and from the steps, items and levels its source names. Read "links and timers not reached" in `summary.txt` before the rewrite: a page there is either dead in the old script, no page links to
it, or it needs a test.

The record plays talks, links, double clicks on an item, kills, hits and skills cast at an NPC. Where the source asks for it, the quest is also begun by a clan of the levels around the
limit, at the stage of the Seed of Infinity it names, and by a clan that holds the fort or the castle. It writes down pages, messages, sounds, items, progress, timers and spawns, and of the NPC what it says and casts, its death and that it is gone. Gestures and lines on the
screen it does not. A hit is played at 100, 75, 35, 25 and 5 % of health, with each weapon among the items and each skill the old source asks for, and with one skill it does not ask for. A note in `summary.txt` names the NPCs no hit and
no skill got an answer from.

Not seen: a hit by a summon, what an NPC says that the script has just brought, an NPC that must have been brought by the script itself (the sagas), zones and ways. All of this needs a test with `ScriptPlay` (`server`, test fixtures):

| Part | Test |
| --- | --- |
| hits by a summon, hits on an NPC the script brought | `play.attack(player, npc, bySummon)` |
| aggro range, end of a way | `ScriptPlay` cannot play them yet: add the method with the first test that needs it |
| timers | `play.pass(Duration)`: what runs, and nothing after the owner is gone |
| state of an NPC | a second NPC of the kind and a respawn begin fresh |
| boss | entry, begin, idle, death, restart in each status |
| instanced zone | entry, each stage, the end, a kill outside |
| shop or event outside a quest | price, one adena less, a second click, outside the period |

`Bag` stands for the items of the one player of a test.

## 5. When the API lacks something

Do not work around it in the script. A comment that explains why the script does something odd marks the place where the API is wrong.
Ask in [#384](https://github.com/l2nx/nx-l2/issues/384) with the old code and the place; a new method comes with the first script that needs
it. Known to be missing: input typed into a link,
links on a page without an NPC.
