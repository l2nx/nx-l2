# Design

## 1. What the script is

In the three seeds of Gracia stand energy seeds, NPCs of six elements. A player with the agathion for it collects one (skill 5780) and gets one
or two stones of its element. After some minutes another one grows in its place. In the Seed of Annihilation a monster may jump out. The Seeds of
Infinity and of Destruction are open only for a time: outside of it nothing stands there, and nobody may be there.

| Part | Today | Afterwards |
| --- | --- | --- |
| stage, time, doors, players inside and Edric of the Seed of Destruction | `SeedOfDestructionManager` and two events of `EnergySeeds` | the bean `SeedOfDestruction` (§3) |
| 440 places | code of `EnergySeeds` | a data file of the script (§4) |
| growing, collecting, the monster, who is kept out | `EnergySeeds`, an old script | `EnergySeeds`, a `Script` (§5) |

`EnergySeeds` shares its package with `Maguen`, an old script. Whatever shares a package with a new script is judged by the rules of the new API,
so it moves to `ai/areas/Gracia/AI/EnergySeeds/` first. The header and the authors of the file stay.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `gracia.SeedOfDestruction` | the seed: stage, count of Tiat, doors, who is inside (§3) | `EnergySeeds`, the dungeon of Tiat, `//gracia_seeds`, the map of the seeds |
| `gracia.SeedOfDestructionStageBegan(int stage)` | a `WorldFact`: the seed has begun this stage | `EnergySeeds` |
| `ScriptRegistration.runInTurn(String hook, Runnable piece)` | a piece of `MassWork` of the kind `HOUR`, run by the guard of the scripts | `EnergySeeds` |
| `Spawns.summonWithoutHome(int npcId, Location place)` | a monster with the animation of a summoning and without a `Spawn`: it belongs to no place | `EnergySeeds` |
| `SeedOfInfinity.BEFORE_THE_GATE` | becomes public; the script has a copy of it today | `EnergySeeds` |

**`runInTurn`** stands beside the method of the same name that takes a player. Spec 015 D17 asks for turns when a script moves hundreds of NPCs.
The comment of `ScriptRegistration.happened` sends such a script to `InTurns`, but `ScriptRules` lets no script call `partition`: the comment
names `runInTurn` from now on.

**`summonWithoutHome`** does what the old script does by hand: `new Monster`, full HP and MP, the heading, `SummonAnimation.show`, `spawnMe`. It
stands beside `layTrap`, which makes a trap the same way. `spawn` gives every NPC a `Spawn`, and a monster with one is another monster: after a
fight that has run out of time, or a step to another floor, it is back at its place with nobody to fight, it is put on the ground there, it
may be a champion, and the leash holds it. `ai.neverReturn` stops only the walk home.

> 🤖 Machine decision, 2026-12-26: one more form of `ScriptRegistration.runInTurn`, instead of `InTurns` in the list of calls a script may make:
> that list only shrinks, and the piece runs under the guard, so that a failure names its script. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: a method of `Spawns` for a monster without a home, instead of `spawn` with `neverReturn`: a conversion changes
> nothing, and a script may not make a `Monster` itself. Not validated by a human.

Everything else exists: `Spawns.spawn`, `findAll` and `despawn`; `NpcAi.attack`; `Movements.teleport`; `Items.give` and `collect`; `Quests.of`
and `playFound`; `ZoneHooks.enter` and `ScriptZone.setWayOutAtEntry`; `Timers`, `Lives.begin`, `ScriptState`, `Parting`, `Doors`.

## 3. SeedOfDestruction

A bean in the root of the slice `gracia`, built as `SeedOfInfinity` is: it has no state, all of it is in `GraciaSeeds`. It takes `Spawns` for
Edric. An old script and a command may therefore make one of their own, `new SeedOfDestruction(new Spawns())`, as they do with `SeedOfInfinity`,
until they take it through a constructor.

| Method | What it does |
| --- | --- |
| `resume()` | at the start of the server, where `WorldLoader` makes the manager today |
| `stage()`, `isOpen()` | 1 while Tiat has to be killed, 2 while the seed is open; open is stage 2 and nothing else |
| `tiatKills()`, `closesAt()` | for the page of the game master; `closesAt` is 0 while the seed is not open |
| `countTiat()` | counts in stage 1 only; the last kill needed opens the seed |
| `setStage(int stage)` | what `//set_sodstate` does today, and no more; the repair of §7 takes its place |

**The seed opens** with the kill number `l2nx.gracia.destruction.tiat-kills`, in this order:

1. The state is stored: stage 2, the time, the number of kills as it is.
2. Edric (32527) appears at (-248525, 250048, 4307), heading 24576, unless he is there.
3. The time runs: after `l2nx.gracia.destruction.open-for` the seed closes. It is a timer of the world loop, as today, and not one of `Timers`,
   which take a day at most: the setting has no upper limit.
4. The 29 doors 12240003 to 12240031 open.
5. `SeedOfDestructionStageBegan(2)` is told.

**It closes** when its time is over: stage 1 with no kills is stored, Edric goes, the doors shut, who is inside is sent out,
`SeedOfDestructionStageBegan(1)` is told.

- **Sent out** is who the script sends out today: `Parting.sendAwayWithLateOnes` for the zone 60009, with the condition and the place it
  has in the script. The place becomes the public constant `BEFORE_THE_GATE`, (-248717, 250260, 4337).
- **At the start:** stage 2 whose time is over becomes stage 1, and so does stage 3, which the server does not have. Stage 2 goes on for the rest
  of its time, with Edric. Nobody is told and no door moves: no script is there yet, and the doors are repaired in §6.
- **`setStage`** stores the stage with the time of now; stage 1 has no kills, 3 becomes 1. Edric comes or goes, and at stage 2 the time runs. No
  door moves, nobody is sent out, no fact is told. The end of an earlier opening still closes the seed. All of that is l2nx/nx-l2#947 and stays
  until §7.

**Who used the manager:**

| Caller | Asks |
| --- | --- |
| `WorldLoader` | `resume()`, through its constructor; `HighFiveServerTest` builds a `WorldLoader` too |
| `ShowSeedsHandler` | `stage()`, through its constructor |
| `AdminGraciaSeeds` | `countTiat()`, `setStage(..)`, `stage()`, `tiatKills()`, `closesAt()` |
| the script `SeedOfDestruction` | `countTiat()`; `stage() == 1` and `isOpen()` for Alenos |
| `EnergySeeds` | the fact, `isOpen()`, `BEFORE_THE_GATE` |

What lay in between goes: the events `StartSoDAi` and `StopSoDAi`, `updateSodState` and the name `ENERGY_SEEDS`.

**Two steps.** With all of its callers the manager is too much for one sitting. In the first step it stays as a shell without state, whose
methods call the bean, for the old script, the command and the map. In the second step all three ask the bean and the shell goes.

> 🤖 Machine decision, 2026-12-26: the bean has the name of the seed, as `SeedOfInfinity`, although the old dungeon script has the same one: that
> script writes the package before the name of the bean, in one line. Another name for the bean would hide that the two seeds are one thing
> twice. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: Edric stays with the stage, instead of standing in the file of the script: `//set_sodstate` moves him today and
> tells no script. Not validated by a human.

## 4. The places

440 places, in `data/scripts/ai/areas/Gracia/AI/EnergySeeds/EnergySeeds.xml`, with the schema `data/xsd/energySeeds.xsd`:

```xml
<seed name="DESTRUCTION">
	<group npcIds="18678 18679 18680">
		<place x="-248360" y="219272" z="-12448" />
	</group>
</seed>
```

A place has a list of NPCs, one of which stands there, drawn anew each time. `heading` is optional and 0 without it.

| Seed | Places | What stands there |
| --- | --- | --- |
| `INFINITY` | 139 | 116 energy seeds, each of a fixed element; 22 Stabilized Seeds of Generation (32542) and the Center Tumor (32547), with their headings |
| `DESTRUCTION` | 102 | 100 energy seeds of two or three elements; two Temporary Teleporters (32602) |
| `BISTAKON` | 54 | energy seeds of all six elements |
| `REPTILIKON` | 66 | the same |
| `COKRAKON` | 79 | the same |

The number of places for each list, for `SeedPlacesTest`; the lists of the Seed of Destruction are in the order of the file:

| Seed | Places by list |
| --- | --- |
| `INFINITY` | 18678: 21, 18679: 25, 18680: 18, 18681: 19, 18682: 17, 18683: 16, 32542: 22, 32547: 1 |
| `DESTRUCTION` | 18678 18679: 8, 18679 18680: 8, 18680 18681: 4, 18681 18682: 16, 18682 18683: 4, 18683 18678: 16, 18678 18679 18680: 12, 18679 18680 18681: 8, 18680 18681 18682: 8, 18681 18682 18683: 8, 18682 18683 18678: 4, 18683 18678 18679: 4, 32602: 2 |
| `BISTAKON`, `REPTILIKON`, `COKRAKON` | all six: 54, 66, 79 |

`SeedPlaces` reads the file when the script is made, as `TrustPoints` does for Hellbound: an `IXmlReader` beside the script. A mistake in the
file stops the start. A `Place` is a record: its number in the file, its `Seed`, the NPCs and the `Location`.

**Two places stand twice in the tables,** one of the Seed of Destruction with two different lists and one of `REPTILIKON` with all six, and stay.
So a place is known by its number, not by where it is.

**The file is made from the old class** by a throwaway program, which is not committed. It then compares what `SeedPlaces` has read with the
tables of the class, place by place: seed, NPCs in their order, x, y, z and heading, 440 on each side, none left over. One line for each place,
`DESTRUCTION;18678 18679 18680;-248360;219272;-12448;0`, sorted by their characters and joined by a line feed, has the SHA-256
`2d8c36135d0dc3bfe03e9a89421aed22539eb7033c6152e6d978df2d9b418b87`. The task reports both.

> 🤖 Machine decision, 2026-12-26: a data file of the script, instead of a table in a class of its own: the repo keeps such tables of scripts
> there (`tar_beetle.xml`, `hellboundTrustPoints.xml`), the schema checks them, and who runs a server can change them. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: not `data/spawns`: what is listed there appears at the start, comes back as the same NPC and knows no stage of
> a seed. Not validated by a human.

## 5. EnergySeeds

The script keeps nothing: whether a seed is open is asked of its bean, and what stands there of the world. Each NPC it brings remembers its place
(`ScriptState`).

**The five seeds** are one enum. It holds the last two columns; which seed is open the script asks:

| `Seed` | Open | Find for quest 692 | Monsters |
| --- | --- | --- | --- |
| `INFINITY` | `seedOfInfinity.isOpen()` | 13798 | - |
| `DESTRUCTION` | `seedOfDestruction.isOpen()` | 13867 | - |
| `BISTAKON` | always | 15535 | 22746, 22747, 22748, 22749 |
| `REPTILIKON` | always | 15535 | 22754, 22755, 22756 |
| `COKRAKON` | always | 15535 | 22760, 22761, 22762 |

**Growing.** `grow(place)` brings one of its NPCs by chance, when the seed is open and nothing stands at the place. "Stands" is asked of
`spawns.findAll` for the NPCs of the place: one that remembers this place.

- **When everything is loaded** (`whenLoaded`) all places of the open seeds grow, each in its turn.
- **A seed begins a stage** (`on.happened` for both facts): open, all of its places grow in turns; else what stands at its places goes in turns.
  A piece that comes too late finds the seed closed, or the place taken, and does nothing. The turns keep their order, so what has to go is gone
  before something new grows there.
- **After a collection** the place grows again after 480,000 to 659,999 milliseconds, drawn anew each time, by a timer of nobody
  (`timers.with(Lives.begin())`). When the seed is closed by then, or the place taken, nothing grows.

**Collecting:** an energy seed (18678 to 18683) sees the skill 5780, and it is among the targets.

1. It vanishes, whoever brought it. Its place is read before: what an NPC remembers ends with it. One that remembers no place, as one a game master has called, gives nothing.
2. The place grows again as above.
3. In an open seed the player reads `YOUR_COLLECTION_HAS_SUCCEEDED` and gets the stone of its element: two with 33 %, else one.
4. At step 3 of quest 692 they get one find with 60 %: `items.collect`, and the sound `quests.playFound`. The step is a constant of the script,
   as in the other scripts that ask for a step.
5. In the Seed of Annihilation with 50 % one of the monsters of the region jumps out where the energy seed was, with its heading
   (`spawns.summonWithoutHome`), and attacks the player (`ai.attack`, hate 999). After 30 seconds it vanishes; while it fights it is asked again every 30 seconds.

| Energy seed | 18678 water | 18679 fire | 18680 wind | 18681 earth | 18682 divinity | 18683 darkness |
| --- | --- | --- | --- | --- | --- | --- |
| Stone | 14016 | 14015 | 14017 | 14018 | 14020 | 14019 |

**Clicks:** an energy seed answers with nothing. A Temporary Teleporter takes the player to `SeedOfDestruction.BEFORE_THE_GATE` in the open
world. It stands inside the four battles of the Mounted Troops too: the way leads out of the reflection, and a test clicks it from inside one.

**Kept out:** of the zone 60009 while the Seed of Destruction is not open, to its `BEFORE_THE_GATE`; of 60010 while the Seed of Infinity is not at
stage 3, to that of the other bean. One private method registers both ways for a zone, as the old script does:

- `on.zone(..).enter`: a player in the open world who is no game master is teleported there;
- `ScriptZone.setWayOutAtEntry`, for who was saved inside. `EntryPlace` leaves out game masters and who comes back to an instance.

**Not taken over:** the reaction to the kill of an energy seed. They are of the type `Folk`, and only an `Attackable` tells of its kill, so it
never ran.

> 🤖 Machine decision, 2026-12-26: what stands at a place is asked of the world, instead of a map in the script: `World` keeps its NPCs by their
> id, so the question costs a look at the few hundred energy seeds, and nothing can fall out of step with what really stands there. Not validated
> by a human.

> 🤖 Machine decision, 2026-12-26: the stones come by `items.give`, as those of `StarStones` do, instead of the static `Items.grant`. The log of
> items names them as given by a quest, not as a reward; the player sees the same. Not validated by a human.

## 6. The doors after a restart (#943)

**Wrong.** By the data 21 of the 29 doors are shut when the server starts. Only the kill that opens the seed opens them, so after a restart while
the seed is open they stay shut until it opens the next time.

**Repair.** `resume()` opens the 29 doors when the seed is still open, as `SeedOfInfinity.resume` opens its gate. `DoorData` is loaded long
before.

**Test.** In `SeedOfDestructionTest`: a start within the time of the opening opens every door, red before; a start after it, and one at each other
stage, moves none.

**Left as it is:** a start with a closed seed. The doors stand as the data say.

## 7. The command of the game master (#947)

**Wrong.** `//set_sodstate` stores a stage. Stage 2 leaves the doors shut and brings no energy seeds, stage 1 leaves the doors open and the
players inside, and the end of an earlier opening closes a later one.

**Repair.** `begin(int stage)` takes the place of `setStage`, and it is the only way from one stage to another: the last kill of Tiat, the end of
the time and the command all call it.

- It stores the stage with the time of now, and no kills at stage 1. Stage 3 becomes 1, as today.
- Stage 2 opens the seed, with all of §3. When the seed was open and is not any more, it closes, with all of §3.
- The fact is told each time, so the energy seeds follow.
- `resume()` stays apart: at the start it only stores that the time is over, since no script is there to hear of it.
- **The time** of an opening ends that opening only: the timer remembers when the stage began, and does nothing when that is not the stored one
  any more.

This is what happens at each stage, 3 being 1:

| Command | At stage 1 | At stage 2 |
| --- | --- | --- |
| `//set_sodstate 1` | the count begins anew | the seed closes |
| `//set_sodstate 2` | the seed opens for its full time | its time begins anew; the places that wait after a collection grow at once |

Another number up to 9 is stored as today: the seed is not open then, and closes if it was. From there 1 and 2 do what they do at stage 1.

**Test.** `SeedOfDestructionTest`, all red before: by `begin(2)` the doors open and the fact is told once; by `begin(1)` they shut, who is inside
is handed to `Parting`, and the fact is told; set back and opened again an hour later, the seed stays open when the first time is over and closes
at the end of its own; the same with stage 2 twice; stage 5 closes the open seed. The cases of the last kill and of the end of the time stay
green. `AdminGraciaSeedsTest`: the command opens the seed.

> 🤖 Machine decision, 2026-12-26: the same stage again begins it anew, as today, instead of nothing as at the Seed of Infinity: it is how a game
> master sets the count of Tiat back. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: the timer compares when its opening began, instead of being cancelled: the bean has no state, as
> `SeedOfInfinity` has none. Not validated by a human.

## 8. What players notice

- **By the conversion:** nothing.
- **By §6:** after a restart they can go through the open Seed of Destruction.
- **By §7:** only what a game master does: who is inside is sent out when the seed is closed by the command.

## 9. How the old behaviour is kept

The recorder of the runbook plays quests only, so nothing is recorded here. The outcomes are read from the old class **before** it is replaced,
and the tests pin them. Where the class and this design disagree, but for §6 and §7, the class is right and the task says so.

| Test | Pins |
| --- | --- |
| `SeedOfDestructionTest` | the kill before the last and the last; the order of the opening, with the fact after the stored state; the end of the time, on the loop and over a restart; stages 1, 2 and 3 at a start; Edric in each of them, never twice; who is inside is handed to `Parting` with the condition, one in an instance not |
| `ScriptsTest` | `runInTurn`: waits while a crowd has the time (`BusyMassWork`), and a failure is counted for the script |
| `SpawnsTest` | `summonWithoutHome`: the monster stands at the place with its heading and full HP, without a `Spawn`, and the summoning is shown |
| `SeedPlacesTest` | the shipped file: the number of places of each seed and of each list of NPCs (§4), both double places, the 23 places of 32542 and 32547 with their headings; a mistake stops with the name of the file |
| `EnergySeedsTest` | what it pins today, asked by facts, skills and time: a seed that opens and closes, in turns, that closes and opens while turns wait, and that opens before a collected one is back. New: each stone; 33, 60 and 50 % at their borders; the time at both of its ends; each find, at step 3 and at no other; the monster of each region, its enemy, its end after 30 seconds and later in a fight; an energy seed of nobody; another skill, another target; two who collect the same one; the teleporter; both zones, open and closed, for a player, a game master, one in an instance and a monster, and the answer at the entry into the game |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`: the last number that hits and the first that misses.
- **`ScriptPlay` is not changed.** A zone is played as `NornilsGardenTest` does it.
- **The script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task. A script that has only been moved is a new name on the list of the old
  ones, so group 1 never goes out without group 3. The last group cleans the lists.

> 🤖 Machine decision, 2026-12-26: no delta specs: the conversion changes no rule of the game, and the repairs make the server do what its own
> code does on the usual way. Not validated by a human.

## 10. Cost on the world loop

- **A seed that opens or closes:** at most 139 NPCs, a few in each pass, as today. For each place that grows one look at the NPCs of up to six
  ids, some 60 each.
- **At the start** the 199 places of the Seed of Annihilation grow in the same turns.
- **A collection:** one timer, one NPC gone, at most one come. The skill is told to every energy seed around, as today; all but its target stop
  at the first question.
- **Players inside at the close** go in turns by `Parting`.
- **Nothing grows with the players online.**

## 11. What goes

- `SeedOfDestructionManager` with its events and its test, whose cases are in `SeedOfDestructionTest`.
- The tables, maps and the class `ESSpawn` of `EnergySeeds`, and its line in `GraciaLoader`; the loader stays for the scripts that are left.

## Open questions

None.
