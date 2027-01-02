---
topic: Products
checked: no
---

# How to rewrite a script for the script API

**When you need it:** a quest, boss, instanced zone or event still extends `Quest` or one of its subclasses and has to move to `Script`.

**Result:** the new class stands in place of the old file, and every difference between the two records has a reason.

**Who can do it:** anyone with a clone of this repository.

**Downtime:** not measured. **Time:** a recording run costs about two minutes for the build and the start of the server, and then about 100
to 150 cases a second; the rewrite itself is not measured.

## Before you start

1. Read [spec 015](../specs/015-script-api.md) §3 once before the first script: the design and its reasons are there.
2. Choose a model to copy from, in `chronicles/high-five/scripts/src/main/java/app/l2nx/highfive/scripts`:

   | Script | Shows |
   | --- | --- |
   | `quests/Q00003_WillTheSealBeBroken` | a short quest: start, talks, kills |
   | `quests/Q00230_TestOfTheSummoner` | a long quest: equal parts as a table, state and timers of an NPC |
   | `instances/MithrilMine` | an instanced zone that belongs to a quest |
   | `events/MasterOfEnchanting` | a shop and an event with a period |
   | `ai/bosses/Antharas` | an epic boss: phases, scene, restart |
   | `ai/bosses/Sailren` | a raid without a field in the script: it lives on the NPC that began it, each beast knows its raid, a stored date is asked instead of awaited |

3. Read [the mistakes made before](#if-something-goes-wrong).

In the commands `Q00010_.*` stands for the name of your quest.

## Steps

1. **Record the old quest** before you touch it, and keep the folder:

   ```sh
   ./gradlew :chronicles:high-five:boot:recordQuests "-Pquest.names=Q00010_.*"
   ```

   The result is in `chronicles/high-five/boot/build/quest-records`.

   If you rewrite several quests, record the whole batch in one run, before the first rewrite and after the last:
   `"-Pquest.names=(Q00010|Q00011|Q00012)_.*"`. One run per quest would pay the two minutes twice for each. The cases take half a minute
   for a short quest (2,800 cases), three to four minutes for a long one (23,000).

2. **Read "links and timers not reached" in `summary.txt`** before the rewrite. A page there is either dead in the old script, no page
   links to it, or it needs a test.
3. **Write down what the quest is,** not what the code does: who gives it, its steps in words, what each step needs, what it pays. The steps
   become named constants.
4. **Write the new class** over the old file, same name, same package. What replaces what: [Old and new](#old-and-new).

   Remove its `main`. It leaves the frozen list of old scripts (`archunit-store`); a new script never
   joins it.

   The file keeps its header. A new file for what several scripts share takes the license and the copyright line of those scripts, GPLv3
   when one of them has it, and adds the L2NX line ([spec 001](../specs/001-project-design.md)).

5. **Play the same cases** with the kept folder, then compare the two folders with `diff`. Compare only runs that recorded every quest: a
   run that did not is red, and half a record finds nothing.

   ```sh
   ./gradlew :chronicles:high-five:boot:recordQuests "-Pquest.names=Q00010_.*" "-Pquest.plans=<the kept folder>"
   ```

6. **Explain each difference** in one line: was, is, reason. A difference without a reason is a mistake. Differences that come from the API
   itself: [What the API itself changes](#what-the-api-itself-changes).
7. **Test what the record does not see** — [the list](#what-the-record-does-not-see) — and break the script once to see the test fail.

## When the API lacks something

1. Do not work around it in the script. A comment that explains why the script does something odd marks the place where the API is wrong.
2. Ask in [#384](https://github.com/l2nx/nx-l2/issues/384) with the old code and the place. A new method comes with the first script that
   needs it.

## Verification

- The run recorded every quest it was asked for. **A run that did not is red** and names them; the others are recorded all the same. Never
  hide its exit code in a script or a CI step: a comparison with half a record finds nothing.
- Every difference of the two folders has its line: was, is, reason.
- The tests of what the record does not see pass, and failed when the script was broken.

## Rollback

The new class replaces the old file under the same name: revert the commit of the rewrite.

## If something goes wrong

| What you see | Why | What to do |
| --- | --- | --- |
| The recording run is red and names quests | they were not recorded, the others were | do not compare half a record; repeat the run for them |
| The run fails, and still records the other quests | a quest takes longer than an hour, or it deals in items but no case gives or takes one | look at that quest |
| `summary.txt` has a note with names of NPCs | no hit and no skill got an answer from them | test them: [What the record does not see](#what-the-record-does-not-see) |

Mistakes made with the first five scripts and with the trial of 2026-12-24:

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
- **A change of the game hidden in the rewrite.** A bug of the old code is fixed in a commit of its own, or in the rewrite with an issue
  that says what the player saw before and sees now.
- **A condition asked in the turn, not at the death.** A raid of more than nine is answered player by player, up to seconds after the kill.
  Who was there and in the raid is settled by the choice of the credit (`byRaidOnly`), never by a question in the handler.
- **A table of rewards in a `HashMap`.** With rising bounds it was not walked in order, and some rewards never came: use a `TreeMap`.

## Old and new

| Old | New |
| --- | --- |
| `addStartNpc`, race and level in `onTalk`, `startQuest` in `onEvent` | `quest.start(npc).requires(condition, refusalPage).offer(page).accept(page)` |
| pages between the offer and the answer | `.pages(...)` between `offer` and `accept` |
| `case "30141-05.html": htmltext = event` | `quest.link(npc, "30141-05.html").atStep(...).open()` |
| `switch` over the state and `isCond` in `onTalk` | one `quest.talk(npc).atStep(...)` for each step, with `.open(page)` or `.run(this::...)` |
| `getNoQuestMsg`, `getAlreadyCompletedMsg` | nothing: the scope answers |
| `setCond(2, true)`, `exitQuest(false, true)` | `progress().advanceTo(STEP)`, `progress().finish()` |
| `exitQuest(true, true)`, `exitQuest(QuestType.DAILY, true)` | `progress().finishRepeatable()`; `.daily(page)` at the start and `progress().finish()` |
| `setState(State.STARTED)` and `exitQuest(false)` of another quest, so that it counts as done | `quests.complete(player, Q00241_X.class)`: done whether it was begun or not, its quest items go, nothing is paid and no sound plays |
| `getRandomPartyMemberState(player, step, lots, npc)` with lots other than 3 | `.byRandomMemberWithKillerLots(lots)`, the number as it was, with a condition as its second argument |
| `addItemTalkId`, `onItemTalk`: an item begins the quest | `quest.startDailyByItem(item, doneTodayPage).requires(..).begin(startedPage, handler)`; outside of quests `on.itemOpened(item, handler)` |
| the link of the yes also stands on a page of a later step | `.acceptAndShowAgain(page)` instead of `accept` |
| `getNpcStringId()` overridden | `quests.define(on, id, number)` |
| a refusal at the start that hangs on the NPC (the state of its fortress), or a page that names somebody | `.unless((player, npc) -> Refusal or null, pages...)` before `offer`; at a later step ask the same method in the talk |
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
| `giveItems(player, sword, 1)` with `setEnchantLevel(10)` on what it returns | `items.giveEnchanted(player, sword, 10)` |
| `getItemEquipped(player, PAPERDOLL_RHAND) == SWORD` | `player.getActiveWeaponItem().getId() == SWORD` |
| `doSimultaneousCast`, `setUseRaidCurse(false)` | `casting.castBeside(npc, target, skill)`, `spawns.liftRaidCurse(boss)` |
| `skill.applyEffects(player, player)` for a blessing | `casting.strikeEach(List.of(player), skill)` |
| `giveItemRandomly(.., chance, true)` with `setCond(n)` | `if (items.collect(.., chance)) progress().advanceQuietlyTo(n)` |
| `addEventReceivedId`, `npc.broadcastEvent("SCE_X", radius, reference)` | a record that is a `ScriptEvent`, `on.npc(..).hears(X.class, ..)`, `scriptEvents.send(npc, radius, new X(..))`; to the NPC itself: a call of a method |
| `@RegisterEvent` with `ListenerRegisterType.GLOBAL` | `on.happened(Fact.class, ..)`, the fact is a `WorldFact` of the slice; hundreds of NPCs for one fact come and go by `on.runInTurn(hook, piece)`, one piece each. `InTurns` is not for scripts |
| `new Monster(template)` with `SummonAnimation.show` and `spawnMe`: a monster made by hand, which has no spawn to go back to | `spawns.summonWithoutHome(npcId, place)` |
| `setParalyzed(true)` for an NPC that stands helpless and can be hurt | `ai.breakOff(npc)`, `movements.halt(npc)`, `ai.pause(npc)`, `movements.immobilize(npc)`; `ai.resume(npc)` and `movements.letGo(npc)` end it, and it remembers whom it hates |
| a method that sets the defence or the regeneration of an NPC anew by the state of the fight | `StatChanges.put(npc, this, modifiers)`: the modifiers of one source are replaced as a whole |
| `onAttack` that ends the blow (`TerminateReturn`) for an NPC nobody may hit | `on.npc(..).refuseSwings(npc -> ...)` |
| `onOlympiadMatchFinish`, `addOlympiadMatchFinishId` | `on.happened(OlympiadMatchFought.class, ..)`, each match once; the defeats of the period `OlympiadRecords.defeatsOf(player)` |
| `setOnEnterWorld(true)`, `setOnEnterWorld(false)` of a script that `TerritoryWarManager` has found by its name | `on.happened(TerritoryWarBegan.class, ..)`, `on.happened(TerritoryWarEnded.class, ..)`, and `on.players().entered(..)` with `wars.isOn()` for who comes late |
| `TerritoryWarManager.getInstance()` in a script | `TerritoryWars`: `isOn`, `territoryOf(player)`, `fighters()`, `victors(killer, beaten)`, `givePoint(player, WarPoint.X)` for `giveTWPoint` with its numbers and `giveTWQuestPoint`, `countFallen`, `breakCatapult`, `announce`, `bringWardHome` |
| `onDeath` of a quest that asked for it by `QuestLog.askOfDeath` | `on.happened(CreatureDied.class, death -> ..)`: every death of the server, so ask first whose it is; the killer is `null` for nobody, and a servitor when it has struck |
| a quest without a page, which the server begins and ends: a class of its own for its name and number | `quests.defineForTheLog(name, questId)`, as many of them in one script as it needs, or `quests.defineAbandonable(name, questId)` for one the player may give up; `quests.byName(player, name)` in place of `of(player, X.class)` |
| `setState(STARTED)` and `setCond(1)` of a quest nobody has asked for | `progress.startUnasked()`; with `setState(STARTED, false)`, so that it is not kept for the next entry, `progress.startForNow()` |
| `OnDayNightChange` | `on.happened(DayNightChanged.class, change -> ..)`: `change.night()` |
| `OnCastleSiegeStart`, `OnCastleSiegeFinish` | `on.happened(CastleSiegeBegan.class, ..)`, `on.happened(CastleSiegeEnded.class, ..)`, for every castle: compare `castleId()` |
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
| `ItemHandler.getInstance().getHandler(..).onItemUse(player, item, true)`: a script uses an item of the player | `items.use(player, item)`: the first of its number in the bag, nothing without one |
| `takeItems(player, id, -1)` | `items.takeAll(player, id)` |
| count, then take, then give | `items.exchange(player, cost, goods)`: a page for `DONE`, one for `NOT_ENOUGH`, none for `REFUSED`. With a random item `items.exchangeForOneOf(..)`, never a draw before the question about the bag |
| `giveAdena(.., true)`, `addExpAndSp` | `items.rewardAdena`, `quests.rewardExperience` |
| `startQuestTimer("NAME", ms, npc, player)` and its `case` | `timers.with(npc, player).after(Duration, code)`, or `every` |
| `cancelQuestTimer` by name | keep the `TimerScope` of the phase, `cancelAll()` |
| a second `startQuestTimer` with the name, the NPC and the player of one that still runs: it did nothing | keep the `TimerScope`, ask `isRunning()` before `after` |
| `scriptValue`, `NpcVariables`, a map by NPC | `ScriptState<T>`, a small class with named fields |
| a `busy` flag while an NPC a player has called is there | `CalledNpc`; one for each bookshelf or instance: `ScriptState<CalledNpc>`. The timer that sends it away belongs to the NPC, not to the player |
| `getVariables().getLong(...)` of the player | `CharacterValue.named("<Script>", "<value>")`, a `static final` field; several places become several numbers |
| a stored date with a timer to it | `dates.runAt(COMES_AT, instant, code)`, and in `whenLoaded` `dates.resume(COMES_AT, code)` |
| fields and `static` fields of one fight | one object for the fight, made at its begin |
| an array of entrances, one of them drawn for each who enters | `state -> ...` as the place of `enterTogether`: it is asked once for each who enters |
| a loop over `getAllInstanceTimes` that compares the names of instances: one run a day over several templates | `EntryRule.noneLocked(TEMPLATE_IDS)` among the rules of `enterTogether`, with all templates of the kind |
| the level or another condition asked again of who comes back | `if (dungeon.hasRun(player) && ...)` before `enterTogether`, which asks no rule of them |
| `removeBuffs` of the script with a list of the skills that stay | `<removeBuffs type="WHITELIST">` with these skills in the instance template: the entry does it for player and summon |
| a task of the loop that calls `Reentries.lockAll(world)` some time after the entry | `dungeon.lockAfter(player, Duration)`: it locks also when the reflection has closed by then |
| `setDuration(ms)` and `setEmptyDestroyTime(0)` at the end of a run | `dungeon.endIn(npc, Duration)` and `dungeon.closeOnceEmpty(npc)`; the second only where the old script had it: loot on the ground goes with the last player who leaves |
| `InstanceManager.getInstance(id).removeNpcs()` | `dungeon.clear(reflection)` |
| `npc.getSpawn().stopRespawn()` | `spawns.neverBringBack(npc)` |
| the same in a loop over the spawns of a room the script has kept | `dungeon.neverBringBack(npc, ids)`: whose body is gone already stays away too |
| `npc.asAttackable().setSeeThroughSilentMove(true)` | `spawns.noticeSilentMove(npc)`; for one that does so at every place its data say `seesThroughSilentMove` |
| `world.getAliveNpcs(..)`, `world.spawnGroup(..)`, `world.closeDoor(..)`, `world.timers()` | the same of the scope: `countAlive`, `spawnGroup`, `closeDoor`, `timers`, each with something that is inside |
| `spawnGroup` of more than about twenty, which takes too long for one pass | `dungeon.spawnGroupInTurn(reflection, group, npc -> ..)`; what needs all of them, also the count of a kill for a `Pack`, is a piece behind them: `dungeon.timers(npc).inTurn(..)` |
| `world.getNpcs(ids)`; a list of NPCs kept beside the reflection | `dungeon.findAll(npc, ids)`: who stands there now, in the order they came; `countAlive` also counts one with HP that was taken away and waits for its return |
| `npc.vitals().setDead(true)` without `doDie`, as in `bossSimpleDie`: a boss lies there and may get up again | `death.fall(npc)`, then `death.getUp(npc, hp)` or, for the real death, `death.killFallen(npc, killer)` |
| `player.doDie(player)`, `npc.doDie(killer)` | `death.kill(creature, killer)`, `null` for nobody |
| `DecayTaskManager.cancel(npc)`: the body stays until the script takes it away | `death.keepTheBody(npc)` |
| `addDamageHate(target, 0, hate)` without an order to attack | `ai.hate(npc, target, hate)`; with the order `ai.attack(npc, target, hate)` |
| `creature.reduceCurrentHp(hp, by, null)`: a wound by a number of the script, for an NPC or a player | `death.wound(creature, hp, by)`, `null` for a wound by nobody |
| the entry, the wards and the tumors of a hall of the Seed of Infinity, in each script | `TumorHalls`: `enter`, `spring`, `destroy`, `revive`, `lead` |
| `door.setMeshIndex(2)` and `door.setTargetable(false)`: a door that a skill has to find | `dungeon.hideDoor(npc, doorId)`; the data of the door say `stealth="true"` and `targetable="false"` |
| `door.setIsAttackableDoor(true)`: a door players may break in one run | `dungeon.makeBreakable(npc, doorIds)` |
| a scene or a spell for those in the dungeon | `dungeon.playersInside(npc)`; `members` counts those who are outside for now, too |
| `npc.say`, `teleToLocation`, `doCast`, `deleteMe`, `addSpawn` | `speech`, `movements`, `casting` or `ai`, `spawns` |
| `npc.setTitle(title)` for an NPC that already stands there | `scenes.changeTitle(npc, title)`; who sees it already reads the old one |
| `World.getNearestVisibleObject(npc, type, filter)` | `neighbours.nearest(npc, type, filter)`, `null` for none |
| `teleToLocation(x, y, z, true)` for who stays in the reflection | `movements.teleport(player, place)`, exactly to the place. Not `movements.teleportNear`: it takes the player to the reflection of the place, which is the open world for a place without one |
| `teleToLocation(place, spread)` | `movements.teleportNear(player, place, spread)`: up to `spread` beside the place along each axis |
| `npc.setInvisible(true)`, `npc.setInvisible(false)` | `scenes.hide(npc)`, `scenes.show(npc)` |
| `AttackStanceTaskManager.addAttackStanceTask(npc)` with `AttackStanceChanged.begun(npc)` | `scenes.takeFightingPose(npc)`, for 15 seconds |
| `npc.sayTo(player, ChatType.WHISPER, line, name)` | `speech.whisper(npc, player, line, name)` |
| `list.add(npc)` in `onSpawn` of an NPC the script brings itself | keep what `spawns.spawn(...)` returns: `spawn` runs a pass later, when the fight may be over |
| `npc.setRunning()` | `movements.run(npc)` |
| `npc.say(ChatType.NPC_GENERAL, "?")`: an NPC that has noticed somebody | `speech.wonder(npc)` |
| `sendPacket(SystemMessageId.X)`, `new SystemMessage(SystemMessageId.X)` with `addInt`, `addItemName` … | `player.tell(MessageKey.X)`, `MessageShown.builder(MessageKey.X)` with `number`, `item` … and `build()` |
| `World.broadcastToAllOnlinePlayers(..)` with a message of the client | `messages.showToEverybody(MessageKey.X, params)` |
| `player.sendMessage("…")` for a player | a key with its text in every language file: `player.tell(ServerText.X)`, `ServerTextShown.builder(ServerText.X)` with parameters |
| `sendPacket(ActionFailed.STATIC_PACKET)` | `player.tell(ActionCancelled.INSTANCE)` |
| `broadcastPacket(new PlaySound(file))` | `scenes.in(zone).sound(file)` |
| the first number of `PlaySound` is 1: music | the event `MusicPlayed` |
| `new PlaySound(.., file, 1, id, x, y, z)`: a sound of an object | `SoundPlayedAt.musicFrom(npc, file)`, `effectFrom` when the first number is 0 |
| `SummonAnimation.show(npc)` | `scenes.showAsSummoned(npc)` |
| `player.setTarget(npc)` for a player who has clicked something else | `scenes.select(player, npc)` |
| `player.abortAttack()`, `abortCast()`, `setTarget(null)` for a player and the summon together | `scenes.loseTarget(player)` |
| `addSummonSpawnId`, `addSummonTalkId`, a listener for the death of a summon or for a blow at it | `on.summon(npcIds).appears(..)`, `.clicked(..)`, `.died(..)`, `.struckAt(..)` |
| `summon.say(..)`, `summon.unSummon(owner)` | `speech.sayBySummon(summon, line)`, `spawns.dismiss(summon)` |
| a loop over `World.getPlayers()` with the map region of the NPC and a packet to each | `speech.shoutInRegion(npc, line)` |
| a loop over `World.getPlayers()` that asks each for `isInCombat()` | `fighters.visitPlayers(player -> ..)`: those in a fight, each as a piece of `MassWork` |
| a listener for `ON_NPC_MANOR_BYPASS` | `on.npc(..).manorMenu(request -> ..)` |
| `$input` in a link, the rest of the event split at spaces | `click.input()`: what the player typed, never a part of the link |
| a link on a page of no NPC, as one of the community board | `on.link("event", click -> ..)`; on a page of an NPC it is refused |
| `TL:`, `TC:` and `CE:` in `onEvent`: a link of the tutorial window, and what the client reports for it | `on.happened(TutorialLinkFollowed.class, click -> ..)`: `click.link()` as the page writes it; `on.happened(TutorialEventReported.class, report -> ..)`: the client names the number, asked for or not |
| a folder of hundreds of pages that link to one another, `htmltext = event` for any name | `on.npc(..).allPages()`: each page of the folder opens by a link of its name |
| a page sent to another player than the one who has clicked | `click.openFor(other, page, values)`: as one of no NPC, so its links are registered by `on.link(..)` |
| tags written into a page by `replace` | `click.open(page, values, markup)`: values are shown as text, markup as it is; `click.openOnBoard(..)` for the board |
| a listener for the login, the level, the class, a question mark or a received item of any player | `on.players().entered(..)`, `.levelChanged((player, level) -> ..)`, `.classTransferred(..)`, `.markPressed(number, ..)`, `.itemReceived(..)` |
| `OnPlayerSit`, `OnPlayerItemPickup` | `on.happened(PlayerSatDown.class, ..)`, `on.happened(ItemPickedUp.class, pickup -> ..)`, for every player: compare `itemId()` |
| a listener for `ON_CREATURE_ATTACKED` on one player | `swings.begin(this, player, code)` of `SwingWatch`, only while the script waits for it; `swings.end(this, player)` |
| a list of the NPCs of a room and a count of the dead | `Pack`: `add(npcs)`, `fell(npc)` is `true` for the last one, `standing()` are the handles of those who still stand |
| `addTrap`, `addTrapActionId` | `spawns.layTrap(npcId, place, reflection)`, `on.npc(..).disarmed(..)`; a group of a template cannot bring a trap |
| a search for `GroundItem` around the NPC, `deleteMe()` on it | `drops.nearest(npc, radius, item)`, `drops.takeAway(item)` |
| the start time of an instance kept in the world of the script | `dungeon.age(npc)` |
| `instance.getInstanceEndTime()` minus the time of now | `dungeon.timeLeft(npc)` |
| `instance.eject(player)`, `ejectPlayer` | `dungeon.eject(player)`, to the exit of the template or to a town; `dungeon.release(npc, player)` when the player is to enter a new one |
| `new SocialAction(id, n)` | `GestureShown.of(npc, n)`, to the viewers with `Replication.emit(npc, event)` |
| `new ExShowScreenMessage(..)`, `showOnScreenMsg` | `ScreenLineShown.of(line, duration)`, with `.at(position)`, `.fading()` |
| `new SpecialCamera(..)` | `CameraMoved.of(npc, distance, yaw, pitch, travel, stay)`, with `.turning(turn, rise)`, `.inWidescreen()` |
| `new RadarControl(0, 2, x, y, z)` | `Radar.flag(player, x, y, z)`; with an arrow `Radar.mark` |
| code in `onActivate` | `on.whenLoaded(this::...)` |
| a class that extends `LongTimeEvent` | `events.define(on)`: the period, the spawns and the drops of its `config.xml`; the NPCs by `event.npc(..)`, which ask the script only while the event runs |
| `startEvent()` overridden, a timer that asks `isEventPeriod()` each time | `event.begun(code)`, and `timers.with(event.life())` or a `ScriptState` on that life: both end with the event |
| `extends Event`: `eventStart`, `eventStop`, `loadSchedules("config.xml")` | `StartableEvent` with `isRunning`, `begin`, `cancel`, and in `register` first `if (!starts.define(on, this)) return;`. `EventStarts` reads the schedule and says why an event does not begin |
| `eventBypass(player, order)` | `obey(gameMaster, order)`: the page the game master reads next, `null` for none |
| a game in the Coliseum with its own sign-up, countdown, teams and way home | `ArenaEvents.define(on, rules, game)`: in `ArenaRules` what is different, in `ArenaGame` what only this game has |
| `ON_CREATURE_DEATH` of a player and a timer that gets the dead up, whom `RestartPoints` found among the listeners | `EventPlayers.raiseBy(player, code)`: it also runs when the player picks a way back; it ends with `EventPlayers.leave` |
| `setInvul`, `setImmobilized`, `disableAllSkills` for a player and the summon in a pause | `movements.hold(playable)` with `death.protect(playable)`, `release` and `unprotect` for the end |
| `createDynamicInstance` for players who have not asked to enter; `destroyInstance` | `reflections.open(templateId)`, and `closeIn(Duration)` of the reflection it gives back |
| `stopSkillEffects(.., AbnormalType)` | `casting.endKind(creature, kind)` |

## What the API itself changes

The same in every rewritten hunt, on purpose. A comparison of the records shows them again and again; anything else needs a reason of its
own.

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

## What the record does not see

A rewritten quest is recorded without `-Pquest.plans` too: its plan comes from what the script registers and from the steps, items and
levels its source names.

The record plays talks, links, double clicks on an item, kills, hits and skills cast at an NPC:

- Where the source asks for it, the quest is also begun by a clan of the levels around the limit, at the stage of the Seed of Infinity it
  names, and by a clan that holds the fort or the castle.
- A hit is played at 100, 75, 35, 25 and 5 % of health, with each weapon among the items and each skill the old source asks for, and with
  one skill it does not ask for.
- It writes down pages, messages, sounds, items, progress, timers and spawns, and of the NPC what it says and casts, its death and that it
  is gone. Gestures and lines on the screen it does not.

Not seen: a hit by a summon, what an NPC says that the script has just brought, an NPC that must have been brought by the script itself
(the sagas), zones and ways. All of this needs a test with `ScriptPlay` (`server`, test fixtures):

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
