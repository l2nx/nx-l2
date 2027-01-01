# Design

## 1. What the scripts are

| Script | In plain words | Remembers |
| --- | --- | --- |
| `TowerOfNaia` | a party breaks the lock at the entrance and is let in; inside, a machine in each of twelve rooms shuts the party in with its monsters for five minutes | the lock, and who still stands in each room |
| `CoreNaia` | the death of the Mutated Elpy fills the core under the tower with poison and spores; the elements of the slain ones decide which Epidos the others become | the challenge, and the date the elpy comes back |
| `BossFloors` | a party with seal breakers fights the Demon Prince on the fifth floor of the Tower of Infinitum, or Ranku on the tenth | nothing |

Each is a `Script` with `register(ScriptRegistration on)` and its services in the constructor. The header and the authors of the files stay, a new file for the core takes those
of `TowerOfNaia`. `TowerOfNaia`, `DemonPrinceFloor` and `RankuFloor` leave `HellboundLoader`, which goes on starting `TullyWorkshop` and `UrbanArea`.

`CoreNaia` has a folder of its own, `AI/Zones/CoreNaia`; it opens no page. The name is that of the client: "It is Core Naia" (`32370-03a.htm`).

> 🤖 Machine decision, 2026-12-26: a folder of its own, instead of that of the tower: the architecture tests judge every class beside a script of the new API by its rules, and the old
> `TowerOfNaia` stands for one task longer. So each task leaves a server that works. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: two scripts, instead of one with the lock, the rooms and the core: they share no NPC, no state and no page, and each can be converted and played
> by itself. Not validated by a human.

> 🤖 Machine decision, 2026-12-26: one script with two rows for the floors, instead of two scripts under their old names: they are nearly the same code with other numbers, as the four
> hideouts of Jinia's guild did. Not validated by a human.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `script.Pack` | `List<Integer> standing()`: the handles of those whose kill has not been told yet, as a copy | the end of a room (§4) |

Everything else exists:

- `Spawns` (`spawn`, `spawnMinion`, `despawn`, `find`, `moveSpawnPoint`), `Movements` (`teleport`, `teleportNear`, `walk`, `moveTo`, `isAtHome`), `NpcAi` (`pause`, `letWander`),
  `Casting.cast`, `Speech.say`, `Timers`, `SavedDates`, `Parties`, `Items` (`has`, `take`);
- `ReflectionScope` with `enterTogether`, `setExit`, `endIn`, `closeOnceEmpty`, `release`, `EntryRule`, `Reentries.lockRunOf`;
- without a service: `Doors.open(Doors.get(id))`, `ZoneManager.getZoneById`, `World.findObject`, `Parting.sendAway`, as other converted scripts call them.

> 🤖 Machine decision, 2026-12-26: `Pack` tells who still stands, instead of a second list of the same handles in the script: the room asks both questions, "was it the last" and "who
> is left". Not validated by a human.

**State.** Both scripts of the tower keep theirs on the life of the server, as `AnomicFoundry` does: `Life world = Lives.begin()`, one `ScriptState` with a small class, and
`timers.with(world)`. A state class names an NPC by its handle and finds it with `World.findObject`. A handle can belong to something else once its NPC is gone, so whoever finds one
asks for the number of the NPC as well.

Each call of `timers.with(world)` makes a scope of its own, and `cancelAll` ends the timers of that scope only. The tower keeps one scope, that of the next lock, to put a new timer in its
place. The timer of a room is cancelled by nobody, so what happens in one room or at the entrance never touches that of another.

> 🤖 Machine decision, 2026-12-26: one life for the tower, instead of one for each room: a room is over with one timer in a scope of its own, and a second life would hold nothing more. Not validated by a
> human.

## 3. TowerOfNaia: the entrance

**At the start** (`whenLoaded`): every room is made ready (§4), the lock (18491) appears at (16409, 244438, 11620) heading -1048, and the Controller (18492) at (16608, 244420, 11620)
heading 31264.

**The lock.** The state holds its handle where the old class holds the lock itself: it is set and cleared in the same places.

- **A blow** at this lock: its HP in percent, cut to a whole number, are compared with a mark that lies on the lock (`ScriptState`), 90 at first. At or below the mark, once for each blow:

  | Mark | Wards (18493) as minions of the lock |
  | --- | --- |
  | 50 | 1 |
  | 10 | 2 |
  | any other | none |

  Then the Controller says `EMERGENCY_EMERGENCY_THE_OUTER_WALL_IS_WEAKENING_RAPIDLY`, and the mark goes down by 10. Without a Controller nothing of this happens.
- **Its kill:** the next lock appears after 5 minutes. The timer of an earlier one ends.
- "Broken" means below: the HP are at most a tenth of the most it can have, the tenth cut to a whole number.

**The Controller.**

| The player | What happens |
| --- | --- |
| clicks it | `18492-01.htm` while there is a lock, else `18492-02.htm` |
| pushes the button (`18492-05.htm`) | the lock is there and broken: the page of this name. Else a shock: the Controller casts the skill 5527 at the player |
| enters (`teleport`), no lock, or one that is not broken | nothing |
| enters without a party | goes to (-47271, 246098, -9120), at that very place |
| enters with a party whose leader is within 3,000 of the Controller | each member within 2,000 of it goes there, beside the place (`teleportNear`) |
| enters with a party whose leader is farther away | a shock, and nothing else |

Distances count the height and the size of both bodies (`LocationUtil.checkIfInRange`). Any member may push the button. Whenever somebody was let in, the lock is taken away (`spawns.despawn`) and the timer of the next lock is set to 20
minutes, in place of an earlier one.

**The Dwarven Ghost** (32370): only `.pages("32370-03a.htm", "32370-03b.htm")`. Its clicks and its talk belong to the workshop of Tully, whose page leads here.

## 4. TowerOfNaia: the rooms

One table, a row for each room: the machine, the zone, the entrance, the exit, the monsters. The monsters with place and heading are copied from `SPAWNS` of the old class.

| Machine | Zone | Entrance | Exit | Monsters |
| --- | --- | --- | --- | --- |
| 18494 | 200020 | 18250001 | 18250002 | 6: 22393, 22394 |
| 18495 | 200021 | 18250003 | 18250004 | 8: 22439 |
| 18496 | 200022 | 18250005 | 18250006 | 4: 22441, 22442 |
| 18497 | 200023 | 18250007 | 18250008 | 8: 22440 |
| 18498 | 200024 | 18250009 | 18250010 | 6: 22393, 22394, 22411 |
| 18499 | 200025 | 18250011 | 18250101 | 2: 22395 |
| 18500 | 200026 | 18250013 | 18250014 | 7: 22393, 22394, 22412 |
| 18501 | 200027 | 18250015 | 18250102 | 2: 22395 |
| 18502 | 200028 | 18250017 | 18250018 | 5: 22441 |
| 18503 | 200029 | 18250019 | 18250103 | 2: 22395 |
| 18504 | 200030 | 18250021 | 18250022 | 6: 22413 |
| 18505 | 200031 | 18250023 | 18250024 | 12: 18490 |

**The state** is a map from the machine to the `Pack` of its room. A room is taken while it is in the map, also when its monsters are dead.

| When | What happens |
| --- | --- |
| a machine is clicked | the room is taken: nothing. No party: `YOU_MUST_BE_IN_A_PARTY_IN_ORDER_TO_OPERATE_THE_MACHINE`. Else `manager.htm` |
| the switch is flipped (`go`) | the room is taken: nothing. No party: the same message. Else, in this order: whoever is in the zone and not of the party of the player is sent away, the entrance closes, the monsters appear, and the end is set to 5 minutes |
| the kill of one of the monsters is told, inside the zone of its room | `pack.fell`: with the last one the exit opens |
| the 5 minutes are over, and at the start | everybody in the zone is sent away, the room is free, the entrance opens, the exit closes, and every monster of the pack that is not dead goes |

- **Sent away** is `Parting.sendAway` with the players of the zone, `isCharacterInZone` as its question and `movements.teleport` to (16110, 243841, 11616), as today.
- The kill hook names all eleven numbers of the monsters. It asks the rows whose zone holds the NPC (`isInsideZone`), then the pack of that row, so a stranger of the same number and a monster of an
  earlier fight count nowhere.

## 5. CoreNaia

**The Mutated Elpy** (25604) stands at (-45474, 247450, -13994), heading 49152.

- **At the start** (`whenLoaded`): the challenge is over (below). Then `dates.resume(COMES_AT, ..)`, and without a date she comes at once. The date keeps its stored name:
  `ServerValue.named("TowerOfNaia", "elpyComesAt")`.
- **She appears** (`spawn`): the door 18250025 opens, the poison (zone 200100) and the pillar (zone 200101) go off.
- **Her kill:** the challenge runs. She comes back in 43,200 to 216,000 seconds, both included, each as likely as the others: a stored date (`dates.runAt`), since a timer of a script lasts a day at most. The door closes, the poison goes on, and ten basic
  spores (25613) appear at (-45464, 246768, -14210), heading 49152. What the challenge has counted before stays.

> 🤖 Machine decision, 2026-12-26: the date is stored under the name of the tower, instead of that of the new script: a server that is updated knows when she comes. Not validated by a human.

**The elements,** one table. All spores but the first ten appear where the elpy stood, with her heading.

| Spore | Scale | Its kill moves it by | Opposite | Epidos | Where they gather |
| --- | --- | --- | --- | --- | --- |
| fire, 25605 | fire and water | +2 | water | 25610 | (-45488, 246768, -14183) |
| water, 25606 | fire and water | -2 | fire | 25609 | (-44767, 247419, -14183) |
| wind, 25607 | wind and earth | +2 | earth | 25612 | (-46207, 247417, -14183) |
| earth, 25608 | wind and earth | -2 | wind | 25611 | (-45462, 248174, -14183) |

The Epidos that comes is of the element opposite to the spores that were slain.

**The challenge** is in one of four phases: quiet, running, gathering, given up. It counts the two scales, how many spores of an element have vanished by themselves, and the handles of the spores
it has brought.

**While it runs:**

| When | What happens |
| --- | --- |
| a spore appears (`spawn`), whoever has brought it | it walks to one of the six places of `SPORES_MOVE_POINTS`, each as likely as the others, which is its spawn point from then on. In 60 seconds it vanishes |
| a living basic spore vanishes, or the kill of one is told | two spores appear, each of a random element |
| a living spore of an element vanishes | one more has vanished. Below 600 of them its opposite appears. With the 600th the challenge is given up |
| the kill of a spore of an element is told | the scales, below |

Whoever vanishes goes after the next ones have come (`spawns.despawn`). A spore that is killed or vanishes is no longer one of the challenge.

**The scales.** A kill, in this order:

1. One less has vanished; the number may fall below 0.
2. Its scale moves by 2, the other one by 1 towards 0.
3. At 20, 40, 60, 80 or 100, on either side, with 50 %: every living spore of this element that the challenge has brought says one of `IT_S_S1`, `S1_IS_STRONG`, `IT_S_ALWAYS_S1` and `S1_WON_T_DO`,
   drawn for each, with `Fire`, `Water`, `Wind` or `Earth`.
4. Below 120 one spore comes. It is the opposite one when the scale leans (above 0 for fire and wind, 0 or below for water and earth) and a draw of 1,000 is above 200. Else its element is random.
5. At 120 or more they gather. The number of the vanished begins again at 0, and every living spore of the challenge is paused, wanders no more and walks to the place of the slain element, its spawn
   point from then on.

**While they gather** the challenge looks every 3 seconds:

- ten or more have arrived, or none of the spores lives any more: all that are left vanish, the Epidos appears at the place, heading 0, and the challenge is over;
- else each living one that stands at its spawn point (`movements.isAtHome`) vanishes and is counted as arrived.

The kill of a spore of an element takes its handle out of the challenge; that of a basic one is not heard, and its handle stays; who gathers is asked of those who live.

**Given up:** no kill is heard. 60 seconds later all spores vanish, and the challenge is over.

The timers of these two phases ask first whether the phase is still theirs.

**Over:** quiet again, everything counted is 0, the poison goes off, the pillar on.

- The minions of an Epidos have the numbers of the spores. They are heard like any spore, as today: outside a running or gathering challenge nothing comes of it.
- The `spawn` hook stays for the walk, since it hears of every spore. A handle is kept as `spawns.spawn` returns it: the hook runs a pass later, when the challenge may be over.
- The timer of a spore belongs to it, those of the challenge to the life of the server.
- The old class turns the pillar on and off again in one breath; only the last of these calls changes anything.

> 🤖 Machine decision, 2026-12-26: four named phases and a row for each element, instead of numbers and five arrays that belong together by their order. Not validated by a human.

## 6. BossFloors

| | Demon Prince | Ranku |
| --- | --- | --- |
| Template | 142 | 143 |
| Teleport Device | 32748 | 32752 |
| Boss | 25540 | 25542 |
| Seal breaker, one of each member | 15515 | 15516 |
| Entry | (-22208, 277056, -8239) | (-19008, 277024, -15000) |
| Exit | (-19024, 277122, -8256) | (-19008, 277122, -13376) |
| Cubic, and where it appears | 32375, (-22144, 278744, -8239) | 32374, (-19056, 278732, -15000) |

**The entry** is the talk with the device. First, unless the player is a game master, also for who comes back: no party: `gk-noparty.htm`; not its leader: `gk-noleader.htm`. Then `enterTogether` with the party
(`parties.partyOf`):

- rules: `EntryRule.fromLevel(78)`, `EntryRule.near(500)`, each has a seal breaker (`EntryRule.meeting`, `C1_S_QUEST_REQUIREMENT_IS_NOT_SUFFICIENT_AND_CANNOT_BE_ENTERED`). Another run and the lock are
  asked by the entry itself;
- `NEW`: one seal breaker of each member (`items.take`).

**The end.** The death of the boss takes the run of the day (`died(Reentries::lockRunOf)`; the template says `ON_FINISH`). Its kill sets the exit (`setExit`), closes the run
(`endIn(closesAfter)`, `closeOnceEmpty`) and brings the cubic, heading 0.

**The way out** is the talk with the cubic, inside only: what the old class of the floor does with the player there, `release` included, then `movements.teleportNear` to the exit. A place of three numbers lies in the open world, and up to 50
units beside it are as today.

- **The pages** `32374.htm`, `32375.htm`, `32748.htm` and `32752.htm` of `data/html/default` name `BossFloors`. `gk-noparty.htm` and `gk-noleader.htm` are the same in both folders, byte by byte: one pair moves
  to `Hellbound/Instances/BossFloors`, the other goes.
- **The templates** stand in two constants, `TEMPLATE_ID_DEMON_PRINCE` and `TEMPLATE_ID_RANKU`: `InstanceTermsTest` finds the script of a template by such a name.

## 7. What players notice

**The Tower of Naia:** who flips the switch of a room that is taken meanwhile, or enters by a page opened before the lock was gone, reads nothing. Today the inner name of the link stands in the chat, `go` or
`teleport`.

> 🤖 Machine decision, 2026-12-26: the inner name of a link is no longer shown, instead of a new way to write it: a link that has nothing to do does nothing, as in every converted script. Not validated by a
> human.

**The two floors,** the rules of the common entry (spec 015 §2):

- Who is in another occupied run keeps the whole party out; a run that everybody has left keeps nobody out.
- When several reasons keep a party out at once, another one may be named first.
- A game master who leads a party: the other members are asked for level, distance, seal breaker and lock. Today nobody is.
- A game master who is a member of the party is asked for nothing but another run. Today they are asked like everybody.
- The leader goes first, the others follow in turns. Everybody arrives exactly at the entry, no longer up to 50 units beside it.
- The run of the day is taken with the death of the boss, not 2.5 seconds later.

## 8. How the old behaviour is kept

The recorder of the runbook plays quests only. Two scenes on the started server play the tower and the core from the beginning to the end; they ask the old class by the old API and follow in the last group,
with the same outcomes. For the tasks the outcomes are read from the old class **before** it is replaced, and the test of each script pins them with `ScriptPlay`. Where the tables above and the old class
disagree the class is right, and the task says so.

| Test | Pins |
| --- | --- |
| `PackTest` | who stands: all, without one that fell, none; a copy |
| `TowerOfNaiaTest` | the lock at 91, 90, 50 and 10 %, with several marks passed by one blow, and a new lock that begins at 90; the wards and the line; 5 minutes after a kill, 20 after an entry; the shock; alone, with a party, the leader at 3,000 and beyond, a member at 2,000 and beyond; the two pages of the ghost. Each room with its doors, zone and number of monsters; no party, a room that is taken; the strangers before the first monster; the last kill, one outside the zone, one of the fight before; the end with monsters alive and dead, and the next fight; two parties in two rooms, where each fight ends at its own time, also when a lock is slain meanwhile |
| `CoreNaiaTest` | she comes at once, at the stored date, and soon when it has passed; the shortest and the longest wait; door, poison and pillar; each element with its opposite, Epidos and place; both scales; each border: 20, 100, 120, a draw of 200 and 201, the scale at 0 for fire and for water; the 599th and the 600th that vanishes; the look with nine and with ten that have arrived, with none left; a spore born in the pass in which they begin to gather; a kill in each phase; the next challenge begins at 0 |
| `BossFloorsTest` | both floors: each refusal with who is named, the page before anything else, also for who comes back; the seal breaker of each; the lock, the exit, the time and the cubic; the way out of each floor as in its old class; a cubic in the open world |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`: the last number that hits and the first that misses.
- **`BossFloorsTest`** plays on `DungeonStage`, as `CastleDungeonTest` does.
- **Shared tests:** `EntryOfAPartyTest` compiles only against old scripts: the two floors leave it, the town stays. The two cases of the spores in `TowerOfNaiaTest` move to `CoreNaiaTest`.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. The last group cleans the lists.

> 🤖 Machine decision, 2026-12-26: no delta specs, since no rule of the game changes. Not validated by a human.

## 9. Cost on the world loop

- **A room** brings at most 12 monsters in one pass, as today, and has one timer. Who is sent away goes in portions.
- **A kill** of one of the eleven monsters asks twelve zones for a point and looks into one set of handles.
- **The entrance:** a blow at the lock is one comparison. A party of nine at most is let in at once, as today.
- **The core:** a challenge begins with ten spores and has some twenty at most, ten more for each further kill of the elpy; each has one timer. A kill walks over them only when they speak or begin to gather, a
  look every 3 seconds only while they gather. While nobody has slain the elpy there is one waiting date and nothing else.
- **The poison** goes on and off for whoever is in the core at that moment, as today.
- **The floors** have no timer of their own. An entry looks for the run of each member, as every dungeon does.
- **Nothing grows with the players online.**

## 10. What goes

- `DemonPrinceFloor`, `RankuFloor`, one pair of their pages, and three lines of `HellboundLoader`.
- The maps and arrays of `TowerOfNaia` that belong together by their order, `StopRoomTask`, the names of its timers.
- Nothing in the server: other old scripts still use `InstanceScript`.

## Open questions

None.
