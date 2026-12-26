# Design

## 1. What the dungeons are

**The Crystal Caverns** (template 10): a party of level 78 or more, each with a Contaminated Crystal, once a day, 90 minutes. The guide inside asks
for the way:

| Way | What happens | Boss | Crystal for the Contaminated one |
| --- | --- | --- | --- |
| Coral Garden | 37 monsters, two hungry golems that open a door, then the boss | Tears | Clear, 9697 |
| Emerald Square, past the gatekeeper Lohan | 44 monsters, four guards one after the other, a trap, four secret rooms | Darnel | Blue, 9695 |
| Steam corridor, past the gatekeeper Provo | four corridors against the clock, an oracle to heal behind each of the first three | Kechi | Red, 9696 |

Behind each boss a guide leads out, or to **Baylor**, for a party whose members all have the three crystals. He is a raid of his own, with a scene, an
alarm and an invulnerability.

**The Dark Cloud Mansion** (template 9): two players of level 78 or more, 30 minutes, as often as they like. A row of rooms, three of them with a
riddle. Each of the two gets a Contaminated Crystal.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `Pack`, new, in `script` | the NPCs of a room by their handles: `add(List<Npc>)`, and `fell(Npc)`, true once, with the kill of the last of them | the three ways, the mansion |
| `Spawns.layTrap(int npcId, Location place, int reflection)` | a trap of nobody, that stays until it is disarmed: the lines of `Quest.addTrap`, which calls it from now on | the Emerald Square |
| `NpcHooks.disarmed(Consumer<Npc>)` | a trap has been disarmed: `ON_TRAP_ACTION` with `TRAP_DISARMED` | the Emerald Square |
| `Drops.nearest(Npc npc, int radius, int itemId)` | the `GroundItem` of this kind nearest to the NPC, in its reflection; `null` for none | the golems |
| `Drops.takeAway(GroundItem)` | the item is gone from the ground, into nobody's bag | the golems |
| `Scenes.loseTarget(Player)` | the player and the summon break off what they are at, lose their target and stand still; the calls of `stopAttack` in the old class, in its order | Tears |
| `Flights.throwUp(Creature by, Creature thrown, int reach)` | thrown away from `by`, as far as the ground lets it. The reckoning stands twice today, in the effect `ThrowUp` and in the old script; both call this | Baylor |
| `ReflectionScope.age(WorldObject inside)` | how long ago the reflection was made, from `Instance.getInstanceStartTime` | Baylor |

Everything else exists: `ReflectionScope` with `spawnGroup`, `clear`, `timers`, `closeOnceEmpty` and `enterTogether`, `EntryRule.meeting`, `Spawns`,
`NpcAi`, `Movements.hold` and `release`, `Death.prevent` and `allow`, `Casting`, `Speech`, `Items`, `CalledNpc`, `Timers`.

- **`Pack`** holds handles, never an NPC. A script hears of a kill 2.5 seconds after the death, so to count the living would call a room empty with
  the first kill of its last two monsters, and once more with the second.
- **`Drops.nearest`** gives the item itself; a script keeps its handle and asks `World.findObject` at the next look.
- **`ThrowUp`** keeps its own limit of 2,000 units with its line in the log.

> 🤖 Machine decision, 2026-12-26: `Pack` is a type of the script API, instead of a set in each script: fourteen rooms in four scripts ask the same
> question. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: what lies on the ground is asked of `Drops`, instead of `Neighbours`: `Drops` is the service for items on the
> ground. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the age of a run is asked of the reflection, instead of written down by the entrance: the fight with Baylor then
> needs nothing of the script of the entrance. Not validated by a human.

## 3. The five scripts of the caverns

| Class | What it is | Its links |
| --- | --- | --- |
| `CrystalCaverns` | the entrance, the guide inside, the halls before the two gatekeepers | the talk (enter), `EmeraldSteam` |
| `CoralGarden` | the way of Tears | the talk with the guide inside (begin) |
| `EmeraldSquare` | the way of Darnel, from Lohan's death on | - |
| `SteamCorridor` | the way of Kechi, from Provo's death on | the talk with an oracle (go on) |
| `BaylorsLair` | Baylor, and the two guides who lead out | the talk with the guide behind a boss (begin), `TeleportOut`, `TeleportParme` |

- All lie in the folder `instances/CrystalCaverns`, whose pages they share. Each has a `ReflectionScope` of the template 10 and a state class of its
  own, and reads nothing of the state of another one. No class comes near 600 lines.
- **The number of the template** stands once, as `CrystalCaverns.TEMPLATE_ID`; the others use this constant. `InstanceTermsTest` finds the scripts of
  a template by it and asks each for its lock, and only the entrance locks.
- **`Caverns`**, a `@Component` beside them, holds what the parts share:
  - `leadsAParty(Player)`: no party (`YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER`), not its leader
    (`ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER`); a game master always does;
  - `mayGoOn(Player leader, int... items)`: the same, then for each member that they have every item
    (`C1_S_ITEM_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED`) and are within 1,000 of the leader (`EntryRule.near`). The first refusal is told
    by `EntryRefusals.tell`. A game master is asked nothing;
  - `slain(scope, kill, crystal, guide)`: the end of a way (below);
  - `handOutShards(scope, kill)`: the second half of it, for Baylor.
- **`JointUse`**, a plain state class: a thing that every member of a party has to use within three seconds of the first. Tears and Baylor ask it.

**The end of a way.** The run closes in 5 minutes (`endIn`), the guide 32280 appears at a place of the way with heading 0, and each member of the
party of the killer who is inside, or the killer alone,

1. gives a Contaminated Crystal (9690), when they have one, for the crystal of the way,
2. gets a White (9597) or a Black (9598) Seed of Evil Shard, one chance in two, as many as the rate `GameSettings.RATES.get().drop().chance().monster()`
   says, cut to a whole number and at least one.

The crystal is taken with `items.take` and the other one given with `items.collect`, which gives an item that is no quest item as it is written and
never refuses.

> 🤖 Machine decision, 2026-12-26: five scripts, instead of one script with helpers: the parts share no state, a link then says which part answers, and
> each can be converted and played by itself. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: `collect` after `take`, instead of `Items.exchange`: an exchange refuses a full bag, and the player would lose the
> crystal of the boss. Not validated by a human.

**The two gatekeepers.** With the kill of one of them his way begins and the other one is gone. When both are dead before a script hears of the first,
Lohan's way begins. So the script of Lohan begins at once and lets Provo vanish, and the script of Provo begins only when Lohan stands there alive
(`scope.find`, `isDead`; a Lohan who is gone is not found and counts as dead), and lets him vanish. That takes no state they would have to share.

> 🤖 Machine decision, 2026-12-26: of two gatekeepers who die within the same 2.5 seconds Lohan decides the way, instead of the one who died first. Not
> validated by a human.

**In between.** The tasks take the parts out of the old class one after the other, and the caverns can be played after each of them:

- A `ReflectionScope` asks only for the template of a run, so a new part works in a run that the old class has made.
- The task of a part takes away from the old class the NPCs, zones, trap, links, events, arrays and fields of this part and nothing else, so no first
  click, kill or zone is answered by both. What is left there asks for the status of its own part only.
- A part begins by something in the world and not by the status: by the kill of a gatekeeper, by the guide who is still there, by a guide behind a
  boss.
- The old class lets the guide go only by its status. From the task of the Coral Garden on it also asks that the guide `isSpawned()`, or a second
  player with the page still open could begin a second way.
- `CrystalCaverns.TEMPLATE_ID` of the old class is no longer private. Its class name stays until the last task rewrites it.
- `Caverns` comes first, by itself. Then the order is: steam corridor, Emerald Square, Coral Garden, Baylor, entrance. Each task joins the one
  before it, since all of them change the old class.

## 4. The templates

Everything is in `instance.xsd` already. No group is called `general`, so no NPC of them appears before a script asks: a template can land before its
script, and the old script goes on placing its own monsters. The numbers come from the arrays and calls of the old classes; what a template said
before stays.

**Template 10:**

| Group | NPCs | From |
| --- | --- | --- |
| `beforeTheGates` | 25, Lohan 22275 at (148206, 149486, -12140) heading 32308, Provo 22277 at (148203, 151093, -12140) heading 31100 | `FIRST_SPAWNS`, `runFirst` |
| `square` | 44 | `EMERALD_SPAWNS` |
| `secretRoom1` to `secretRoom4` | 6, 5, 5, 5 | `ROOM1_SPAWNS` to `ROOM4_SPAWNS` |
| `corridor1` to `corridor4` | 6, 5, 4, 7 | `STEAM1_SPAWNS` to `STEAM4_SPAWNS` |
| `oracles1` to `oracles3` | 4, 3, 2 | `ordreOracle1` to `ordreOracle3` |

Rows that are commented out in the old class are not taken over. The guards of the gatekeepers and the followers of Kechi's captains are minions of
their leaders and stand in the data of those. The 37 places of the Coral Garden stay in its script, since chance picks the kind for each.

**Template 9,** all with `allowRandomWalk="false"` on the template, heading 0 where none is named:

| Group | NPCs |
| --- | --- |
| `start` | 22272 at (146817, 180335), (146741, 180589) |
| `hall` | 22273 at (147217, 180112), (148521, 180112), (148525, 180910), (147242, 180910); 22274 at (147217, 180209), (148435, 180910), (147242, 180819); 22272 at (148521, 180209) |
| `firstRoom` | 22264 at (147842, 179837), (147711, 179708), (147842, 179552), (147964, 179708) |
| `monoliths` | 32324 at (147800, 181150), (147900, 181215), (147900, 181345), (147800, 181410), (147700, 181345), (147700, 181215), in this order |
| `thirdRoom` | 22273 at (148765, 180450), (148995, 180190), (148995, 180705); 22274 at (148865, 180190), (148865, 180705); 22272 at (149090, 180450) |
| `symbolOfFaith` | 32288 at (147818, 179643) |
| `symbolOfAdversity` | 32289 at (147808, 181281), heading 16383 |
| `symbolOfAdventure` | 32290 at (148910, 178397), heading 16383 |
| `symbolOfTruth` | 32291 at (148911, 181940), heading 16383 |

All stand at the height -6117.

> 🤖 Machine decision, 2026-12-26: the monsters with a fixed kind and place go into the templates, as in Kamaloka; what chance decides stays in the
> scripts. Not validated by a human.

## 5. CrystalCaverns: the entrance

**The guide** (32281) stands outside at the entrance and inside as well. The first click opens `32281.htm` inside, and outside the page that is his
today, `data/html/default/32281.htm`. A script that answers a first click answers it everywhere, and it opens pages of its own folder only: the page
moves there as `32281-outside.htm`. Its two further pages stay where they are.

**The entry** is the talk (`Script CrystalCaverns`), `enterTogether` to (143348, 148707, -11972):

- `mayBegin` is `caverns.leadsAParty`;
- rules: `EntryRule.fromLevel(78)`, each has a Contaminated Crystal (`EntryRule.meeting`,
  `C1_S_ITEM_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED`), `EntryRule.near(1000)`. The entry asks for the lock itself, and locks with the
  entry, as the template says (`ON_ENTER`). The crystal is not taken here.
- A new run: everybody of the group reads `ScriptText.WELCOME_TO_CRYSTAL_CAVERNS`, and the guide appears at (143172, 148894, -11975), heading 0.

**The way.** `EmeraldSteam` on the page of the guide inside, while he `isSpawned()`: the group `beforeTheGates` appears, the door 24220021 opens, the
guide is gone. The other link of this page says `Script CoralGarden` from the task of the Coral Garden on.

## 6. CoralGarden

**It begins** with the talk at the guide inside, while he `isSpawned()`: the doors 24220024 and 24220025 open, he is gone, and at each of the 37
places of `HALL_SPAWNS` stands one of 22311 to 22317, by chance. With the last of them come Tears (25534) at (144298, 154420, -11854), heading 32767,
and two golems (32328) at (140547, 151670, -11813), heading 32767, and (141941, 151684, -11813), heading 63371.

**A golem** looks around every 2 seconds, the first time 2 seconds after it has appeared. What it is at lies on it: `ScriptState<Golem>`. A click on
it opens nothing.

| It is | At the next look |
| --- | --- |
| hungry | sees the nearest Crystal Fragment (9693) within 300: has seen it. None: 5 %, `AH_I_M_HUNGRY` in the shout channel of players |
| has seen one | remembers where it stands and goes to the fragment |
| on its way | the fragment is gone: goes back to where it stood. It has arrived (`Intention.ACTIVE`): eats it (`drops.takeAway`, `movements.stay`), and is there or hungry again |
| on its way back | has arrived: hungry again |
| there | nothing more |

What it is at names the fragment by its handle. It is there within 100 of (142999, 151671) or (139494, 151668), on the ground: the look of the skill
5441 for 1 millisecond. With the second golem the door 24220026 opens.

**A blow at Tears:**

1. Before that door is open: whoever strikes leaves the run for good, to (149361, 172327, -945) (`leave`).
2. With her images around her: a blow ends all of them, under the conditions of the old class.
3. Else one draw of 1,000:
   - below 40 % of her HP and the draw below 5: the party of the striker loses its targets (`scenes.loseTarget`) and ten images (25535) stand at her
     place with her HP, each after the one she hates most with a hate of 99,999;
   - else, once in the fight, below 15 % and the draw above 994, or below 10 %: nothing hurts her any more (`death.prevent`).

**The cure:** when every member of a party uses a Water Dragon Scale (the skill 2369) on her within 3 seconds (`JointUse`), she can be hurt again with
80 %. Who has no party is heard only as a game master, and then alone.

**Her kill** ends the way, once that door is open, with a Clear Crystal and the guide at (144312, 154420, -11855).

## 7. EmeraldSquare

It begins with the kill of Lohan (§3): he drops the Blue Coral Key (9698), and the group `square` appears.

| When | Then |
| --- | --- |
| the last of the square is dead | Tourmaline (22292) at (148202, 144791, -12235) |
| Tourmaline | Terod (22301) at (147777, 146780, -12281) |
| Terod | Tourmaline at (143694, 142659, -11882) |
| Tourmaline | Dolph (22299) at (142054, 143288, -11825) |
| Dolph | the trap 18378 at (143680, 142608, -11886), and `YOU_HAVE_FINALLY_COME_HERE_BUT_YOU_WILL_NOT_BE_ABLE_TO_FIND_THE_SECRET_ROOM` as a shout of it |
| the trap is disarmed | the door 24220001 opens, the group `secretRoom1`, and Lahm (32359) at (142110, 139896, -11888), heading 8033 |

One table; all have heading 0 but Lahm. Nobody sees a trap that is not found yet, so it has no viewers: its line goes to everybody inside as an
`NpcSpoke` in the channel `NPC_SHOUT` (`Replication.tell`).

**The other three secret rooms** open and close from the death of Dolph until Darnel appears; from then on each door stays as it is:

| Zone | Door | Group |
| --- | --- | --- |
| 20105 | 24220002 | `secretRoom2` |
| 20106 | 24220003 | `secretRoom3` |
| 20107 | 24220004 | `secretRoom4` |

- A player who comes into the zone of a closed door and has a Secret Key (9694) opens it, and one key is taken. The first time the room fills.
- When the one who has opened a door leaves its zone, the door closes.
- Which door is open, and by whom, is kept in the run: nobody else opens them.

**Darnel** (25531) appears when all four rooms are cleared, at (152759, 145949, -12588), heading 21592, and the doors 24220005 and 24220006 open. His
kill ends the way with a Blue Crystal and the guide at (152761, 145950, -12588).

## 8. SteamCorridor and BaylorsLair

### SteamCorridor

It begins with the kill of Provo (§3): he drops the Red Coral Key (9699), and the first corridor begins.

| Corridor | Group | Skill 5239 at level | Minutes | They come to | Behind it |
| --- | --- | --- | --- | --- | --- |
| 1 | `corridor1` | 1 | 5 | - | `oracles1`, the true one 32275; the door 24220022 closes |
| 2 | `corridor2` | 2 | 10 | (147529, 152587, -12169) | `oracles2`, the true one 32276 |
| 3 | `corridor3` | 4 | 20 | (150194, 152610, -12169) | `oracles3`, the true one 32277 |
| 4 | `corridor4` | 3 | 15 | (149743, 149986, -12141) | Kechi |

- The skill shows the time that is left. It is given to each member of the party who is inside, with the beginning of the corridor.
- **The time is over:** everybody inside stands at (144653, 152606, -12126) with the skill at level 1 anew, every NPC of the caverns goes (`clear`),
  and the first corridor begins again with its 5 minutes. The time is a `TimerScope` of the run, which the next corridor and Kechi cancel.
- **The oracles.** The first click opens `no.htm`, at a true one that is awake its own page. These three pages move from `data/html/default` into the
  folder of the script and name it in their link. A true one is healed with one of the skills 1011, 1015, 1217, 1218, 1401 and 5146: 15 % that it
  wakes, and the others behind this corridor vanish.
- **Going on** is the talk with one that is awake: `caverns.mayGoOn(leader, RED_CORAL)`, the next corridor, one Red Coral (9692) of each member, and
  all go there.

**Kechi** (25532) appears with the last monster of the fourth corridor at (154069, 149525, -12158), heading 51165. The time is off, the party loses
the skill 5239, the doors 24220023 and 24220061 open. She looks every second whether she is in a fight. From then on the two doors are closed, and
nine henchmen (25533) come after 60 seconds, and again after 120, 90, 60, 50 and 40 more, while she lives. They appear like summoned ones, at the nine
places of the old class, so they stay in the script. Her kill ends the way with a Red Crystal and the guide at (154077, 149527, -12159).

### BaylorsLair

**The guide behind a boss** (32280): his page `data/html/default/32280.htm` names `Script BaylorsLair` instead of `CrystalCaverns`. The talk begins
the fight, once in a run, for a party where each has the three crystals (`caverns.mayGoOn(leader, 9695, 9696, 9697)`). They keep them.

- The run lasts as long as it would have without the end of the way: `endIn` 90 minutes less `scope.age`.
- The members stand on a ring of 150 around (153571, 142075, -12737), at equal distances, and are held (`movements.hold`), each until the end of the
  scene, by a timer of their own.

**The scene,** one table, in seconds from the talk. The pictures are `CameraMoved` in widescreen: distance, yaw, pitch, travel and stay.

| At | |
| --- | --- |
| 30 | Baylor (29099) at (153572, 142075, -12738), heading 10800, paused; the camera 29120 at (153273, 141400, -12738), heading 10800: 700, -45, 160, 500, 15200 |
| 32 | ten Crystal Prison Guards (29104) on a ring of 300 around (153571, 142075, -12737), the number `i` at the angle `i * 0.618`; they do nothing |
| 32.2 | Baylor's gesture 1 |
| 43.2 | his camera: 500, -45, 170, 5000, 9000 |
| 51.2 | his camera: 300, 0, 120, 2000, 5000; his gesture 3 |
| 55.2 | his camera: 747, 0, 160, 2000, 3000; the look of his skill 5402 for 2 seconds |
| 57.2 | the camera goes, Baylor is free, the party is released, and each of them who is inside is thrown with a reach of 300 (`Flights.throwUp`), the summon too; the ten guards die |

**The fight** begins when he is in combat, asked every second.

- **An alarm** (18474) after 40 seconds, at one of the four places of `ALARMSPAWN`, heading 10800, paused and immobile, with
  `AN_ALARM_HAS_BEEN_SET_OFF_...` in the shout channel of players. With its kill the next one follows in 40 seconds, while he has more than 30 % of
  his HP.
- **Every 5 seconds** one draw of 100, and the first row that fits:

| HP | Asked | He does |
| --- | --- | --- |
| below 20 %, invincible less than twice, under neither 5224 nor 5225 | below 15 %, or the draw below 10 | casts 5225 and shouts `DEMON_KING_BELETH_GIVE_ME_THE_POWER_AAAHH`. It ends 30 seconds after the order, but for the second one when it was given below 15 %: that one lasts as long as the skill says |
| below 30 %, under neither | the draw above 50 | casts 5224 |
| any | the draw below 33 | casts 5229 at one of the party who is inside, by chance |

When the first condition of the first row fits and its second does not, he does nothing. "Twice" counts the casts of 5225 that have finished
(`castFinished`).

- **A Water Dragon Claw** (the skill 2360) of every member of a party within 3 seconds, while he is invincible, ends the invincibility, with the look
  of the skill 5480 for 4 seconds.

With his death, whoever killed him, the timers of the fight end.

**His kill:** the music `BS01_D`, the run closes in 5 minutes, `caverns.handOutShards`. A second later Parme (32271) stands at (153572, 142075,
-9728), one of the chests 29116 and 29117 where he has fallen, and the guide 32279 at (153572, 142075, -12738), Parme and the guide with heading
10800.

**The ways out:** `TeleportOut` at 32279 and 32280: to (149413, 173078, -5014) in the open world, the player stays a member. `TeleportParme` at 32279:
to (153689, 142226, -9750) inside. The first click on 32279 opens `32279-01.htm` for who is on quest 131, else `32279.htm`; both pages name
`BaylorsLair`.

**Not taken over,** since nobody can notice it: the timer `baylor_despawn`, which no line answers; the skills 5244 and 5245, which Baylor is given
with an alarm and never casts; the talk with 32279, for which no page has a link; the guide 32278, who appears nowhere; the map from an oracle to a
captain, which holds only `null`.

> 🤖 Machine decision, 2026-12-26: in the scene Baylor is paused by `NpcAi.pause` and the party held by `Movements.hold`, as in the scenes of Beleth and
> Frintezza, instead of paralysed. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the times of the scene are counted from its beginning and stand in one table, instead of each event setting the
> timer of the next, as in the other films. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the pages change the name of the script they call, instead of one script passing the links on. Not validated by a
> human.

## 9. DarkCloudMansion

**Entry** at Yiyen (32282), by the talk, to (146534, 180464, -6117). `mayBegin`: no party, not its leader, more than two
(`YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT`). Rules: `fromLevel(78)`, `near(1000)`. No lock. A new run begins with the first row:

| Row | What stands there | It is over when | Door that opens then | Symbol that appears then |
| --- | --- | --- | --- | --- |
| 1 | `start` | all are dead | 24230001 | - |
| 2 | `hall` | all are dead | 24230002 | - |
| 3 | `firstRoom` | all are dead | - | `symbolOfFaith` |
| 4 | `hall` | all are dead | 24230005 | - |
| 5 | `monoliths` | all six are touched in their order | - | `symbolOfAdversity` |
| 6 | `hall` | all are dead | 24230003 | - |
| 7 | `thirdRoom` | all are dead | 24230004 | - |
| 8 | the shadow columns | all seven walls are open | - | `symbolOfAdventure` |
| 9 | `thirdRoom` | all are dead | 24230006 | - |
| 10 | the samples of Beleth | the three true ones are found | - | `symbolOfTruth` |

One list of rows, and the run remembers the number of its row, its `Pack` and what the riddles need. A `Pack` answers "all are dead"; the riddles call
the next row themselves.

**The monoliths** (row 5). One of the 15 orders of `MonolithOrder` by chance: it gives each stone its number. The first click on a stone opens no
page:

- the number that is due: the look of the skill 5441 for 1 millisecond, and the next number is due;
- any other, also one that was right before: one of the seven rows of `GolemSpawn` by chance brings a golem (18369 or 18370), which does not wander. A
  stone has one golem at a time (`CalledNpc`).

With the last one the six stones vanish.

**The shadow columns** (row 8). Seven rows of five: 22402 at x = 148660 + 125 · column, y = 179280 - 125 · row, z = -6115, heading 16215, paused. Each
row takes one of the five patterns of `ColumnRows` by chance; a column with 0 is false and nothing hurts it.

- While a wall still stands: a column that is struck wakes and attacks whoever has struck it. A false one also calls one of 22272, 22273 and 22274 to
  the place of the player, with 12 %.
- The kill of a column of the row before the next wall opens that wall: 24230007 for the first, up to 24230013.

**The samples of Beleth** (row 10). Seven NPCs, 18371 to 18377, at x = 148720 + 65 · number, y = 182145, z = -6117, heading 48810, paused, not
wandering. One of the nine patterns of `Beleths` by chance says which three are true. As they appear a true one says one of the five lines of
`spawnChat` with 95 %, a false one with 67 %, in the general channel of players.

| When | Then |
| --- | --- |
| a true one is struck for the first time | one line of `successChat`; it is found; 1.5 seconds later it vanishes |
| the 1.5 seconds of any of them are over, all three are found and nobody has struck a false one | all vanish, row 10 is over |
| a false one is struck for the first time | the round is lost. It wakes and attacks whoever has struck it, with one line of `faildChat`. 4 seconds later each true one says one of `decayChat`, half a second after that all that nobody has struck vanish |
| the kill of one is told in a lost round | all that nobody has struck vanish, and the true ones. When all seven are gone or dead, seven new ones appear 6 seconds later, with a new pattern |
| the kill of one is told, the three are found and the round is not lost | all vanish, row 10 is over |

The kill of anything but a sample counts for nothing here, unlike in the old class (§11).

The timers belong to the run (`scope.timers`), since the body of a dead sample goes before some of them. What a sample is (true, struck, gone) lies on
it. How many of the true ones are found belongs to the run: a sample that has vanished is no longer among the NPCs of the reflection.

**The Symbol of Truth** (32291). The first click opens its page, which moves from `data/html/default` into the folder of the script, and gives a
Contaminated Crystal (9690) to who has none. The talk is the way out, for good, to (139968, 150367, -3111). With the last player inside the mansion
closes: `closeOnceEmpty` before `leave`, when `playersInside` is that player alone.

## 10. The Water Dragon Scale

Tears cannot be hurt any more below 10 % of her HP at the latest, and only the scales of the whole party end that (§6). The client says where they
come from: "You may find Water Dragon Scales in the Chromatic Highlands" (`32288.htm`). There whoever saves the kindred of a Dark Water Dragon is
rewarded with what the NPC 18485 drops (`DarkWaterDragon.KINDRED_WITH_THE_REWARD`), and the data give 18485 no drop list. No other monster and no quest
gives a scale, only the shop of the custom community board sells it, where a server has switched that on. So Tears cannot be slain, and nobody gets the
crystal that opens the way to Baylor (l2nx/nx-l2#938).

**The repair:** 18485 gets a drop list with one Water Dragon Scale (9691), always. The script of the dragon hands it out already.

- The fight with Tears stays as it is.
- The Water Dragon Claw (9700), which nobody drops either, is not needed: Baylor's invincibility ends by itself.

> 🤖 Machine decision, 2026-12-26: this one repair is a part of the conversion, instead of an issue for later: the Coral Garden and Baylor cannot be
> finished without it. The source is repaired, instead of an invulnerability of Tears that ends by itself. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: one scale for each kindred that is saved, with certainty. The data and the pages name neither a number nor a chance.
> Not validated by a human.

## 11. What players notice

**Both dungeons,** the rules of the common entry (spec 015 §2):

- Who is in another occupied run keeps the whole party out; a run that everybody has left keeps nobody out.
- When several reasons keep a party out at once, another one may be named first. At the mansion the whole party reads the reason, no longer the leader
  alone, and a game master who leads a party is not asked for level and distance.
- The leader goes first, the other one or the others follow in turns. Whoever is brought somewhere inside stands exactly at the place, no longer up to
  50 units beside it.

**The Crystal Caverns:**

- **The kindred of Fafurion gives a Water Dragon Scale,** so Tears can be slain (§10).
- When the time in the steam corridor is over, everybody inside is taken back, not only the party that has begun the corridor.
- When Lohan and Provo fall within the same 2.5 seconds, Lohan's way is open, whoever fell first.
- The line of the trap is heard by everybody inside, not only near it.
- Who leaves the lair during the scene can move at the end of the scene; today only a new login helps.
- The party loses its targets when the scene begins, and may use items while it lasts.
- The guide behind Baylor offers the way to Parme to who has taken quest 131, not to who has only been asked about it.
- With the death of Baylor his alarm and his moves end at once; before, an alarm or his shout could still come over his body.
- When a game master leads a party in, the other members are asked for level, crystal, distance and lock; today the whole party goes in unasked.
- The guide outside also shows his page to the holder of a cursed weapon; today he shows them none.

**The Dark Cloud Mansion:** in the room of the samples of Beleth only the kill of a sample counts, no longer that of a monster left over from an
earlier room.

## 12. What goes

- `CCWorld`, `CrystalGolem`, `DMCNpc`, `DMCRoom`, the maps, arrays and constants the tables and templates replace, the commented rows.
- `RaidersOfBaylorTest`: the test of `BaylorsLair` plays the same.
- With the last group: `SkillSource.SCRIPT`, which only the old class used.
- Nothing else in the server: other old scripts still use `InstanceScript` and `Quest.addTrap`.

## 13. How the old behaviour is kept

The recorder of the runbook plays quests only. The scenes on the started server play both dungeons from the entrance to the end today, each way and
the two ends; they ask the old scripts by the old API and follow in the last group, with the same outcomes. For the tasks the outcomes are read from
the old class **before** a part is replaced, and the test of the part pins them with `ScriptPlay`. Where the tables above and the old class disagree
the class is right, and the task says so.

| Test | Pins |
| --- | --- |
| `PackTest` | the last one of several; one killed twice; a stranger; an empty pack; a second `add` |
| `DisarmedTrapTest`, `SpawnsTest` | a disarmed trap is told, a sprung one is not; the trap has no owner and no end |
| `DropsTest`, `ScenesTest`, `FlightsTest`, `ReflectionScopeTest` | the nearest of two items, none of another kind or too far away; what a player and a summon lose; the landing place, with the numbers the effect `ThrowUp` reckons today; the age |
| `CrystalCavernsTemplateTest`, `DarkCloudMansionTemplateTest` | every NPC of every group with place and heading, against the old arrays; times, exit and doors as before; no group `general` |
| `CavernsTest` | each refusal with who is named; the crystal and the shard for who is inside, for who is not, without a Contaminated Crystal, with a full bag, without a party |
| `SteamCorridorTest` | each corridor with its time, skill and place; the time that runs out in each of them, twice in a row; a run beside it keeps its own time (from `RunsSideBySideTest`); the oracles at 15 % and with each skill; without coral; the waves of henchmen; Provo with Lohan alive, dead and gone |
| `EmeraldSquareTest` | the guards in their order; the trap; each room with and without a key, a second player in the zone, the opener who leaves; Darnel only with the last of all four rooms; Lohan with Provo alive and dead |
| `CoralGardenTest`, `JointUseTest` | a golem over two fragments, one that is taken away, both places at their border; the kick before the door; the images and what ends them; each border of HP and draw; the cure at 80 % by one, two and nine, too late, and by a game master |
| `BaylorsLairTest` | each crystal that is missing; once in a run; the time that is left; the scene picture by picture; who left the game or the lair meanwhile; the alarm; each row of the fight at its borders; the claws; the end; each way out |
| `CrystalCavernsTest` | each refusal, the welcome, the guide inside and outside, the choice, a click on a guide who has gone |
| `DarkCloudMansionTest` | the ten rows; one, two and three players; the stones in and out of their order and a second golem; the columns with every pattern, a false one at 12 %; the samples: three true ones, a lost round with one and with two false ones, a false one struck after the third true one; the crystal once; the last player closes it |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`: the last number that hits and the first that misses.
- **Zones and traps** are no part of `ScriptPlay`, which is not changed: the tests tell them to the listeners themselves, as `WarpgateTest` does.
- **Shared tests:** the case of the steam corridor leaves `RunsSideBySideTest`, the case of the mansion leaves `FightsToTheEndTest`; both compile only
  against an old script.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen list of old scripts** is not touched by a task: fewer violations than listed are allowed. The last group cleans it.

> 🤖 Machine decision, 2026-12-26: no delta specs, since no rule of the game changes. Not validated by a human.

## 14. Cost on the world loop

- **An entry** moves the leader at once and up to eight others in turns.
- **A group** of up to 44 NPCs appears in one pass, as today.
- **Timers:** two golems look every 2 seconds for an item within 300, until they are there; the steam corridor has one timer for the run instead of
  one for each member; Kechi and Baylor ask themselves one question a second until their fight begins, Baylor one every 5 seconds in it.
- **A kill** in a room is one look into a set of handles.
- **Nothing grows with the players online** but the entry itself, which looks for the run of a player among the open ones, as for every dungeon.

## Open questions

None.
