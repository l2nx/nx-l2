# Design

Twelve tasks, one for each file that is wrong. Each repair sits where the fault is and adds no type. Each has a test that is red before it.

## 1. Lairs and visits

### 1.1 The time to come back into a boss lair (#911)

**Wrong.** `BossZone.allowPlayerEntry` lets a character in with a short time to arrive (`BossZone.java:264`): 30 seconds for the lair of Valakas and the chamber of
Beleth. Who leaves the game inside gets the time of the lair instead, `InvadeTime`, 30 minutes for both. Only `onExit` sets it (`BossZone.java:120`), and
`ZoneType.removeCharacter` calls `onExit` only for who is on the list of the zone (`ZoneType.java:331`).

A player goes through the Heart of Volcano and loses the connection while the client still loads. The position is the lair already, but no zone knows the character
yet. The 30 seconds stay. Who comes back two minutes later is put out (`wayOutAtEntry`, `BossZone.java:206`), though who loses the connection a moment later, inside,
has 30 minutes.

**Repair.** `Player.leaveWorld` takes the character out of all zones of the region it is in (`Player.java:2260`, `ZoneRegion.removeFromZones`). It asks every zone of the
region, also one that does not hold the character. So `BossZone` overrides `removeCharacter`: after the parent has done its part, a player who

- has left the game (`!isOnline()`),
- stands within the lair by its coordinates (`isInsideZone`), and
- is admitted at this moment (`isAdmitted`),

gets the entry until `gameMillis() + timeInvade`. The branch in `onExit` stays: who has been inside for a while has an entry
that has run out, and gets the time of the lair all the same. `BossZone` is
`@SingleWriter`: the method begins with `WorldPartition.assertOwner()`, as all public ones.

Who is online and only walks past costs one question more.

> 🤖 Machine decision, 2026-12-26: the time is set when the player leaves, instead of being worked out from the last access at the entry. A player who was let in, never
> arrived and has been online ever since would look the same there. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: an entry that has run out before the connection is lost stays run out. The zone would have sent this player away on arrival.
> Not validated by a human.

**Test.** `BossZoneArrivalTest` (new, beside `BossZoneTest`, whose `bossZone()` it can use), with `InvadeTime` of 30 minutes and a server that has been up for longer:

- let in for 30 seconds, leaves the game before it arrives, comes back after ten minutes: `wayOutAtEntry` is `null`. Red before;
- the same after 31 minutes: the place before the lair;
- the 30 seconds are over when it leaves the game: the place before the lair;
- let in, leaves the game elsewhere, outside the lair: the 30 seconds count;
- nobody let it in: the place before the lair.

### 1.2 The empty nest of Sailren

**Wrong.** `Sailren.checkActivity` ends a raid after ten minutes without a blow only while a player is in the nest (`Sailren.java:173`). A party dies, everybody goes to the
village, and the condition is never true. The raid goes on until `LONGEST_RAID`, 3,200 seconds after its beginning. Until then the Shilen's Stone Statue refuses every
party with page `32109-05`: "There is another brave party fighting against Sailren right now, so I cannot teleport you into the nest. When they return, I will
teleport you." They have returned, and the nest is shut.

**Repair.** The question for players inside goes. Ten minutes without a blow end the raid, whoever is there. `end` sends the beasts away.

> 🤖 Machine decision, 2026-12-26: the ten minutes hold for an empty nest too, instead of an end at once. In the first minutes the party may still load, and the first
> beasts come after a minute. Not validated by a human.

**Test.** `SailrenTest`:

- nobody is in the nest and nobody strikes: after twelve minutes (the check comes every two) the beasts are gone, and the next party is let in. Red before;
- after nine minutes the statue still refuses;
- somebody strikes in the eighth minute: after twelve minutes the raid goes on.

`raid_shouldHaveFiveMinutesToLeave_howeverLateSailrenDies` lets 49 minutes pass without a blow and without anybody inside. It gets blows of a player of the lair in
between. The scenes `RaidsOnSailren` of the started server strike at least every five minutes and stay as they are.

### 1.3 A film for a crowd (#975, point 3)

**Wrong.** Twice a week `Lindvior.flyPast` collects every player within 4,000 units of the camera at the Keucereus base (`Lindvior.java:133`) and shows all of them the film by one
call, `scenes.forPlayers(watchers).movie(...)` (`Lindvior.java:138`). `Scene.movie` plays it for one after the other in the same pass (`Scene.java:54`). For each player that
is a stopped attack, a stopped move that those around are told of, and a message. The work grows with the crowd, and the world waits for it.

**Repair.** `Scene.movie` gives each player the film as a piece of its own: `MassWork.run(Kind.CROWD, player, ...)`. While the world loop has time for
it and nothing else of this kind waits, a piece runs at once, so a film for one player or a party starts as today. The queue of `Kind.CROWD` is one for the whole server
(`MassWork.java:362`). While another crowd moves, a castle that is emptied for example, the film of one player waits behind those pieces too and starts some moments after
the call. None of the seven scripts that show a film needs it to have begun when the call returns. `Lindvior` stays as it is.

> 🤖 Machine decision, 2026-12-26: in `Scene`, instead of in the script. A script of the new API may not call `MassWork`: `ScriptRules.SCRIPTS_TAKE_SERVICES` refuses calls
> to the package `partition`. And every later film for a crowd has it too. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: nobody is asked again when the turn comes. It is a matter of moments, and `Movies.play` holds the film back for one who is
> loading. Not validated by a human.

**Test.** `SceneMovieTest` (new, beside `ScenesTest`), with `BusyMassWork`: another crowd has taken the share of the interval; a film for three players has started for none of
them, and after `end()` for all three, once. Red before. `ScenesTest` stays green: without a crowd all see it at once.

**Noticed.** Two scripts teleport a fixed time after the call, so while a crowd moves the teleport can come a moment before the end of the film. The Ice Queen's Castle sends
the watchers of its last film out after 24 seconds (`IceQueensCastle.java:194-196`), and quest Q00192, Seven Signs, Series of Doubt, brings its player beside Croop after 32
(`Q00192_SevenSignsSeriesOfDoubt.java:157-163`). Both stay as they are.

## 2. Dungeons

### 2.1 Pailaka, Devil's Legacy: the way back

**Wrong.** Zone 20109 lies at the water north of the entrance. Who comes into it is brought back to the entrance a second later. The event `TELEPORT` calls
`player.teleToLocation(TELEPORT)` (`PailakaDevilsLegacy.java:211`). This location carries the instance 0, as every `Location(x, y, z)` does, and
`Creature.teleToLocation(ILocational)` hands it on. The player stands at the same coordinates in the open world: an isle
without Lematan and without a way on. The survivor who lets in is in the town of Giran.

**Repair.** The event teleports with `teleportPlayer(player, TELEPORT, world.getInstanceId())`, as the entry of the dungeon does (`PailakaDevilsLegacy.java:368`), and only a
player who is still in this run (`player.getInstanceId() == world.getInstanceId()`). Within the second a scroll of escape can end, and #953 is about just that.

**Test.** `PailakaDevilsLegacyTest` (new), the script as a mock with real methods as in `RunsAfterALogoutTest`:

- the player enters the zone and the timer fires: a teleport to the entrance with the instance of the run. Red before;
- the player is in the open world by then: no teleport. Red before.

### 2.2 The Urban Area of Hellbound

**Wrong, the prisoners.** A Native Prisoner is petrified when it appears, by skill 4616 with an `abnormalTime` of 360 seconds. One timer, "rebuff", puts the petrification
on again after 357 seconds (`UrbanArea.java:212`), and nothing starts it a second time. So at the latest 717 seconds after the beginning of a run of 30 minutes the prisoner
stands there free, though Amaskari lives. A click opens page `32358-02`, "the released native prisoner pulls himself together", without the link "Break the magical
restraints" of `32358-01`. The party cannot free it, and the 10 points of trust are lost.

The event itself says until when: it puts the petrification on as long as Amaskari is not dead (`UrbanArea.java:165`).

**Repair.** The timer repeats: `startQuestTimer("rebuff", 357000, npc, null, true)`. Who frees the prisoner cancels it, as today, and it ends with the NPC.

**Wrong, the refusal (#983).** `IN_ANOTHER_INSTANCE_ZONE` is sent with the name of the member (`UrbanArea.java:344`), and its text has no place for one.

**Repair.** It is sent without a parameter: `MessageShown.of(...)`, as `ReflectionEntry` does for all the converted dungeons.

> 🤖 Machine decision, 2026-12-26: one task for both, instead of two. They are in one file, and each is a line. Not validated by a human.

**Test.** `UrbanAreaTest` (new):

- a prisoner appears, and 25 minutes pass: it has been petrified again every 357 seconds. Red before. A click then opens `32358-01`;
- Amaskari dies: it is not petrified again;
- the prisoner is freed: 10 points of trust, and it is not petrified again;
- a member belongs to another run: the party is told `MessageShown.of(IN_ANOTHER_INSTANCE_ZONE)`. Red before.

`EntryOfAPartyTest` and `WayOutOfARunTest` name `UrbanArea` too. They ask nothing of this and stay as they are.

### 2.3 The guards of the Sanctum of the Lords of Dawn

**Wrong.** A guard that notices a player starts the timer "teleportPlayer" of two seconds (`SSQSanctumOfTheLordsOfDawn.java:255`). The event looks for the run of the guard and
teleports the player with `player.getInstanceId()` (`:113-151`). Whose scroll of escape has ended within the two seconds is in a village by then, in no instance,
and is taken from there to the coordinates of a corner of the Sanctum in the open world, where nothing is.

**Repair.** The player is teleported only when its instance is that of the guard. The rest of the event stays: the guard says its line, forgets the player and
goes on its round.

**Test.** `SSQSanctumOfTheLordsOfDawnTest` (new):

- a guard of each of the four groups catches a player who is in the run: the teleport to the corner of its group, in this instance;
- the player has left: no teleport. Red before. The guard goes on its round.

`ReadyForTheNextTest` holds the round of the guard and stays green.

### 2.4 The Four Sepulchers

**Wrong, the weight.** Before a party enters, `tryEnter` asks each member for the quest, for the pass and for the weight of the bag. The first two ask the member, the
third asks the leader each time (`FourSepulchers.java:576`) and tells the member (`:577`). A member with too much weight gets in. When the leader carries too much, the
first member of the list reads that their bag is full, and the party does not learn who is meant.

**Repair.** `mem.getWeightPenalty()`.

**Wrong, the charms.** Four Charms of Corner stand in the fourth room, each for an effect that lies on the whole room. Charm 18196 ends the zone with skill 4146, "Decrease
P. Def.", and says "The P. Atk. reduction device has now been destroyed." Charm 18197 ends the zone with skill 4145, "Decrease P. Atk.", and says "The Defense
reduction device has been destroyed." (`FourSepulchers.java:211-212` with `:221-222`). The party reads that the effect is gone that it still has.

**Repair.** The two skills change places in `FourSepulchers.java:211-212`: 4145 for charm 18196, 4146 for charm 18197. The two lines stay. The third charm is right. The
fourth keeps its `TODO`: the client has no line for it.

> 🤖 Machine decision, 2026-12-26: the two skills change places, instead of the two lines. The source is the data of the NPCs: the parameter `AreaName` is
> `conquerors_weakness` for charm 18196 and `conquerors_pddown` for charm 18197 (`data/stats/npcs/18100-18199.xml:5265`, `:5315`). "pddown" is the reduction of P. Def., so
> 18197 is the Defense device, as its line says, and 18196 is that of P. Atk. The zones of the same names hold the two skills the other way round: `conquerors_weakness` has
> 4146 and `conquerors_pddown` has 4145 (`data/zones/effect.xml:259`, `:270`), and so have those of the other three sepulchers. No code looks a zone up by this name, the
> script finds it by its skill. The zones of a room lie over each other, so for the players both repairs are the same. `effect.xml` stays as it is. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: only the member with too much weight is told, as today. The client's text says "your inventory", and the manager has no page for
> it. Not validated by a human.

**Test.** `FourSepulchersTest`:

- a member carries too much: nobody is teleported, no pass is taken, and this member is told. Red before;
- the leader carries too much: the leader is told, and no other. Red before;
- a charm dies in a room with all four zones, and only the zone of its effect is off: for 18196 that of 4145 with the line about P. Atk., for 18197 that of 4146 with the
  line about Defense (both red before), for 18198 that of 4148 with the line about poison.

### 2.5 The refusal of the Ice Queen's Castle (#983)

**Wrong.** A player below level 82 who asks Jinia for the way in is told "C1's level does not correspond to the requirements for entry" without a name
(`IceQueensCastle.java:144`), so the text has a hole.

**Repair.** The message names the player. `EntryRule.fromLevel(LEAST_LEVEL).refusalOf(player, player)` gives it as all the other dungeons have it, and `null` for who may
enter.

**Test.** `IceQueensCastleTest.jinia_shouldAskForTheLevel_onlyWhenTheRunBegins` holds the message without a name today. It asks for the one with the visible
name. Red before.

### 2.6 A rift room without a place (#977)

**Wrong.** `DimensionalRift.xsd` lets every room leave out `teleportX`, `teleportY` and `teleportZ`, because nobody is teleported into the zone of the rift (area 0, room 1). The load
asks only whether area 0 has the rooms 0 and 1 (`DimensionalRiftData.java:72-77`). Without a place `DimensionalRiftManager` takes that of an empty `SpawnPoint`
(`DimensionalRiftManager.java:84`), so who is sent to the waiting room is sent to 0, 0, 0. The same holds for a room of the areas 1 to 6, where a party lands.

Without `teleportX` the other two are dropped in silence. With `teleportX` alone the load fails, but the message names neither area nor room
(`RiftRoomTemplate.java:35`).

**Repair.** `DimensionalRiftData.parseDocument` counts the three attributes of each room before it builds it:

- all three: fine;
- none: fine for area 0, room 1, and refused for every other room;
- one or two: refused, for each room.

The exception names area and room, and `IXmlReader` puts the file before it, as for a room that is missing.

> 🤖 Machine decision, 2026-12-26: the rooms of the areas 1 to 6 too, though the title of the issue names the waiting room only. Its expected behaviour is about every room
> that players are sent to. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the check in the load, instead of the schema. XSD 1.0 cannot say that an attribute depends on another. The comment in the schema
> is right already. Not validated by a human.

**Test.** `DimensionalRiftDataTest.ParseFile`: refused are area 0, room 0 without a place (red before), a room of area 1 without one (red before), and a room with one or two of the
three numbers, each with area and room in the message (red before). The two cases about a room that is missing give their room 0 a place, or it would be refused for
another reason. That area 0, room 1 is taken without a place has a test already: `load_shouldLeaveTeleportNull_whenRoomIsRiftBounds` reads it from the shipped file, where every
other room has all three numbers. `ParseFile` gets no scene with a file that is taken: it parses with the shared `DimensionalRiftData.getInstance()`, and such a file would
replace the rooms that the other tests read (`DimensionalRiftData.java:78`).

## 3. Data of the world

### 3.1 The chamberlain of Oren

**Wrong.** The clan that owns Oren buys the teleports of the second level, and a member asks Brasseur for the "Ancient Battleground" for 500 adena. `35226.xml:12` has the
place 118509, 4779, -4000. The teleporters of six fortresses have the same name with 118509, -4779, -4000: Bayou, Narsell, Western, Dragonspine, Antharas and Ivory. The minus of `y`
is lost, and the player lands 9,558 units away, outside the battleground.

**Repair.** `y="-4779"`.

**Test.** `ChamberlainTeleportPlacesTest` (new) reads the lists with `TeleporterData`: the Ancient Battleground of Brasseur (NPC 35226, list `OTHER`, place 7, which
page `35226-t2.html` names) is that of the fortress Ivory. Red before.

### 3.2 Six monsters off the ground

**Wrong.** `Spawn` puts a monster on the ground only when the ground is less than 300 units away (`Spawn.java:267`). Six rows are farther off, so nobody sees or
fights these monsters, and they count as spawned:

| File and line | Monster | Height | Its neighbours |
|---|---|---|---|
| `17_23.xml:6` | Vuku Orc Fighter (20017) | -35924 | -3588, -3602 |
| `18_22.xml:69` | Ol Mahum Guard (20058) | -29200 | -2851 to -3085 |
| `24_21.xml:602` | Bloody Karik (22854) | -776 | -5472 |
| `24_21.xml:626` | Bloody Karik (22854) | -776 | -5256 |
| `24_21.xml:699` | Bloody Karinness (22856) | -776 | -5256 |
| `24_21.xml:706` | Bloody Karinness (22856) | -776 | -5256 |

The first two are slips with a digit too many: -3592 and -2920. No other height of `data/spawns` lies below -16,000. The other four are in the Lair of Antharas. More than
ninety of their kind stand there, all between -3,480 and -5,472, and nothing else in this file stands above -2,500.

**Repair.** -3592, -2920, -5472, and -5256 three times. The ground itself does the rest.

> 🤖 Machine decision, 2026-12-26: the height of the pack around each of the four, instead of another floor or no monster at all. The places are in the middle of their
> packs, 228 to 503 units from the next one of their kind. Not validated by a human.

**Test.** `SpawnHeightsTest` (new) reads the files below `data/spawns` as `NpcTemplateTypeTest` reads those of the NPCs:

- every spawn with a height of its own lies between -16,384 and 16,383. Red before for two;
- every Bloody Karik and Bloody Karinness of `24_21.xml` stands below -3,000. Red before for four.

### 3.3 The landing zone of the Keucereus base

**Wrong.** A player in a flying transformation may end it only in a landing zone (`ConditionPlayerCanUntransform.java:53`). The fourth corner of `14_25_keucereus alliance base_1` is
-186731, 186731 (`landing.xml:16`): the number of X stands in Y too. The other three corners lie at Y 245594 to 246967. So the zone is a sliver that reaches 58,000 units over
the sea, and there the transformation ends in mid-air instead of the answer "You are too high to perform this action."

`14_25_keucereus alliance base_7` is the same ground with the right corner: -186731, 246909. The other zones of the base are in the file twice too.

**Repair.** `Y="246909"`.

> 🤖 Machine decision, 2026-12-26: the corner is corrected, instead of the zone going because `base_7` covers it. The other doubles stay as well. Not validated by a human.

**Test.** `LandingZonesTest` (new) reads `data/zones/landing.xml`:

- the corners of `base_1` are those of `base_7`. Red before;
- no landing zone is longer than 5,000 units along X or Y. Red before for this one alone: the next has 3,709.

## Open questions

None.

## What the review of the delivery changed

**The film of a crowd (§1.3).** For up to nine viewers the film begins at once, only for more it goes in turns. The Disciples' Necropolis shows one film after
another and asks each second whether the first is still seen; a film that waits its turn is not seen yet, and the last one would have been lost (#965).

> 🤖 Machine decision, 2027-01-01: the size of a party as the border, instead of a single viewer: Jinia's party leaves the castle 24 seconds after its film
> has been asked for. Not validated by a human.
