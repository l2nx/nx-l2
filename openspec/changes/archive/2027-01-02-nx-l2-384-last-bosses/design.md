# Design

## 1. What the scripts are

| Script | In plain words | Remembers |
| --- | --- | --- |
| `Valakas` | the fire dragon in the Forge of the Gods: up to 200 players have half an hour to come, then he appears with a film, fights, and after his death cubes lead out | the fight, on him; his status, health, place and return, stored (`GrandBosses`); who may enter |
| `IceQueensCastleBattle` | a command channel of 10 to 27 fights the Ice Queen Freya in three acts: on her throne, her knights with their captain Glakias, and she herself. It can be entered easy or hard | the run, on the life of the reflection; a little on the monsters |

Each is a `Script` with `register(ScriptRegistration on)` and its services in the constructor. `main` goes, the header and the authors of the files stay; a class taken out of an old one gets its header.

**State.** What belongs to a boss or a monster lies on it (`ScriptState`), what belongs to a run on the life of its reflection. A state class names an NPC by its handle and finds it with `World.findObject`.

**Groups.** More than ten NPCs never appear in one pass: each is a piece of `TimerScope.inTurn`.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `world.combat.Death` | `kill(Creature creature, Creature killer)` in place of `kill(Npc, ..)` | who strikes Valakas from outside of his lair |
| `world.combat.Death` | `keepTheBody(Npc npc)`: the body stays until the script takes it away (`DecayTaskManager.cancel`) | Freya lies there for the last scene |
| `raidboss.GrandBosses` | `find(bossId)`: the boss whose state is stored, also when a game master has put up another one of its kind | the half hour of Valakas |

Everything else exists:

- `GrandBosses` (`status`, `setStatus`, `spawn`, `restore`, `storedPlace`, `storedReturn`, `returnAt`, `died`), `Spawns` (`spawn`, `spawnNear`, `find`, `moveSpawnPoint`, `despawn`), `Movements` (`teleport`, `teleportNear`, `run`, `runTo`, `moveTo`, `reachable`,
  `follow`, `stay`, `immobilize`, `letGo`), `NpcAi` (`attack`, `hate`, `forgetHate`, `giveUp`, `enemyOf`, `pause`, `resume`, `letWander`, `neverReturn`), `Casting` (`cast`, `canCast`, `levelOn`), `Death` (`prevent`, `allow`, `survive`,
  `protect`, `unprotect`, `killEach`), `Scenes` (`in`, `forPlayers`, `changeLook`), `Scene` (`camera`, `gesture`, `screenLine`, `movie`), `Speech.sayInShoutChat`, `Items.has`, `Parties`, `Quests.of`, `Neighbours.forEach`, `Timers`;
- of the reflections `ReflectionScope` (`isInside`, `of`, `enterTogether`, `find`, `findAll`, `playersInside`, `timers`, `openDoor`, `closeDoor`, `endIn`, `closeOnceEmpty`), `EntryRule` and `Reentries.lockRunOf`;
- without a service, as other converted scripts call them: `Doors.open(Doors.get(id))`, `ZoneManager.getZoneById`, `BossZone` (`allowPlayerEntry`, `oustAllPlayers`, `getPlayerCount`, `tell`), `World` (`findObject`, and for Valakas `getVisibleObjects` with a condition and
  `getVisibleObjectsInRange`), `Health`, `LocationUtil.checkIfInRange`, `Replication.tell`.

## 3. Valakas

The lair is the `BossZone` 12010, its ground the zone 13010. Places keep the values of the old class.

> 🤖 Machine decision, 2027-01-02: one script for the dragon and the way to him, instead of two: Antharas and his Heart of Warding are one as well, and the entry begins the fight. Not validated by a human.

### The way to him

| Who | The link | What happens |
| --- | --- | --- |
| Klein (31540) | the talk (`Script Valakas`) | by the players in the lair: fewer than 50 `31540-01.htm`, than 100 `-02`, than 150 `-03`, than 200 `-04`, else `-05` |
| Klein | `ENTER` | he takes one Floating Stone (7267), for one visit of the lair, as his page `31540-1.htm` says. The player goes to the Hall of Flames (183813, -115157, -3303) and may enter (`MAY_ENTER`); who still may, goes without another one. Without a stone `31540-06.htm` |
| Heart of Volcano (31385) | `ENTER_LAIR` | the table below |
| gatekeepers 31384, 31686, 31687 | `OPEN_DOOR_1`, `_2`, `_3` | the door 24210004, 24210005 or 24210006 opens |
| cube (31759) | `EXIT` | to (150037, -57720, -2976), up to 499 more along x and y |

`ENTER_LAIR`, the first that holds:

| Asked | Answer |
| --- | --- |
| he is in the fight | `31385-02.htm` |
| he is dead, or the player may not enter | `31385-04.htm` |
| 200 players are in the lair | `31385-03.htm` |
| else | `MAY_ENTER` is used up. The player has 30 seconds to arrive (`allowPlayerEntry`) and goes to (204328, -111874, 70), up to 599 more along x and y. Was he alive and alone, his status is waiting now and the half hour (`gathering` of the settings) begins, a timer of the boss that `GrandBosses` keeps |

`MAY_ENTER` is `CharacterValue.named("Valakas", "mayEnter")`, 1 or 0. The ten pages of `ValakasTeleporters` move to `ai/bosses/Valakas` by `git mv`, but for `31385-01.htm`, which goes: it was for a server without the script of Valakas.
Their links and those of the six pages in `data/html/default` name `Valakas`.

> 🤖 Machine decision, 2027-01-02: the right to enter starts anew under the name of the new script, instead of being carried over from the old quest state. Not validated by a human.

### His life

| Status | Where he is |
| --- | --- |
| alive | nobody has come. He hides at (220963, -104895, -1620), in a corner of the lair, or is still at the far place after a fight that was given up. Nothing hurts him |
| waiting | the same; the half hour runs |
| in the fight | in the middle, (212852, -114842, -1632) |
| dead | gone until the stored date |

He runs, never returns to his spawn by himself and does not wander. When his time has come he appears at the far place of his row in `GrandBosses.xml`, (-105200, -253104, -15264); after a restart he appears where the last save saw him
(`restore` at `storedPlace`). From there he is taken to his hiding place, unless he is in the fight. All this as today: the place he appears at is the one he belongs to (§6).

On him lies a small class `Fight`: its timers, the time of the last blow and the handle of whom he is after. So the script has no field that changes.

> 🤖 Machine decision, 2027-01-02: the fight lies on the dragon, instead of in a field of the script as with Antharas: fields that change are refused by now, and nothing of it is needed without him. Not validated by a human.

**A crash or a restart.** `grand_boss_states` holds his status, place, health and the date of his return. A death is written at once, everything else with the next save, at most half a minute later. `restore()` reads it when the scripts are
loaded:

| Stored | The server starts | Who was in the lair |
| --- | --- | --- |
| alive | he hides, with the stored health | nobody may come back (`oustAllPlayers` empties the list): a town |
| waiting, also when the film was running | he hides, and the half hour begins anew. The film comes after it, once | may come back until 30 minutes after they have left the game (the zones 12010 and 70052) |
| in the fight | he stands where the last save saw him, with that health, without a film. The 15 minutes without a blow begin anew | the same |
| dead, the date is ahead | he comes at that date. There are no cubes | nobody may come back: a town |
| dead, the date is past | he comes in the next pass | the same |

The status is set to "in the fight" with the end of the film and not before, as today: who has gathered loses nothing by a crash in the film.

- **A crash before the next save** loses at most the last half minute: a first visitor may find him "alive" again and be sent to a town.
- **A crash after his death,** in the film or in the 15 minutes of the cubes: the death and the date of his return are stored. Who was inside stands in a town; what still lay on the ground is lost.
- **A return twice** is not possible: `GrandBosses` holds one date for each boss.

### He comes

`begin`: the last blow is now, he goes to the middle of the lair, and the film is shown to everybody in the lair. Its times are counted from there; the pictures are one table, `ValakasFilm`, with the numbers of the old class, all in
widescreen.

| After | Distance, yaw, pitch | Travel, stay (ms) | Turn, rise |
| --- | --- | --- | --- |
| 0.1 s | music `BS03_A`, gesture 3 | | |
| 1.7 s | 1800, 180, -1 | 1500, 10000 | |
| 3.2 s | 1300, 180, -5 | 3000, 10000 | 0, -5 |
| 6.5 s | 500, 180, -8 | 600, 10000 | 0, 60 |
| 9.4 s | 800, 180, -8 | 2700, 10000 | 0, 30 |
| 12.1 s | 200, 250, 70 | 0, 10000 | 30, 80 |
| 12.43 s | 1100, 250, 70 | 2500, 10000 | 30, 80 |
| 15.43 s | 700, 150, 30 | 0, 10000 | -10, 60 |
| 16.83 s | 1200, 150, 20 | 2900, 10000 | -10, 30 |
| 23.53 s | 750, 170, -10 | 3400, 4000 | 10, -15 |
| 26 s | the fight is on | | |

With the fight the status is "in the fight", he can be hurt, and when the settings say so (`greetsHeroes`) the first hero in the lair is named to everybody there for 4 seconds: `S1_YOU_CANNOT_HOPE_TO_DEFEAT_ME_WITH_YOUR_MEAGER_STRENGTH`.

### The fight

**A blow** at him, the first that holds:

| Asked | What happens |
| --- | --- |
| the player stands outside of the lair, also when this blow has killed him | the player dies by their own hand (`death.kill`) |
| nothing can hurt him, or he is dead | nothing |
| he is not in the fight | the player goes to (150037, -57255, -2976) |
| else | on a strider and not hindered yet: he casts 4258 at the player at once. The last blow is now |

**Every minute:** without a blow for more than 15 minutes the fight is over. He goes to the far place, forgets everybody (`ai.giveUp`), is whole again and alive, nothing hurts him, and everybody is sent out (`oustAllPlayers`). Else his
regeneration (4691) is looked at: the first row that holds names its level, and unless it is on him he stands and casts it on himself. A higher one, which a lower one does not replace, ends before:

| Health | Level |
| --- | --- |
| below a quarter | 4 |
| below half | 3 |
| below three quarters | 2 |
| any | 1 |

**Every two seconds,** unless he casts:

1. He stays with whom he is after. When that one is gone, dead or out of his surroundings, and else with 1 in 10, he draws another of those he sees: players and servitors, alive and not hidden, no pets.
2. He sees nobody of them: with 1 in 10 he draws a place up to 1,400 away along each axis and walks there when the straight way is free, that is when `movements.reachable` ends at that place. Else he stays.
3. He draws a skill, each of a list as likely as the others. Health is counted in whole percent, cut off.

   | The first that holds | He casts one of |
   | --- | --- |
   | below 75 %, 1 in 150, and it is not on him | his Lava Skin (4680) |
   | at least 20 players within 1,200 | 4683, 4684, 4685, 4686, 4688, 4689, 4690 |
   | above 50 % | 4681, 4682, 4683, 4689 |
   | else | 4681, 4682, 4683, 4689, 4690 |

4. Is the one he is after within the range of the skill, 600 at least, he stands and casts it at them (`movements.stay`, `casting.cast`). Else he follows.

**A cast is through,** told only of one that has reached a player or a servitor: when he stands outside of his ground, he goes back to the middle.

**Not taken over:**

- the next skill one second after a cast: the old class asks for it under the name of a timer that runs already, so it never came;
- a talk with the Heart of Volcano, a gatekeeper or a cube: no page has a link for it.

### The end

Whoever killed him (`died`): his timers end, the return is drawn from the settings (`respawn`, up to `respawnSpread` earlier or later) and stored with the death at once. The lair hears the music `BS03_D` and sees the first picture: 1200, 20, -10,
13 seconds, not in widescreen. Then, in widescreen and `angled(1, 0)`, with timers of the body:

| After | Distance, yaw, pitch | Travel, stay (ms) | Turn, rise |
| --- | --- | --- | --- |
| 0.3 s | 2000, 130, -1 | 0, 10000 | |
| 0.6 s | 1100, 210, -5 | 3000, 10000 | -13, 0 |
| 3.8 s | 1300, 200, -8 | 3000, 10000 | 0, 15 |
| 8.2 s | 1000, 190, 0 | 500, 10000 | 0, 10 |
| 8.7 s | 1700, 120, 0 | 2500, 10000 | 12, 40 |
| 13.3 s | 1700, 20, 0 | 700, 10000 | 10, 10 |
| 14 s | 1700, 10, 0 | 1000, 10000 | 20, 70 |
| 16.5 s | 1700, 10, 0 | 300, 250 | 20, -20 |

16.5 s after the death the 15 cubes (31759) come in turns, each for 15 minutes, and 15 minutes later everybody in the lair is sent out. The timers belong to the
end of the fight (`Lives.begin()`), and who is inside when he has come back by then belongs to the next raid.

### Two hundred in the lair

| Moment | Work for the world loop |
| --- | --- |
| the entry | each player comes by a click of their own, over half an hour. A talk with Klein and an entry count the lair once |
| he comes | one teleport of one NPC. Each picture, the music and the gesture are one event for the zone (`lair.tell`), up to 200 receivers |
| the fight | every two seconds one or two walks over whom he sees. A blow asks one zone and one status, whatever the number of players. What his skills do to a crowd goes in portions already |
| the cubes | one NPC a piece, each shown to everybody near |
| everybody is sent out, after 15 minutes without a blow or after the end | `oustAllPlayers`: in portions (`Parting`), also for who is still loading |

A scene with 200 players in the lair measures the longest pass of each of these (§7). On 2027-01-02: 14 ms, at the start of the sending out in a cold run; 7 ms in the better of two runs. The cubes vanish in the same pass in which everybody begins to be led out.

> 🤖 Machine decision, 2027-01-02: the cubes come one by one, instead of all in one pass: nobody asks for the last of them, and the crowd that sees them is the largest of all bosses. Not validated by a human.

## 4. The battle with Freya

### The classes

| Class | What it is |
| --- | --- |
| `IceQueensCastleBattle` | the script: entry, Sirra, the acts, the films, the helpers and the end |
| `CastleRuns` | the two reflection templates, 139 and 144, as one: the hooks for NPCs of both, the run of an NPC, who is inside, timers, and the close of a run |
| `Run` | the state of one run, with its `Mode` and its `Stage` |
| `IceHall` | the monsters of the hall: knights, glaciers and Archer's Breaths |
| `FreyaSkills` | what Freya answers a blow with |
| `Glakias` | how the captain of the knights fights |

The four helpers of the script lie beside it, as `BelethSkills` and `ScarletVanHalisha` do. A hook belongs to both templates at once (`on.npcWhen(runs::isInside, ids)`): registered once for each, a link would have two handlers.

> 🤖 Machine decision, 2027-01-02: three parts of the fight in classes of their own, instead of one script of a thousand lines: each has a table of its own and can be tested without the others. Not validated by a human.

**The modes,** one table in place of a question at each place:

| | easy | hard |
| --- | --- | --- |
| Link at Jinia (32781), template | `enterEasy`, 139 | `enterHardcore`, 144 |
| Freya herself, knight, Glakias | 29179, 18855, 25699 | 29180, 18856, 25700 |
| Her blizzard, and how long until the next | 6274, 55 to 60 s | 6275, 35 to 40 s |
| The strong blizzard (6697) | none | four in a run |
| A knight out of a statue wakes after | 15 to 20 s | 5 to 10 s |
| A slain knight comes back after | 50 to 60 s | 30 to 60 s |
| Time for the knights and Glakias | none | 6 minutes, with a clock |
| Her own buffs | none | 6285 when she comes, 6284 15 s after the last one, and not before the end of what she casts or while she walks: asked at the end of a cast and each second |
| Quest 10286 from step 5 to 6 | with the open door | none |

All times between two numbers are whole seconds, both included.

**The run** remembers its mode and stage, the handles of Freya and of the helpers, whether she has moved, whether the helpers have been called, the slain knights, the strong blizzards, the end of the clock, and the timers of the act.

**Stages:** `ENTRANCE`, `THRONE`, `KNIGHTS`, `GLAKIAS`, `HERSELF`. **An act** lasts from the coming of its monsters until its end; there are three, and the knights and Glakias are one of them. An act has one scope of timers. What ends an act
ends it once: the scope is cancelled, and without an act no monster comes and nothing counts. Only the loss of MP that follows a strong blizzard is a timer of the run: it comes also when the act has ended meanwhile, as today.

> 🤖 Machine decision, 2027-01-02: one scope of timers for each act, instead of a timer by name and a cancel for each: the monsters that have still to come go with their act. The longest wait for a monster is 60 seconds and the shortest pause 81, so none would
> reach the next act today either. Not validated by a human.

### The entry

`enterTogether` with the raid of the leader (`parties.raidOf`: the command channel; of a game master also a party, or nobody else). Asked first, of the leader (`mayBegin`); a game master passes:

| The first that holds | The leader reads |
| --- | --- |
| no party | `YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER` |
| no command channel | `YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL` |
| does not lead it | `ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER` |
| fewer than 10 or more than 27 | `YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT` |

Of every member: level 82 (`fromLevel`), within 1,000 of the leader (`near`), and neither of the two templates locked (`noneLocked(139, 144)`): whom one of them has locked waits for the reset before the other, too.

Each who enters goes to one of the six places of `ENTER_LOC`, drawn for each. Who comes back goes to (114694, -113700, -11200) in the stage `HERSELF`, before it to one of the six.

> 🤖 Machine decision, 2027-01-02: who comes back stands exactly at the place, instead of up to the spread of the settings beside it: `enterTogether` does so for every converted dungeon. Not validated by a human.

**Sirra** (32762) answers a click by the run: before the battle `32762-easy.html` or `-hard.html` with the link `openDoor`, from the stage `THRONE` on `-easyfight.html` or `-hardfight.html` with the link `portInside`, which leads to the same
place in the hall, as today up to the spread of the settings beside it (`teleportNear`, with a place that names the reflection). Anywhere else `32762.html`. The first click at an NPC belongs to one script, and only this one knows the stage: `Sirra.java` goes, its five pages move here by `git mv`.

> 🤖 Machine decision, 2027-01-02: Sirra belongs to the battle, instead of a script of her own that asks for the stage of another: her page outside is a single line. Not validated by a human.

### The course

The places are the constants of the old class. Each line is shown to everybody inside for 6 seconds, a clock is `TimerShown.down`, a film goes through `Scene.movie`. Freya in each of her shapes, Glakias, Jinia
and Kegor appear animated, the monsters of the hall do not. "Slain" and "his kill" are the hook `kill`, which is told 2.5 s after the death.

| When | What happens |
| --- | --- |
| `openDoor`, once in a run | the door 23140101 opens. Everybody inside sees the hall whole (`FreyaHallShown(false)`, the seven emitters off). Easy: who is alive and at step 5 of quest 10286 goes on to step 6 |
| 60 s later | the door closes, stage `THRONE`, film `SC_BOSS_FREYA_OPENING` |
| 53.5 s later | Freya (29177) appears on her throne, animated; no blow kills her (`death.survive`). `BEGIN_STAGE_1`. **The first act:** its monsters after 2 s, the blizzard after 50 s |
| a blow that finds her below 2 % | she vanishes, the act is over, film `SC_BOSS_FREYA_PHASECH_A` |
| 23.1 s later | Freya (29178) stands at her spell: nothing hurts her, she does nothing (`ai.pause`) and does not wander. Clock of 60 s, `TIME_REMAINING_UNTIL_NEXT_BATTLE`. Stage `KNIGHTS` |
| 60 s later | **the second act:** its monsters, `BEGIN_STAGE_2`. Hard: clock of 360 s, `BATTLE_END_LIMIT_TIME` |
| the 10th slain knight | stage `GLAKIAS`, film `SC_ICE_HEAVYKNIGHT_SPAWN`. The knights fight on, and nothing hurts those inside (`death.protect`) |
| 7 s later | the protection ends. Glakias appears, animated. Eight more statues, those above, join; their knights come 5 s later. Hard: 3 s later the clock again with what is left |
| his kill | the act is over. Clock of 60 s, `TIME_REMAINING_UNTIL_NEXT_BATTLE` |
| 60 s later | the Freya at her spell vanishes, film `SC_BOSS_FREYA_PHASECH_B` |
| 21.5 s later | everybody sees the hall destroyed (`FreyaHallShown(true)`, the emitters on). Freya herself appears on her throne. Stage `HERSELF`, `BEGIN_STAGE_3`. **The third act:** its monsters, the blizzard after 50 s. Hard: her buffs |
| a blow that finds her below 20 %, once | nothing hurts her and she does nothing. Nothing hurts those inside (`death.protect`). Film `SC_BOSS_KEGOR_INTRUSION` |
| 27 s later | she fights on, the protection ends. `BEGIN_STAGE_4`. Jinia (18850) and Kegor (18851) appear |
| her death | below |

- **The clock** of the hard mode begins with the second act. When it runs out and Glakias has not died, the act is over: film `SC_BOSS_FREYA_DEFEAT`, and 22 seconds later the run closes. Who still stands in the hall stays until then.
  Has he died and is his kill still to be told, 2.5 s after his death, the clock changes nothing and his kill ends the act.
- **The protection** is a timer of each player, so it also ends for who has left the run meanwhile. One who is invulnerable for another reason stays so.
- **Who watches a film** is protected in these two, which come in the middle of an act.

**The blizzard.** She casts unless nothing can hurt her at that moment, or she is on her way and the cast does not begin; the next one is planned either way. A line is shown and a strong one counted only with a cast. The ordinary one shows `STRONG_MAGIC_POWER_CAN_BE_FELT_FROM_SOMEWHERE`. Hard: when her health is below 80, 60, 40 or 20 %, for the first,
second, third and fourth strong one of the run, the strong one takes its place, with `MAGIC_POWER_SO_STRONG_THAT_IT_COULD_MAKE_YOU_LOSE_YOUR_MIND_CAN_BE_FELT_FROM_SOMEWHERE`, and 7 s later everybody inside has no MP (a timer of the run). With each, also one that
she does not cast, every living monster of the hall that is not in combat attacks somebody.

**She leaves her throne** once in each of her two acts, unless she is in combat already: she runs to the middle (114730, -114805, -11200). In the first act with the first blow at her or the first slain knight, and
`FREYA_HAS_STARTED_TO_MOVE` is shown; in the third with the first blow or after 10 s, without a line.

**Her death,** whoever struck last: the run is locked at once (`Reentries.lockRunOf`). 2.5 seconds later the act is over, film `SC_BOSS_FREYA_ENDING_A`, and her body stays (`death.keepTheBody`). Then:

| After | What happens |
| --- | --- |
| 16 s | Jinia vanishes. Is Kegor still there, the body goes to (114767, -114795, -11200) and he to (114659, -114796, -11205) |
| a click at Kegor, as soon as the act is over | `18851.html`; its second link opens `18851-01.html`. Before that he says nothing, and Jinia never does |
| `killFreya` at Kegor | who asked goes from step 6 to step 7 of the quest. Kegor and the body vanish, film `SC_BOSS_FREYA_ENDING_B`; the run closes 58.5 s later |
| 5 minutes, unless `killFreya` came | the run closes |

**The run closes** (`CastleRuns.close`): the body goes, everybody sees the hall whole again (`FreyaHallShown(false)` alone, the emitters stay as they are), the run is locked, ends after the time of the settings (`GameSettings.REFLECTION.closesAfter`) and as soon as it is empty. After the defeat it is the
same without the first two.

A Freya who falls outside of the third act, as a game master can bring her, locks the run and does nothing else.

> 🤖 Machine decision, 2027-01-02: a Freya without her act ends nothing, instead of the film and the close of the run: only a game master can bring her, and the run has its own. Not validated by a human.

**A crash or a restart** ends the run, as that of every reflection: nothing of it is stored but the locks. `grand_boss_states` holds no row of
Freya.

### The hall

"Somebody" is one of the players inside who are alive and not hidden, drawn for each monster; it runs at them (`ai.attack`). With nobody to draw it asks again every 10 seconds.

| Who | How many | What |
| --- | --- | --- |
| knights of the statues | 8 in the first act and the first half of the second, 16 from Glakias on | each appears where its statue stands, in ice (`changeLook` 1, paused, immobile), and its place from then on is one within 1,000 of the middle along each axis |
| knights of the middle | 3 at the begin of each act | in ice, not immobile, for 2 to 5 s |
| glaciers (18853) | 1, 2 and 4 at the begin of the three acts | at a place within 1,000 of the middle along each axis, in ice; after 1.4 s look 2 |

- **They come in turns:** the knights of the statues first, then those of the middle, then the glaciers: 12, 13 and 23 of them, and 8 with Glakias. Who has still to come does not when the act is over.
- **A knight wakes** by its time or by a blow: look 2, it may move and attacks somebody.
- **A slain knight** of a statue: another comes out of the same statue, after the time of the mode.
- **A glacier** casts Cold Mana's Fragment (6301) once and bursts with it: 20 s after it has turned to look 2, or with the first blow that finds it below half, whoever is near. A Breath
  appears at its place, in 75 of 100, and attacks the nearest player in the hall; the glacier bursts (look 3) and dies, and nobody gets the credit.
- **A glacier has burst or is slain by a player:** another comes 30 to 60 s later. While one is on its way no second one is planned.
- **A Breath** (18854) casts its Ice Storm (6299) at 20 s, when ready and not casting, and Self-Destruction (6300) at 60 s, which kills it by its data. With the first blow that finds it below 5 % it casts no Ice Storm any more, and
  Self-Destruction a second later.
- **An act is over:** every living knight, glacier and Breath dies, with no credit to anybody (`death.killEach`).

> 🤖 Machine decision, 2027-01-02: the monsters of an act come one by one, instead of all in one pass: up to 23 of them appear before the whole raid. Not validated by a human.

The statues are places and no longer NPCs: the invisible 18919 stood there only to carry timers.

> 🤖 Machine decision, 2027-01-02: no invisible NPCs, neither for the statues nor to hold the variables of the run: the run has a state and timers of its own, and nobody could see or click them. Not validated by a human.

### What Freya answers

`FreyaSkills`, for 29177 and for herself, with each blow. On a strider and not hindered yet, while she casts nothing and it is ready: 4258 at the player. Then, each row asked only when the roll of the one before did not hit, and each with a roll out of 10,000 of its own:

| On the throne | Herself | The skill | At whom |
| --- | --- | --- | --- |
| 3,333 | 3,333 | Ice Ball (6278) | one in two the player who struck, else whom she hates most; within 800, and the latter alive |
| 800 | 1,333 | Summon Spirits (6277) | the same |
| 1,500 | 1,500 | Attack Nearby Range (6279) | around her |
| - | 1,333 | Reflect Magic (6282) | herself, unless it is on her |

Each only when ready and when she casts nothing; a roll that hits without that is spent. The code for "the player or whom she hates" stands once. A blow of a servitor counts as one of its owner. The blow that kills her is answered by nothing.

### Glakias

On him lies whether he has begun and whether he is done. In the first 5 seconds he answers nothing but a blow that finds him below 2 %. With the first blow after that, his timers begin:

| When | What |
| --- | --- |
| after 5 to 30 s | Leader's Roar (6294) on himself; not ready or casting: again 30 s later, until it has been cast |
| every 25 s | he forgets whom he hates (`ai.forgetHate`), and hates each player within 1,000 anew, by 10,000 to 20,000 |
| after 5 s, then every 10 s | one in two Rush (6296) at whom he hates most, alive and nearer than 1,000, unless he casts |
| after 60 s, once | `THE_SPACE_FEELS_LIKE_ITS_GRADUALLY_STARTING_TO_SHAKE`, and one of four shouts (`sayInShoutChat`). With `ARCHER_HEED_MY_CALL` three Breaths come beside him and attack whom he hates most, if there is one. Not when he is done or the act is over |

**Each blow,** as in the table of Freya: 2,500 Power Strike (6293), one in four at the player; 1,500 Point Target (6295), one in two; 1,500 Cylinder Throw (6297), one in two. Else at whom he hates most, alive and nearer than 1,000; the player is
taken at any distance.

**Below 2 %** he is done: with each blow he casts 4618 at the player, and none of the three any more.

### Jinia and Kegor

Nothing hurts them, they run and never return to their places (`ai.neverReturn`). Each 5 s after they have come, and from then on: farther than 100 on the ground from Freya they follow her and look again 5 s later; near her they cast their `Skill01_ID` (6641, 6643) at her when ready, the next
time 20 s later, else 5 s. 1 s after they have come and then every 25 s Jinia casts 6288 and Kegor 6289. All of it ends with the act.

## 5. What players notice

- **Cubes and monsters** come one after the other, within a fraction of a second.
- **The entry to Freya:** the raid follows its leader one by one. A refusal is read by the whole command channel, not by the party of the leader only. A member who is in another dungeon that is still on stops the entry, as in every converted
  dungeon.
- **Who comes back** to the battle stands exactly at the place, not near it.
- **The end of an act** is the end of all that belongs to it.
- **Glakias** who dies before the clock of the hard mode runs out is a won act, however late his kill is told.

One repair, which hardly anybody can see: when one blow takes Freya from above 20 % to her death, the film of Jinia and Kegor does not begin after it, and the end comes without them. Before, that film ran into the one of her end, a step of the end
failed in the log, and both came to fight a body. One blow for a fifth of her health, more than 500,000, is in effect one of a game master.

> 🤖 Machine decision, 2027-01-02: this failure is repaired with the rewrite, instead of in a commit of its own: the new class would have to fail on purpose to keep it. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the hall is shown whole when the door opens, instead of at the entry: the raid arrives in turns, and by then everybody is inside; before the door is open nobody sees the hall. Not validated by a human.

## 6. Odd, and kept

These look like slips of the old classes. A conversion does not mend them; whoever writes it takes them over as they stand above:

- He sets out for the place he has appeared at when the last player leaves the lair, since he belongs to it: the far place, or after a restart where the last save saw him.
- The four strong blizzards are counted over the whole run: those of the throne are missing later.
- Leader's Roar comes once, though it lasts five minutes.
- Of several glaciers that burst or are slain within a minute one comes back.
- Only who speaks to Kegor gets step 7 of the quest.

## 7. How the old behaviour is kept

The recorder of the runbook plays quests only. The outcomes are read from the old classes **before** they are replaced, each registration followed to its event: a cast of an NPC is told only when it has reached a player or a servitor, a kill only
when a player or a servitor struck last. The test of each class pins them with `ScriptPlay`, Valakas with `StagedBosses`, Freya with `DungeonStage`. Where the tables above and the old class disagree the class is right, but for §5, and the task says
so.

| Test | Pins |
| --- | --- |
| `DeathTest` | a player killed by their own hand; the body that stays |
| `ValakasTest` | the number of players at each border of Klein's pages; the entry in each status, with and without the right, at 199 and 200; the right used once; the first entry starts the half hour and the second does not; each status at the start of the server, a date behind and ahead, a second half hour after a restart; the film by its times, and the status at its end and not before; a hero and none, the setting off; each row of a blow, the one that kills from inside and from outside; 15 minutes and a second more; each row of the regeneration at its border; whom he stays with and when he draws anew, a servitor, a pet, a hidden player; 19 and 20 around him; 50 and 51 %, 74 and 75 %; the range of 600; nobody in view, with the way free and barred; where he appears after a death and after a restart; outside of his ground; the return within the spread, also of one whom no raid has fought; cubes, 15 minutes, everybody out; the next raid begins fresh. It takes over the two cases of `ValakasTeleportersTest` |
| `IceHallTest` | how many of which kind in each act and mode, in their order; the act that ends while some have still to come; waking by time and by a blow; the return to the same statue; the glacier by time, by a blow at half, twice; the burst with everybody far away, the nearest player; 74 and 75 of its chance; the one after a burst; a slain one that does not burst; four glaciers that go within a minute; the life of a Breath, at 5 % and above; nobody to attack, then somebody |
| `FreyaSkillsTest` | each row at its border, in both shapes; 800 and beyond; a dead enemy; while she casts; the strider; a blow of a servitor |
| `GlakiasTest` | the first 5 seconds; each timer; the roar that is not ready; the hate that is new while the damage stays; each shout, with and without an enemy; each row of a blow; below 2 %, before and after his timers have begun |
| `IceQueensCastleBattleTest` | each refusal and each rule of the entry, a game master; who has won easy does not enter hard, and the other way round; the way back in each stage; each page of Sirra (from `SirraTest`); the whole course by its times in both modes; a second click at the door; each end of an act, once; a second blow after it; the 9th and the 10th knight; the clock that runs out; strong blizzards over both acts, the loss of MP when the act has ended meanwhile; the protection, also of who has left; the death by a player, by Jinia, by one blow from above 20 %; Kegor asked before and after the 16 s, and by nobody; the steps of the quest for a dead member, another step, the hard mode; the hall shown to each once; two runs side by side |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`: the last number that hits and the first that misses.
- **Shared tests:** `FightsToTheEndTest` holds one case, that of Freya, and goes. `InstanceTermsTest` reads the sources: the numbers of the two templates stand as `TEMPLATE_ID_EASY` and `TEMPLATE_ID_HARD` in `CastleRuns`, which also locks.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **Scenes on the started server:** `RaidsOnValakas`, with what `DeathOfValakas` asked, and `FightWithFreya` ask the new scripts by talks, clicks and links, with the same outcomes. They find `comeBack` and `restore` of a boss by these names, so `Valakas` has both,
  without parameters. New ones measure the passes of the loop: with 200 players in the lair the film, the cubes and the way out; with a raid of 27 the entry, the begin and the end of each act, the films and the close. None may take 50 ms. The leak detector of the
  tests, which notes a stack trace for every write into a frame, rests while they measure: with it the views of 200 players filled in passes of 160 ms, without it in 14.
- **The frozen lists** of `archunit-store` are not touched by the groups 1 to 4: fewer violations than listed are allowed. Group 5 has cleaned the lists.

> 🤖 Machine decision, 2027-01-02: no delta specs: no living spec describes these two fights, and what a player notices stands in §5. Not validated by a human.

## 8. Cost on the world loop

| Script | At most at once | Besides |
| --- | --- | --- |
| `Valakas` | 1; the 15 cubes in turns | while he fights one look every 2 seconds over whom he sees, one a minute for his regeneration. Nothing while nobody is there |
| `IceQueensCastleBattle` | 2, Jinia and Kegor; 12, 13, 8 and 23 monsters in turns | one timer for each monster that sleeps, returns or bursts; four for Glakias, two for each helper, one for the blizzard. A blow costs at most four rolls. A monster that looks for somebody goes over 27 players, with a blizzard up to 23 of them in one pass |

- **The raid** of 27 enters in turns, and a film for more than nine begins in turns (`Scene.movie`).
- **The death of a whole hall** goes in portions.
- **Two hundred in the lair of Valakas:** §3.
- **Measured** with 27 in the hall on 2027-01-02: 16 ms at the entry in a cold run, 8 ms at the begin of the first act, 10 ms when Glakias comes; 6 ms at most in the better of two runs.
- **Nothing grows with the players online.**

## 9. What goes

- `ValakasTeleporters`, `Sirra`, their tests, and the page `31385-01.htm`.
- One failure, as a repair: the film of Jinia and Kegor after the death of Freya (§5).
- The names of the timers, the numbers by mode, the fields of `Valakas`.
- `InstanceScript`: this was the last script that extended it. With it `ReflectionScope.status`, the status and the parameters of `InstanceWorld` (`getStatus`, `isStatus`, `setStatus`, `incStatus`, `setParameter`, `getParameters`),
  `InstanceParameters`, and the cases that test them.
- `addDeathId` and the four `playMovie` of `Quest`. One scene calls `playMovie` to show a film; it asks `Movies.play`.
- In the scenes the branches for a boss whose script is old: none is left.

## Open questions

None.
