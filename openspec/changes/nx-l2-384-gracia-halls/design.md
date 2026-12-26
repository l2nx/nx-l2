# Design

## 1. What the halls are

| Hall | Who enters | A run | Won when |
| --- | --- | --- | --- |
| Suffering, attack (template 115) | a party, everybody of level 75 to 82 at the first step of quest 694 | five rooms with a tumor each, then the twins Klodekus and Klanikus | both twins are dead at once; the time decides the chest |
| Suffering, defence (116) | the same with quest 695 | the same five waves, all in the room of the twins | the same |
| Erosion, attack (119) | a command channel of 18 to 27 (a setting), everybody of level 75 to 85 at the first step of quest 696 | four tumors that come back to life; without them Cohemenes shows himself | Cohemenes is dead before all four live again |
| Erosion, defence (120) | the same with quest 697 | tumors send undead to the four Seeds of Life | no seed is dead after 20 minutes |

The client pages say the same: a party for the one hall, a command channel with the numbers of the settings for the other (`32537-1.htm` to
`32537-4.htm`), both twins to be killed, for "if only one is slain, he will be resurrected by his twin" (quest 694), Cohemenes after the four tumors
(quest 696), the seeds "for the time specified" (quest 697).

**Attack and defence of the Hall of Suffering are one thing with two data sets.** They differ in the template, the entrance and the quest, and in nothing
else. Tumors, waves, twins, times and chests are the same.

**Attack and defence of the Hall of Erosion are two things in one house.** They share the house: entrance, 57 undead, wards, what becomes of a tumor, the way
through one. What the run is about differs: here a boss who hides, there seeds, marches and a clock.

> 🤖 Machine decision, 2026-12-26: one script `HallOfSuffering` with two rows, and two scripts with a common bean for the Hall of Erosion, instead of
> one form for both: one script for both Halls of Erosion would ask at every step which of the two it is. Not validated by a human.

**The model** is that of the converted dungeons: a `ReflectionScope` for each template and a small state class for a run, which holds handles, never an NPC.
Headers and authors of the files stay. The scripts leave `GraciaLoader`.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `Death.fall(Npc)` | the NPC lies there as if dead: no HP, no target, no effects, no movement, no AI. Nobody gets anything for it, no script hears of a death, the body stays. The calls of `bossSimpleDie` of the old class, in its order; nothing for one that is dead | the twins |
| `Death.getUp(Npc, double hp)` | one that has fallen lives again with these HP: `doRevive`, then `Health.setHp` | the twins |
| `Death.killFallen(Npc, Creature killer)` | the real death of one that lies: `vitals().setDead(false)`, then `doDie` | the twins |
| `NpcAi.hate(Npc, Creature, int hate)`, private so far, becomes public | adds this much hate and nothing else: whom the NPC attacks is up to itself. Nothing for a target of `null` | who heals in the Hall of Suffering, the guards of the twins |
| `ReflectionScope.findAll(WorldObject inside, int... npcIds)` | the NPCs of these ids that stand in the reflection now, in the order they came: those of `InstanceWorld.getNpcs(int...)` that are spawned (`isSpawned`) | the tumors of all four halls with tumors |
| `TumorHalls`, new, a bean in `ai/areas/Gracia/instances` beside `Marches` | §5 | both Halls of Erosion, later the two Hearts |

**`findAll`, not `countAlive`.** `countAlive` asks for HP, not whether somebody stands there: one that was taken away without a death and is still on the list of the
reflection, as while it waits for its return, has its HP. `findAll` asks who stands there now. How many tumors are destroyed is `findAll(npc, 32535).size()` everywhere in
this change.

**What goes:** `ReflectionScope.parameter`. Its last reader is the quest, which gets the chest in another way (§4). `DestroyedTumors` counts tumors (§7).

**What comes from the change `nx-l2-384-dungeons-3`,** whose tasks go first: `Pack` (the NPCs of a room, and the kill of the last of them) and `ReflectionScope.age` (how long ago the
run was made).

Everything else exists: `ReflectionScope` with `enterTogether`, `spawnGroup`, `find`, `members`, `playersInside`, `timers`, `endIn`, `closeOnceEmpty` and
`clear`; `EntryRule` with `fromLevel`, `upToLevel`, `near` and `meeting`; `Reentries.lockRunOf`; `Spawns.spawn` and `despawn`; `NpcAi.attack`, `enemyOf`, `pause` and
`standStill`; `Movements.teleportNear`; `Death.survive`, `prevent`, `allow` and `kill`; `Casting.cast`; `Drops.drop`; `Speech.sayInShoutChat`;
`Scenes.forPlayers(..).screenLine`; `Parties`; `Quests.of`; the bean `SeedOfInfinity`.

> 🤖 Machine decision, 2026-12-26: falling and getting up are methods of `Death`, instead of a pause and a pose: the old class makes the
> twin dead for the client and for every check of the server, and only its reward and its body are kept back. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the tumors of a run are looked for in the reflection, instead of kept in lists of the state: a list and a number beside it had to be
> kept in step at three places. Not validated by a human.

## 3. The templates

Everything is in `instance.xsd` already. Times, exit, clock and the reset at 6:30 stay as they are. Every NPC stands where the old class puts it, with its heading.

| Template | Groups |
| --- | --- |
| 115, 116 | `room1` to `room5`: 5, 6, 8, 9 and 10 monsters, each with the tumor 18704; `twins`: 25665, 25666; `tepios`: 32530. None comes back |
| 119 | `hall`: 57 undead (back after 60 s), four Symbols of Cohemenes 18780 (240 s), twelve wards 18668 (120 s), four tumors 18708 (never) |
| 120 | `hall`: the same 57 undead (60 s), three wards 18667, four wards 18668 and five coffins 18711 (120 s), four destroyed tumors 32535 and four Seeds of Life 32541 (never); `tumors`: four tumors 18708 at the places of the destroyed ones (never) |

**The wards** 18667 and 18668 get `canMove="false"` in their data. The tumors, the coffins and the seeds have it already; the old scripts make the wards immobile one by one, each time one
appears. The Hall of Erosion does it today for the wards 18667 of the two Hearts as well, whose own scripts forget them, so a hook of the hall alone would let those go.

> 🤖 Machine decision, 2026-12-26: a mark in the data of the wards, instead of `movements.immobilize` in each script: this is where the other NPCs of these halls have it, and they stand in
> these four halls only. Not validated by a human.

The seeds keep the order of `SEEDS_SPAWN`: the number of a seed in it is the number of its route in `Routes.xml`.

> 🤖 Machine decision, 2026-12-26: named groups, none called `general`, so that the templates can land before the scripts: the old scripts place their own NPCs, and
> nothing stands there twice. Not validated by a human.

## 4. HallOfSuffering

| Link of the Mouth of Ekimus (32537) | Template | Entrance | Quest |
| --- | --- | --- | --- |
| `attack` | 115 | (-187567, 205570, -9538) | 694 |
| `defence` | 116 | (-174701, 218109, -9592) | 695 |

The page `32537-1.htm` links to `Script HallOfSuffering attack`, `32537-2.htm` to `Script HallOfSuffering defence`. The templates are constants named `TEMPLATE_ID_..`, for
`InstanceTermsTest`.

**Entry:** `enterTogether` with `parties.partyOf`.

- `mayBegin`: a game master may; no party (`YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER`); not its leader
  (`ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER`).
- Rules: `fromLevel(75)`, `upToLevel(82)`, `near(1000)`, and `quests.of(member, quest).isAtStep(1)` with
  `C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED`.
- In a new run the first room appears. Who comes back stands at the entrance.

**The rooms.** The tumor of a room appears with half of its HP (`Health.setHp`, as in the old class: a wound takes less from a champion) and is paused. With its kill it vanishes, and a destroyed tumor (32531) stands in
its place. The next room comes when the script has heard of the kill of everything in the last one, after the fifth the twins: the run holds a `Pack` of its
room. A kill is told up to 2.5 seconds after the death, so to count the living would open a room earlier than today.

**Heals.** Whoever casts a skill with the effect `HEAL` or `REBALANCE_HP` within 1,000 of a monster of the rooms or a guard of the twins (22509 to 22515) draws its hate: 4 times
the effect points of the skill, 2,000 when it has none. Both old classes listened to the same monsters, each with half of that.

> 🤖 Machine decision, 2026-12-26: the sum stays, instead of what one of the two classes added: that is what a healer has in the hall today. Not validated by a human.

**The twins** cannot be killed by a blow (`death.survive`). What a blow at one of them does, told a moment after it; the first row that fits is the only one:

| The blow | What happens |
| --- | --- |
| the first of a fight | takes the run of the day (`Reentries.lockRunOf`); guards after 60 seconds; every 10 seconds the look at their distance, which goes on until the end |
| its damage is at least what the twin has left, and both stand | the twin falls (`death.fall`); after 20 seconds it gets up |
| the same, and one of the two lies | both die (the one that lies by `killFallen`, first), the fight is over |

- **Getting up:** with the HP the other one has then, casting 5824 on itself, and it goes for whom the other hates most, with a hate of 1,000. The other cannot be hurt for 30
  seconds (`death.prevent`).
- **Distance:** farther than 500 from each other neither can be hurt, nearer both can. This look ends the 30 seconds too.
- **Guards:** one of 22509 to 22513 by chance at the place of Klodekus, with 33 % a second one at the place of Klanikus; each gets a hate of 1 for whom the
  twin struck first hates most. Every 60 seconds again. When neither twin is in combat, no guard comes, and the next blow is the first of a new fight.
- **The end of the fight:** its timers end with the death of both, and a blow told after it does nothing.

> 🤖 Machine decision, 2026-12-26: the fight ends with the death of both twins, instead of with the news of it 2.5 seconds later. Today the first twin may get up in
> between: it lives again after its own death, the victory is not noticed, its body vanishes and Tepios never comes, so the run cannot be finished. This repairs a
> run that is stuck (l2nx/nx-l2#939). Not validated by a human.

**Victory,** once, with the first news of the kill of the twins when both are dead: Tepios appears, the clock leaves the screen of every member (`TimerShown`, gone), `endIn` 5 minutes, `closeOnceEmpty`. The age of the
run (`hall.age`) decides the chest:

| Before minute | 21 | 23 | 25 | 27 | 29 | 31 | 33 | 35 | 37 | later |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Chest | 13777 | 13778 | 13779 | 13780 | 13781 | 13782 | 13783 | 13784 | 13785 | 13786 |

**The chest and the quest.** `SufferingCourse.setPrize(Npc tepios, Duration run)` reckons the chest and keeps it on Tepios (`ScriptState`), where the talk with him asks for it. The course
knows the chests and their pages already. Without a prize he answers as today, `32530-11.html`.

> 🤖 Machine decision, 2026-12-26: the course of the quest keeps the chest on Tepios, instead of a fact or a state shared by two scripts: he is there for nothing
> else, and he goes with the run. Not validated by a human.

## 5. TumorHalls

What the four halls with tumors (18708) have in common, in methods a script calls from its own hooks. The Hearts have other entrances, times and lines, so nothing is
registered here.

| Method | What it does |
| --- | --- |
| `enter(Player leader, ReflectionScope<?> hall, Location entrance, int least, int most, EntryRule... more)` | `enterTogether` for the command channel of the leader (`parties.raidOf`) |
| `spring(Npc ward, int... monsters)` | up to four monsters appear at the place of a ward, one after the other: at least one, and another one while a new draw of 1 to 4 is above the number there. What becomes of the ward is up to the script |
| `destroy(Kill kill)` | 2 to 5 Tears of a Freed Soul (13797) for the killer, the tumor vanishes; returns the destroyed one (32535) at its place |
| `revive(Npc destroyed)` | the other way round; returns the living tumor |
| `lead(Player leader, ReflectionScope<?> hall, int fewest)` | the way through a destroyed tumor, below |

**Entry.**

- `mayBegin`, told to the leader: a game master may; no party; not the leader of the party; no command channel
  (`YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL`); not its leader. For the leaders the message is
  `ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER`.
- Rules, told to the whole channel: the size of the channel, with `C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY` that names nobody, as today; then `fromLevel(75)`,
  `upToLevel(85)`, `near(1000)` and those of the script.

**The way.** Only for the leader of a party (a player alone is none, though `Parties.leadsParty` says so), and only while at least `fewest` destroyed tumors stand in the hall (`findAll`); else nothing
happens. One tear is taken
(`Items.charge`, with its message when there is none). One of the destroyed tumors is drawn. All inside read
`S1_S_PARTY_HAS_MOVED_TO_A_DIFFERENT_LOCATION_THROUGH_THE_CRACK_IN_THE_TUMOR` for 8 seconds, and the living members of the party within 500 of the leader go there
(`Party.membersNear`, `movements.teleportNear`).

> 🤖 Machine decision, 2026-12-26: the size of the channel is one of the rules of the entry, instead of a question before them: the refusal then goes to the whole channel by
> the common way, and nobody writes a second one. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: services a script calls, instead of a course that registers itself: the halls agree in what a tumor does, not in when and with which
> line. Not validated by a human.

## 6. The Halls of Erosion

Both enter with a talk to the Mouth of Ekimus (32537) at (-179659, 211061, -12784), by the settings of their side (`GraciaSettings`), at the first step of their quest. A new run:
the group `hall` appears, and all members read `YOU_CAN_HEAR_THE_UNDEAD_OF_EKIMUS_RUSHING_TOWARD_YOU_S1_S2_IT_HAS_NOW_BEGUN`. All lines on the screen last 8 seconds; the names of hall
and side are their parameters where the line asks for them.

When a player comes into the aggression range of a ward 18668, `spring`:

| | Attack | Defence |
| --- | --- | --- |
| Monsters of a ward | 22516, 22520, 22522, 22524 | the same, 22526 and 22532 |
| The ward | dies by itself | vanishes |
| Way through a tumor (link `warp` of 32535) | two destroyed ones at least | one |

**HallOfErosionAttack.** A run remembers its timers, whether Cohemenes has come, whether he was struck and whether it is over. "All four" is asked of the destroyed tumors: four of them stand, or none. The living
cannot tell, since of two that die together the second is dead before the first kill is told. That Cohemenes has come is a mark in the state of the run, set as he appears and never
taken back: a search does not find who is gone. So he comes once in a run.

- **A tumor is killed:** `destroy`. After 20 seconds four coffins (18710) grow at its place, after 180 seconds it is alive again. While another one lives, all inside read
  `THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NIN_ORDER_TO_DRAW_OUT_THE_COWARDLY_COHEMENES_YOU_MUST_DESTROY_ALL_THE_TUMORS`.
- **All four are destroyed,** and Cohemenes (25634) has not come yet: he appears at one of four places by chance (`COHEMENES_SPAWN`), shouts
  `C_MON_C_MON_SHOW_YOUR_FACE_..`, and the line `ALL_THE_TUMORS_INSIDE_S1_HAVE_BEEN_DESTROYED_..` is shown.
- **The first blow at him** takes the run of the day.
- **All four live again after he has come: lost.** He vanishes, `YOU_HAVE_FAILED_AT_S1_S2_THE_INSTANCE_WILL_SHORTLY_EXPIRE`, and the end.
- **He is killed: won.** He shouts `KEU_I_WILL_LEAVE_FOR_NOW_..`; the members at the first step of quest 696 have done it (its counter `cohemenes`);
  `CONGRATULATIONS_YOU_HAVE_SUCCEEDED_AT_S1_S2_..`; the end; then `seedOfInfinity.countCohemenes()`.
- **The end:** the run of the day is taken, `endIn` 5 minutes, `closeOnceEmpty`, the timers of the tumors end, and tumors, wards, symbols and coffins vanish; wards and symbols
  come back after their usual time. The undead and the destroyed tumors stay. A tumor whose kill is told after the end still leaves its tears and a destroyed one, and no timer begins.

**HallOfErosionDefence.** A run remembers the handles of its 57 undead, its `Marches`, how many tumors were killed, how long a tumor stays destroyed, its timers and whether it is over.

- **From the beginning:** the run of the day is taken; the seeds do nothing about their attackers (`ai.standStill`); after a second four coffins (18709) stand at each
  destroyed tumor; once a second `marches.goOn()`.
- **After 180 seconds** the destroyed tumors and these coffins vanish, the group `tumors` appears, and each tumor begins to call. All inside read
  `THE_TUMOR_INSIDE_S1_HAS_COMPLETELY_REVIVED_NRECOVERED_NEARBY_UNDEAD_ARE_SWARMING_TOWARD_SEED_OF_LIFE`.
- **A tumor calls** at once and again after `undeadInterval`, as long as it lives: the nearest `undead` of the 57 that live, are there, do not march yet and stand
  within 1,000 of it go to the seed nearest to it, by the route `hall_of_erosion_defence_<number of the seed>`.
- **A tumor is killed:** `destroy`, `marches.callBack`, the line `THE_TUMOR_INSIDE_S1_HAS_BEEN_DESTROYED_NTHE_NEARBY_UNDEAD_..`. With the fourth kill of the run a Ravenous Soul Devourer
  (25636) appears there and shouts `HA_HA_HA`. After 180 seconds, and 5 more for each coffin 18711 killed before this tumor, it is alive again, calls, and the line of its revival is shown.
- **A seed is killed: lost,** with the line of the failure.
- **After 20 minutes: won.** With somebody inside it counts for the seed (`countDefenceOfErosion`); the members inside at the first step of quest 697 have done it (its counter
  `defenceDone`); the line of the victory.
- **The end:** the timers end, `marches.clear()`, `endIn` 5 minutes, and every NPC goes (`hall.clear`). The old class also sets the empty time to 5 minutes; that never closes the
  hall earlier than the 5 minutes themselves, so it is not taken over.

A timer that may run while nobody is inside holds an NPC of the run: a seed, a tumor.

The two counters become public constants of `Q00696_ConquerTheHallOfErosion` and `SeedDefenceCourse`, instead of a second copy of their names.

**Not taken over:** in the attack a coffin 18711 would delay the tumors, but none stands there and none is brought.

> 🤖 Machine decision, 2026-12-26: what no player can reach is not converted. Not validated by a human.

## 7. DestroyedTumors

The destroyed tumor as an NPC of all four halls with tumors. The first click opens `32535.htm` or `32536.htm`. Its links, for whoever stands in the hall (a link of an NPC is registered
once for all halls, `on.npc(32535).link(..)`, and finds the row of the hall the tumor stands in; a second registration is a mistake that stops the start):

| Template | `examine_tumor` at 32535, for the leader of a party | `showcheckpage`, with a tear |
| --- | --- | --- |
| 119 | `32535-1.htm` | two destroyed tumors or more: `32535-5a.htm`, else `32535-3.htm` |
| 120 | `32535-1.htm` | `32535-5b.htm` |
| 121 | `32535-7.htm` | two or more: `32535-5.htm`, else `32535-3.htm` |
| 122 | `32535-4.htm`, for everybody | nothing |

- Everybody else reads `32535-2.htm` at `examine_tumor`, in the templates 119 to 121. Without a tear `showcheckpage` opens `32535-6.htm`.
- In 121 also: `examine_tumor` at 32536 opens `32536-1.htm` for the leader, else `32536-2.htm`; `reenter` opens `32535-8.htm` with three tears, else `32535-6.htm`.
- The leader of a party is who leads one: a player alone reads `32535-2.htm` too.
- How many are destroyed is `hall.findAll(npc, 32535).size()` (§2). In the templates 119 and 121 that is the number the old text map held, plus one, so the script works with the old Hearts and
  before the Halls of Erosion are converted.
- The numbers of the templates are not named `TEMPLATE_ID_..`: `InstanceTermsTest` would take this script for one that has to lock them.

**Not taken over:** the page "not ready yet" in the first minute after the start of the server. Nobody can stand before a destroyed tumor by then. The stored state of a quest that
does not exist goes too; rows of it that exist are left alone.

> 🤖 Machine decision, 2026-12-26: a table with a row for each hall in this script, instead of its pages in the four halls: the pages name this script. Not validated by a human.

## 8. What players notice

Rules of the common entry, as in the dungeons converted before (spec 015 §2):

- Who is in another occupied run keeps the whole group out. A run that everybody has left keeps nobody out.
- The leader goes first, the others follow in turns.
- When several reasons keep a group out at once, another one may be named first.
- A game master who leads a group: the other members are asked for level, distance, quest and lock, and a channel for its size. Today nobody is.

Of these halls:

- **Hall of Suffering: a victory always counts** (§4). Today Tepios stays away when the second twin dies in the last 2.5 seconds before the first gets up.
- A game master who only visits a hall sees the pages of a destroyed tumor.

## 9. How the old behaviour is kept

The recorder of the runbook plays quests only, so nothing is recorded here. The outcomes are read from the old class **before** it is replaced, and the test of each script pins them with
`ScriptPlay`. The old class stands in the worktree of the task until then; where it and this design disagree, but for §4 and §8, the class is right and the task says so.

| Test | Pins |
| --- | --- |
| `GraciaHallTemplatesTest` | each NPC of the four templates with its place, heading, respawn and group; the times; the order of the seeds; that both wards cannot move |
| `DeathTest`, `ReflectionScopeTest` | falling, twice, and without a kill or a death told; getting up with the HP asked for; the death of one that lies; the NPCs of some ids, neither those of another run nor one that was taken away with its HP |
| `SufferingCourseTest` | what it pins today, with the prize on Tepios; each chest at both of its borders; no prize |
| `HallOfSufferingTest` | both rows: each refusal, the way back; the rooms, with the last two kills told apart; half of the HP of a tumor; a heal with and without effect points, which adds hate and sends nobody off; the first blow; a twin falls and gets up, with whom it attacks; both dead, first and second in either order; **the second dies 19 seconds after the first: Tepios comes, nobody gets up**; 500 and 501 apart; guards at 33 %, with a hate of 1 for whom the struck twin hates most, for nobody, and never with an order to attack; a new fight after a pause; the end; two runs side by side |
| `DestroyedTumorsTest` | each cell of §7, for a leader, a member and a player alone; one and two destroyed tumors, and one beside another that has revived; no tear, one, two and three; outside of any hall |
| `TumorHallsTest` | 17, 18, 27 and 28 players and the settings; each refusal; one to four monsters at each border of the draws; 2 and 5 tears; the way: who goes, who is too far, dead or no leader; no tear; too few tumors |
| `HallOfErosionAttackTest` | both ways to the end; Cohemenes only after the fourth, and once, also when two tumors die together and when he is gone already; coffins and revival at their times, not after the end; what stays; the lock with the first blow; who has done the quest; two runs side by side |
| `HallOfErosionDefenceTest` | what it pins today; the calls with their number, distance and route; the march of a monster that has come back to life; the devourer with the fourth kill only; the delay of a coffin; a seed killed before and after the end; won with somebody inside and with nobody |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`: the last number that hits and the first that misses.
- **`RunsSideBySideTest`** holds cases of these halls: each task takes its own out and into the test of its script. The cases of the other scripts stay.
- **`ScriptPlay` is not changed.**
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. The last group cleans them.

> 🤖 Machine decision, 2026-12-26: no delta specs, since no rule of the game changes; the repair of §4 restores one the page of quest 694 names. Not validated by a human.

## 10. Cost on the world loop

- **An entry** moves the leader at once and up to 26 others in turns. The NPCs of a hall appear in one pass, as today: at most 77.
- **Hall of Suffering:** in the fight a look at the distance every 10 seconds, guards every 60, one timer for a twin that lies. A heal is told to the monsters within 1,000, as today.
- **Hall of Erosion:** two timers for each destroyed tumor. The defence goes over its marches once a second and over 57 handles for each call of a tumor, as today.
- **Looking for tumors** walks over the NPCs of the run, some 100: for a click at a destroyed tumor, a kill of a tumor and its revival.
- **Nothing grows with the players online** but the question whether a player has a run, which walks over the open reflections once for a click at the Mouth of Ekimus, as the common entry does.

## 11. What goes

- `HallOfSufferingAttack` and `HallOfSufferingDefence`; the maps, arrays and constants the templates replace; the four subclasses of `InstanceWorld`.
- `ReflectionScope.parameter`. `InstanceWorld.setParameter` still serves other old dungeons.
- The five lines of `GraciaLoader`; the loader stays for the scripts that are left.

## Open questions

None.
