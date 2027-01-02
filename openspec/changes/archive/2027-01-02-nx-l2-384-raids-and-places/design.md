# Design

## 1. What the scripts are

| Script | In plain words | Remembers |
| --- | --- | --- |
| `FourSepulchers` | in the last five minutes of an hour a party may enter one of four tombs and has 50 minutes for its rooms, its shadow of Halisha and the chests | the run of each tomb |
| `AndreasVanHalter` | who has slain 16 guards of the Pagan Temple opens the altar; after a ritual the raid boss can be fought | the raid, on the boss |
| `Venom` | the raid boss in the dungeon of Rune Castle; in a siege he fights for the throne once the towers have fallen | the siege, on the boss; whether he is dead, stored |
| `EilhalderVonHellmann` | a raid boss of the Forest of the Dead who is there at night only | nothing |
| `PrimevalIsle` | how the dinosaurs of the isle fight, flee, rage and lie in wait, its eggs and its stinging plants | a little on each NPC |
| `TullyWorkshop` | the ways through the Steel Citadel, the rooms of its 6th and 8th floor and the challengers of Darion on the 7th | the two floors with rooms, the 7th floor |
| `TullyDetonator` | the death of Tully starts a detonator; his machines hold five medals, his ghost and his tombstone show the way on | the detonator; the state of each machine |
| `SteelCitadelRoof` | the doors around Darion and the crystal pillar that holds the soul of Tully | nothing |

Each is a `Script` with `register(ScriptRegistration on)` and its services in the constructor. `main` goes, the header and the authors of the files stay, the two new scripts take those of
`TullyWorkshop`. Every one of the six has its package to itself, so none moves.

**State.** What belongs to a boss or a monster lies on it (`ScriptState`), and ends with it. What outlives every NPC, a tomb or a floor, lies on the life of the server as in `TowerOfNaia`:
`Life world = Lives.begin()`, one `ScriptState` with a small class, `timers.with(world)`. A state class names an NPC by its handle and finds it with `World.findObject`; a handle can belong
to something else once its NPC is gone, so whoever finds one asks for the number of the NPC as well.

**Groups.** More than ten NPCs never appear in one pass: each is a piece of `on.runInTurn(hook, piece)`, as the seeds of `EnergySeeds` are. The same for more than ten that vanish.

> 🤖 Machine decision, 2027-01-01: the limit is ten, instead of a measured one: the largest groups that appear in one pass elsewhere are of this size or belong to a dungeon that nobody else
> sees. Not validated by a human.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `world.movement.Movements` | `teleportNear(Player player, Location place, int spread)`: up to `spread` units beside the place along each axis, as `teleToLocation(place, spread)` does | the entry of a tomb (80), whom Venom throws (100 to 650) |
| `world.combat.Death` | `wound(Creature creature, double hp, Creature by)` in place of `wound(Npc, ..)` | a servant of Darion drains a player |
| `item.Items` | `use(Player player, int itemId)`: the first item of this number in the bag is used as by a double click with Ctrl held, by its handler in `ItemHandler`; nothing without an item or a handler. The test bag (`Bag`) remembers what was used | the Mesozoic Stone calls its pet |
| `chat.Speech` | `wonder(Npc npc)`: only a question mark, in the chat of NPCs | a tyrannosaur that notices somebody |
| `period.DayNightChanged(boolean night)` | a `WorldFact`, told by `GameTimeTaskManager.onChange` where it told the old event | `EilhalderVonHellmann` |
| `siege.CastleSiegeBegan(int castleId)`, `siege.CastleSiegeEnded(int castleId)` | `WorldFact`s, told by `Siege` where it told the old events | `Venom` |

Everything else exists:

- `Spawns` (`spawn`, `spawnNear`, `spawnMinion`, `minionsOf`, `find`, `despawn`), `Movements` (`teleport`, `teleportNear`, `toTown`, `turn`, `run`, `moveTo`, `reachable`, `fleeFrom`, `stay`,
  `immobilize`, `letGo`), `NpcAi` (`attack`, `forgetHate`, `giveUp`, `forgive`, `enemyOf`, `intentionOf`, `pause`, `letWander`, `neverReturn`), `Casting` (`cast`, `canCast`, `isCasting`,
  `levelOn`, `end`, `holdBack`, `makeReady`), `Death` (`prevent`, `allow`), `Speech` (`say`, `shout`), `Drops.drop`, `Items` (`has`, `give`, `take`, `takeAll`), `Parties`, `Quests.of`, `Neighbours.forEach`,
  `Timers`;
- without a service, as other converted scripts call them: `Doors.open(Doors.get(id))`, `ZoneManager.getZoneById`, `World.findObject`, `World.getPlayer`, `Health`, `Parting.sendAway`,
  `PartyDraw.draw`, `LocationUtil.checkIfInRange`, `Replication.emit`.

**What goes** with the old events: `OnDayNightChange`, `OnCastleSiegeStart`, `OnCastleSiegeFinish`, their three constants in `EventType` and the four methods `setCastleSiegeStartId` and
`setCastleSiegeFinishId` of `Quest`. These two scripts were their only listeners.

> 🤖 Machine decision, 2027-01-01: nightfall is a fact of the world, instead of a timer of the script by `GameTime.until`: the server has one clock for day and night already, which also
> follows the change to summer time. Not validated by a human.

> 🤖 Machine decision, 2027-01-01: the fact of day and night lies in the slice `period`, instead of `clock` or `taskmanagers`: what lies in those two no script may read. Not validated by a
> human.

> 🤖 Machine decision, 2027-01-01: `Speech.wonder` without a text, instead of a method that takes one: no line without a translation can slip through it. Not validated by a human.

## 3. FourSepulchers

**The four tombs,** one table.

| | Conquerors | Emperors | Great Sages | Judges |
| --- | --- | --- | --- | --- |
| Number in the file of the rooms | 1 | 2 | 3 | 4 |
| Statue | 31921 | 31922 | 31923 | 31924 |
| Zone | 200221 | 200222 | 200224 | 200223 |
| First hall | (181632, -85587, -7218) | (179963, -88978, -7218) | (173217, -86132, -7218) | (175608, -82296, -7218) |
| Gatekeepers | 31925 to 31929 | 31930 to 31934 | 31935 to 31939 | 31940 to 31944 |
| Gates to the rooms 2, 3, 4, 5 and 7 | 25150012 to 25150016 | 25150002 to 25150006 | 25150032 to 25150036 | 25150022 to 25150026 |
| Shadow of Halisha | 25346 | 25342 | 25339 | 25349 |
| Effect zones of the charms 18196, 18197, 18198, 18199 | 200122 to 200125 | 200126 to 200129 | 200130 to 200133 | 200134 to 200137 |

The places of the chests are copied from `CHEST_SPAWN_LOCATIONS`. The 16 effect zones are those around the chest of room 4 in `data/zones/effect.xml`. They have no id today and get the ones
of the table, by their skill: 4145 (`.._pddown`), 4146 (`.._weakness`), 4148 (`.._poison`), 4624 (`.._nonheal`); `conquerors`, `lords`, `savants` and `magistrates` are the four tombs in the
order of the table.

What stands in the rooms stays in `FourSepulchers.xml`. A class beside the script, `SepulcherRooms`, reads it at the start, as `SeedPlaces` does for the energy seeds.

> 🤖 Machine decision, 2027-01-01: ids for the 16 zones, instead of a search for all zones at a place: a script names its zones by id like every other. Not validated by a human.

> 🤖 Machine decision, 2027-01-01: the tomb of a gatekeeper and of a shadow is known by its number, instead of by the zone it stands in: the numbers belong to one tomb each. Not validated by
> a human.

**The statues call** every hour at minute 55, by the calendar of the server: `YOU_MAY_NOW_ENTER_THE_SEPULCHER`, then `IF_YOU_PLACE_YOUR_HAND_ON_THE_STONE_STATUE_..`, both shouted. Each call
sets the timer of the next one.

**The entry** (`ENTER` at a statue). Without the quest 620 the player reads what every NPC says who has nothing for them (`openNothingHere`). One who has the quest but is not at it gets no
answer. Else the first that holds:

| Asked | Answer |
| --- | --- |
| no party | `-SP.html` |
| not its leader | `-NL.html` |
| a player is in the tomb, or one whom the run of this hour has led in still loads it | `-FULL.html` |
| minute 0 to 54 of the hour, by the calendar of the server, as the statues call | `-NE.html` |
| fewer than 4 members, the leader among them | `-SP.html` |
| a member farther than 700 from the leader | `C1_IS_IN_A_LOCATION_WHICH_CANNOT_BE_ENTERED_..` with the name, to the leader |
| a member neither at the quest nor done with it | `-NS.html` with the name |
| a member without an Entrance Pass (7075) | `-SE.html` with the name |
| a member with a weight penalty of 3 or more | `INVENTORY_NEARLY_FULL`, to that member only |

The last four are asked of one member after another, so nobody is left behind. The pages begin with the number of the statue. Who still loads is in no zone: the run knows the handles of those it has led
in and the hour of its entry, and asks whether one of them is on the way to a place in the tomb (`isTeleporting`, `isInsideZone`). Then:

1. The timers of the run before end: that of the first chest and the look at the monsters.
2. Every monster in the zone vanishes, and every Mysterious Box (31468), Key Box (31467) and Ghost of Wigoth (31452), in turns. The gatekeepers can open again.
3. The four effect zones go off, the five gates close.
4. Every member goes to the first hall (`teleportNear`, 80), loses one pass and every Chapel Key (7260), and gets a used pass (7261) unless they hold an Antique
   Brooch (7262).
5. The leader reads `-OK.html`. The run is at room 1.
6. The first chest comes in as many whole minutes as the hour has left. 50 minutes after the entry everybody in the zone is sent out (`oustAllPlayers`, in portions).

**The course.** A run has a room, 1 to 8.

| Room | Begins with | Who comes | What opens the way on |
| --- | --- | --- | --- |
| 1 | its chest | 15 | the kill of 18120 brings a Key Box |
| 2 | its chest | 10 | all are dead: 50 % the same ten once more, each time anew, else a Key Box where the last of them lay |
| 3 | its chest | 25 or 26 | the kill of the Victim (18150) brings 18158 at its place; the kill of that one a Key Box |
| 4 | its chest | 22, four charms among them; the four effect zones go on | the kill of 18177 brings a Key Box |
| 5 | its chest | 35 | all are dead: room 6 begins |
| 6 | the end of room 5 | 23 | the kill of 18212 brings a Key Box |
| 7 | the last gate | the shadow of Halisha | its kill begins room 8 and brings the Ghost of Wigoth beside its body (`spawnNear`) |
| 8 | the kill of the shadow | 58 or 60 Treasure Chests | - |

- **A Mysterious Box** is clicked, by whomever: it vanishes, and the monsters of the room of this tomb come. **A Key Box** is clicked: it vanishes, and the player gets a Chapel Key.
- **A gatekeeper** (`OPEN_GATE`), once in each run, for a player at the quest 620: with a Chapel Key all keys of the player go, the run is one room further, the gate to that room opens and
  closes after 15 seconds, and the gatekeeper says `THE_MONSTERS_HAVE_SPAWNED`. Behind the gate to room 7 the shadow stands, behind any other a Mysterious Box. Without a key:
  `Gatekeeper-no.html` with the name of the gatekeeper. Whoever is not at the quest, and everybody when this gate was opened already: `openNothingHere`.
- **"All are dead"** is looked at every 5 seconds, from 5 seconds after the room began, and not while some of the room have still to come: who is dead or gone leaves the list. The place of
  the last in the list is kept from look to look, since a body lies for longer than 5 seconds.

**Who does something of their own.** None of these wanders (`ai.letWander`): 18150, the charms, 18232, 18256, the shadows.

| Who | What |
| --- | --- |
| Victim (18150) | does nothing by itself (`ai.pause`) and runs. After 1 second and then every 3, as long as it lives: within 600 of its spawn, on the ground, it runs towards a place up to 400 beside the spawn along each axis (`movements.reachable`); anywhere it says one of `HELP_ME`, `DON_T_MISS`, `KEEP_PUSHING` |
| a charm | its kill ends the effect zone of its skill, when the killer is inside that zone. It says `THE_P_ATK_REDUCTION_DEVICE_..`, `THE_DEFENSE_REDUCTION_DEVICE_..`, `THE_POISON_DEVICE_..`. The fourth says nothing: the line the client has for its device says that it will be activated. Who is in the zone reads `THE_EFFECT_OF_S1_HAS_BEEN_REMOVED` with the skill 4624 |
| Statue (18232) | turns to stone (4616) and never returns to its place; after 5 minutes the skill ends (`casting.end`) |
| Treasure Chest (18256) | its kill drops 300 to 1,300 adena, both included |

The pages of the four statues, of 31452 to 31454, 31919, 31920 and of the gatekeepers open by a click: `<number>.html`.

**Not taken over:** the line in the log for a missing statue, and the end of an invulnerability nobody has set on the statues.

## 4. AndreasVanHalter

**The raid** lies on the boss (29062): whether it is quiet, in the ritual or in the fight; the guards slain; the last blow or the begin of the ritual (game time), at first
the moment he appeared; the handles of those the ritual brought.

| When | What happens |
| --- | --- |
| he appears | the doors 19160014 and 19160015 open, 19160016 and 19160017 close. Every minute he is looked at |
| the kill of a guard (22175, 22176, 22188, 22189) is told while he lives and the raid is quiet | one more; with the 16th the ritual begins, and the 5 hours begin anew |
| a blow at the living boss | the last blow is now, and he is kept from hiding, below |
| the look finds no blow for 5 hours, and he is not striking | quiet again with no guard slain, the 5 hours begin anew, whoever the ritual brought vanishes, the doors as when he appears, and he gives up the fight (`ai.giveUp`) |
| his kill is told | whoever the ritual brought vanishes, the doors as when he appears |

**Kept from hiding,** the first that holds: at a height of -10500 or below he goes to (-16393, -53433, -10439); within 200 of the door 19160016, on the ground, to (-15690, -54030, -10439);
of 19160017 to (-17150, -54064, -10439).

**The ritual.** At once the first pair of doors closes and the second opens, four gatekeepers (32051) appear at their places, and the Ritual Offering (32038) at (-16384, -53197, -10439),
heading 15992. Then, counted from there:

| After | What happens |
| --- | --- |
| 3 s | he turns to 16384. The camera (13014) appears at (-16362, -53754, -10439), for 30 seconds. He casts 1168, level 7, at the offering and stands still (`movements.immobilize`). Sound `BS04_A`; the camera: 1500, 88, 89, 0, 5000 |
| 3.3 s | the offering makes the gesture 1 and has no HP left; the camera as before |
| 3.6 s | the offering vanishes; the camera: 450, 88, 3, 5500, 5000 |
| 13 s | the camera: 500, 88, 4, 5000, 5000 |
| 18 s | the camera: 3000, 88, 4, 6000, 5000 |
| 24 s | he moves again (`letGo`), the camera vanishes, the fight is on |

The film is shown to those who see the boss (`Replication.emit(boss, ..)`), in widescreen. Its timers belong to him.

> 🤖 Machine decision, 2027-01-01: the times of the ritual are counted from its begin and stand in one table, instead of each step setting the timer of the next, as in the talent show. Not
> validated by a human.

## 5. Venom

**In the dungeon.** The stored status keeps its name, `ServerValue.named("Venom", "status")`: 0 alive, 1 dead.

| When | What happens |
| --- | --- |
| he appears (29054), and the status says dead | he vanishes |
| he appears, alive | the place he keeps is where he stands; his two teleports (4995, 4996) are held back; he shouts `WHO_DARES_TO_COVET_THE_THRONE_OF_OUR_CASTLE_..`; he never returns to his spawn by himself |
| the Dungeon Gatekeeper (35506) appears | he stays, whether Venom lives or not |
| the gatekeeper is clicked; asked for the way | `35506.html`; in the last 24 hours before the next siege of the castle he sends the player to (12589, -49044, -3008), else `35506-02.html` |
| he dies | the status is dead, at once: the news of his kill comes seconds later, when a siege may have ended and brought another one |
| his kill is told | he shouts `IT_S_NOT_OVER_YET_..`; outside of a siege a cubic (29055) appears at (12047, -49211, -3009) for 2 minutes |
| the cubic is clicked; asked for the way | `29055.html`; to town (`movements.toTown`) |

The castle is that of the NPC (`npc.getCastle()`), as for every NPC of a castle.

**In a siege of the castle 8,** while he lives:

- **It begins:** he has all HP and MP, both teleports are ready. Every 30 seconds he asks for the control towers. With one left, or none, he goes to the throne (11025, -49152, -537), which
  is the place he keeps from then on; the gatekeeper shouts `OH_NO_THE_DEFENSES_HAVE_FAILED_..`; the question ends, and every 10 seconds he is brought back to his place when he stands
  outside of the siege zone and is not on his way.
- **Who comes near** him, a player and not their summon, alive: with 1 in 3 he notices them, ten at most at a time.
- **It ends,** whether he lives or not: no more looks, the status is alive. A dead or missing one appears at (11882, -49216, -3008); the living one gives up the fight (`ai.giveUp`) and goes
  there. That is his place, and both teleports are held back.

**A blow:** each row is asked only when the one before did not hold, each with a roll of its own.

| Asked | He casts at the player |
| --- | --- |
| in a siege, 25 % | 4995 |
| in a siege, below a third of his HP, 25 %, and he casts nothing | 4996 |
| the player is farther than 300 on the ground, 10 %, and he casts nothing | 4993 |
| 10 %, and he casts nothing | 4994 |

**Thrown.** When 4995 or 4996 is through, the player, unless dead, goes near one of the first eleven places of `TARGET_TELEPORTS`, with the spread that belongs to it, and he forgives them
(`ai.forgive`). With 4996 the same happens, once, to everybody he has noticed who stood within 250 of that player before the throw, and he has noticed nobody any more.

- **Not taken over:** the answer to the skill 4222. He never casts it, and no script is told of a skill an NPC casts on itself.

> 🤖 Machine decision, 2027-01-01: whom he has noticed lies on him, instead of in the script: a new Venom does not know the players of the siege before. Not validated by a human.

## 6. EilhalderVonHellmann

`on.happened(DayNightChanged.class, ..)`, and once at the start of the server (`whenLoaded`) by the hour it is. He is found by his number (25328), so the script remembers nothing.

- **Night:** unless he stands there alive, he appears at (59090, -42188, -3003).
- **Day:** who is there and not in combat vanishes; else he is asked again every 30 seconds until he is not. His timer belongs to him.

The fact is told with the change only, and the one of a night that has begun is told before the scripts are there. So a server that starts at night asks the clock.

## 7. PrimevalIsle

**The monsters** are those of `MONSTERS` in the old class. Their skills and chances stand in their data: `SelfRangeBuff1`, `PhysicalSpecial1`, `PhysicalSpecial2`, `ProbPhysicalSpecial1`,
`ProbPhysicalSpecial2`, `ag_type`. "Chance p" means here a roll of 0 to 99 that is less than p. Each of them remembers whether it has fled, whether it has strengthened itself, and a factor for
its chances, 1 at first.

| When | What happens |
| --- | --- |
| a Deinonychus (22743) sees a player, 30 %; an Ornithomimus (22742) that has not fled yet, always | it forgets whom it hates and runs 3,000 straight away from the player (`movements.fleeFrom`). It has fled |
| any other with `ag_type` 1 sees a player | chance of the first skill by the factor: with it the monster casts it at the player when it is ready, and that is all. Without it the same with the second |
| a blow | the factor is 2 at half of its HP and below, else 1 |
| a blow at 30 % of its HP and below, until it has strengthened itself | it forgets whom it hates. When `SelfRangeBuff1` is ready it has strengthened itself: it stops on its way (`movements.halt`), casts that, and runs, and that is all. Muted it fights on without the cast. When no cast has begun, at whom it hated most: each of the two skills with its chance by the factor, when ready |
| a player comes into its view while it casts `SelfRangeBuff1` | nothing yet, as another skill would take the place of that cast, and one that casts cannot flee: it looks at the player again each second until the cast is over |

**The tyrannosaurs** (22215, 22216, 22217).

| When | What happens |
| --- | --- |
| it sees one of the plant eaters of `VEGETABLE` | it casts 6172 at it and runs |
| somebody comes into its range, also a summon, but for who has just entered the game and not acted yet, and it has noticed nobody | it says "?" (`speech.wonder`), forgets whom it hates, and remembers the player. After 6 seconds it has noticed nobody any more; when the player is within 800 it casts 5120 at them and attacks (`ai.attack`) |
| a blow at 30 % of its HP and below while it has noticed somebody | it casts Berserk (5087), level 2, when ready. "The rage" below takes the place of this row |
| a blow, the player farther than 100, with the height | 5120 at the player |
| a blow, the player nearer | at whom it hates most, each with a roll of its own: 5120, 5083 (level 4), 5081 (4), 5082 (4) |
| it appears, and its data say `CollectGhost` 1 | after `CollectGhostDespawnTime` minutes it vanishes, unless it is in combat; then it is asked again every 30 minutes |

The skills of the two rows "a blow" only when ready, with these chances out of 100, by whether it has noticed somebody: 5120 0 or 10, 5083 0 or 5, 5081 0 or 3, 5082 0 or 5.

**The others.**

| Who | What |
| --- | --- |
| Sprigants (18345, 18346) | cast 5085 or 5086 every 15 seconds while they live |
| Ancient Egg (18344) | the first blow that hits with 80 out of 100 makes each monster within 500, one in two, attack whoever struck, the player or the summon |
| the kill of an egg, or of an Ornithomimus that has fled: 3 % for the killer. The kill of Sailren (29065): always, for one of the party (`PartyDraw.draw`) | with the bag at 80 % or below a Deinonychus Mesozoic Stone (14828), used at once when the player has no pet (`items.use`), and `LIFE_STONE_FROM_THE_BEGINNING_ACQUIRED` on the screen; else `WHEN_INVENTORY_WEIGHT_NUMBER_ARE_MORE_THAN_80_..`. Both for 6 seconds |

**The rage of a tyrannosaur** is a repair, in a commit of its own after the conversion (task 5.2).

The old class has it and it never comes. `onSpellFinished` sets the values 3 and 5, by which the chances of the skills rise, once Berserk is through. But a script hears of a skill of an NPC
only when its first target is a player or a summon (`Npc.tellScriptsOfTheSkill`), and Berserk is cast at itself: the method is never called, and its test calls it by hand. The first Berserk
could not begin either: it asks for the value 3, which only its own end would set. The data of all three name both levels (`SelfBuff1`, `SelfBuff2`), each with the chance 100.

| A blow | What happens |
| --- | --- |
| at 60 % of its HP and below, no Berserk on it | it casts Berserk, level 1, when ready |
| at 30 % and below, no Berserk of level 2 on it | it casts Berserk, level 2, when ready; once that cast has begun, level 1 ends (`casting.end`) |
| above 60 %, a Berserk on it | the Berserk ends (`casting.end`), and it is a calm one again. The same when somebody comes into its range or its view |

- On its way it stops first (`movements.halt`), as the AI of an NPC does: an NPC that moves begins no cast.
- One blow brings a Berserk or the other skills, not both. While it casts Berserk (`casting.isCasting`) it begins no other skill, neither at a blow nor when it attacks after the 6 seconds:
  another cast would take the place of this one. Nor does it bite prey that comes into view then.
- Berserk has no duration, so it ends only where the script ends it. No timer asks whether the wounds have healed: nobody is there then to see it.
- Level 1 has to end first: a toggle of the same number that is on already is not laid a second time (`Hits.hit`).
- How angry it is, is read from the effect (`casting.levelOn(npc, 5087)`), as `BaylorsLair` does it: no event for a cast at itself, and nothing more to remember.
- Under Berserk it notices nobody: no "?", and it forgets nobody.

The chances out of 100 of the two rows "a blow", now four columns; they are those of the values 0, 1, 3 and 5 of the old class:

| Skill | calm | has noticed somebody | Berserk 1 | Berserk 2 |
| --- | --- | --- | --- | --- |
| 5120 | 0 | 10 | 30 | 50 |
| 5083 | 0 | 5 | 15 | 25 |
| 5081 | 0 | 3 | 9 | 15 |
| 5082 | 0 | 5 | 15 | 25 |

> 🤖 Machine decision, 2027-01-01: the rage begins at 60 and at 30 % of the HP whether it has noticed somebody or not, instead of only within the 6 seconds after the "?": the data give both
> levels the chance 100 and name no other condition. Not validated by a human.

> 🤖 Machine decision, 2027-01-01: the rage is read from the effect of Berserk, instead of widening `castFinished` to skills an NPC casts on itself: fourteen scripts listen there and count
> on a player. Not validated by a human.

**Not taken over,** since nothing comes of it:

- The rest of `onSpellFinished`, never called either: the prey falls dead after 6172, and the tyrannosaur is invulnerable twice for 30 seconds. In the data 6172 is a blow with a damage of its
  own, and no data of a tyrannosaur name the skill 5225.
- The order to attack whom it hates most once Berserk is through: it goes on with its fight by itself.
- The order to attack somebody whom the NPC does not hate (a tyrannosaur its prey, a monster after it has strengthened itself). While it casts, the order is refused; otherwise the next
  thought of the NPC ends it.
- The kill of a Deinonychus: the old class hears of it and does nothing.

> 🤖 Machine decision, 2027-01-01: what never happens in the old class and what no data name is not converted. Not validated by a human.

## 8. The Steel Citadel

`TullyWorkshop` becomes three scripts that share no state. `TullyDetonator` and `SteelCitadelRoof` come first and take their part out of the old class, so each task leaves a server that
works. Each has a folder of its own in `AI/Zones`. The 23 pages of `TullyDetonator` (`32344-*`, `32370-*`, `32371-*`) move there by `git mv`, and its name stands in their links;
`32370-03.htm` goes on leading to `TowerOfNaia`.

> 🤖 Machine decision, 2027-01-01: three scripts, instead of one: they share no NPC but the ghost that two of them bring, and each can be played by itself. Not validated by a human.

### SteelCitadelRoof

| When | The pillar (18506) | Doors |
| --- | --- | --- |
| Darion (25603) appears | nothing hurts it (`death.prevent`) | 20250008 and 20250009 close; after 1 s 20250777 and 20250778 open; after 4 s 20250004 to 20250007 close |
| his kill is told; the server starts | it can be hurt (`death.allow`) | 20250004 and 20250005 open; after 2 s 20250006 and 20250007 open; after 3 s 20250778 closes; after 6 s 20250777 closes; after 11 s 20250008 and 20250009 open |

- **At the start** of the scripts no raid boss is in the world yet, so the doors always begin as after his death, and his appearance moves them a moment later. Each row ends
  what the other has still to do: with Darion there the roof stays shut until his death.
- **The pillar** stands at (21008, 244000, 11087) and comes back 20 minutes after it is gone. It becomes a row of `data/spawns/Hellbound/Hellbound.xml` with `respawnDelay="1200"`. When it
  appears while Darion is alive (`RaidBossSpawnManager.getRaidBossStatusId`), nothing hurts it.
- **Its kill** brings the Old Dwarven Ghost (32370) 30 units beside it, x +30 and y -30, for 15 minutes.

> 🤖 Machine decision, 2027-01-01: the pillar stands in the spawn data, instead of being brought by the script: the scripts react before the first NPC appears, so its first appearance is
> heard too. Not validated by a human.

### TullyDetonator

Tully (25544) counts within 1,000 of (-12557, 273901, -9000) only, with the height when he appears and without it when he dies.

**His kill** brings 14 NPCs, `POST_MORTEM_SPAWNLIST` of the old class: five Ingenious Contraptions (32371), six golems (22392), two ghosts (32370), the first of them for 15 minutes, and the
Spooky Tombstone (32344). The first contraption comes at once and is the speaker, the others follow in turns. The doors 19260051 and 19260052 open. The speaker shouts
`DETONATOR_INITIALIZATION_TIME_SET_FOR_S1_MINUTE_S_FROM_NOW` with 10.

**The detonator** has 600 seconds. Every 10 seconds it has 10 seconds less:

| Left | What happens |
| --- | --- |
| more than 60 s, a whole minute | `S1_MINUTE_S_ARE_REMAINING` |
| 60 s and less | `S1_SECOND_S_REMAINING` |
| nothing | contraptions and golems vanish, the damage zone 200011 goes on, and off again after 5 minutes. The detonator has stopped |

**A golem is killed while it runs:** 30 % `A_FATAL_ERROR_HAS_OCCURRED`; with more than 180 seconds left it has 180 less, but not below 60, and the speaker shouts
`ZZZZ_CITY_INTERFERENCE_ERROR_FORWARD_EFFECT_CREATED`. Else `TIME_RIFT_DEVICE_ACTIVATION_SUCCESSFUL`; with at most 420 seconds left it has 180 more, and the speaker shouts
`ZZZZ_CITY_INTERFERENCE_ERROR_RECURRENCE_EFFECT_CREATED`. The golem says its line, it does not shout it.

**Tully appears:** whatever he left behind vanishes. **At the start of the server** the second ghost and the tombstone stand there until he does.

**A contraption** remembers which medal it holds, 10427 to 10431 in the order of the list, and three things apart from one another: whether it works, whether it is out of order, whether it
has given its medal. One that works goes on working when it gets out of order.

| The player | What happens |
| --- | --- |
| clicks it | the first that holds: it works: `32371-02.htm`; out of order: `32371-04.htm`; else `32371-01a.htm` for a Maestro, `32371-01.htm` for everybody else |
| touches it (`touch_device`) | out of order: `32371-04.htm`. Else 50 % for a Maestro, 20 % for others; 60 and 30 % when it works already. Then it works, and `32371-03a.htm` or `32371-03.htm` opens. Without luck it is out of order for a minute, then it shouts `DE_ACTIVATE_THE_ALARM`; `32371-04.htm` opens |
| takes the medal (`take_reward`) | it does not work: `32371-04.htm`. The player holds one of the five, or it has given its own: `32371-05.htm`. Else the medal is theirs, and this contraption vanishes unless it is the first of the five |

"A Maestro" is one by `PlayerClass.equalsOrChildOf`.

**The ghost** (32370), by the place it stands at, within 100:

| Place | A click |
| --- | --- |
| (-11984, 272928, -9040) | it says `HA_HA_YOU_WERE_SO_AFRAID_OF_DEATH_..` and vanishes |
| (-14643, 274588, -9040) | `32370-01.htm` |
| (-45531, 245872, -14192) | `32370-03.htm` |
| anywhere else | `32370-02.htm` |

Its links open the pages `32370-01a` to `-01e` and `-02a` to `-02c`. `teleport` leads to (-12176, 279696, -13596): who is alone goes there. In a party only the leader may ask
(`ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER`); all have to be within 3,000, else `32370-01f.htm`; then all go (`teleportNear`).

**The tombstone** (32344): a click opens `32344-01.htm` for a player with a medal, else `32344-01a.htm`. Asked for the way: five members of the
party within 300 have to hold a medal each, of five different kinds. Nobody holds one, or no party: `32344-03.htm`; not the five: `32344-02.htm`; else the tombstone takes one medal of each kind, and every member within 6,000 on the
ground goes to (26612, 248567, -2856).

### TullyWorkshop

**The ways.** "All" are the members of the party (`parties.partyOf`).

| Who | The link | What happens |
| --- | --- | --- |
| Dorian (32373) | `enter` | no party or not its leader: `32373-02a.htm`; somebody farther than 300: `32373-02.htm`; else all go near (-13400, 272827, -15300) |
| 17 gatekeepers (18445 to 18461) | a click; `open` | `doorman-01c.htm` for a Maestro, else `doorman-01.htm`; his doors of `TULLY_DOORLIST` open, and close by themselves 2 minutes after the last time he was asked (`close_time` of the door, `Doors.open`). 18455 stands twice: the one at x -14610 opens 19260019 |
| teleport devices (32753 to 32756) | `up`, `down` | no party: `YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER`; not its leader: `ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER`; farther than 4,000: `YOU_ARE_TOO_FAR_FROM_THE_NPC_FOR_THAT_TO_WORK`; else all within 4,000 go near the place of `TELE_COORDS`. 32753 leads only up |
| cubics (32467) | a click | `32467-01.htm` at (-12752, 279696, -13596), `-02` at the same place at -10492, each within 100, else `-03` |
| cubics | `cube68_tp_0`, `_1`, `_2` | the 6th floor (-12176, 279696, -13596), the 8th (-12176, 279696, -10492), the roof (21935, 243923, 11088). Who is alone goes there; else the leader only, with the message above; farther than 3,000: `32467-04.htm`; all within 6,000 go near the place |

22377, 22378, 22379 and 22383: a blow by a player more than 150 above or below. The monster forgets whom it hates and brings the player beside it, x +50 and y -50.

**The rooms of the 6th and the 8th floor.**

| Room | Zone | The servant appears at | The agent appears at |
| --- | --- | --- | --- |
| 6th, 1 | 200012 | (-13214, 278493, -13601) | (-13312, 279172, -13599) |
| 6th, 2 | 200013 | (-11727, 280711, -13601) | (-11696, 280208, -13599) |
| 6th, 3 | 200014 | (-13562, 280175, -13601) | (-13008, 280496, -13599) |
| 6th, 4 | 200015 | (-11514, 278592, -13601) | (-11984, 278880, -13599) |
| 8th, 1 | 200016 | (-13370, 278459, -10497) | (-13312, 279172, -10492) |
| 8th, 2 | 200017 | (-11984, 280894, -10497) | (-11696, 280208, -10492) |
| 8th, 3 | 200018 | (-14050, 280312, -10497) | (-13008, 280496, -10492) |
| 8th, 4 | 200019 | (-11559, 278725, -10495) | (-11984, 278880, -10492) |

Each room counts its slain wardens, 0 to 6 on the 6th floor and 0 to 9 on the 8th at the begin, drawn for each room. Both floors share the turn of the servants, and one servant or agent at a
time.

1. **A warden** (22423, 22431) is killed: one more in the room its spawn lies in. When a servant may come, the fullest room of the floor, the first of equals, calls one from 7 on the 6th and
   from 10 on the 8th floor. The servant is 22405 to 22407 on the 6th and 22408 to 22410 on the 8th floor, by the turn.
2. **A servant** that nobody has touched (neither attacking nor casting, full HP) goes after 3 minutes, and another one may come; else it is asked again 3 minutes later.
3. **Its kill,** while no agent is there: another one may come. After the third in turn the turn begins anew, and so do the counts of the floor; when Darion is alive, the Mysterious Agent
   (32372) appears in the room that called the servant, and no servant comes while it is there. After the first and the second the count of that room is 0, that of every other one is one
   more times 0, 1 or 2, drawn for each; with 499 out of 1,000 the next one has its turn.
4. **It says,** whether an agent is there or not: the third of a floor shouts `I_FAILED_PLEASE_FORGIVE_ME_DARION`, the others `S1_I_LL_BE_BACK_DON_T_GET_COMFORTABLE` with the name of the
   killer.
5. **It drains** (5392 is through): it says `S1_THANK_YOU_FOR_GIVING_ME_YOUR_LIFE` with the name of the player, who loses the whole of their HP divided by the number of the servant, 1 to 6
   (`death.wound`, by nobody). Its own HP change by 10 minus that number.

**The agent in a room** goes after 3 minutes or when it is refused (`despawn_agent`); then servants and agents may come again. Click: only the leader of a party reads more than
`32372-01a.htm`, and that is `32372-01.htm` in a room, `32372-02.htm` on the 7th floor. `tele_to_7th_floor`: in a party the leader only, with the message above; all within 6,000 go near
(-12501, 281397, -11936), who is alone goes there. An agent waits on the 7th floor from then on, at (-12527, 279714, -11622), heading 16384, unless one does already.

**The 7th floor.** 35 monsters, `SPAWNLIST_7TH_FLOOR` of the old class, in turns: the three challengers Kiretcenah (25602), Temenir (25600) and Draxius (25601), and 32 others.

| When | What happens |
| --- | --- |
| the agent there is asked for the blessing (`buff`) | by anybody but the leader of a party: `32372-01a.htm`. Somebody of the party farther than 400: `32372-01b.htm`. Else it casts 5526 at each of them. After a minute everybody within 300 of it goes near the 8th floor, in portions, and it vanishes |
| 5526 is through | the player goes near the roof |
| the agent is refused (`refuse`) | it vanishes. Each living challenger without servitors gets two (25596) and attacks one of the party, drawn for each, unless dead. The fight has begun |
| a challenger is struck and lives | Draxius, unless it is he, gives it 0.01 % of his whole HP, but never his last. Kiretcenah, unless it is he, casts 4065 (level 11) at it when he casts nothing |
| a challenger is called for help | one without servitors gets two. Unless the fight has begun already: it begins, and the agent vanishes |
| the fight has begun | 20 minutes later the floor is over |
| the third challenger is killed | the floor is over |
| the floor is over | every monster of the list that is not dead vanishes, in turns. After a minute a cubic appears where the agent stood, for 10 minutes; then everybody within 500 of it goes near the 8th floor, in portions. 2 minutes later the floor begins anew |
| 5331 of Temenir is through | he has 0.5 % more HP |

A kill counts only for the challengers this floor has brought, which it knows by their handles. The pages `32372-02a` to `-02c` open by their links.

**Not taken over:** the way down of 32753, which no page offers, and the fourth number of the places of the agent, which the old class never reads.

## 9. What players notice

- **Inner names of links** (`ENTER`, `open`, `buff` and the like) no longer stand in the chat when a link has nothing to do, as in every converted script.
- **A large room fills in turns,** as a rule within a fraction of a second.

Three repairs, which the proposal names too:

- **The roof of the citadel:** the doors also move when Darion appears or dies while the pillar is away, in the 20 minutes after its kill. Before, the script failed there
  (`pillarSpawn.getLastSpawn()` is `null`) and the doors stayed as they were: open around a living Darion.
- **A tomb:** the kill of a shadow of Halisha that was led out of its tomb brings the Treasure Chests and the Ghost of Wigoth all the same. Before, the script found no tomb for it and failed:
  the party had neither.
- **The tyrannosaurs** rage (§7). Before, one below 60 % of its HP fought as at full HP, and cast the second Berserk only within 6 seconds after its "?". Now it has 1.9 times its P. Atk. and
  1.15 times its attack speed from 60 % on, 2.8 and 1.33 times and 2.8 times its P. Def. from 30 % on, and uses its skills more often.

These follow the pages and the data:

- **A contraption** that is out of order is so for everybody until its minute is over, and it gives its medal once it works.
- **The Spooky Tombstone** takes the five medals it asks for, each from another member, as its page says.
- **The agent on the 7th floor** blesses a party, at the word of its leader.
- **A tomb** opens to a party of four and more who all stand near their leader. The statue asks the hour first, and it is full while its party still arrives.
- **A dinosaur** that is struck on the run stops for its haste and has it then: until that is cast it does nothing else.

And one that hardly anybody can see: when Venom dies in a siege and the towers fall while his body still lies there, the body is no longer brought to the throne, and the gatekeeper does not
shout that the defences have failed.

> 🤖 Machine decision, 2027-01-01: the failures of the roof and of the tomb are repaired with the rewrite, instead of in commits of their own: the new classes would have to fail on purpose
> to keep them. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: the agent answers everybody but the leader of a party with its page `32372-01a.htm` ("Only the party leader may speak with him"), as it does when it is
> clicked. Not validated by a human.

> 🤖 Machine decision, 2027-01-02: a member who stands too far away keeps the party out, instead of being left behind: the client has a line for the refusal and none for who stays outside, and the
> common entry of a party does the same. Not validated by a human.

## 10. How the old behaviour is kept

The recorder of the runbook plays quests only. For the tasks the outcomes are read from the old class **before** it is replaced, and the test of each script pins them with `ScriptPlay`.
Where the tables above and the old class disagree the class is right, but for §9, and the task says so.

| Test | Pins |
| --- | --- |
| `MovementsTest`, `DeathTest`, `ItemsTest`, `SpeechTest` | the spread; a wounded player; the first of two items, none, one without a handler; the question mark |
| `GameTimeTaskManagerTest`, `SiegeCourseTest` | each fact, once, with its value; the end after the begin when a game master stops a siege before it has begun |
| `SepulcherRoomsTest` | the shipped file: how many stand in each room of each tomb; the 16 zones with their skills by id |
| `FourSepulchersTest` | what it pins today; a shadow killed outside of its tomb; each refusal in its order and with the name; minute 54 and 55; what the entry clears and takes; 700 and 701, in a party of four and of five; a second party while the first still loads, once nobody is on the way in, and in the next hour; each room with its key; room 2 on both sides of its roll, with the place of the last body; a look while some have still to come; a second click on a gate; the gates with their 15 seconds; the call of the statues over two hours; two tombs side by side; 50 minutes |
| `AndreasVanHalterTest` | the 15th and the 16th guard, one while he is dead and one in the fight; the ritual by its times; his death in the ritual; each of the three places; **a blow that kills leaves him where he fell**; 5 hours, and a blow just before; the next raid |
| `VenomTest` | each status at his start, and the gatekeeper in both; the end of a siege between his death and the news of it; 24 hours before a siege, at its hour and after; every row of a blow at its border, in a siege and outside; the towers at 2 and 1; the looks at the siege zone; the tenth and the eleventh he notices, a summon, a dead player; thrown with others within 250; the end of a siege with him alive, dead and missing; the cubic |
| `EilhalderVonHellmannTest` | a start at night and by day; night, a second night while he stands, one after his death; day in and out of combat, until the fight is over |
| `PrimevalIsleTest` | each row of §7, each chance at its border, each HP border; the haste with nothing beside it, a blow and a player in view while it is cast; what it pins today about the hate; the rage by blows, never by a call of the script: 61, 60, 31 and 30 %, the second Berserk over the first, a blow while it casts, no "?" under Berserk; prey that has left the game; a second respawn that begins fresh; the bag at 80 % and above, with and without a pet; the party of Sailren |
| `SteelCitadelRoofTest` | both rows by their times, one after the other within seconds; the pillar that appears while Darion lives and while he is dead, and one that is away; its row in the shipped file; the ghost |
| `TullyDetonatorTest` | the countdown with each line; a golem at 180, 181, 420 and 421 seconds and with 60 as the least; the end and the zone; the speaker; each contraption with its medal, only once it works, the roll at its borders, the minute out of order for everybody; the four places of the ghost; the tombstone with 0, 4 and 5 kinds of medals, with a member who holds several kinds and one who holds two of a kind, and what it takes; Tully far from his room |
| `TullyWorkshopTest` | what it pins today about rooms, servants, agents and hate; each way with each refusal; both 18455; the two minutes in the data of the doors; the help of Draxius and Kiretcenah; both floors sharing the turn; the 7th floor from each of its begins to each of its ends, and again; who stands in reach when agent and cubic go; the drain of each servant |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`: the last number that hits and the first that misses.
- **Shared tests:** `BlowThatKillsTest` holds one case, that of Andreas, and goes. `ReadyForTheNextTest` loses the cases of Eilhalder and Venom, `RunsAfterALogoutTest` that of the
  tyrannosaur.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **Scenes on the started server** ask `FourSepulchers`, `TullyWorkshop` and `TullyDetonator` by talks, clicks and links, with the same outcomes. Two more measure the passes of the loop while
  the fifth room and the treasury of a tomb fill, and while the 7th floor empties and fills: none takes 50 ms. Measured on 2027-01-02: 9 ms at most.
- **The frozen lists** of `archunit-store` are not touched by the groups 1 to 6: fewer violations than listed are allowed. Group 7 cleans the lists.

> 🤖 Machine decision, 2027-01-01: no delta specs: no capability holds these places, and the repairs make the scripts do what their own numbers and the data say. Not validated by a human.

## 11. Cost on the world loop

| Script | At most at once | Besides |
| --- | --- | --- |
| `FourSepulchers` | 10; rooms of up to 60 come in turns, and what an old run left goes in turns | one look every 5 seconds for a tomb in room 2 or 5, one timer for the Victim and for each statue; an entry asks the zone once |
| `AndreasVanHalter` | 5 for the ritual | one look a minute while he lives; a kill of a guard is one count |
| `Venom` | 1 | in a siege one question every 30 seconds, then one every 10; whom he has noticed are ten at most |
| `EilhalderVonHellmann` | 1, with his own minions | one fact every two or four hours |
| `PrimevalIsle` | none | a tyrannosaur and a monster look around as today, some 230 in all. A blow at an egg asks once for the monsters within 500 |
| `SteelCitadelRoof` | 1 | four timers when Darion comes or dies |
| `TullyDetonator` | 1, the other 13 in turns | one timer while the detonator runs |
| `TullyWorkshop` | 2; the 35 of the 7th floor come and go in turns | one timer for a servant, one for an agent; a kill of a warden asks eight zones for a point |

- **Who is sent away** from a tomb, an agent or a cubic goes in portions.
- **A party** of nine at most is moved at once, as today.
- **Nothing grows with the players online.**

## 12. What goes

- The maps and arrays that belong together by a number or their order, the static fields, the names of the timers, `DoorTask`.
- Three old events with their constants and four methods of `Quest` (§2).
- One line of `HellboundLoader`. It goes on starting `UrbanArea`; should that script be converted first, the loader goes with this change.

## Open questions

None.
