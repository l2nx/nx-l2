# Design

## 1. What the scripts are

| Script | In plain words | Remembers |
| --- | --- | --- |
| `ChambersOfDelusion` | a party of level 80 is moved from room to room of a chamber by time, until it leaves or the raid of a great chamber is over | the party, the room, the next change and the watch over who is inside |
| `PailakaDevilsLegacy` | quest 129: one player fights through the Devil's Isle to Lematan, who flees to his ship at half of his health | how far Lematan is |
| `SSQSanctumOfTheLordsOfDawn` | quest 195: one player in the shape of a guard sneaks past the guards of the sanctum; who is caught goes back to the last corner | whether the card has opened the first door, and the corner of each guard |
| `UrbanArea` | a party frees the natives of the town; whatever makes noise may call Amaskari | whether she is dead, her next call, whether the tombstone has been used |
| `Maguen` | a Maguen follows a player, shows one plasma after the other and gives the one that is caught; three of them make a blessing. Nemo hands out the collector and calls one for practice | for each Maguen: whose it is, what it shows, whether it has been caught |
| `ZealotOfShilen` | the guards of the air harbour fight the Zealots of Shilen for ever | nothing |

Each is a `Script` with `register(ScriptRegistration on)` and its services in the constructor. Headers and authors of the files stay; `ChambersOfDelusion` takes those of `Chamber`. A run is a `ReflectionScope` with
a small state class that holds handles, never an NPC.

> 🤖 Machine decision, 2027-01-01: one script with six rows for the chambers, instead of six scripts under their old names: they differ in numbers only, as the two floors of the Tower of Infinitum did. Not validated by a human.

> 🤖 Machine decision, 2027-01-01: Nemo is a part of the script `Maguen`, instead of two scripts with a service between them: his Maguen is the same one, and what he asks (is one there, how many) is asked of the Maguens. Not
> validated by a human.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `ReflectionScope.timeLeft(WorldObject inside)` | a `Duration`: how long it lasts from now on, as `Instance.getInstanceEndTime` says. Beside `age` | the chambers ask it at each change of a room |
| `ReflectionScope.eject(Player player)` | puts the player out the way the end of the reflection does, by `Instance.eject`: to its exit, to a town without one. The player stays a member | who stands in a chamber without a place to go back to |
| `Scenes.changeTitle(Npc npc, String title)` | the line over the name of the NPC, for who sees it from then on: `Npc.setTitle` and nothing else | a Maguen bears the name of its player |
| `Neighbours.nearest(Npc npc, Class<T> kind, Predicate<T> which)` | the nearest one of the kind the NPC has in view, `null` for none: `World.getNearestVisibleObject` | the guards of the air harbour |

Everything else exists:

- `ReflectionScope` with `enterTogether`, `hasRun`, `find`, `findAll`, `playersInside`, `members`, `spawnGroup`, `spawnGroupInTurn`, `isInside`, `timers`, `openDoor`, `endIn`, `closeOnceEmpty`, `leave` and `release`; `EntryRule` with `fromLevel` and `near`;
  `Reentries.lockRunOf`;
- `Spawns` (`spawn`, `summonNear`, `despawn`, `findAll`, `moveSpawnPoint`, `neverBringBack`, `dismiss`), `Movements` (`teleport`, `teleportNear`, `runTo`, `run`, `follow`, `stay`, `immobilize`), `NpcAi` (`pause`, `resume`, `attack`, `enemyOf`,
  `forgetHate`, `forgive`, `standStill`, `takeSide`, `letWander`, `neverReturn`), `Death` (`kill`, `wound`, `prevent`), `Casting` (`cast`, `strike`, `end`, `levelOn`), `Speech` (`say`, `sayWithin`), `Scenes` (`forPlayer`,
  `forPlayers`, `changeLook`), `Drops.drop`, `Items` (`has`, `give`, `take`, `takeAll`), `Parties`, `Quests.of`, `ScriptEvents.send`, `Neighbours.forEach`, `Timers`, `TimerScope.inTurn`, `ScriptState`, `CharacterValue`, the bean `Hellbound`;
- without a service, as other converted scripts call them: `PartyDraw.draw`, `Shapes.idOf`, `Replication.emit` with `SkillAnimationPlayed` and `GestureShown`.

> 🤖 Machine decision, 2027-01-01: `timeLeft` asks the reflection, instead of the length of the template minus `age`: the length changes twice in a great chamber. Not validated by a human.

> 🤖 Machine decision, 2027-01-01: `eject`, instead of a constant with the exit of the six templates in the script: the exit is data. Not validated by a human.

> 🤖 Machine decision, 2027-01-01: a changed title is not shown again to those who see the NPC already, as today: a repair would be a change of its own. Not validated by a human.

## 3. ChambersOfDelusion

| Chamber | Template | Guardian | Managers | Aenkinel | Chest | Rooms |
| --- | --- | --- | --- | --- | --- | --- |
| East | 127 | 32658 | 32664 to 32668 | 25690 | 18838 | 4 and the raid room |
| West | 128 | 32659 | 32669 to 32673 | 25691 | 18838 | the same |
| South | 129 | 32660 | 32674 to 32678 | 25692 | 18838 | the same |
| North | 130 | 32661 | 32679 to 32683 | 25693 | 18838 | the same |
| Square, great | 131 | 32662 | 32684 to 32692 | 25694 | 18820 | 8 and the raid room |
| Tower, great | 132 | 32663 | 32693 to 32701 | 25695 | 18823 | 8 and the raid room |

The places of the rooms are the `ENTER_POINTS` of the six classes, in their order; the last one is the raid room. The numbers of the templates stand in constants named `TEMPLATE_ID_..`, for `InstanceTermsTest`.

**The six templates.** Only the managers stay in `general`: 5 in a small chamber, 9 in a great one. The monsters and Aenkinel become the group `monsters`, `boxes` stays. Places, headings and respawn times stay as they are.

**A run** remembers its party, its room and two `TimerScope`: the next change and the watch. The first room is drawn with the state of the run, among all but the raid room, each as likely as the others.

> 🤖 Machine decision, 2027-01-01: the run keeps the `Party` itself, instead of a list of its members: "the party that has entered" is what the watch, a change and the links ask for, with whoever belongs to it then, and a party
> has no number. Not validated by a human.

**The entry** is the talk with the guardian: `enterTogether` with `parties.partyOf`, the place asked of the state (the present room).

- `mayBegin`, also for a game master: no party (`YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER`); not its leader (`ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER`).
- Rules: `fromLevel(80)`, `near(1000)`. The lock of a great chamber is asked by the entry itself; the small ones have none.
- `NEW`: every mark (15311) of each member is taken and the leader gets one; where each of them stood before the entry is stored (`CharacterValue.named("ChambersOfDelusion", "returnX")`, `returnY`, `returnZ`, the names of
  today). So the places are noted before `enterTogether`, which moves the leader at once. Then the watch and the first change are planned, and `monsters` come one by one
  (`spawnGroupInTurn`), behind the party. Nothing waits for the whole group: the timers and the links need the managers alone, and no kill is counted.

**The next change.** The wait is 480 to 599 seconds, each second as likely as the others, and 60 seconds after a kill of a small Aenkinel. Only when `timeLeft` is longer than the wait: 5 seconds before its end the earth quakes for
each of the party inside (at the place of each, 20, for 10 seconds), and with its end the room changes "by time".

**A change,** in this order:

1. The next room. Great: with less than 10 minutes left the raid room. Small: by time only, not from the raid room, with a chance of 325 in 1,000 the raid room. Else one of the other rooms but the raid room, not the present one,
   each as likely as the others.
2. Those of the party who are inside go there one by one (`inTurn` of the timers of the run), beside the place (`teleportNear`, with the number of the reflection in the place). Who has left the chamber before their turn is left where they are.
3. In the raid room of a great chamber now: the run lasts 20 minutes longer (`endIn` with `timeLeft` and 20 minutes), and its last manager says `TWENTY_MINUTES_ARE_ADDED_TO_THE_REMAINING_TIME_IN_THE_INSTANT_ZONE`. Else the next
   change is planned. So neither time nor a mark leads on from that room.

"Those of the party inside" are the `playersInside` whose party is that of the run.

> 🤖 Machine decision, 2027-01-02: the party goes to the next room and out one by one, instead of in one pass: nine moves at once take longer than a pass may (§11). Not validated by a human.

> 🤖 Machine decision, 2027-01-02: only the leader of the party that has entered gives orders, and the way out takes everybody inside, whatever party they belong to by then: it ends the run. Not validated by a human.

**The links of a manager:**

Only the leader of the party that has entered gives orders.

| Link | Who | What happens |
| --- | --- | --- |
| `next_room` | no party: `no_party.html`; not the leader of the party of the run: `no_leader.html`; in the raid room of a great chamber: `no_room.html`, and the mark stays; without a mark: `no_item.html` | the mark goes, the planned change ends, the room changes, not by time |
| `go_out` | the same two pages | both timers of the run end, everybody who is inside is led out, one by one as at a change of rooms; behind the last of them the run ends (`closeOnceEmpty` and `endIn` without a delay) and takes no more orders |
| `look_party` | of the party of the run | goes to the present room, exactly to the place; for anybody else nothing |

**The watch:** every 60 seconds, as long as at least a minute is left, whoever is inside and not of the party of the run is led out.

**Led out:** to the stored place, beside it, in the open world (`teleportNear`); who has none (x and y are 0) by `eject`. Then `release`.

**Aenkinel.** His death takes the run of the day (`died(Reentries::lockRunOf)`; only the great chambers have a reset). With the news of his kill, great: with more than 5 minutes left, `endIn` 5 minutes. Small: the planned change ends, and one in 60
seconds is planned. In both the group `boxes` appears. He comes back in the small ones by their data.

**The chests** are registered once for all chambers. A chest is used once (`ScriptState`).

- **The blow** that leaves an unused one below a tenth of its HP (the tenth cut to a whole number), also the one that kills it: it is used. With 25 % it is lucky: each row of the table for itself, then the chests around hear `ChestOpened(true)`. Else they hear
  `ChestOpened(false)`. Then it bursts as they do. The event goes 2,000 far (`scriptEvents.send`).
- **Who hears it** is used and bursts.
- **A chest bursts:** a lucky one casts 5758 and dies, with nobody who gets the credit (`death.kill`); another one casts 5376 at level 4, which kills its caster by itself.

| Chance | Item |
| --- | --- |
| 33 % | 3 of 4042 |
| 50 % | 4 of 4044 |
| 50 % | 4 of 4043 |
| 16 % | 2 of 9628 |

> 🤖 Machine decision, 2027-01-02: a lucky chest dies with its firework, instead of being taken out of the world at once: the client shows the firework on the chest. Not validated by a human.

> 🤖 Machine decision, 2027-01-01: the timers hold the first manager of the chamber, who stands there as long as the run does, instead of a player: nobody may be inside when one of them runs. Not validated by a human.

> 🤖 Machine decision, 2027-01-01: `next_room` takes every mark (`takeAll`), instead of one: nobody has more than one, and the script leaves the list of those that take and give by two calls. Not validated by a human.

The pages `32658.htm` to `32701.htm` of `data/html/default` name `ChambersOfDelusion` in place of the six names, and nothing else in them changes.

## 4. PailakaDevilsLegacy

**The template 44.** What the script places today stands there: Lematan (18633) at (88108, -209252, -3744), heading 6425, in `general`; his eight followers (18634) at the places of `FOLLOWERS_LOC` in `followers`; the Dwarf Adventurer (32511) at (84983, -208736,
-3336), heading 49915, in `adventurer`. None comes back. The chests and the pirates leave `general`:

| Group | Who | NPCs |
| --- | --- | --- |
| `general` | the supporter, three adventurers, Kams, Hikoro, Alkaso, Gerbera, Lematan, 8 kegs | 17 |
| `isle` | 25 chests, then the pirates: 6 of 18623, 27 of 18624, 56 of 18625, 25 of 18626, 24 of 18627 | 163 |
| `followers` | 18634 | 8 |
| `adventurer` | 32511 | 1 |

Places, headings, respawn times and the kill delay of the chests stay as they are.

> 🤖 Machine decision, 2027-01-01: Lematan, his followers, the adventurer and Amaskari (§6) stand in the templates, instead of being spawned by the scripts from constants: where an NPC stands is data, and the other converted dungeons keep it there. Not validated by a human.

**The entry** is the link `enter` of the Devil's Isle Survivor (32498). It is open to who is on quest 129; for anybody else nothing happens. `enterTogether` for the player alone, at (76427, -219045, -3780). In a new run `isle` comes one by one (`spawnGroupInTurn`). The first
pirate stands 2,200 from the entrance, and nothing waits for the whole group: no kill is counted, and Lematan is there from the beginning. Who is refused reads why, and nothing else happens. Then: quest 129 at its first step goes to the second, `32498-01.htm`; else
`32498-02.htm`.

> 🤖 Machine decision, 2027-01-01: the chests and the pirates are one group, instead of one for each kind: they come one by one anyway, and the script asks for none of them alone. Not validated by a human.

> 🤖 Machine decision, 2027-01-01: `enterTogether` for one player, instead of `enter`: it says whether the run is new. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the isle opens only to who is on quest 129: it is the dungeon of that quest. Not validated by a human.

**Lematan** is on the ground, on his way or on the ship (`ScriptState` on him). What he does ends with his death.

| Where he is | What happens |
| --- | --- |
| on the ground | from the first blow on, after 1 second and then every 5: with 30 % he casts 5708 at whom he hates most |
| on the ground, a blow leaves him below half of his HP | he is paused and runs to (86116, -209117, -3774); every 5 seconds he is sent again |
| on his way, he has stopped (`moveFinished`) | the look of the skill 4671 on him for 2 seconds (`SkillAnimationPlayed`); from his stop on he counts as on the ship. Then he forgets his hate, acts again, stands at (85000, -208699, -3336), which is his spawn point from then on, and casts 5756 on himself. `followers` appears, each of them paused and immobile |
| on the ship | the next row after 10 milliseconds and then every 15 seconds; from 4 seconds on, every 15 seconds, each living follower casts 5712 at him |
| a round on the ship | who he hates most is farther than 800 away, the height counted in: he goes back to his place on the ship. With 10 % he casts 5711 on himself. With 50 %, when he hates anybody, 5709 or 5710 at that one, each as likely as the other |

With the news of his kill the followers vanish and `adventurer` appears.

**A powder keg** (18622): the first blow that does damage. Each monster within 600 goes for the keg (`ai.attack`) and loses 500 to 700 HP by it (`death.wound`), the keg casts 5714, and 2 seconds later it vanishes. It comes back by its data.

**A chest** (32495): the first blow. One row, and 3 seconds later it vanishes:

| Of 7 | Item | How many |
| --- | --- | --- |
| 2 | 13048 | 1 to 10 |
| 1 | 13049 | 1 to 5 |
| 1 | 13150 | 1 to 2 |
| 1 | 13059 | 1 to 7 |
| 1 | 13032 | 1 to 10 |
| 1 | 13033 | 1 to 10 |

**The water** (zone 20109): a living player of the isle who is not being teleported goes back to the entrance after 1 second, when still on the isle. One timer for a player, as in Pailaka, Song of Ice and Fire.

**The way off the isle** (zone 200000, left): the Tigress of the sword (14916, 14917) is dismissed (`spawns.dismiss`).

## 5. SSQSanctumOfTheLordsOfDawn

**The entry** is the talk with the Light of Dawn (32575). Quest 195 at step 3, the card (13822) and the shape 113: `enterTogether` for the player alone, at (-76161, 213401, -7120), and `32575-01.html`. Else `32575-02.html`. In a new run the groups `save_point1` to `save_point4`
come one by one (`spawnGroupInTurn`). The run remembers for each guard, by its handle and as soon as it stands, the corner its group leads to; the handle stays when the guard comes back. So nothing waits for a whole group.

| Group | Guards | Corner |
| --- | --- | --- |
| `save_point1` | 11 | (-75775, 213415, -7120) |
| `save_point2` | 17 | (-74959, 209240, -7472) |
| `save_point3` | 29 | (-77699, 208905, -7640) |
| `save_point4` | 3 | (-79939, 205857, -7888) |

**A guard** (18834, 18835, 27351) into whose aggression range a player comes: it is paused, and the look of the skill 5978 is shown for 2 seconds. After these 2 seconds, by a timer of the guard alone (`timers.with(guard)`, one at a time), so that it acts again whatever becomes of the player:

1. It says `INTRUDER_PROTECT_THE_PRIESTS_OF_DAWN` (18834), `HOW_DARE_YOU_INTRUDE_WITH_THAT_TRANSFORMATION_GET_LOST` (18835) or `WHO_ARE_YOU_A_NEW_FACE_LIKE_YOU_CAN_T_APPROACH_THIS_PLACE` (27351).
2. The player, when still in the game and in the sanctum, goes to its corner.
3. It forgives the player and acts again.

**The talks inside:**

| NPC | What happens |
| --- | --- |
| Identity Confirm Device (32578), with the card and the shape | the first time: the door 17240001 opens, and the player reads `BY_USING_THE_INVISIBLE_SKILL_..`, `MALE_GUARDS_CAN_DETECT_..` and `FEMALE_GUARDS_NOTICE_..`. The second time: 17240003 opens and the film `SSQ_RITUAL_OF_PRIEST` begins for the members. Both times the device is gone for good (`spawns.neverBringBack` before `spawns.despawn`). Always `32578-01.html` |
| the same without one of them | `32578-02.html` |
| Password Entry Device (32577) | 17240005 opens, `32577-01.html` |
| Darkness of Dawn (32579) | the player leaves the run for (-12585, 122305, -2989) (`leave`), `32579-01.html` |
| Bookshelf of Dawn (32580) | `endIn` 5 minutes, the player goes to (-75925, 213399, -7128) inside, `32580-01.html` |

35 seconds after the film has begun, by a timer of the run, whatever has become of the player: the group `high_priest_of_dawn` appears, and every member who is in the game, wherever they stand, reads `BY_USING_THE_SKILL_OF_EINHASAD_S_HOLY_SWORD_DEFEAT_THE_EVIL_LILIMS`.

## 6. UrbanArea

**The template 2.** Amaskari (22449) stands there as a comment, at the place and with the heading the script gives her.

| Group | Who | NPCs |
| --- | --- | --- |
| `general` | the tombstone, 5 natives, 4 patrolmen (22360), the keymaster | 11 |
| `garrison` | Amaskari, then the 40 guards (22359) | 41, and her 10 prisoners, who come with her by her data |

**The entry** is the talk with Kanaf (32346). First, also for who comes back, unless the player is a game master: no party: `32346-party.htm`; a level of the island below 10: `32346-lvl.htm`. Then `enterTogether` with `parties.partyOf` at (14117, 255434, -2016):

- `mayBegin`: a game master may; not the leader: `32346-leader.htm`;
- rules: `fromLevel(78)`, `near(1000)`.

In a new run `garrison` comes one by one (`spawnGroupInTurn`), behind the party. Amaskari is the first of it, so she is there before any guard can call her, and nothing waits for the whole group.

**A native** (32358) does nothing about its attackers (`standStill`), is `PEACEFUL`, and is turned to stone: 4616 strikes it as it appears and every 357 seconds as long as Amaskari is not dead. Its first page is `32358-01.htm` in stone, else `32358-02.htm`. The link `break_chains`:

| The native | What happens |
| --- | --- |
| is no stone, or Amaskari is dead | it says `THANK_YOU_FOR_SAVING_ME` and `NOW_I_CAN_ESCAPE_ON_MY_OWN`, is stone no more, and vanishes after 3 seconds |
| else | it is stone no more and is not struck again, says `THANK_YOU_FOR_SAVING_ME` and `GUARDS_ARE_COMING_RUN`, 10 points of trust (`hellbound.addTrust`), vanishes after 3 seconds, and may call Amaskari from 5,000 away |

**Alarm,** once for each life of an NPC (`ScriptState`):

| Who | When | Says | May call Amaskari from |
| --- | --- | --- | --- |
| a town guard (22359) | a player comes into its aggression range | `INVADER` | 1,000 |
| a town guard | a blow, while Amaskari is not dead | `INVADER`, heard within 1,000 | 1,000 |
| the keymaster (22361) | a blow, while Amaskari is not dead | `YOU_HAVE_DONE_WELL_IN_FINDING_ME_BUT_I_CANNOT_JUST_HAND_YOU_THE_KEY`, heard within 5,000 | 5,000 |

**A call:** she lives, a chance of 25 in 1,000, and she is within that distance of the caller, without the height. After 25 seconds, in place of an earlier call: when both live, she stands where the caller is or was last, and says
`I_LL_MAKE_YOU_FEEL_SUFFERING_LIKE_A_FLAME_THAT_IS_NEVER_EXTINGUISHED`. A freed native that has vanished counts as living.

"Amaskari is dead" above is a mark of the run, set with the news of her kill; a call asks her herself.

**The tombstone** (32343), the first of these that fits: no party `32343-02.htm`; used already `32343-02c.htm`; no key (9714) `32343-02a.htm`; a member farther than 300 from it `32343-02b.htm`. Else a key is taken, `endIn` 5 minutes, `closeOnceEmpty`,
`32343-02d.htm`, and after 285 seconds the living members who are inside leave the run (`release`) for (16262, 283651, -9700) in the open world, beside the place (`teleportNear`). The dead stay until the end.

## 7. Maguen

`Maguen` moves into `AI/Maguen`, the seven pages of Nemo come along. They name `Script Maguen` in place of `Script Nemo`.

**A Maguen** (18839) appears beside a place like a summoned one, bears the name of its player for everybody who sees it, runs after them and stays for a minute (`despawn`). The player reads `MAGUEN_APPEARANCE` for 4 seconds. Its state: the handle of the player, whether it is for practice, which plasma it shows,
whether it was caught, its timers. All timers but that of the minute end with the player too (`timers.with(maguen, player)`).

**It comes**

- with the kill of one of the ten `ELITES` by a player in a party: `PartyDraw.draw` picks one of the party, and with a chance of 10 in 1,000 and 10 more for each member it comes for that one, beside the body, when the killer is nearer to it than 2,000;
- by Nemo, for practice, beside him.

**What it shows.** It looks for its player every second. Nearer than 100, the height counted in, for the first time:

| After | What happens |
| --- | --- |
| 4 seconds | it stays where it is and shows one of three plasmas by chance |
| 5,000 to 5,299 ms | nothing, and at once one of the three by chance |
| 4,600 to 5,199 ms | the same |
| 4,200 to 5,099 ms | nothing more |
| 0.5 seconds | the end |

With each of the four it makes one of three gestures by chance. The plasmas are the looks 1 (Bistakon), 2 (Cokrakon) and 3 (Reptilikon), nothing is 4 (`scenes.changeLook`).

**The catch.** The player it belongs to casts 9060 near it while it shows a plasma, once for a Maguen: these timers end.

- **A Maguen of an elite:** of the shown kind the player has `n` levels (`casting.levelOn`). The Maguen casts that kind at level `n` + 1, and it is added to what the player has gathered: the other kinds stay. When `n` is 3, all three kinds are
  taken from the player (`casting.end`) and nothing is cast.
- **One for practice:** it shows the catch (`SkillAnimationPlayed` of the shown plasma) and shows nothing after that; the end after 1 second. It gives no plasma and leaves those the player has gathered as they are.

> 🤖 Machine decision, 2027-01-02: the plasma of a catch is added to those gathered, so one of each kind can be gathered too, as the table of levels reads. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: a Maguen for practice shows the catch and gives no plasma: Nemo says it is no real Maguen. Not validated by a human.

| Plasma | Skill | Blessing | Line |
| --- | --- | --- | --- |
| Bistakon | 6367 | 6343 | `ENOUGH_MAGUEN_PLASMA_BISTAKON_HAVE_GATHERED` |
| Cokrakon | 6368 | 6365 | `ENOUGH_MAGUEN_PLASMA_COKRAKON_HAVE_GATHERED` |
| Reptilikon | 6369 | 6366 | `ENOUGH_MAGUEN_PLASMA_LEPTILIKON_HAVE_GATHERED` |

**A skill of a Maguen at a player has ended** (`castFinished`), the levels the player has now; it shows nothing any more:

| Levels | What happens |
| --- | --- |
| 3 of one kind, 0 of the others | its line for 4 seconds, the plasma goes, its blessing, the collar; the end after 3 seconds |
| 1 of each | `THE_PLASMAS_HAVE_FILLED_THE_AEROSCOPE_AND_ARE_HARMONIZED`, all go, one of the three blessings by chance, the collar; the end after 3 seconds |
| else 3 together | `THE_PLASMAS_HAVE_FILLED_THE_AEROSCOPE_BUT_THEY_ARE_RAMMING_INTO_EACH_OTHER_EXPLODING_AND_DYING`, all go; it stays until its minute is over |
| else | the end after 1 second |

- **The blessing** is level 1 with 70 %, else level 2, cast at the player.
- **The collar:** with 1 in 10,000 the player gets one, 15488 in 19 of 20 cases, else 15489.
- **The end:** it dies (`death.kill`, nobody gets the credit). While an end is planned no other one is: the blessing ends as a skill too.

**Nemo** (32735): `32735.html`, the page `32735-01.html`, and two links.

| Link | What happens |
| --- | --- |
| `giveCollector` | the player has a collector (15487): `32735-03.html`; a bag over 90 %: `32735-04.html`; else one, `32735-02.html` |
| `summonMaguen` | one for practice is there for this player, or 18 for anybody: `32735-06.html`; else one comes, `32735-05.html` |

Who is there is asked of the Maguens themselves: `spawns.findAll(18839)`, those for practice that are not dead.

## 8. ZealotOfShilen

- A Zealot (18782) does not wander.
- A guard (32628, 32629) cannot be hurt (`death.prevent`) and does not go back to its place. Every 10 seconds, when it does not strike and is not dead, it runs at the nearest living monster it has in view (`ai.attack`).
- A click: `32628-01.html` while it strikes, else the page of its number.

## 9. What players notice

Rules of the common entry, in the chambers and the town, as in the dungeons converted before (spec 015 §2):

- Who is in another occupied run keeps the whole party out. In the town a run that everybody has left keeps nobody out any more.
- When several reasons keep a party out at once, another one may be named first.
- A game master among the members is asked for nothing but another run. A game master who enters a chamber needs a party as before.
- The leader goes first, the others follow in turns.
- In the town the members of a game master's party are asked the rules too.

Of the single scripts:

- **All four dungeons:** everybody arrives exactly at the entrance, no longer up to 50 units beside it. So does who is brought back from the water of the Devil's Isle.
- **All four dungeons:** monsters, guards and chests may appear a moment after the players, in less than half a second unless other crowds move at the same time (§11).
- **Chambers:** only the leader of the party that has entered gives orders; the leader of another party inside reads that the request is the leader's. The way out takes everybody inside, whatever their party.
- **Chambers:** on a change of room and on the way out the players follow one by one. Who has left the chamber before their turn is left where they are.
- **Devil's Isle:** only who is on quest 129 is let in.
- **Maguens:** the plasma of a catch is added to those gathered. One of each kind makes a blessing, three of two kinds burst.
- **Maguens:** one for practice shows the catch, gives no plasma and leaves the gathered ones alone.
- **Chambers:** what follows the kill of Aenkinel also follows when the killer has left the run before the news of it, 2.5 seconds after the death.
- **Devil's Isle:** a Tigress that is dead when its owner leaves the isle stays there until its body goes.
- **Nemo:** who leaves the game and comes back while the Maguen called for practice is still there gets no second one until it has gone.

## 10. How the old behaviour is kept

The recorder of the runbook plays quests only. Two scenes on the started server play the chambers and the sanctum. They were written against the old classes; now they enter by a talk and ask by links, with the same outcomes, and after each
entry they let time pass until everybody stands there. Scenes of the Devil's Isle and of the town play the fight with Lematan and the coming of Amaskari, and `PassesOfTheSmallDungeons` measures the passes (§11). The test of each script pins with
`ScriptPlay` what the old class did. Where this design and the old class disagree, but for §9, the class was right.

| Test | Pins |
| --- | --- |
| `ReflectionScopeTest`, `ScenesTest`, `NeighboursTest` | the four methods of §2; `timeLeft` after a changed end; nobody in view |
| `DelusionChamberTemplatesTest` | over the six shipped files: the managers of each alone in `general`, how many of which kind in `monsters`, the boxes, times, exit, reset |
| `ChambersOfDelusionTest` | each row: guardian, template, places, managers; a new run asks for `monsters`, a return does not; each refusal; the marks; the stored places; each room but that of the raid can be the first; 480 and 599 seconds, and a wait that is as long as the time left; the quake 5 seconds before; 324 and 325; the raid room never by an entry or a mark in a small chamber, never twice in a row; 10 minutes left in a great one, the 20 minutes more, no change after it; each link for the leader, a member, the leader of another party, a player alone, with and without a mark; the party one by one; the watch over a stranger, over who has left the party, in the last minute; the way out with and without a stored place, for everybody inside; the kill in a small and a great chamber with 5 minutes left and with more; a chest at a tenth and below, killed by one blow, each border of the table, one that hears it; two runs side by side. It takes over the two cases of the chambers from `WayOutOfARunTest` |
| `PailakaDevilsLegacyTemplateTest` | over the shipped file: how many of which kind in each group; the places of Lematan, the followers and the adventurer; times, exit, doors, the kill delay of the chests |
| `PailakaDevilsLegacyTest` | the entry at each step and a second one, nobody without the quest; a new run asks for `isle`, a return does not; each row of §4 for Lematan: 29 and 30, half of his HP, a stop on the ground and on his way, sent again, his death in each of the three; the followers, dead and alive; 800 and beyond; no enemy; the keg without damage, twice, and a monster that is dead; each row of the chest; the water, and who has left the isle by then; the Tigress and another summon. It keeps what it pins today |
| `SSQSanctumOfTheLordsOfDawnTest` | each condition of the entry; the four corners, also for a guard that has come back; the three lines; who has left the sanctum meanwhile; the guard acts again; the device row by row; the film and the priests, also for a player who is outside or out of the game by then, for one who is no member any more, and for a run that is closed; the other three NPCs. It takes over the case of the guard from `ReadyForTheNextTest` |
| `UrbanAreaTemplateTest` | over the shipped file: how many of which kind in each group, Amaskari first in hers, her place, times, exit |
| `UrbanAreaTest` | each refusal and page with who is named; the native in stone over the whole run, after Amaskari and when it is freed; the alarm once, by sight, then by a blow, and after a respawn; 24 and 25; 1,000, 5,000 and beyond; a new call in place of the earlier one; a caller that is dead, a native that is gone; the tombstone row by row; the dead who stay. It takes over the cases of `EntryOfAPartyTest`, which goes, and that of the town in `WayOutOfARunTest`, which goes too |
| `MaguenTest` | the kill alone, in a party of two and of nine, at each border of the chance, 2,000 and beyond; the steps with their shortest and longest time; the catch by another player, twice, while nothing is shown; each level of each plasma, added beside the others; each row of the table of levels; the blessing and the collar at their borders; a catch of one for practice; the minute; Nemo's pages, the second Maguen of a player, the 18th and the 19th, one that has gone. It takes over the case of Nemo from `ReadyForTheNextTest` |
| `ZealotOfShilenTest` | the nearest living monster, none, a guard that strikes already; the pages; that the guard cannot be hurt after a respawn |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`: the last number that hits and the first that misses.
- **The dungeons** play on `DungeonStage`. It learns when a run ends, which the chambers ask for, and brings a group in turn.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. The last group cleans them.

> 🤖 Machine decision, 2027-01-02: no delta specs: no living spec describes these places, and what a player notices stands in §9. Not validated by a human.

## 11. Cost on the world loop

**NPCs that come.** No pass may take longer than 50 ms, and 48 to 57 NPCs before the eyes of 36 players took 52 to 72 ms. So a group of more than about twenty comes by `spawnGroupInTurn`, where each NPC is a piece of mass work:

| Script | With the instance, in one pass | At the entry, one by one | Waits for the whole group | Later, in one pass | Today in one pass |
| --- | --- | --- | --- | --- | --- |
| `ChambersOfDelusion`, small | 5 | 25, 26, 27 and 24 (East, West, South, North) | nothing | 4 chests | 30, 31, 32 and 29 |
| `ChambersOfDelusion`, great | 9 | 50 (Square), 69 (Tower) | nothing | 4 chests | 59 and 78 |
| `PailakaDevilsLegacy` | 17 | 163 | nothing | 8 followers, 1 adventurer | 180 |
| `SSQSanctumOfTheLordsOfDawn` | 5 | 60 | nothing: each guard gets its corner as it stands | 6 priests | 65 |
| `UrbanArea` | 11 | 41, the first with her 10 prisoners in one piece | nothing: Amaskari is the first | none | 62 |
| `Maguen`, `ZealotOfShilen` | | | | one at a time | one at a time |

At the measured price, 1.3 ms each, the 163 of the isle take 0.4 seconds, since mass work has half of the loop. Who still waits when the run closes does not come.

Measured on the started server (`PassesOfTheSmallDungeons`), the longest pass of an entry: 37 ms at the Tower, cold; 14 ms at most at the sanctum, the isle and the town.

> 🤖 Machine decision, 2027-01-01: what has to be there from the beginning stands in `general` and comes with the instance, instead of everything in turn: the timers and links of the chambers ask for a manager, and up to seventeen fit in a pass. Not validated by a human.

**The rest:**

- **An entry** moves the leader at once and up to eight others in turns.
- **A change of a room and the way out** move the players one by one, each a piece of mass work. At the Tower with nine players the longest pass of a change of rooms took 9 ms; in one pass it took 58 ms.
- **Timers:** two for a chamber (one a minute, one in eight to ten minutes); two for Lematan on his ship; one for a native every six minutes; one or two for a Maguen in its minute.
- **The guards** of the air harbour are four, each with a look around every 10 seconds.
- **A keg** goes over the monsters within 600 of it. **A link of Nemo** goes over the Maguens of the world: 18 for practice and the few of the elites.
- **Nothing grows with the players online** but the question whether a player has a run, which walks over the open reflections once for a talk at an entrance, as the common entry does.

## 12. What goes

- `Chamber` and its six subclasses; `Nemo`; `GraciaLoader` with its path in `docs/public/en/feature-map/region.md`; the line of `UrbanArea` in `HellboundLoader`.
- `EntryOfAPartyTest` and `WayOutOfARunTest`: the cases here are the last they have.
- `ON_SHIP` of Lematan, which nobody reads; the stored state of the six chambers as quests. Rows of it that exist are left alone.
- Nothing in the server: other old scripts still use `InstanceScript`.

## Open questions

None.
