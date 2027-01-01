# Design

This change stands on `nx-l2-384-energy-seeds` (the bean `gracia.SeedOfDestruction`, called "the bean" below) and on `nx-l2-384-gracia-halls` (`ReflectionScope.findAll`).

## 1. What the scripts are

| Script | In the game | A run | Won when |
| --- | --- | --- | --- |
| `SeedOfDestruction` (template 110) | a command channel of 36 to 45 (a setting) from level 75 (a setting) goes through the fortress, while the seed is not open | the hall behind the entrance, the square with the Obelisk, the corridors with three devices, the fortress with two more, the throne | Tiat is dead |
| `MountedTroop` (123 to 126) | a party of up to nine from level 75 beats one of four remnant troops for quest 693 | a first hall with its doorman, a second one behind two doors | the machine in the second hall is destroyed |

The client pages say the same: corridors with "barriers and doors controlled by several devices", then the fortress and the throne room (`32526-1.htm`), and four battles that differ in how hard they
are (`32527-06.htm`).

**`SeedOfDestruction` is one script.** Its stages follow one another, and each needs one or two facts of the one before.

**`MountedTroop` is one script with four rows.** The battles differ in the template, the difficulty the quest reads, the doorman and who stands in the halls, and in nothing else.

> 🤖 Machine decision, 2026-12-26: one script with a table, instead of a base class with four subclasses: the subclasses hold nothing but these numbers. The four pages of the quest that name them
> name the one script. Not validated by a human.

**The model** is that of the converted dungeons: a `ReflectionScope` for each template and a small state class for a run, which holds numbers, never an NPC. An NPC that is deleted leaves the list of
its instance, so what a run has to remember of somebody who is gone is in this state. Headers and authors of the files stay. Both scripts leave `GraciaLoader`, which stays for the scripts that are left.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `Spawns.noticeSilentMove(Npc)` | the NPC notices who moves silently, whatever its data say: `asAttackable().setSeeThroughSilentMove(true)`. Beside `joinRaid`, which marks an NPC in the same way | `SeedOfDestruction` |
| `ReflectionScope.makeBreakable(WorldObject inside, int... doorIds)` | players and their summons may strike these doors of this reflection: `setIsAttackableDoor(true)`. One that is not there is a mistake, as with `openDoor` | `SeedOfDestruction` |

> 🤖 Machine decision, 2026-12-26: a method for the one that notices silent movement, instead of the mark `seesThroughSilentMove` in the data of the NPC: the data speak for
> every place such a monster stands at, and a conversion changes none. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: a method of the reflection for the doors, instead of a mark in `Doors.xml`: the same doors stand in the open seed, where players have nothing to break. Not validated by a human.

Everything else exists:

- `ReflectionScope`: `enterTogether`, `of`, `isInside`, `members`, `playersInside`, `spawnGroup` for an NPC and for the number of a reflection, `findAll`, `openDoor`, `closeDoor`, `timers`, `endIn`,
  `closeOnceEmpty`, `clear`; `EntryRule.fromLevel` and `near`; `Reentries.lockRunOf` and `lockedNow`; `Pack`.
- `Spawns`: `spawn`, `layTrap`, `joinRaid`, `despawn`. `NpcAi`: `pause`, `letWander`. `Movements`: `immobilize`, `runTo`, `teleport`, `teleportNear`. `Casting.cast(npc, skill)`.
- `Parties`: `partyOf`, `raidOf`, `leadsParty`, `leadsRaid`. `Quests.of`. `Timers`. `Scenes.forPlayers(..).movie`.
- `Replication.tell(players, ScreenLineShown.of(..).at(MIDDLE_CENTER))` for a line in the middle of the screen, as `LastImperialTomb` shows its lines.
- `PolygonTerritory` for a random place in a hall, as `TarPit` uses it.

> 🤖 Machine decision, 2026-12-26: the script asks its four questions about the command channel itself, as `LastImperialTomb` and the cavern of Zaken do, instead of one shared method: the scripts
> ask them in another order or answer with another message, and `Parties` holds what they have in common. Not validated by a human.

## 3. The template of the dungeon

Everything is in `instance.xsd` already. Times, exit, doors and the resets on Wednesday and Saturday at 6:30 stay as they are. Every NPC stands where the old class puts it, with its heading; none comes
back by itself, and none wanders: `allowRandomWalk="false"` at the template.

| Group | NPCs | From the table |
| --- | --- | --- |
| `entranceHall` | 21 | `ENTRANCE_GROUND_SPAWNS_1` |
| `entranceRoom` | 10 | `ENTRANCE_GROUND_SPAWNS_2`, with a moving device |
| `entranceWalls`* | 7 | `ENTRANCE_UPPER_SPAWNS` |
| `square`* | 3 | `SQUARE_SPAWNS_STATIC`: the Obelisk, NPC 32528, a moving device |
| `squareMonsters` | 57 | `SQUARE_SPAWNS_MAIN` |
| `squareHalf` | 29 | `SQUARE_SPAWNS_HALF` |
| `corridorWalls`* | 84 | `CORRIDOR_SPAWNS_UPPER` |
| `corridors` | 112 | `CORRIDOR_SPAWNS_GROUND` without its 26 traps |
| `scoutWalls`* | 19 | `SCOUTPASS_SPAWNS_UPPER` |
| `scoutPass` | 14 | `SCOUTPASS_SPAWNS_GROUND` |
| `beforeTheFortress` | 53 | `PREFORT_SPAWNS` |
| `fortressWalls`* | 63 | `FORT_SPAWNS_UPPER`; one of its places stands there twice and stays |
| `fortress` | 57 | `FORT_SPAWNS_GROUND` |
| `throne` | 47 | `spawnTheThrone`: Tiat, four bodyguards, and `ONETR` (22543), `TWOTR` (22541), `FRETR`, `FORTR` (22536), `FIVETR` (22537), all with heading 16285 |
| `portals`* | 2 | `FORT_PORTALS` |
| `morePortals`* | 4 | `THRONE_PORTALS` |

`*`: these do not move (`movements.immobilize`). The template has no mark for it, so the script does it after `spawnGroup`.

No group is called `general`, so the template can land before the script: the old class places its own NPCs, and nothing stands there twice.

**The 26 traps** stay in the script, as a list of an id and a place, and are laid by `spawns.layTrap`: a group cannot bring a trap. The task of the script compares its list with the class in the same way,
before the table goes: one line for each trap, `id;x;y;z;heading`, sorted and joined as below, has the SHA-256 `f8854629e9cbfbaddcbb49a1a31b7e3a5d529ac0f615d841cf82c3d665ddf10a`.

**The groups are made from the old class** by a throwaway program, which is not committed. It then compares what `InstanceTemplates` has read with the tables of the class: 582 on each side, none left over.
One line for each NPC, `throne;29163;-250400;207271;-11961;16285`, sorted by their characters and joined by a line feed, has the SHA-256
`8c64b23828ae3621ab5de2af39d0ee442be133c4cb6b7c9ddff2d7c7dcf2b9ea`. The task reports both.

> 🤖 Machine decision, 2026-12-26: the test over the shipped file holds the number of each NPC in each group and not all 582 places: a second copy of the file would only repeat it, and the comparison is made
> once, while the old class stands. Not validated by a human.

**The battles** keep their templates. Three fixed NPCs and two halls filled by chance are the same in all four, so they stand once in the script.

## 4. SeedOfDestruction

The bean has the name of the script, so the script writes the package before it, as it does since `nx-l2-384-energy-seeds`.

### The entry

The talk with Alenos (32526), by his link to the script:

| The seed | What happens |
| --- | --- |
| `stage()` is 1 | the entry into the dungeon, at (-242759, 219981, -9986) |
| `isOpen()` | the player goes to (-245800, 220488, -12112) in the open world |
| else | nothing |

`enterTogether` with `parties.raidOf`:

- `mayBegin`, told to the leader alone: a game master may; no party (`YOU_ARE_NOT_CURRENTLY_IN_A_PARTY_SO_YOU_CANNOT_ENTER`); no command channel
  (`YOU_CANNOT_ENTER_BECAUSE_YOU_ARE_NOT_ASSOCIATED_WITH_THE_CURRENT_COMMAND_CHANNEL`); not its leader (`ONLY_A_PARTY_LEADER_CAN_MAKE_THE_REQUEST_TO_ENTER`); fewer than `minPlayers` or more than `maxPlayers`
  (`YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT`).
- Rules: `fromLevel(minLevel)` and `near(1000)`. The three numbers are read from `GraciaSettings.Destruction` at each entry.
- In a new run: everybody of the group reads `WELCOME_TO_SEED_OF_DESTRUCTION`, the doors are made ready as in the old class (`makeBreakable` for `ATTACKABLE_DOORS`, `closeDoor` for 12240027 and 12240031),
  and the first stage begins.

### The stages

A run remembers its stage, a `Pack`, how many devices are destroyed, how many warriors have come through the portals, whether the throne was entered and whether the warriors were called.

| Stage | Begins with | What comes | Goes on when |
| --- | --- | --- | --- |
| `ENTRANCE` | the entry | `entranceHall`, `entranceRoom`, `entranceWalls` | all of `entranceHall` are killed |
| `SQUARE` | that | the line `THE_ENEMIES_HAVE_ATTACKED_..`, the doors 12240001 and 12240002 open, `square`, `squareMonsters` | all of `squareMonsters` are killed, or the Obelisk is struck |
| `SQUARE_CLEARED` | the kills | nothing | the Obelisk is struck |
| `OBELISK` | the first blow at it | `squareMonsters` once more from `SQUARE`, `squareHalf` from `SQUARE_CLEARED` | the Obelisk (18776) is killed |
| `CORRIDORS` | that | the line `OBELISK_HAS_COLLAPSED_..`, the doors of the square open, `corridorWalls`, `corridors`, the traps | the third Great Powerful Device (18777) is killed |
| `FORTRESS` | that | the door 12240027 opens, `squareHalf`, `scoutWalls`, `scoutPass`, `beforeTheFortress`, the line `ENEMIES_ARE_TRYING_TO_DESTROY_THE_FORTRESS_..`, `fortressWalls`, `fortress` | the second device of the throne (18778) is killed |
| `THRONE` | that | the door 12240031 opens | Tiat is killed |
| `WON` | that | below | |

- **"All are killed"** is a `Pack`: the script has heard of the kill of each. Monsters that come with a blow at the Obelisk belong to none.
- **The lines** last 5 seconds, in the middle of the screen, for everybody inside.
- **Who notices silent movement:** whoever the old class marks for it (`setSeeThroughSilentMove`), a few warriors and guards that come later among them.
- **Paused** (`ai.pause`), each time one appears: the Obelisk, both kinds of devices. The portals too.

**Group by group.** The groups of `CORRIDORS` and `FORTRESS` are up to 235 NPCs. Each group is a timer of the run without a delay (`dungeon.timers(..).after(Duration.ZERO, ..)`), the 26 traps another one, in the order
of the table, and one more comes last: it opens the doors and shows the line, so no way opens before everybody stands. The number of the stage changes with the kill itself, so nothing begins a stage twice. Timers due at
the same moment run in their order, and what is over the budget of a pass runs in the next one. They end with the run, so a run that closes in between brings nobody.

> 🤖 Machine decision, 2027-01-01: every group comes NPC by NPC (`ReflectionScope.spawnGroupInTurn`), instead of group by group: with 36 players watching, the blow at the Obelisk took 52 ms and the start of the fortress 63 ms in the scene, and 6 ms each since. Doors, traps and the count of the fallen stand behind the last NPC of their group. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: timers of the run, instead of `on.runInTurn`: a piece of that would have to ask whether the run is still there, and `isInside` is true until the last NPC and player of a closed run have
> gone. Not validated by a human.

### The moving devices (32601)

| Stage | First click |
| --- | --- |
| `ENTRANCE` | the page of an NPC that has nothing to say (`openNothingToSay`) |
| `SQUARE` | `32601-1.htm` |
| `SQUARE_CLEARED` to `THRONE` | `32601-2.htm` |
| `WON` | `32601-3.htm` |

**The link** leads to the square, (-245802, 220528, -12104), in the same reflection. In a run that is won it leads out, to `BEFORE_THE_GATE` of the bean, which is the exit of the template: `movements.teleportNear`,
whose place of three numbers is in the open world. The player stays a member.

They stand in this dungeon only, so both hooks are those of the reflection.

### The throne

**The first player in the zone 25253** of a run (`on.zone(..).enter`, a player inside this reflection) begins it, once: all inside see the film `SC_BOSS_TIAT_OPENING`, and 55 seconds later `throne` and `portals` appear.
The timer belongs to the run and holds the number of the reflection: whoever came first may have left.

**A portal** (18696) does nothing itself and does not move. Every 30 seconds, by a timer of its own (`timers.with(portal)`), it brings one of the 14 warriors of `SPAWN_MOB_IDS` by chance, at its spawn point; the
warrior runs to (-250403, 207273, -11952), and wanders like any monster. At most 100 have come this way; the number begins again at 0 when the warriors are called. A dead portal brings nobody (`isDead`: its timer lasts
until the body is gone).

**A blow at Tiat** that leaves her alive with less than half of her HP (the half cut to a whole number), once in a run: the line `COME_OUT_WARRIORS_PROTECT_SEED_OF_DESTRUCTION`, she casts 5818 and then 181 on herself
(`casting.cast(tiat, skill)`), and `morePortals` appear.

**A bodyguard** (29162) that is killed appears again at its place with the news of its kill, as one of the guards of a raid (`spawns.joinRaid`), and does not wander.

**The death of Tiat** takes the run of the week (`Reentries.lockRunOf`), and the bean counts her (`countTiat`), both in `died`. So she counts once, and also when the run closes before the script hears of the kill, which is
2.5 seconds later. With the news of the kill:

1. The stage is `WON`.
2. Every NPC goes (`dungeon.clear`), in portions. `endIn` 5 minutes, `closeOnceEmpty`.
3. 250 milliseconds later all inside see the film `SC_BOSS_TIAT_ENDING_SUCCES`, `clear` runs once more for whoever has come back in between, and a moving device appears where she stood, (-250400, 207271, -11961), heading 16285.
   The timer belongs to the run: Tiat is gone.

> 🤖 Machine decision, 2026-12-26: the kill counts for the seed with the death, instead of with the news of it: it is lost today when the run closes in between, although the run of the week is taken. Not validated by a
> human.

**The films** are played by the one call the other halls use, `scenes.forPlayers(dungeon.playersInside(..)).movie(..)`: everybody inside sees one at the same moment.

**Not taken over:**

- the skills 5699 and 5700 for Tiat when a portal is destroyed: an earlier `return` keeps this code from ever running;
- the lists of mages and the four fields for the bodyguards, which nobody reads; the number 8 of the course, which never occurs; the switch `DEBUG`;
- the state of a quest named after the script, which the old class makes at each talk. Rows of it that exist are left alone.

> 🤖 Machine decision, 2026-12-26: what never runs is not converted. Not validated by a human.

## 5. MountedTroop

| Link | Template | Difficulty | Doorman | First hall | Second hall |
| --- | --- | --- | --- | --- | --- |
| `chamberlains` | 123 | 1 | 18786 | 3 × 18786, 3 × 18789 | 3 × 18786, 2 × 18789 |
| `soldiers` | 124 | 2 | 18786 | 4 × 18785, 3 × 18786, 3 × 18789 | 4 × 18786, 3 × 18789 |
| `warriors` | 125 | 3 | 18785 | 1 × 18785, 3 × 18786, 2 × 18790, 3 × 18784, 1 × 18783 | 3 × 18784, 3 × 18788, 1 × 18786 |
| `greatWarriors` | 126 | 4 | 18783 | 2 × 18790, 2 × 18787, 2 × 18784, 3 × 18783 | 2 × 18787, 5 × 18785, 2 × 18784 |

The links stand on the pages `32527-07.html` to `32527-10.html` of quest 693, in this order: `bypass -h Script MountedTroop chamberlains`. The script answers them for Edric (32527). The names of the templates are constants
`TEMPLATE_ID_..`, for `InstanceTermsTest`.

**What the quest reads.** `DIFFICULTY`, `MEMBERS` and `WON` of `Q00693_DefeatingDragonkinRemnants` become public constants; the battle sets them through `quests.of(player, ..)`, and only for who is on the quest.

**The entry.** The leader takes along the members of the party who are on the quest. Who is not on it, the leader included, does not go; without the leader nothing happens.

- `mayBegin`: no party; not its leader; a party of more than nine (`YOU_CANNOT_ENTER_DUE_TO_THE_PARTY_HAVING_EXCEEDED_THE_LIMIT`); the first of those who go that is on a flying mount, who alone reads
  `YOU_CANNOT_ENTER_A_SEED_WHILE_IN_A_FLYING_TRANSFORMATION_STATE`. When one of those who go has fought today (`Reentries.lockedNow`), the leader sees `32527-instance-lock.html`, and the common entry tells the party who it is.
- Rules: `fromLevel(75)`, `near(1000)`. The place is (-242754, 219982, -10011).
- When they go in, the leader sees `32527-entrance.html`. The common entry locks the template and removes the buffs, as the template says.
- A new battle: each who goes gets `DIFFICULTY` of the row, `WON` 0 and `MEMBERS`, the number of the whole party.

**What stands there:** the doorman at (-239504, 219984, -10112), heading 32767; the machine (18703) at (-238320, 219983, -10112), paused and immobile; a Temporary Teleporter (32602) at the entrance, whose click belongs to
`EnergySeeds`; and in each hall its troop, each at a random place of the hall (`PolygonTerritory`, the eight corners and both heights of the old class) with a random heading. The doorman and the troops wander.

**The course.** A run remembers the handle of its doorman: in each battle others of its kind stand in the halls.

- The doorman is killed: 2 seconds later the doors 12240001 and 12240002 open, by a timer of the run.
- The machine is killed: every living NPC of the troops goes (`findAll` for 18783 to 18790, those that are not `isDead`, `spawns.despawn`), a body stays; the members inside who are on the quest have won
  (`WON` 1), `endIn` after `closes-after` of the settings, `closeOnceEmpty`. The teleporter stays.

**Not taken over:** the two doors are shut once more at the beginning. They are shut by their data.

> 🤖 Machine decision, 2026-12-26: a member who is not on the quest is left outside as today, but is not asked for level, distance, mount and lock any more: the entry asks those who enter. Quest 693 shows the links only when everybody is on it, so this
> is somebody who has joined the party since. Not validated by a human.

## 6. What players notice

Rules of the common entry, as in the dungeons converted before (spec 015 §2):

- Who is in another occupied run keeps the whole group out. A run that everybody has left keeps nobody out.
- The leader goes first, the others follow in turns.
- When several reasons keep a group out at once, another one may be named first.
- A game master who leads a channel: the other members are asked for level, distance and lock. A game master in a party of quest 693 is not asked.

Of the Seed of Destruction:

- A portal stops with its death. Today one more warrior may come in the 2.5 seconds until the script hears of it.
- The kill of Tiat always counts for the seed (§4). Today it does not when the time of the run is over in the 2.5 seconds until the script hears of it.
- A game master who only visits the dungeon sees its films.

Of the battles against the Mounted Troops:

- Whoever goes in stands exactly at the place, no longer up to 50 units beside it.
- `32527-entrance.html` is shown when the party goes in. Today it also comes when another run keeps the leader out.
- A leader whose page is still open goes back into the running battle by its link, as by the way back of the quest. Today it says that they have fought today.
- A leader who has given the quest up while the page was open: nothing happens. Today the others go in without them.

> 🤖 Machine decision, 2026-12-26: these four, instead of an entry of its own for one script: each needs a page that is left open or a second run, and none changes who wins what. Not validated by a human.

## 7. How the old behaviour is kept

The recorder of the runbook plays quests only, so nothing is recorded here. The outcomes are read from the old class **before** it is replaced, and the test of each script pins them with `ScriptPlay` and `DungeonStage`. The old
class stands in the worktree of the task until then; where it and this design disagree, but for §6, the class is right and the task says so.

| Test | Pins |
| --- | --- |
| `SeedOfDestructionTemplateTest` | the times, the exit, the 31 doors, the resets; the groups in their order and none called `general`; the number of each NPC in each group; that none wanders and none comes back |
| `SpawnsTest`, `ReflectionScopeTest` | an NPC that notices silent movement; a door that may be broken in one run and not in another, and one that is not there |
| `SeedOfDestructionTest` | each refusal with who reads it; 35, 36, 45 and 46 players and the settings; the way back; the welcome, once for each; the seed at the stages 1 and 2 and at another one. Each stage: what comes, which doors, the line; the last but one and the last kill of both packs; the Obelisk struck before and after the square is cleared, and struck twice; the second and third device, the first and second of the throne. Which groups do not move, which notice silent movement; the traps. The two stages that come group by group: the doors and the line after the last group, and nobody more when the run closes in between. The pages of a device, its way in and its way out. The zone: once, by a player of the run only, the film for each inside, and the throne although the first one has left. The portal: its time, each draw at both ends, 99 and 100 warriors, its death. Tiat at half of her HP and one below, twice. A bodyguard that is killed. The victory: once, the count and the lock with the death, both also when the run closes before the news of the kill, the times, the way out. Two runs side by side |
| `MountedTroopTest` | each row; each refusal with who reads it, and the page of the lock; nine and ten members; a member and a leader without the quest; the three numbers of the quest; the machine; places in both halls, inside their corners; the doorman and another of his kind; the doors at 2 seconds; the machine: who goes, who stays, who has won: inside, outside, never let in, without the quest, and out of the party by now; the lock until the next reset; two battles side by side |
| `Q00693_DefeatingDragonkinRemnantsTest` | what it pins today; the case of the victory moves to `MountedTroopTest`. The four pages link to a row of the script |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`.
- **`RunsSideBySideTest`** goes: the three cases of this dungeon are the last it has, and they move to `SeedOfDestructionTest`.
- **`ScriptPlay` is not changed.**
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. The last group cleans them.

> 🤖 Machine decision, 2026-12-26: no delta specs, since no rule of the game changes. Not validated by a human.

## 8. Cost on the world loop

- **An entry** moves the leader at once and the others in turns. The NPCs of every stage come one by one within the budget of a pass: 38 with the entry, 60 with the square, 57 at most with the blow at the Obelisk, 49 with the throne.
- **The corridors and the fortress:** 196 NPCs and 26 traps, and 235 NPCs, in the same way. The largest group has 112.
- **The end:** the NPCs go in portions. A film stops each player inside, 45 by the default of the setting, in one pass, as today. A line on the screen is one event for all inside.
- **While a run goes on:** one timer for each portal, six at most, each every 30 seconds. A kill asks a set of handles.
- **A blow at Tiat** compares two numbers.
- **A battle:** 21 NPCs at most in one pass, one timer.
- **Nothing grows with the players online** but the question of the common entry whether a player has a run, once for a click at Alenos or Edric.

## 9. What goes

- `ChamblainsMountedTroop`, `SoldiersMountedTroop`, `WarriorsMountedTroop` and `GreatWarriorsMountedTroop`.
- The tables of places, the class of a run and the class of a place in `SeedOfDestruction`.
- `RunsSideBySideTest`, and five lines of `GraciaLoader`.

## Open questions

None.
