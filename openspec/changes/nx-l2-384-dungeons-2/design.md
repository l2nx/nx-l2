# Design

## 1. What the dungeons are

| Script | Templates | In plain words | A run remembers |
| --- | --- | --- | --- |
| `CastleDungeon` | 13 to 21 | the clan that holds a castle sends a party into its prison against three raid bosses, one after the other | how many bosses are dead |
| `CavernOfThePirateCaptain` | 114, 133, 135 | a raid looks for the hidden Zaken: four blue candles stand around his room, a red one calls his guards | when it began, his room, the blue candles that burn |
| `NornilsGarden` | 11 | the last test of a young party with a Kamael: guards with keys, gates, three passwords | the first guard, which ambushes have sprung |
| `NornilsGardenQuest` | 12 | a visit to Mother Nornil for quest 236 | where the player came from |
| `PailakaSongOfIceAndFire` | 43 | the temple of quest 128: bottles, braziers and flowers that give potions | nothing |
| `PailakaInjuredDragon` | 45 | the way of quest 144: walls of Silenos with mages behind them, then Latana and the films with her | nothing, Latana remembers the fight |
| `SSQElcadiasTent` | 158 | a talk with Elcadia in her tent | nothing |
| `SSQHideoutOfTheDawn` | 113 | a talk with the priests in their hideout | nothing |
| `SSQLibraryOfSages` | 156 | the search for a book, with Elcadia at the side of the player | Elcadia |
| `SSQDisciplesNecropolisPast` | 112 | quest 196: five rooms of Lilim, then four sealing devices while Anakim and Lilith fight | kills, the battle |
| `SSQMonasteryOfSilence` | 151 | quests 10294 to 10296: rooms with books, two tombs and Etis van Etina, with Elcadia | Elcadia, two counts, the film before Etis |

**The model** is that of the converted dungeons: a script with a `ReflectionScope` for each template, and a small state class for a run. State
holds handles, never an NPC. Each script keeps its name, its folder, the header of its file and its authors; `main` goes. No loader names any of
them. A link belongs to the NPC whose page has it; the pages offer it nowhere else.

> 🤖 Machine decision, 2026-12-25: one script for each dungeon under its present name, instead of moving the small ones into their quests: several
> quests share a dungeon, and the links in the pages name the script. Not validated by a human.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `ReflectionScope.enterTogether(.., Function<R, Location> place, ..)` | asks for the place once for each who enters, not once for the group | Zaken (three entrances on three floors), the castles |
| `ReflectionScope.hideDoor(WorldObject inside, int doorId)` | the door looks like the wall until a skill finds it | `NornilsGarden` |
| `Scenes.hide(Npc npc)`, `Scenes.show(Npc npc)` | nobody sees the NPC, or everybody again; calls `setInvisible` | Zaken, Bloom |
| `Scenes.takeFightingPose(Npc npc)` | the NPC stands ready to fight for 15 seconds, as after a blow of its own | Latana |
| `Speech.whisper(Npc npc, Player player, NpcStringId line, String... parameters)` | the present method with parameters, as `say` and `shout` have them | the Necropolis |
| `FortContracts.answerOf(int fortress)` | what the owner of this fortress has said to its castle | `CastleDungeon` |

- **The place.** The signature of `ReflectionScope` is there already, with the place asked once for the whole group. `ReflectionEntry.enterTogether`
  takes `Function<InstanceWorld, Supplier<Location>>` from now on: the state of the run is found once, the supplier is asked for the leader and
  for each member. Finding the state at each arrival would begin a new life for a run that has closed meanwhile. The overload with one
  `Location` stays.
- **The door** gets the mesh 2 and its viewers are told. Its data say already that it cannot be targeted. The script asks for it: other doors with
  the mark `stealth` are seen from the beginning.
- **The pose.** `AttackStanceTaskManager.addAttackStanceTask` and `AttackStanceChanged.begun`, as the old script did. The event alone would not do:
  the server calls the pose off 15 seconds after the last blow.
- `answerTo(Npc)` of `FortContracts` stays as it is.

Everything else exists: `Spawns`, `NpcAi`, `Movements`, `Speech`, `Drops`, `Items`, `Casting`, `Death`, `Neighbours`, `Timers`, `ScriptState`,
`Parties`, `Quests`, `CameraMoved`, `SkillAnimationPlayed`. Whether a monster stands near a player (§9) is `World.forFirstVisibleObjectInRange`, which
scripts may call; `Neighbours` starts from an NPC.

> 🤖 Machine decision, 2026-12-25: `enterTogether` asks for the place each time, instead of a second method for a list of entrances: one line of the
> entry changes, and the scripts that give one place notice nothing. The last tomb of Frintezza, which gives the place by the stage of the fight, gives
> the entrance to every member of a new raid. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: hiding and the pose are methods of `Scenes`, instead of `NpcAi`: they change what players see, not what the NPC
> does. Not validated by a human.

## 3. The first click

`SSQElcadiasTent`, `SSQHideoutOfTheDawn`, `SSQLibraryOfSages` and `SSQMonasteryOfSilence` ask for the first click on their NPCs and never answer
it: the player sees nothing, and the links that lead on stand on those pages (l2nx/nx-l2#921). The new scripts open the page `<npc id>.html` of
their folder:

| Script | NPCs |
| --- | --- |
| `SSQElcadiasTent` | 32862, 32784 |
| `SSQHideoutOfTheDawn` | 32617 |
| `SSQLibraryOfSages` | 32861, 32785, 32809 to 32813 |
| `SSQMonasteryOfSilence` | the devices 32817 to 32820, each with the link to its room |

The scripts register no other first click. In the monastery everybody else is answered already: Elcadia (32787) by quest 10294, which opens
`32787.html`, the others with their page in `data/html/default`, or with `npcdefault.htm` when they have none.

> 🤖 Machine decision, 2026-12-25: the first click is answered in the conversion itself, instead of kept silent and repaired later: the quests cannot
> be played without it. Not validated by a human.

## 4. CastleDungeon

One map `TEMPLATE_IDS` from the warden to its template (36403 to 36411, 13 to 21), as a literal: `InstanceTermsTest` finds the script of a template
by it. One map from the castle to the fortresses that have to answer: 1: 101, 102; 2: 103; 3: 104; 4: 105; 5: 106, 107; 6: 108; 7: 109; 8: 110;
9: 111. The rest of the old map is read by nobody and goes.

**The first click** on a warden opens `36403.html`. **The talk:**

1. Who has a run in this template goes back into it.
2. Else `mayBegin`, in this order:

| Question | Answer |
| --- | --- |
| no party | `36403-01.html` |
| not its leader | `ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER` |
| a siege of the castle goes on | `36403-04.html` |
| the leader is the lord (`isMyLord`) or of the clan that holds the castle, and one of the fortresses has not answered (`Answer.NONE`) | `36403-05.html` |
| a member is not of the clan that holds the castle | `36403-02.html` |
| a member is locked (`Reentries.lockedNow`) | `36403-03.html` |

3. The rule `EntryRule.near(1000)`.

Each member arrives at one of the three entrances by chance. The template locks for four hours with the entry (`ON_ENTER`), which the common entry
does. It names no exit: who is put out comes to a town, so the script calls no `setExit`.

**The bosses** appear at (11793, -49190, -3008), heading 0, one by chance of each row:

| | |
| --- | --- |
| first | 25546, 25549, 25552 |
| second | 25553, 25554, 25557, 25560 |
| third | 25563, 25566, 25569 |

The kill (`kill`, not `died`: today nothing follows when no player has killed it) of the first and second brings the next. That of the third ends the
run: `endIn(GameSettings.REFLECTION.get().closesAfter())` and `closeOnceEmpty`.

`InstanceTermsTest` learns that `enterTogether` locks a template with `ON_ENTER`, and forgets the name `CASTLE_DUNGEON`.

Rejected: `WardenDungeons` of the quests 511, 726 and 727. It puts people out at the place of the leader and knows one entrance.

## 5. CavernOfThePirateCaptain

| Link of 32713 | Template | Level from | Players | Zaken | His guards: Doll Blader, Veil Master, Pirate Zombie, its Captain |
| --- | --- | --- | --- | --- | --- |
| `enter60` | 133 | 55 | 9 to 27 | 29176 | 29023, 29024, 29027, 29026 |
| `enter60night` | 114 | 55 | 72 to 450 | 29022 | the same |
| `enter83` | 135 | 78 | 9 to 27 | 29181 | 29182, 29183, 29185, 29184 |

The three templates are constants named `TEMPLATE_ID_..`, for `InstanceTermsTest`.

**Entry.** The group is the command channel, else the party (`Parties.raidOf`).

- `mayBegin`: a game master may; no party (`YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER`); does not lead the raid
  (`ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER`); too many or too few (`YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT` for both).
- Rules: `fromLevel`, `near(1000)`. The lock is asked by the entry.
- Everybody, also who comes back, arrives by chance at (52684, 219989, -3496), (52669, 219120, -3224) or (52672, 219439, -3312).

**The house.** Three equal floors at the heights -3498, -3226 and -2954. A floor has twelve candles and five rooms:

| Candle | Place | Candle | Place | Candle | Place |
| --- | --- | --- | --- | --- | --- |
| 1 | 53313, 220133 | 5 | 54240, 217155 | 9 | 56195, 219095 |
| 2 | 53313, 218079 | 6 | 55257, 220028 | 10 | 56280, 217155 |
| 3 | 54240, 221045 | 7 | 55257, 218172 | 11 | 57215, 220133 |
| 4 | 54325, 219095 | 8 | 56280, 221045 | 12 | 57215, 218079 |

| Room | Middle | Candles around it | Candles that call guards into it |
| --- | --- | --- | --- |
| 1 | 54240, 220133 | 1, 3, 4, 6 | 1, 3 |
| 2 | 54240, 218073 | 2, 4, 5, 7 | 2, 5 |
| 3 | 55265, 219095 | 4, 6, 7, 9 | 4, 6, 7, 9 |
| 4 | 56289, 220133 | 6, 8, 9, 11 | 8, 11 |
| 5 | 56289, 218073 | 7, 9, 10, 12 | 10, 12 |

These tables say the same as the 36 places and the 15 rows of the old class: compared number by number.

**A new run:** one of the 15 rooms by chance, 36 candles (32705), the four around the room are blue. Zaken appears in the middle of the room, hidden
(`scenes.hide`) and paused (`ai.pause`). What a candle is (floor, room, blue, lit) lies on the candle: `ScriptState<Candle>`.

**A click on a candle** opens no page. The first one lights it:

| After | Blue | Red |
| --- | --- | --- |
| 0.5 s | it burns: `scenes.arm(candle, 15280)` | the same |
| 3.5 s | `scenes.arm(candle, 15302)` | `scenes.arm(candle, 15281)`, `THE_CANDLES_CAN_LEAD_YOU_TO_ZAKEN_DESTROY_HIM` for 6 s on the screens of all inside, and the four guards |

- Both timers belong to the candle and to who has lit it.
- Guards of a candle come into its room, each at the middle plus 0 to 349 in x and in y, and attack who has lit it.
- **The fourth blue candle:** 5.5 s after the click Zaken shows himself (`scenes.show`, `ai.resume`) with Doll Blader, Pirate Zombie and Captain, who
  attack the player nearest to that candle. In the template 135 everybody reads `WHO_DARES_AWAKEN_THE_MIGHTY_ZAKEN` for 6 s. This timer belongs to
  the candle alone. With nobody inside the three stand in the middle and attack nobody.
- One registration for the candles of the three templates, which finds the cavern of the candle: a second first talk of one NPC is a conflict.

**The end.** The death of a Zaken takes the run of the day (`died(Reentries::lockRunOf)`). The kill closes it: `endIn(closesAfter)`, `closeOnceEmpty`. In
the template 135 each player inside within 1,500 of him draws a prize, by the time since the run began:

| Until | Chance | Prize |
| --- | --- | --- |
| 5 minutes | 50 % | 15763, Sealed Vorpal Ring |
| 10 minutes | 30 % | 15764, Sealed Vorpal Earring |
| 15 minutes | 25 % | 15763 |

> 🤖 Machine decision, 2026-12-25: the candles stay in the script, instead of moving into the three templates: the rooms are defined by them, and 36
> lines three times over would say less than one table. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: the hidden Zaken is paused by `NpcAi.pause`, instead of paralysed: he does as little, and it needs no new method. Not
> validated by a human.

## 6. NornilsGarden

**The template** (11) says from now on what the script said: `activityTime` 70, `emptyDestroyTime` 300 (seconds). `removeBuffs` goes out of it: the old
script had an entry of its own, which took no effects away, and the common one would take the four blessings below. Four groups are new, with the places
of the old arrays:

| Group | From | Appears |
| --- | --- | --- |
| `firstGuard` | 18362 at (-109702, 74696, -12528), heading 49568 | with a new run |
| `ambushOfTheFirstGuard` | `GROUP_1`, 4 | with the first blow at that guard |
| `ambushOfSpiculasGuard` | `GROUP_2`, 8 | with the kill of 18355 |
| `ambushAtTheMidwayGate` | `GROUP_3`, 7 | when somebody enters the zone 20111 |
| `ambushAtTheLastGate` | `GROUP_4`, 9 | when somebody enters the zone 20112 |

Each ambush springs once in a run. The places of the last three stand in the group `general` too; both groups stay as they are.

**Entry** at the guard 32330. The first click opens `32330.html`, a link `32330-01.html`; the link is `enter_instance`.

- Who has a run: the level is asked again (17 to 21, the message goes to the player), then back into it.
- Else `mayBegin` with this list, member by member; the first refusal is told to the leader alone, with its page:

| Question | Message | Page |
| --- | --- | --- |
| no party | `YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER` | `32330-05.html` |
| not its leader | `ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER` | `32330-08.html` |
| `EntryRule.upToLevel(21)` | of the rule | `32330-06.html` |
| `EntryRule.fromLevel(17)` | of the rule | `32330-07.html` |
| has a first class already | `C1_S_LEVEL_DOES_NOT_CORRESPOND_TO_THE_REQUIREMENTS_FOR_ENTRY` | `32330-06.html` |
| `EntryRule.near(500)` | of the rule | `32330-08.html` |
| a Kamael who is not on quest 179 | `C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED` | `32330-08.html` |
| nobody is a Kamael | none | `32330-08.html` |

- A new run: `setExit` to where the leader stood, `hideDoor(16200010)`, the first guard. All arrive at (-111184, 74540, -12430).
- Whoever goes in, for the first time or again, gets the skills 4322, 4327, 4329 and 4324 of level 1, and so does the summon (`casting.strikeEach`).

**Inside:**

- Zones (`on.zone`), for a player who is alive, in the game, not in the middle of a teleport, and inside: 20110 opens the door 16200001, 20111 the door
  16200004, 20112 the door 16200013.
- A jar of herbs (18478) that is struck drops and breaks: one draw for life (below 10: one 8602; below 40: two 8601; below 70: three 8600; each that
  holds) and one for mana (8605, 8604, 8603 the same way), then `death.kill(jar, player)`.
- Guards with a key, dropped with their kill (18352 to 18361 and 25528); three of them hold a bridge, which opens:

| Guard | Key | Bridge | Guard | Key | Bridge |
| --- | --- | --- | --- | --- | --- |
| 18352 | 9703 | - | 18358 | 9713 | - |
| 18353 | 9704 | - | 18359 | 9709 | 16200023 |
| 18354 | 9705 | - | 18360 | 9710 | - |
| 18355 | 9706 | - | 18361 | 9711 | - |
| 18356 | 9707 | 16200024 | 25528 | 9712 | - |
| 18357 | 9708 | 16200025 | | | |

- **The passwords.** 32260 holds the door 16200014, 32261 the door 16200015, 32262 the door 16200016. The talk opens `-01.html` for who is on quest
  179, nothing here for anybody else. What each link does stays as it is: it is read in the old class. How far a player is belongs to the
  player: `ScriptState<Password>`.
- **The way out:** the link `exit` of 32258, on pages of the quests 179 and 182, takes who is in an instance to (-74058, 52040, -3680) in the open world.
  They stay members of the run.

> 🤖 Machine decision, 2026-12-25: how far a player is with a password lives with the player and not in the stored state of a quest of this name: a
> password begins anew with its first page anyway, and nobody else reads that state. Rows of it that exist already are left alone. Not validated
> by a human.

> 🤖 Machine decision, 2026-12-25: the word `check`, which the old API writes into the chat after a right password, is not taken over: it is the name
> of the link, not a line of the game. Not validated by a human.

## 7. NornilsGardenQuest

- **Mao** (32190), link `enter`: who is at a step of quest 236 that leads there (`Q00236_SeedsOfChaos.isExpectedInTheGarden`) goes to
  (-119538, 87177, -12592) with `enter`. The run remembers where the player stood, anew at each entry. Then `enterTheGarden` and the page
  `32190-02.html` follow, as in the old class. Anybody else reads `32190-03.html`.
- **Rodenpicula** (32237) and **Mother Nornil** (32239), first click, wherever they stand: the page `-02.html` for who has completed quest 236, else `-01.html`.
- **The way out**, link `exit` of 32239, only inside and only for who has completed it: `endIn` 5 seconds, `closeOnceEmpty`, `leave` to where the player came
  from, `32239-03.html`.

The two static methods of the quest stay: the quest knows its steps.

## 8. PailakaSongOfIceAndFire

- **Adler** (32497), link `enter` on the pages of quest 128: into the temple at (-52875, 188232, -4696).
- **Bottle** (32492) and **brazier** (32493): the first blow that does damage draws one of six, and 3 seconds later the thing is gone.

| Draw | Bottle | Brazier |
| --- | --- | --- |
| 0 | 1 to 6 of 13041 | nothing |
| 1 | nothing | 1 to 6 of 13040 |
| 2, 3 | 1 to 10 of 13032 | the same |
| 4, 5 | 1 to 10 of 13033 | the same |

- **Bloom** (18616) hides as it appears. After 1 second it begins to change: every 2, 3 or 4 minutes (drawn anew each time) it shows itself or hides
  again, and 5 seconds later the next wait begins. Its kill drops 1 to 7 of 13032 or 13033, as likely as each other.
- **Gargos** (18607) shouts `OHH_OH_OH` one second after it sees its first player.
- **Who leaves the zone 20108** alive, in the game, not by a teleport, and inside the temple, is back at the entrance a second later
  (`movements.teleport`, which stays in the reflection; `teleportNear` does not).

## 9. PailakaInjuredDragon

The link `enter` of the old script stands on no page: quest 144 lets the player in itself. It goes, and with it a flag of the first camera nobody reads.

**The walls of Silenos.** One row for each kind that stands in front, with the mage that comes for it:

| Wall | In front, and the mage behind | Scroll |
| --- | --- | --- |
| 1 | 18635 and 18636: 18644; 18642: 18641 | 13056, for who has the spear 13052 |
| 2 | 18653: 18640; 18654 and 18646: 18648 | 13056, for who has the spear 13052 |
| 3 | 18649 and 18650: 18645; 18659: 18658 | 13057, for who has the spear 13053 |
| 4 | 18655: 18656; 18657: 18652 | 13057, for who has the spear 13053 |

With the kill of one in front, in this order:

1. The scroll with 25 %, when the killer has the spear and not the scroll yet (`items.giveQuestItem`, one).
2. The mage appears 150 behind the place of the fallen, by the heading of its spawn, with the animation of a summoning, and attacks the killer with a hate
   of 1,000.
3. When none of the same wall is alive within 700 (`neighbours.of`), the living mages of that wall within 700 break off and vanish.

**Who walks past a wall.** In the zones 200001 to 200008 a player (alive, in the game, not in a teleport, inside) with a living, visible monster of any
kind within 700 (§2) is taken back to the place of the zone, copied from `NOEXIT_ZONES`: `movements.teleport`, which stays in the reflection.

**Animals** (18637, 18643, 18647, 18651): their kill drops 1 to 10 of 13032 or 13033, as likely as each other.

**Latana** (18660) is paused and immobile as she appears. That no lethal blow kills her becomes a mark of her data (`lethalable="false"`), as for the
other NPCs of that kind. What she remembers lies on her: `ScriptState<Fight>` with "begun", "angry", the `TimerScope` of the fight, which belongs to her
and the player, and that of her pose.

- **It begins once,** when she sees a player who has or had quest 144, or with the first blow of one. The sound is `BS08_A`.
- **At step 4 of the quest** (she is beaten already) there is no fight: a second later the supporter 32512 stands at +100, +100 of her and she is gone.
- **Sees a player when the fight has begun and its timers run no more** (`isRunning()`): the player is back from a new login, which has ended them. The
  rounds begin after 3 seconds. The id of the player would not tell: it is the same after a login.

Both ways into the fight are one table each, in seconds from the sight or the blow. The timers belong to Latana and the player.

| Sight | Blow | Latana |
| --- | --- | --- |
| 1 | 1 | the mark 18605 appears at (105465, -41817, -1768) for 60 seconds |
| 7 | - | the look of the skill 5759 at the mark; `ai.resume`; she attacks the player with a hate of 1 |
| 7 | 1 | she takes her pose, and again every 1.5 seconds until the film is over |
| - | 3 | casts 5715 on herself |
| 16.7 | 5.5 | the look of the skill 5716 at the mark; pose (only after a sight) |
| 22.73, 26.73 | - | pose |
| 27.73 | 17.53 | the first round |

A look is `SkillAnimationPlayed.of(latana, mark, skill, level, hit time)` to her viewers, with the mark as her target: a real cast finds no target in it.

**The films** are lists of pictures, `CameraMoved` in widescreen, told to the player. The numbers are distance, yaw, pitch, travel and stay in milliseconds,
turn and rise, and the two of `angled`. The camera of the first two is the NPC 18603 of the template; without it there is no film. Their timers belong to the
camera and the player.

| Film | At | Picture |
| --- | --- | --- |
| after a sight | 2.01 | 600, 200, 5, 0, 10000; -10, 8; 1, 1 |
| | 4.01 | 400, 200, 5, 4000, 10000; -10, 8; 1, 0 |
| | 8.01 | 300, 195, 4, 1500, 10000; -5, 10; 1, 0 |
| | 9.71 | 130, 2, 5, 0, 10000; 0, 0; 0, 1 |
| | 11.71 | 220, 0, 4, 800, 10000; 5, 10; 0, 0 |
| | 13.71 | 250, 185, 5, 4000, 10000; -5, 10; 1, 0 |
| | 17.71 | 200, 0, 5, 2000, 10000; 0, 25; 0, 0 |
| | 22.24 | 300, -3, 5, 3500, 6000; 0, 6; 0, 0; the film is over, the camera goes 10 s later |
| after a blow | 4.01 | 250, 0, 6, 0, 10000; 2, 0; 0, 1 |
| | 6.01 | 230, 0, 5, 2000, 10000; 0, 0; 0, 0 |
| | 8.51 | 180, 175, 2, 1500, 10000; 0, 10; 1, 0 |
| | 10.01 | 300, 180, 5, 1500, 3000; 0, 6; 1, 0; the film is over, the camera goes 3 s later |
| her death | 0.001 | 450, 200, 3, 0, 10000; -15, 20; 1, 1 |
| | 0.101 | 350, 200, 5, 5600, 10000; -15, 10; 1, 0 |
| | 5.701 | 360, 200, 5, 1000, 2000; -15, 10; 1, 0; the camera goes 10 s later |

When a film is over her pose is no longer renewed, `ai.resume`, and she takes it once more.

**A round,** every 6 seconds as long as both are there: `ai.resume`, pose, then

- nearer than 100 (on the ground): 30 % she casts 5715 at the player, else she attacks with a hate of 1,000;
- farther away: 50 % the mark 18661 appears at the place of the player, and she attacks whom she has as a target with a hate of 10,000,000. 2.01 seconds
  after it she casts 5716 at the player, when the mark is within 900 of her; it goes after 5.01 seconds. Else she casts 5717 at the player.

**Anger:** a blow that leaves her below 30 % of her HP, alive and not angry: she casts 5718, and may do so again 120 seconds later.

**Her kill:** the camera 18604 at (105974, -41794, -1784), heading 32768, with the third film for the first member of the run, and the supporter 32512 at
+100, +100 of her.

> 🤖 Machine decision, 2026-12-25: the times of a film are counted from its beginning and stand in one table, instead of each picture setting the timer of
> the next. A picture no longer waits for the one before it, which is a matter of milliseconds. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: `lethalable="false"` in the data of Latana, instead of a new method for a script: this is where the other NPCs of that kind
> have it. Not validated by a human.

## 10. SSQElcadiasTent, SSQHideoutOfTheDawn, SSQLibraryOfSages

**The tent.** A talk with the Gruff-looking Man (32862) lets in to (89797, -238081, -9632) whom Elcadia expects, else it opens `32862-01.html`. Expected is who

- is at step 2 to 8 of 10292, or has completed it and has not begun 10293;
- is on 10293, or has completed it and has not begun 10294;
- is expected by 10296 (`isExpectedInTheTent`, which stays).

A talk with Elcadia (32784) in the tent is the way out: `leave` to (43347, -87923, -2820). The links to both talks stand on the pages of the first
click (§3).

**The hideout.** Wood (32593), link `32593-01.html`: in, to (-23758, -8959, -5384), and the page, also after a refusal. Jaina (32617): the pages
`32617-01.html` and `32617-02a.html`, and `32617-02.html`, which also takes the player to (147072, 23743, -1984) in the open world
(`movements.teleportNear`: beside the place, as today). The player stays a member. The first click on Jaina opens `32617.html` (§3).

**The library.** A talk with Sophia outside (32596) lets in to (37063, -49813, -1128). Whoever comes in, for the first time or again, has a new Elcadia
(32785) at the side; the one of before goes. After 3 seconds and then every 10 she runs after the player and says one of the four lines of `ELCADIA_DIALOGS`,
by chance. That timer belongs to her and the player.

| Link | NPC | What happens |
| --- | --- | --- |
| `TELEPORT2` | 32861 | the player and Elcadia go to (37355, -50065, -1127) |
| `ENTER` | 32863 | both go to (37063, -49813, -1128) inside |
| `exit` | 32861 | the player goes to (37063, -49813, -1128) in the open world, and Elcadia vanishes |

The first click on 32861, 32785 and the books 32809 to 32813 opens their pages (§3).

## 11. SSQDisciplesNecropolisPast

**The template** gets the seven who fight, in the group `general` with the places of the old class: they appeared with the run anyway. They are Lilith
(32715), her steward and elite (32716, 32717), Anakim (32718), her guardian, guard and executor (32719 to 32721).

**Ways.** All ask for quest 196; who is not at such a step reads that there is nothing here.

| NPC | Steps | What happens |
| --- | --- | --- |
| Promise of Mammon, 32585 | 3, 4 | in, to (-89554, 216078, -7488) |
| Leon, 32587 | from 3 on | takes every Sacred Sword of Einhasad (15310), `leave` to (171895, -17501, -4903), `32587-01.html` |
| Gatekeeper, 32657 | from 3 on | opens the door 17240111, the movie `SSQ_SEALING_EMPEROR_1ST`, the battle begins, and the page that there is nothing here |

The first click on 32586, 32587 and 32657 opens the page `<id>.htm`.

**The Lilim.** Nine kinds. The kills are counted together: 4, 10, 18, 28 and 40 open the doors 17240102, 04, 06, 08 and 10. The first time somebody comes into
its aggression range one of them says its first line, with its kill the second.

| Kind | On sight | Dying |
| --- | --- | --- |
| 27371 | `THIS_PLACE_ONCE_BELONGED_TO_LORD_SHILEN` | - |
| 27372, 27378 | `WHO_DARES_ENTER_THIS_PLACE` | `LORD_SHILEN_SOME_DAY_YOU_WILL_ACCOMPLISH_THIS_MISSION` |
| 27373, 27376 | `THOSE_WHO_ARE_AFRAID_SHOULD_GET_AWAY_AND_THOSE_WHO_ARE_BRAVE_SHOULD_FIGHT` | `WHY_ARE_YOU_GETTING_IN_OUR_WAY` |
| 27377 | `LEAVE_NOW` | `FOR_SHILEN` |
| 27379 | `THIS_PLACE_ONCE_BELONGED_TO_LORD_SHILEN` | `WHY_ARE_YOU_GETTING_IN_OUR_WAY` |
| 27374, 27375 | - | - |

**The battle.** Once a second, from a second after the talk with the gatekeeper on, as long as the player is in the game or until Leon has let them out. A second
talk does not begin a second one.

- Who is not casting casts its skill at one of the other side, by chance: 32715: 6187, 32716: 6188, 32717: 6190, 32718: 6191, 32719: 6192, 32720: 6194,
  32721: 6195, all of level 1.
- Anakim, then Lilith: the first time in the run a line of the beginning, later with 10 % one of three. Lilith whispers something with each of hers to the player when
  the player is within 2,000. The lines are those of the old class, **also where they are those of the other side** (Anakim speaks for Shilien).

**The sealing devices** (27384) cannot be killed: `death.survive` as they appear.

- The first blow that finds one below 10 % of its HP turns it on: one Seal of Binding (13846), the message
  `THE_SEALING_DEVICE_GLITTERS_AND_MOVES_ACTIVATION_COMPLETE_NORMALLY`, and a second later, when the player has four, the movie `SSQ_SEALING_EMPEROR_2ND`; 27
  seconds after it the player stands at the entrance again.
- Each blow, 50 %: the device casts 5980 of level 3.

> 🤖 Machine decision, 2026-12-25: a table of the seven fighters and one of the nine kinds, instead of the `switch` of the old class. Not validated by a human.

## 12. SSQMonasteryOfSilence

A talk with the Odd Globe (32815) lets in to (120717, -86879, -3424). Whoever comes in has a new Elcadia (32787) at the side; the one of before goes. Every 5 seconds
she runs after the player. Every 10 seconds she says one of the three lines for quest 10294, when the player is on it, and one of the three for 10295, when
the player is at the seal (`Q10295_SevenSignsSolinasTomb.isAtTheSeal`).

**The ways.** One table; each takes the player and Elcadia:

| Link | NPC | To |
| --- | --- | --- |
| `TELE2` | 32792 | (85794, -249788, -8320), and 2 s later the movie `SSQ2_HOLY_BURIAL_GROUND_OPENING` |
| `CENTER` | 32804 to 32807 | (85794, -249788, -8320) |
| `EAST` | 32817 | (88665, -249784, -8320) |
| `WEST` | 32818 | (82531, -249405, -8320) |
| `NORTH` | 32819 | (85792, -252336, -8320) |
| `SOUTH` | 32820 | (85798, -246566, -8320) |
| `BACK` | 32803 | (120710, -86971, -3392) |
| `ENTER_Q10295` | 32792 | (45545, -249423, -6788), and 2 s later the movie `SSQ2_SOLINA_TOMB_OPENING` |
| `CASKET_ROOM` | 32792, 32837 | (56033, -252944, -6792) |
| `SOLINAS_RESTING_PLACE` | 32792, 32787, 32842 | (55955, -250394, -6792) |
| `ERIS_OFFICE` | 32793, 32844 | (120717, -86879, -3424) |
| `DIRECTORS_ROOM` | 32837 | (120717, -86879, -3424) |

`EXIT` (32792, 32787): the player goes to (115983, -87351, -3397) in the open world and stays a member, Elcadia vanishes. The first click on the four devices 32817 to
32820 opens the page with their link (§3).

**Doors.** A second after Eris (32792) appears the 16 doors of `DOORS` open, a second after the tomb (32843) appears the four of `FAKE_TOMB_DOORS` close.

**The seal.** A relic and its device call a guardian: `items.take(player, relic, 1)`, else nothing. The places and headings are those of the old class.

| Link | Device | Relic | Guardian |
| --- | --- | --- | --- |
| `USE_SCROLL` | 32838 | 17228 | 18952 |
| `USE_SHIELD` | 32839 | 17229 | 18953 |
| `USE_SWORD` | 32840 | 17230 | 18954 |
| `USE_STAFF` | 32841 | 17231 | 18955 |

When the four are dead, counted as in the old class: the movie `SSQ2_SOLINA_TOMB_CLOSING` and `Q10295.breakTheSeal`.

**The tomb.** `TOMB_GUARDIAN_SPAWN` (32843): the four doors open, the guardians 18956 to 18959 appear, and with each four slaves (27403 with the first two, 27404 with the
others) who attack the player; `32843-01.html`. When the four guardians are dead, counted as in the old class, the door 21100018 opens and
`Q10295.openTheTomb` follows.

**Etis van Etina.** `START_MOVIE_Q10296` (32792): the movie `SSQ2_BOSS_OPENING`, Elcadia goes to (115927, -87005, -3392), and 60 seconds later follows what the link
`TELEPORT_SPACE` (32792) does at once: that wait ends, both go to (76736, -241021, -10780), and Etis (18949) appears at (76625, -240824, -10832), under the
condition of the old class. His kill: the movie `SSQ2_BOSS_CLOSING`, Elcadia goes to (115927, -87005, -3392) and comes to the player 63 seconds later, and `Q10296.defeatEtis`.

The old class orders Elcadia to bless the player in a fight, every 5 seconds. She has no target then, so none of the three skills is ever cast. The script has
no such order; `movements.follow` gives her a target, and with it the order would begin to work.

## 13. What goes

- The maps, arrays and constants the tables above replace, the class `NornilsWorld`, and the unused events.
- Nothing in the server: `InstanceScript` and `InstanceWorld.setParameter` still serve other old dungeons.
- The static methods of the quests 236, 10295 and 10296 stay: the new scripts call them.

## 14. What players notice

Rules of the common entry, as in the dungeons converted before (spec 015 §2):

- Who is in another occupied run keeps the whole party out, in the castles, the cavern and Nornil's Garden. A run that everybody has left keeps nobody out.
- Whoever goes in stands exactly at the place, no longer up to 50 units beside it, and so does who is taken from place to place in the library, the monastery and
  the temple of quest 128, or back from a wall of Silenos.
- The leader goes first, the others follow in turns.
- "Near" is counted from body to body, some 20 units more than before, in the cavern and in Nornil's Garden.

Of these dungeons:

- When several reasons keep a party out at once, another one may be named first. In a castle the pages come before the distance.
- A game master who leads a raid into the cavern: the members are asked for level, distance and lock. Today nobody is.
- **The NPCs of four dungeons of the Seven Signs answer the first click** (§3, l2nx/nx-l2#921): in the tent, the hideout, the library and the
  monastery their pages open, and with them the links that lead on. Today nothing opens.
- Nornil's Garden: the gates with a password answer every Kamael of the party who is on quest 179, not only who has talked to the guard outside. The
  word `check` no longer appears in the chat.
- Nornil's Garden closes 15 seconds later: a template counts from its first check on.
- The visit to Mother Nornil: her link `Go outside` works only inside the garden. Who has left it by a scroll and clicks the Mother Nornil of the open world is
  no longer led back to where they came from, as they were while their run was open.

## 15. How the old behaviour is kept

The recorder of the runbook plays quests only, so nothing is recorded here. The outcomes are read from the old class **before** it is replaced, and the test of each
script pins them with `ScriptPlay`. The old class stands in the worktree of the task until then; the tables above were read from it, and where the two disagree the
class is right and the task says so.

| Test | Pins |
| --- | --- |
| `ReflectionEntryTest`, `ReflectionScopeTest` | the place is asked for each member, and of the state of the run; a hidden door; a member whose turn comes after the run has closed begins no new state |
| `ScenesTest` | hiding, showing, the pose |
| `FortContractsTest` | the three answers of a fortress |
| `CastleDungeonTest` | the way back; each refusal with its page, in its order; both fortresses of Gludio and Aden; an entrance for each member; a boss of each row, the end after the third; a kill in another place |
| `CavernOfThePirateCaptainTest` | the three rows; each refusal, 8, 9, 27 and 28 players, 71, 72, 450 and 451 at night; the room of each of the 36 candles and the blue ones of each of the 15 rooms, against the old arrays; a candle clicked twice; Zaken after the fourth, also with nobody inside; each prize at its borders of time, chance and distance |
| `NornilsGardenTemplateTest` | times, no `removeBuffs`, the places of the four new groups |
| `NornilsGardenTest` | each refusal with its page; the blessings of player and summon, also of who comes back; each gate, ambush (once), key and bridge; the jars at their borders; the passwords as the old class answers them; the way out |
| `NornilsGardenQuestTest` | each step of quest 236; pages before and after; back to where the player came from |
| `PailakaSongOfIceAndFireTest` | each draw of bottle and brazier, once; a blow without damage; Bloom over two changes; the laugh, once; who leaves the zone, dead, by a teleport and outside |
| `PailakaInjuredDragonTest` | each kind of Silenos with its mage and scroll at 25 %; the last of a wall and the last but one; each zone; both ways into the fight with every picture and time; a new login; step 4; the rounds at each border; anger, once in 120 s; her death; that her data hold the mark |
| `SSQElcadiasTentTest` | what it pins today, asked by a talk; the first click on both NPCs opens their page; the way out |
| `SSQHideoutOfTheDawnTest` | the first click on Jaina opens her page; in, the pages, out |
| `SSQLibraryOfSagesTest` | the first click on each of the seven NPCs opens its page; each way with Elcadia; a new one at each entry; her lines; nothing after she is gone |
| `SSQDisciplesNecropolisPastTest` | each way at each step; each kind with its lines; the doors at 4, 10, 18, 28 and 40 and not before; the battle, its lines and that a second talk begins none; a device at 10 % and below; the film with three and with four seals; the seven in the template |
| `SSQMonasteryOfSilenceTest` | the first click on each of the four devices opens its page, and the script answers no other first click; each row of the ways; each relic with and without it; both counts; Etis by the link, by the film and by both; his death; doors; the lines of Elcadia by quest |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`: the last number that hits and the first that misses.
- **Sight and zones** are no part of `ScriptPlay`, which is not changed: the tests tell them to the listeners themselves, as `WarpgateTest` and the test of quest
  114 do.
- **Two shared tests** hold cases of old scripts. The task of the castles removes the three cases of the castle, of Zaken and of Nornil's Garden from
  `RunsAfterALogoutTest`, each of these tests takes over its own; the case of Latana moves from `FightsToTheEndTest` into her test.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen list of old scripts** is not touched by a task: fewer violations than listed are allowed. The last group cleans it.

> 🤖 Machine decision, 2026-12-25: no delta specs, since no rule of the game changes. Not validated by a human.

## 16. Cost on the world loop

- **An entry** moves the leader at once and the others in turns; up to 450 at the nightly Zaken. Its 36 candles come in one pass, as today.
- **Timers:** Bloom one at a time, Elcadia one or two, Latana one round every 6 seconds and some 15 for a film. The battle of the Necropolis looks at seven NPCs once a
  second, for each player who has begun it, as today.
- **A kill of a Silenos** asks for the neighbours within 700 once or twice, as today; a step into one of the eight zones once.
- **A kill of a boss of a castle** asks nine scopes whether it is theirs, a click on a candle three.
- **Nothing grows with the players online** but `hasRun`, which walks over the open reflections once for a click at an entrance, as the common entry does.

## Open questions

None.
