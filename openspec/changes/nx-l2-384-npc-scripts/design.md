# Design

## 1. What the scripts are

| Script | In plain words | Remembers | Becomes |
| --- | --- | --- | --- |
| `Dorian` | the vampire Dorian breaks the silver cross of whoever comes into his view on quest 24 | nothing | a part of quest 24 |
| `Katenar` | Katenar comes to the player who has driven the angel away, and hands over a document of quest 65 | on the NPC | a part of quest 65 |
| `Servitors` | who loses a duel of quest 230 gets a crystal of defeat | nothing | a part of quest 230 |
| `DivineBeast` | a Divine Beast stays only while its owner is in the shape of a Divine Summoner | on the player | `Script` |
| `SinEater` | a Sin Eater grumbles: when it comes, once in a while, when it is clicked, struck at and killed | on the player | `Script` |
| `VarkaKetra` | the monsters of a tribe leave its allies alone, and an ally who kills one falls a level | nothing | `Script` |
| `CastleTeleporter` | the Mass Gatekeeper of a castle brings everybody in the room to the inner castle, after a while | on the NPC | `Script` |
| `Sirra` | Sirra before the hall of the Ice Queen speaks by the difficulty and by whether the battle has begun | nothing | `Script` |

The last five: `Script` with `register(ScriptRegistration on)`, the services in the constructor, no `main`, the header and the authors of the
file stay. No loader names any of the eight.

Whatever shares a package with a new script is judged by the rules of the new API. `VarkaKetra` lies in `ai/others` itself, beside an old
script and two helpers of many; `SinEater` lies in a folder named after a script that goes. Both move into folders of their own first. The
other three have theirs.

> 🤖 Machine decision, 2026-12-25: `Dorian`, `Katenar` and `Servitors` become parts of their quests, instead of scripts of their own that ask
> for the progress of the quest from outside. Each of these NPCs is there for one quest, the ids and the items stand there already, and
> `ANGEL_DEFEATED` and `CALLS_OF_KATENAR` need not be public any more. Not validated by a human.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `script.SummonHooks`, from `ScriptRegistration.summon(int... npcIds)` | what a script hears of summons of these kinds, below | `DivineBeast`, `SinEater`, quest 230 |
| `script.SummonDeath(Summon summon, Creature killer)` | a record; `killer` is `null` when nobody killed it | `SinEater`, quest 230 |
| `Speech.sayBySummon(Summon summon, NpcStringId line)` | the summon says it to everybody who sees it; calls `Summon.say` with `NPC_GENERAL` | `SinEater` |
| `Speech.shoutInRegion(Npc npc, NpcStringId line, String... parameters)` | everybody in the map region of the NPC reads it as a shout of the NPC, however far away | `CastleTeleporter` |
| `Spawns.dismiss(Summon summon)` | it goes as if its owner had sent it away; calls `unSummon` with its owner | `DivineBeast` |
| `ReflectionScope.status(WorldObject inside)` | how far the old script of the dungeon says the run is | `Sirra` |

`SummonHooks` stands beside `NpcHooks` and `ZoneHooks` and is made like them. Each method hangs a guarded listener on the template of the NPC:

| Method | Event of today | Told |
| --- | --- | --- |
| `appears(Consumer<Summon>)` | `ON_PLAYER_SUMMON_SPAWN` | a pass after it has come, also when it comes back with its owner |
| `clicked(Consumer<Summon>)` | `ON_PLAYER_SUMMON_TALK` | its owner opens its window by a click |
| `struckAt(Consumer<Summon>)` | `ON_CREATURE_ATTACKED` | with each swing of a weapon, before it is known whether it hits; the swing goes on |
| `died(Consumer<SummonDeath>)` | `ON_CREATURE_DEATH` | with its death |

An id without a template is a mistake of the registration, as for an NPC.

- `sayBySummon` has a name of its own: beside `say(Npc, NpcStringId, String...)` a second `say` with two parameters would catch every
  `verify(speech).say(any(), any())` of the tests of today, which then look at the wrong method.
- `shoutInRegion` walks with `World.forEachPlayerInMapRegion`, which takes a `WorldObject` instead of a `Player` from now on.
- `status` answers `InstanceWorld.getStatus()`. It gets a `TODO`, as `parameter` beside it has one: it goes when `IceQueensCastleBattle` is
  converted (l2nx/nx-l2#384).

Everything else exists: `Items`, `Quests`, `QuestProgress`, `Timers`, `ScriptState`, `Parties`, `Reflections`, `NpcHooks.sees` and
`NpcHooks.attacksOnSight`. `Shapes.idOf`, `LocationUtil.checkIfInRange` and `Castle.oustAllPlayers` are called as they are.

> 🤖 Machine decision, 2026-12-25: `on.summon(..)` with hooks of its own, instead of more methods of `NpcHooks`: a summon is no `Npc`, and all
> handlers and scopes of `NpcHooks` take one. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: timers do not belong to a summon, although one could think so: `Timers.with` knows an NPC and a player,
> and both scripts are served by the timers of the owner, as today. No life for summons is added. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: `ReflectionScope.status` until the battle is converted, instead of Sirra asking `InstanceManager`, which a
> script may not reach. Not validated by a human.

## 3. Quest 24: the other Dorian

`on.npc(25332).sees(..)` in `registerTheVampires`; `Speech` comes through the constructor. The constant is named after the vampire, since
`DORIAN` is the one who gives the quest (31389).

- Only a player counts, not a summon: `sight.seen() instanceof Player`. (`Sight.player()` would answer the owner of a summon.)
- At the step `WATCH_THE_NIGHT`: `items.takeAll` of the silver cross (7153), `items.give` of one broken cross (7154),
  `advanceTo(TELL_DORIAN)`, and the vampire says `THAT_SIGN`. Whether the player still has the cross is not asked, as today.
- At any other step, and without the quest: nothing.

## 4. Quest 65: Katenar

**He comes.** `callKatenar` is the only place that brings him. After `visitor.set` and the call noted on him he says `I_AM_LATE`, and
`timers.with(katenar).after(50 seconds, ...)` takes him away (`spawns.despawn`).

**A click on him** (32242), `on.npc(KATENAR).firstTalk(..)`:

| The player | Page | Besides |
| --- | --- | --- |
| at `BRING_THE_DOCUMENT` | `32242-04.html` | |
| at `SEARCH_FOR_THE_FREIGHT`, no angel driven away | `32242-01.html` | |
| at `SEARCH_FOR_THE_FREIGHT`, `ANGEL_DEFEATED` | `32242-02.html` for who has called this Katenar, else `32242-03.html` | one Sealed Document (9803), then `advanceTo(BRING_THE_DOCUMENT)` |
| any other | `openNothingHere` | |

**The link `GOOD_LUCK`**, `quest.link(KATENAR, "GOOD_LUCK").atStep(BRING_THE_DOCUMENT)`: he says `GOOD_LUCK` and goes. At another step it does
nothing.

- The four pages move with `git mv` from `data/scripts/ai/others/Katenar` to `data/scripts/quests/Q00065_CertifiedSoulBreaker`. The link on
  `32242-02.html` names `Q00065_CertifiedSoulBreaker` instead of `Katenar`; not a word of the text changes. There is no translation of them.
- `ANGEL_DEFEATED` and `CALLS_OF_KATENAR` become private, and the lines that explain why they are public go. `CALLS_OF_KATENAR` stays beside
  `visitor`: an earlier Katenar still knows his player when the box has another visitor.

> 🤖 Machine decision, 2026-12-25: line and timer stand where the quest calls him, instead of in a `spawn` hook: nothing else in the data or
> the scripts brings him. Not validated by a human.

## 5. Quest 230: a lost duel

`on.summon(..)` of the 24 servitors a first class can have by then, `.died(this::lost)`:

| Servitor | Ids |
| --- | --- |
| Kat the Cat, Mew the Cat | 14111 to 14114, 14159 to 14162 |
| Boxer the Unicorn, Mirage the Unicorn | 14295 to 14298, 14343 to 14346 |
| Shadow, Silhouette | 14479 to 14482, 14527 to 14530 |

`lost(SummonDeath)`, all of it asked:

1. The killer is one of the six opponents of `DUELISTS`; that row names the crystals.
2. The killer is within 1,500, with the height: `LocationUtil.checkIfInRange(1500, killer, summon, true)`.
3. The owner is on the quest and has the crystal "in progress" **of the third duel, that with the Unicorn Racer (3371)**.

Then `items.giveQuestItem` of one crystal of defeat of the row, which has the sound of today, and `items.takeAll` of its crystals "in
progress" and "starting".

Condition 3 is a slip of the old script and stays: whoever loses one of the other five duels gets no crystal of defeat, unless they hold 3371
as well. The implementer writes the id as a constant of its own with one line that says so.

An NPC that is none of the six made the old script fail in the log when the player held 3371. Now nothing happens; the player saw nothing
then either.

> 🤖 Machine decision, 2026-12-25: the crystals come from the table `DUELISTS` of the quest, instead of a second table with the same 18
> ids. Not validated by a human.

## 6. DivineBeast

State on the player: `Watch { TimerScope looks }`. `on.summon(14870).appears(..)`: when no look is running, they begin with
`timers.with(owner).every(2 seconds, ...)`. It has to be asked, since a beast appears again with each teleport of its owner: the old timer was
there once for a player, and without the question each teleport would add another one. Each time:

- the player has no servitor (`Player.hasServitor`): the looks end;
- the player is not in the shape 258 (`Shapes.idOf`): the looks end, and the servitor they have goes (`spawns.dismiss`).

Any servitor counts, not only this beast, as today. So whoever leaves the shape, sends the beast away and has another servitor called before
the next look loses that one. It takes a quick cast, and it stays.

> 🤖 Machine decision, 2026-12-25: the look every two seconds stays, instead of a new fact "a player has left its shape": it belongs to one
> beast at a time, and a new fact of the slice `shape` would have this one listener. Not validated by a human.

## 7. SinEater

One table; a line is drawn by its part of 100, after the chance to speak at all has hit. Both draws are `nextInt(100)`.

| Occasion | Speaks with | Lines and their parts |
| --- | --- | --- |
| it appears | 100 % | `HEY_IT_SEEMS_LIKE_YOU_NEED_MY_HELP_DOESN_T_IT` 50, `ALMOST_GOT_IT_OUCH_STOP_DAMN_THESE_BLOODY_MANACLES` 50 |
| once a minute | 30 % | `YAWWWWN_IT_S_SO_BORING_HERE_..` 20, `HEY_IF_YOU_CONTINUE_TO_WASTE_TIME_..` 20, `I_KNOW_YOU_DON_T_LIKE_ME_..` 20, `I_NEED_A_DRINK` 20, `OH_THIS_IS_DRAGGING_ON_TOO_LONG_..` 20 |
| its owner clicks it | 10 % | `USING_A_SPECIAL_SKILL_HERE_COULD_TRIGGER_A_BLOODBATH` 25, `HEY_WHAT_DO_YOU_EXPECT_OF_ME` 25, `UGGGGGH_PUSH_IT_S_NOT_COMING_OUT` 25, `AH_I_MISSED_THE_MARK` 25 |
| it is struck at | 30 % | `OH_THAT_SMARTS` 35, `HEY_MASTER_PAY_ATTENTION_I_M_DYING_OVER_HERE` 35, `WHAT_HAVE_I_DONE_TO_DESERVE_THIS` 30 |
| it dies | 100 % | `OH_THIS_IS_JUST_GREAT_WHAT_ARE_YOU_GOING_TO_DO_NOW` 30, `YOU_INCONSIDERATE_MORON_..` 40, `OH_NO_THE_MAN_WHO_EATS_ONE_S_SINS_HAS_DIED_..` 30 |

The order of the lines is that of the old class, so the same draw gives the same line; only for the two of its appearance the old class drew
a boolean. A record `Occasion(int chance, List<Line> lines)` and a
record `Line(int part, NpcStringId text)` hold it.

**Once a minute.** State on the player: `Grumbling { TimerScope minutes }`. When a Sin Eater appears and no such timer runs, one begins:
`timers.with(owner).every(1 minute, ...)`. Each time:

- the player has a summon: that one may speak;
- the player has none: the timer ends.

Two things stay as they are, since the old timer belonged to the player: a Sin Eater that comes back within the minute goes on with the
minute of the one before, and any other summon the player has when the minute is over speaks the lines of the Sin Eater, for as long as the
player has a summon.

## 8. VarkaKetra

Two rows of a record `Tribe(int[] monsters, List<Integer> marks, List<Class<?>> quests)`:

| Tribe | Monsters | Marks, level 1 to 5 | Quests |
| --- | --- | --- | --- |
| Ketra | the 25 ids of `KETRA` of the old class | 7211 to 7215 | 605 to 610 |
| Varka | the 25 ids of `VARKA` of the old class | 7221 to 7225 | 611 to 616 |

The ids keep the names beside them as comments. For each tribe, `on.npc(tribe.monsters())`:

- `attacksOnSight(player -> !isAlly(player, tribe))`. An ally has one of the five marks. It is asked for a summon of an ally too.
- `kill(..)`: everybody of `parties.partyOf(killer)` who is within 1,500 of the body, without the height
  (`LocationUtil.checkIfInRange(1500, player, npc, false)`), and is an ally of this tribe:
  1. loses all marks of the lowest level they have, and gets one of the level below it, if there is one;
  2. drops every quest of the row they are on (`quests.of(player, quest)`, `drop()`: without a sound).

> 🤖 Machine decision, 2026-12-25: a row for each tribe with the class of each quest, instead of the names of the quests as texts. Not
> validated by a human.

## 9. CastleTeleporter

The nine gatekeepers 35095, 35137, 35179, 35221, 35266, 35311, 35355, 35502 and 35547. State on the NPC: `Passage { boolean isComing }`.

"The towers have fallen" is: the siege of the castle is on, and it has no control tower left.

- **First talk:** `teleporter-03.html` while the passage is coming; else `teleporter-02.html` when the towers have fallen, and
  `teleporter-01.html` when not.
- **The link `TELEPORT_START`:** when none is coming, one begins: `timers.with(gatekeeper).after(..)` with 8 minutes when the towers have
  fallen and 30 seconds when not. The time is settled then and does not change with the siege. In both cases the page is `teleporter-03.html`.
- **The passage**, in this order: `castle.oustAllPlayers()`, `isComing` is false again, and
  `speech.shoutInRegion(gatekeeper, THE_DEFENDERS_OF_S1_CASTLE_WILL_BE_TELEPORTED_TO_THE_INNER_CASTLE, castle.getName())`.

`Castle.oustAllPlayers` moves the players in portions already. The class keeps its folder and its name, since two pages name the script.

> 🤖 Machine decision, 2026-12-25: `Speech.shoutInRegion`, instead of a walk over all players in the script: a script may not ask for the
> region of a place, and a shout to a region is what the chat of the players has too. Not validated by a human.

## 10. Sirra

`easy = reflections.of(139, ..)` and `hard = reflections.of(144, ..)`, both without a state (`Object`), and one
`on.npc(32762).firstTalk(..)`:

| Where she stands | Status 0 | Any other status |
| --- | --- | --- |
| in a reflection of 139 | `32762-easy.html` | `32762-easyfight.html` |
| in a reflection of 144 | `32762-hard.html` | `32762-hardfight.html` |
| anywhere else | `32762.html` | `32762.html` |

- One registration that asks both scopes, not one for each: a second first talk of the same NPC is a conflict at the start.
- The links on her pages name `IceQueensCastleBattle` and stay with it.
- No constant for the ids of the templates ends in `INSTANCE_ID` or `TEMPLATE_ID`, `EASY_TEMPLATE_ID` neither: `InstanceTermsTest` takes a
  script with such a constant for the one that enters the dungeon.

## 11. What players notice

Nothing. The places, chances, lines and times are those of the old classes; what they do oddly is kept.

A game master notices two things:

- A Katenar (32242) called by hand says nothing and stays, since the quest has not called him.
- In a reflection of 139 or 144 made by `//createinstance`, Sirra shows no page instead of `32762.html`: there is no run whose status she could
  ask for.

## 12. How the old behaviour is kept

The outcomes are read from the old class **before** it is replaced, and the test of each script pins them with `ScriptPlay`. The old class
stands in the worktree of the task until then; the tables above were read from it, and where the two disagree the class is right and the task
says so.

| Test | Pins |
| --- | --- |
| `SummonHooksTest` | each of the four hooks hears its event and only of its own kind; the swing goes on; the killer, and none; an id without a template is a mistake; a handler that fails stops nobody else |
| `SpeechTest` | `shoutInRegion`: who is in the region of the NPC reads it, who is in another does not |
| `WorldPlayersInMapRegionTest` | the walk from an NPC; the walk from a player as before |
| `ReflectionScopeTest` | `status` is that of the reflection the object is in |
| the test of quest 24 | the cross at step 3, with and without it in the bag; steps 2 and 4; no quest; a summon alone; seen twice |
| the test of quest 65 | what its three tests of `Katenar` pin today, played through the quest: the line as he comes; 49 and 50 seconds; every row of §4; `GOOD_LUCK` at the steps 12 and 13; an earlier Katenar who knows his player |
| the test of quest 230 | the crystals of the third duel with 3371; another duel without 3371 and with it; an opponent at 1,500 and beyond; a killer that is none of the six, and no killer; no quest |
| `DivineBeastTest` | nothing before two seconds; stays in the shape 258; goes once in another; a beast that appears again while the looks run adds none; the looks end when there is no servitor, and when the player has left; another servitor before the next look goes too |
| `SinEaterTest` | every chance and every part of the table at its border; minute after minute; the second Sin Eater within a minute; another summon after a minute; no summon ends it; nothing after the player has left |
| `VarkaKetraTest` | an ally of each tribe and a stranger before a monster of each; each of the five levels; two marks at once; the six quests of the row and none of the other; the party at 1,500 and beyond; a killer without a party; an ally of the other tribe |
| `CastleTeleporterTest` | the three pages; 30 seconds and 8 minutes; towers that fall while the passage is coming; a second click; everybody goes before the shout; another passage after it; a second gatekeeper begins fresh |
| `SirraTest` | every cell of the table of §10 |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`, as `PlainsOfLizardmanTest` does: the last number
  that hits and the first that misses.
- **Events of summons** have no method in `ScriptPlay`, which is not changed here. A small fixture beside it, `SummonPlay`, makes a summon of a
  kind with its owner and fires the four events at the listeners of its template. It takes the `ScriptPlay` and lets it pass no time after each
  event, which turns the test red when a handler has failed. The sight of Dorian is fired in the test itself, as
  `Q00275_DarkWingedSpiesTest` does.
- **`Speech.sayBySummon` and `Spawns.dismiss`** only pass on and get no test of their own.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The recorder of the runbook** is not run for the three quests: it does not play what is changed here (a sight, a death of a summon, an NPC
  the script brings).
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. A script that has only been
  moved is a new name on the list of the old scripts, so group 1 never goes out without the tasks 4.2 and 5.1. The last group cleans the lists.

> 🤖 Machine decision, 2026-12-25: the fixture `SummonPlay` in a file of its own, instead of the same lines in three tests. Not validated by a
> human.

> 🤖 Machine decision, 2026-12-25: no new scene on the started server. Its start already checks that every NPC and page a registration names
> exists and that no two scripts answer the same first talk; the pages only a handler opens are opened by the tests. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: no delta specs, since no rule of the game changes. Not validated by a human.

## 13. Cost on the world loop

| Script | Costs |
| --- | --- |
| Quest 24 | one look at the progress of a quest for each creature that comes into the view of one NPC, at night only |
| Quest 65 | one timer for a Katenar, one Katenar for a box |
| Quest 230 | up to six comparisons for the death of one of the 24 servitors |
| `DivineBeast` | one timer for each owner, one comparison every two seconds |
| `SinEater` | one timer for each owner, up to two draws a minute; two draws for a click or a swing at it |
| `VarkaKetra` | up to five looks into a bag when a monster notices a player; at a kill the same for nine players at most |
| `CastleTeleporter` | one timer; the shout walks over the players online |
| `Sirra` | nothing between two clicks |

All of it is as today. The shout is the one thing that grows with the players online: a gatekeeper does it once in 30 seconds at most, the
game has nine of them, and a walk over ten thousand players that only compares a region is short. `PlayerWalkArchitectureTest` lists it as
seldom already. `CastleTeleporter` leaves that list, `Speech` comes on it in its place.

## Open questions

None.
