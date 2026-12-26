# Design

Four repairs, independent of each other. Each changes its own classes and their tests. Paths are short: `server` and `scripts` are the
modules of `chronicles/high-five`.

## 1. A ward brought home for a territory without a clan (#889)

**Wrong.** `TerritoryWarManager.addTerritoryWard` puts the ward up at its new place, takes it from the old territory and then builds the
message with `terNew.getOwnerClan().getName()` (line 394). Without a clan this fails, and `renewSkills(terOld, oldOwnerId)` below it never
runs. The caller has taken the ward out of the hands of the player before, and does not come to note the new owner. A territory loses its
clan in the middle of a war when a game master dissolves the clan or takes the castle away; those who fight for the territory go on.

**After.** The whole method runs. Only the first parameter of the message differs: the name of the clan, or without a clan the territory
itself (`residence(terNew.getTerritoryId())`), as the second parameter names the territory of the ward already. The announcement also pays
all participants their experience, so it must not be left out. The new territory gives no skills, which `renewSkills` handles today.

**Test.** `TerritoryWarManagerTest`, a new nested class for `addTerritoryWard`. The new territory has no clan, the old one has a clan with
a member in the game. The ward stands at the new territory and is gone from the old one, the member gets the skills of the castle anew and
the experience, and the message names the new territory. Red today: `NullPointerException`. A second case with a clan keeps the name of the
clan.

> 🤖 Machine decision, 2026-12-25: without a clan the message names the territory, instead of being left out or getting a text of its own.
> The client has one message for this event, and it is what pays the participants. Not validated by a human.

Rejected:

- To check first and refuse: the ward has left the hands of the player before the call, so a refusal would lose it.
- To pay without a message: nobody would hear of the capture, which is half of the issue.

**Also repaired here: the channel after a missed war.** A war that was over by the time the server came up again opened the territory channel at
its end and never closed it. `endTerritoryWar`, which both ends of a war call, now schedules the close 10 minutes later. The close leaves the
channel alone when the next war has opened its own by then. `TerritoryWarManagerTest.TakeUp` holds both.

> 🤖 Machine decision, 2026-12-26: the channel is repaired together with the ward, instead of in a task of its own: it is the same class, and
> the repair is one moved line and one check. Not validated by a human.

## 2. A ward left in the hands of its carrier (#888)

**Wrong.** `PlayerWorldEntry.enterWorld` takes away the flag of a fortress siege, item 9819 (line 491), and no territory ward, items 13560
to 13568. Read again, with two additions to the issue:

- **There is one way to take a ward, not two.** The only caller of `mechanics/siege/TerritoryWard.activate` is the ward NPC when it is
  killed, and it hands over an item that lies in the inventory already, so it is stored with the character like any other. A ward that its
  carrier has dropped is an NPC again and is taken the same way. The branch of `activate` that makes an item outside the inventory is not
  reached.
- **An ordered stop leaves the ward too, not only a crash.** The stop saves every character first and disconnects them afterwards without a
  second save (`WorldLifecycle.saveAllThenShutDown`, `Disconnection.deleteSavedWith`). The disconnect takes the ward away in memory only.

**After.** Next to the step for the flag, the entry collects every item from 13560 to 13568 in the inventory and destroys it with
`Items.charge(ItemProcessType.DESTROY, ...)`, as `TerritoryWard.dropIt` does. This also takes it out of the hands, and with it goes the
passive skill 846. All of them go, for a player may have kept one of several wars. No question is asked whether the player carries a ward
now: a logout takes the ward away, so nobody enters as a carrier. The ward itself needs nothing: it stands at its place after the start.

The step is a package-private static method, as `notifyClanMembers` in the same class, because the whole entry cannot run in a light test.

**Test.** `PlayerWorldEntryTest`, a new nested class with a real inventory (fixture `HeldItems`): a player with the wards 13560 and 13568
and a weapon of their own keeps only the weapon. Red while the step takes nothing. That `enterWorld` calls the step is not proved by it:
the scene of the issue on a real server does that.

Rejected:

- To drop the wards before the last save of an ordered stop: a crash would still leave them, so the step at the entry is needed anyway.
- A clean-up of the item rows at the start of the server: a second way for what the entry already does for the flag.

## 3. Spawn commands of a game master (#897)

Lines are those of `AdminSpawn` after its split into a method for each command (change `nx-l2-895-code-quality-rules`, task 5.2). This task
comes after it: it needs those methods and the test that pins them. All seven points of the issue are still there. The last one is wider
than the issue says (3.8).

**3.1 Counts.** `//spawn`, `//spawn_monster` and `//spawn_once` pass any amount to one `Spawn` (line 538, from line 328), and
`//circlespawn` makes as many spawns as asked (line 385), all in one pass of the world loop. After the repair a count outside 1 to 50
spawns nothing and is answered with `The count must be from 1 to 50.` One check serves both. `//summon` of an NPC comes through
`//spawn_once` and gets the same answer.

> 🤖 Machine decision, 2026-12-25: a count over the limit is refused, instead of spawned in portions: the simplest of the two ways the issue
> names. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: the limit is 50 for both commands, instead of 100 or a setting. Nothing was measured. The number is kept
> low because the minions of a monster come on top of the count, and a game master may repeat the command. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: a count below 1 is refused with the same answer, instead of `Created ...` for nothing. Not validated by a
> human.

**3.2 `//spawn_misc`.** It takes no count, so there is nothing to refuse: it always goes over all NPC templates, more than 11,000 of them,
in one pass (lines 237 to 253). After the repair each NPC of the room is a piece of `MassWork` (`Kind.CROWD`), as in the other commands
that touch a crowd. The loop asks for the pieces itself, as `AdminKick` does: `Crowd.each` wants a collection, and here is none. The places
are given out as today, the game master is taken there at once and sees the room fill, and the last log line is a piece after the last NPC.

> 🤖 Machine decision, 2026-12-25: `//spawn_misc` goes in portions, instead of being refused for good or removed. The decision "refuse, no
> portions" is about a count somebody types. Here it would end the command, and the portions cost one call. Not validated by a human.

**3.3 Commands without an argument.** `//spawn_misc <x>`, `//spawnmisc <x>` and `//spawn_debug_menu <x>` run as `//spawn <x>` (lines 121 to
123). After the repair they do nothing with an argument, as `//show_spawns`, `//show_npcs` and `//list_pools` do today.

> 🤖 Machine decision, 2026-12-25: nothing happens, instead of running the command without its argument: a slip of the keyboard should not
> fill the room with every NPC. Not validated by a human.

**3.4 The answer of `//circlespawn`** gets its space: `Spawn circle created: 4 Gremlin` (line 408).

**3.5 `//topspawncount`** (line 358). No argument means 5, as today. What is no whole number from 1 up is answered with
`Usage: //topspawncount [count]`; `99999999999` no longer throws.

> 🤖 Machine decision, 2026-12-25: this holds for `x`, `-2` and `0` too, instead of five lines for the first two and silence for the last.
> The issue asks for the usage text at a wrong number. Not validated by a human.

**3.6 Two spaces before a name.** `spawnByIdOrName` splits the command at each space (line 308) and skips words with a tokenizer, which
knows no empty words. After the repair the split takes several spaces as one, so both count the same words.

**3.7 A start past the end.** `showMonsters` and `showNpcs` ask `i == mobsCount` (lines 625 and 651). With `i >= mobsCount` such a page has
only its Back button.

**3.8 An NPC that does not come.** `Spawn.init()` brings nobody for the template of a pet, a decoy or a trap. All four ways to spawn put the
`Spawn` into `SpawnTable` before `init()`: `spawnForShow` (line 271), `//circlespawn` (line 400), `//spawn` with `//spawn_monster` and
`//spawn_once` (line 560), and `//spawnat` (line 598). So an empty spawn stays in the table, and all but `//spawnat` and `//spawn_misc` say
that the NPC was created.

After the repair one private method serves the four: `init()` first, then the spawn enters the table only when `getLastSpawn()` is there,
and the method answers whether it is. In the room the place stays empty, as today. The other three answer
`YOUR_TARGET_CANNOT_BE_FOUND`, as `//spawnat` does today, and `//circlespawn` ends at the first NPC that does not come. A raid boss of
`//spawn` is put into the table by its own manager; that does not change.

A script may read the table while an NPC appears (`Minigame` looks for its burners), but only for other NPCs, which are in it by then.

> 🤖 Machine decision, 2026-12-25: all four ways, instead of `//spawn_misc` alone as in the issue. It is the same mistake in the same file,
> and an answer that names an NPC nobody can see is wrong too. Not validated by a human.

**Test.** `AdminSpawnTest`, which binds the world loop now, as `CrowdCommandsTest` does: `MassWork` needs it. The cases that pin the order of
the steps expect `init()` before the table. These cases change or are new. Each is red before the repair, but for the count of 50, which only
marks the limit:

- 50 is spawned, 51 and 0 are refused, for `//spawn`, `//spawn_monster`, `//spawn_once` and `//circlespawn`;
- while another crowd has the time (fixture `BusyMassWork`), `//spawn_misc` spawns nothing at first and everything in its turn;
- the three commands of 3.3 spawn nothing and say nothing;
- the answer of `//circlespawn` has its space;
- `99999999999`, `x`, `-2` and `0` show the usage of `//topspawncount`;
- `//spawn` with two spaces before `Gremlin` and before `Grey Wolf` spawns them;
- `//spawn_index 40 1000` and `//npc_index N 1000` show Back and no Next;
- a template whose NPC does not come adds nothing to the table, for `//spawn_misc`, `//spawnat`, `//spawn` and `//circlespawn`, and the last
  three answer `YOUR_TARGET_CANNOT_BE_FOUND` and nothing else.

Rejected:

- Portions for a typed count: refused, as decided in 3.1, and a game master has no use for thousands at one place.
- To remove the spawn from the table when the NPC does not come: two steps where the right order needs one.

## 4. A helper of the lord with the same quest begun (#892)

**Wrong.** `QuestTalks.answer` asks the helpers only when `!progress.isStarted()` (line 94). A member who has begun the quest, as a former
lord of the castle has, is answered by the steps of their own quest. The NPC of an errand has none for them and says that there is nothing
here; the chamberlain says that they are not the lord. Only the empty quest of old helpers, at step 0, has a way around it in
`CastleLords.toMember` (line 158).

**After.** `QuestRegistration` gets a second method beside `talkToHelper`, `talkToHelperFirst`, for a helper who comes before their own
quest as well. `QuestTalks` keeps this with the helpers of the NPC and leaves out the question for the started quest. `talkToHelper` does
what it does today. `CastleLords.toMember` and `Confidants.appoint` call the new method; nobody else does in this change, so the
quests 334, 454, 501 and 503 do not change. The clan oaths 118 and 123 do not call it: `nx-l2-870-quest-repairs` puts the apprentice first in their own talks, only while the apprentice is near.

It hides nothing from anybody. The lord is never a helper (`CastleLords.questOfLord` gives `null` for them), and another member has no step
of their own that an NPC would answer with more than a refusal. Links need no change: the links of the errands belong to the NPC and not to
a step.

Two things follow in the same classes:

- `toMember` loses its talk at step 0. The new order covers a helper, and to the others a started quest without a talk answers the same
  page.
- A member with the empty quest is asked by the chamberlain at their first talk; today the first talk only drops the empty quest. It stays
  then and is dropped as today when the member talks to the chamberlain as no helper, or as the lord.

> 🤖 Machine decision, 2026-12-25: the empty quest stays with a member who is chosen, instead of being dropped at that talk too. It does no
> harm there, and a step for it alone would be more code. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: a second method, instead of a flag on `talkToHelper` or the new order for everybody. The name says at the
> call what the quest asks for, and the calls of the other quests stay untouched. Not validated by a human.

**Test.**

- `QuestTalkTest`: with `talkToHelperFirst` a helper with the quest begun gets the page of the helper, and a player who helps nobody the
  page of their step. The test of `talkToHelper` (line 218) stays as it is and holds the old order.
- `ConfidantsTest`, for 708, 709, 711 and 716: a member with the quest begun is asked by the chamberlain, accepts and goes to the NPC of
  the errand up to the promise. Its case of the empty quest expects the question at both talks. `LordPlay` gives a member the quest at a
  step.
- The tests of 708 and 709: such a confidant also delivers the supplies and the roots, the second half of their errand.
- The test of 712: two members with the quest begun ask Marty and Valleria.

All but the unchanged one are red before the repair. The tests of the quests that must not change run with them.

Rejected:

- One method that asks the helpers first in every quest. In 334 and 454 nothing would change, but Kalis of 501 would take the leader of the
  clan for a helper, and the leader could never go on. In 501 and 503 a player with their own quest begun would be answered
  otherwise too. Both would have to say by themselves that who is on the quest is no helper: the rule that `talkToHelper` holds
  once today.
- To ask the helpers after the talks of the player's own step but before "nothing here": enough for the NPCs of the errands, not for the
  chamberlain, who has a talk at these steps.
- To drop the quest of the member when they are chosen: takes away the progress of a player.
- A talk for every step, as `toMember` has for step 0: it helps at the NPCs of the errands but not at the chamberlain, who has talks at these
  steps already, and two for one step are refused.

## Open questions

None.
