# Design

Ten tasks, one for each behaviour. Each repair sits where the fault is and adds no type. Each has a test that is red before it, and is designed on the
code that the changes before it leave.

## 1. A castle that is given up (#972)

**Wrong.** A clan holds one castle. When it wins another, `Castle.applyOwner` sets the owner of the first to 0 and saves it. Nothing else happens to
that castle. Its territory keeps the clan as its owner: the NPCs of the town stay, and the list of territories, the growth of clans and the Mercenary
Captains name it, until a new owner comes or the server restarts.

**Who gets there.** A clan with a castle cannot register for another siege. It can have registered for two sieges on different days before it won the
first; the shipped schedule has all of them on a Sunday. A game master gets there with `//setcastle`.

**Repair.** `applyOwner` calls `held.removeOwner(clan)` in place of the two lines. This is the way of a castle that loses its owner by a game master. It
tells the territory, and it ends what else hangs on the castle. The castle is still saved together with the clan (`saveWithResidence`). After it
`applyOwner` gives the clan its new castle, and `setOwner` gives the members its skills, as today.

`//setcastle` writes into the log of the game masters who loses circlets. When the clan of the target gives up another castle, the command says it for that
clan too, with `tellOfTheCirclets`.

**What the members see.** Nothing of the moment without a castle. The clan window and the change of their stats are told at the end of the pass, the list
of skills a little later, all with the new castle in them. The skills of the first castle go today too, for those of the new one take their place.

> 🤖 Machine decision, 2026-12-26: the whole `removeOwner`, instead of one more line for the territory. The castle has no owner in both cases, and a
> second list of what goes with it would miss the next thing. Not validated by a human.

**Test.** `CastleTest`: a clan that holds a castle becomes the owner of another: the territory of the first has no owner, its functions are gone, and
the clan has the new castle. Red before. `setOwner_shouldReleaseTheCastleTheClanHeldInOneSave_whenTheClanOwnsAnother` asks for the same as today. Its
`ClanTable` has to know the winner now, for `removeOwner` finds the clan by the owner of the castle. `AdminValueLinesTest`: `//setcastle` for a clan
that holds another castle: the line about its circlets. Red before.

**Cost.** The walks over the members of one clan that the clan which loses the castle has too, and a handful of NPCs that leave the town.

**Noticed.** The managers and the captain of the first territory leave its town. The castle has neither functions nor manor plans, and its circlets go
when the setting `takes-circlets-back` says so.

## 2. The territory war and the castle siege (#973)

Designed on the `TerritoryWarManager` and the `Siege` that `nx-l2-970-bug-repairs-7` (§1) leaves.

### 2.1 A war in its last second

**Wrong.** `takeUp` asks at the start of the server whether the time of a war is over. When it is not, `ScheduleStartTWTask` runs a second later. If the
time has run out in that second, the task has no branch for it. No war begins and none is planned until the next restart. The same happens to a war that
the server went down in: its row stays "under way".

**Repair.** The task gets this last branch. It does what `takeUp` does with a war whose time is over:

- the server went down in the war (`interrupted`): `endMissed`;
- otherwise `planTheNextWar`. The channel is not open yet.

> 🤖 Machine decision, 2026-12-26: the branch in the task, instead of a start without the pause of a second. Every date of a war is set with
> this pause (`setTWStartTimeInMillis`). Not validated by a human.

**Test.** `TerritoryWarManagerTest`: the server comes up half a second before the end of a planned war: a second later no war runs, nobody is
registered, and the next one is ahead. Red before. The same for a war the server went down in: its end is told once, `warRows` holds none that is under
way, and the next one is ahead. Red before.

### 2.2 The countdown to the beginning

**Wrong.** The timers count game time, and the beginning is a moment of the wall clock. `ScheduleStartTWTask` compares raw milliseconds. A step that
finds one millisecond too much is taken for the one before it, and tells its message twice.

**Repair.** The time that is left is rounded to the nearest second before the task asks for the step, as `ScheduleEndTWTask` does. That holds for the
question whether the channel closes too. The steps, their messages and the delays to the next step stay.

> 🤖 Machine decision, 2026-12-26: the nearest second, instead of remembering what has been told. The end of a war and the end of a castle siege were
> decided so. Not validated by a human.

**Test.** `TerritoryWarManagerTest`: a war is planned for three hours later, and its beginning moves by a millisecond after each step. The end of the
registration, 20, 10, 5 minutes and 1 minute, and the beginning are told once each. The channel opens with the 20 minutes and stays open. Red before. Steps
that come 40 milliseconds late say the same. With one owned castle and the last step a millisecond early no war begins, and the next one is planned a
second later at the latest.

**Noticed.** A war can begin up to half a second early.

### 2.3 A castle or a fort in the middle of its own siege

**Wrong.** The beginning of a war repairs and shuts the gates of each castle and fort of a territory with an owner, takes over the zone and brings the NPCs
of the territory, whatever goes on there. The end switches the zone off, and repairs and shuts the gates of the castle again; those of a fort in its own
siege it leaves alone already (`resetGatesAfterTheWar`). Then the siege goes on in a zone that is no battlefield. Between the two, the death of the
catapult, which stands in the fort, opens all gates of the castle.

The end of a siege does all of this by itself (`Siege.finish`, `FortSiege.finish`): the gates are whole and shut, and the zone is off.

**When they meet.** A game master begins one of them by a command, or the settings make one longer. With the shipped schedule it can happen once in a new
world: a war that is planned while no castle has an owner begins on a Sunday at 22:00, when the evening sieges end.

**Repair.** One rule for castles and forts: a residence whose own siege is in progress (`getSiege().isInProgress()`) is left alone.

- The beginning leaves out all it does with it: NPCs, gates and zone.
- The end leaves out its gates and its zone. The question of `resetGatesAfterTheWar` moves up and covers both, for both kinds. The NPCs of the territory
  go in any case: a siege can begin in the middle of a war.
- `territoryCatapultDestroyed` does not open the gates of such a castle. The catapult counts as destroyed, and the NPCs of the castle leave, as today.

> 🤖 Machine decision, 2026-12-26: the castles too, though the issue names only the forts. The war does the same to both, and at a castle its end does
> more harm. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the residence stays out of the whole war, instead of joining it when its siege ends. The end of the siege puts it at
> rest, and nothing tells the war of it. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the NPCs of the territory do not come either, instead of standing between both sides. In a fort they have the places
> of the commanders. Not validated by a human.

**Found by the review of the delivery.** Three things follow from the rule:

- The siege the server went down in counts as well (`isUnderWay`): after a restart the war is taken up a moment before the sieges are.
- The gates of such a castle or fort are left out of the ruins a war stores and restores.
- At the end of the war whoever stands in the zone of the siege gets the side of that siege (`SiegeSides.sideChanged`); until then the war hid it.

**Test.** `TerritoryWarManagerTest`, each case for a castle and for a fort:

- the siege is in progress when the war begins: no NPC of the territory comes there, the gates are not touched, and the zone keeps the state and the
  siege it has. The other residence of the territory and the other territory are in the war. Red before;
- the siege begins in the middle of the war: at the end the NPCs leave, the gates are not touched, the zone stays active and belongs to the siege. Red
  before.

For the castle alone: the catapult dies during its siege: no gate opens. Red before. Without a siege all of them open.

`place` in this test gives its castles a siege, as it gives one to the forts.

**Noticed.** The tasks of a war that need the NPCs of this castle or fort cannot be done in this war. The ward of the territory stands in its place and can
be taken, as before.

### 2.4 A clan flag that dies

**Wrong.** A dead clan flag leaves the list of the war, and its body stays until it decays. A game master can revive it with `//res`. The end of the
war does not know this flag, so it stands until the restart.

**Repair.** `removeClanFlag` deletes the flag it takes off the list, as it does with a dead outpost and as `SiegeClan.removeFlag` does in a siege.

> 🤖 Machine decision, 2026-12-26: no body is left, instead of a revived flag that the war takes back. An outpost and the flags of all sieges go so. Not
> validated by a human.

**Test.** `SiegeFlagTest`: the flag dies: it is gone from the world, and the outpost of the clan stays. Red before.

**Noticed.** A destroyed flag vanishes at once.

### 2.5 The countdown of a castle siege that ends early

**Wrong.** `Siege.ScheduleEndSiegeTask` plans itself again and nobody keeps the timer. When a siege ends early, the timer stays. It does nothing unless
another siege of the same castle runs when it fires. Then it goes on beside the timer of that siege, and each later message comes twice.

**Repair.** `Siege` keeps the timer, as it keeps the one for the beginning: `open` and `scheduleNext` store it. `endSiege` cancels it as soon as it ends a
siege. `endMissed` ends a siege that never had one.

**Test.** `SiegeTest`: a siege ends a minute after its beginning, another one of the same castle begins, and its time passes: each step is told once.
Red before.

**Noticed.** While the last enemies leave after the end, no countdown is told any more.

## 3. The two commands for a date (#973)

### 3.1 `//territory_war_time`

Designed on the `AdminTerritoryWar` that `nx-l2-970-bug-repairs-7` (§2) leaves.

**Wrong.** `month`, `day`, `hour` and `min` without a number, or with a word, end in an exception. The page `territorywartime.htm` has a button for day 0,
which is always refused.

**Repair.** The number is read in one place before the four branches. When it is missing or is no number, the command says "Usage: //territory_war_time
[month|day|hour|min <number>]" and changes nothing. The button goes; an empty cell keeps the days in their columns. Without any argument the page opens as
today.

**Test.** `AdminTerritoryWarTest`: each of the four without a number and with a word: the usage, and no date is planned. Red before. The page has one
button for each day from 1 to 31 and no other. Red before.

### 3.2 `//setsiegetime`

**Wrong.** `AdminSiege` has the same two faults, and its page `castlesiegetime.htm` the same button. Besides, `month` adds its number to the
number of the month and refuses what is not in the same year.

**Repair.** As in §3.1, with "Usage: //setsiegetime <castle> [month|day|hour|min <number>]". The date moves by the months with `Calendar.add`. The command
takes -11 to 11 and names these limits when it refuses, as `//territory_war_time` does. A date in the past is refused as today.

> 🤖 Machine decision, 2026-12-26: a few lines in each of the two commands, instead of a class for both. They differ in what they read, in what they set
> and in their answers. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the button of the castle page goes too, though the issue names only the other page. It is refused in the same way. Not
> validated by a human.

**Test.** `AdminSiegeTest`: each of the four without a number and with a word: the usage, and the date of the siege stays. A siege on 10 December and
`month 1`: 10 January of the next year. One on 10 January, while it is December, and `month -1`: 10 December. The page has the days 1 to 31. All red
before. `month 12` is refused and changes nothing.

## 4. NPCs (#974)

### 4.1 The Fenril Hounds and Blackdagger Wing

**Wrong.** `SpawnData` leaves out every raid boss, for these have a table of their own, `RaidBossSpawns.xml`. Five rows of raid bosses
stand in the ordinary spawn files and bring nobody.

**What the hounds are.**

| Number | Name | HP | Minions | Place in `25_14.xml` |
|---|---|---|---|---|
| 29030 | Fenril Hound Kerinne | 104,586 | 2 Kerinne's Ifrit, 2 Kerinne's Golem | 189964, -116820, -1624 |
| 29033 | Fenril Hound Freki | 105,872 | 3 Freki's Ifrit, 1 Freki's Golem | 193260, -116820, -1444 |
| 29036 | Fenril Hound Uruz | 214,199 | none | 189388, -109476, -1064 |
| 29037 | Fenril Hound Kinaz | 108,267 | 4 Kinaz's Ifrit | 192156, -108980, -1060 |

All four have the level 84, the type RaidBoss, the title "Family of Valakas", the skill "Raid Boss" and minions with the respawn of six minutes that raids
have. They drop scrolls against Valakas and name no raid points. The rows give them seven days until they return. No script, quest or page names them.

Their neighbour in the Hall of Flames is Wings of Flame, Ixion (29040): level 84, "Gatekeeper of Valakas", 218,742 HP. It stands in
`RaidBossSpawns.xml` with a respawn of 604800 seconds and no random part.

**Who brings Blackdagger Wing.** The script `DragonVortex` does: a vortex takes a Large Dragon Bone and brings one of seven raid bosses, this one
with a chance of 10 %. The page of the vortex names it. The other six have no row in any spawn file. Quests 254 and 455 and the script
`BlackdaggerWing` ask only for its death and its fight. The row in `23_21.xml` lies near one of the vortices and says 60 seconds.

**Repair.** The four rows of the hounds move to `RaidBossSpawns.xml`, beside Ixion, with their places, `respawnDelay="604800"` and
`respawnRandom="0"`. Their manager then brings them, and keeps their health and the date of their return over a restart. The row of Blackdagger Wing goes.

> 🤖 Machine decision, 2026-12-26: raid bosses with a date of their own, instead of ordinary monsters. Their type, title, skills and minions say so, and
> Ixion is one already. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: seven days without a random part, instead of the spread that most raid bosses have. The rows name none, and Ixion has
> none. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the row of Blackdagger Wing goes, instead of moving to the raid bosses. With it the boss would stand in the valley
> without a bone, and come a second time from the vortex. Not validated by a human.

**Test.** `RaidBossSpawnDataTest`: 192 rows; each hound has its place and the seven days, without a random part. No row of the files below
`data/spawns` names an NPC of the type RaidBoss. Red before, for these five alone. The types come from the files below `data/stats/npcs`, as in
`NpcTemplateTypeTest`.

**Cost.** Four raid bosses and their twelve minions more in the world.

**Noticed.** The hounds stand in the Hall of Flames after the first start. `//spawn` and `//spawn_misc` treat them as the other raid bosses that are known.

### 4.2 An NPC that comes once

Designed on the `AdminSpawn` that `nx-l2-970-bug-repairs-7` (§3) leaves.

**Wrong.** Every command sets a respawn delay, brings the NPC and then ends its respawn when it shall come once. The delay stays, and both windows
with NPC information (`NpcShiftClick`, `NpcViewMod`) read the delay alone. They promise a return after a minute.

This happens with `//spawn_once`, with `//spawn` and `//spawnat` in an instance, with `//circlespawn` in an instance or with `false`, with
`//spawn_misc`, and with a respawn below 0, which `//spawn` and `//circlespawn` take for once.

**Repair.** Who comes once gets no delay in the first place. `Spawn.init` ends the respawn of a spawn without one by itself. So `bring` takes the
respawn in seconds, sets it before `init`, and takes 0 for a raid boss. The callers hand it 0 for an NPC that comes once, also for a respawn below 0:
`Spawn` makes one second of such a number, and without `stopRespawn` the NPC would come back after it. All calls of `stopRespawn` in `AdminSpawn` go.

> 🤖 Machine decision, 2026-12-26: no delay on the spawn, instead of windows that ask whether the respawn has ended. A spawn has ended its respawn also when
> it is stopped for a while, and its delay is right then. Not validated by a human.

**Test.** `AdminSpawnTest`: each of the commands above gives the spawn a delay of 0 before it comes. Red before. The cases that ask for `stopRespawn`
ask for this instead, those of the raid boss too. An ordinary `//spawn`, `//spawnat` and `//circlespawn` keep their delay.

**Noticed.** The windows say that such an NPC does not come back.

## Open questions

None.
