# Design

## 1. What the scripts are

| Script | In plain words | Remembers |
| --- | --- | --- |
| `BeastFarm` | whoever feeds a baby beast of the farm raises it, step by step, until it is tamed or full grown | nothing |
| `TalentShow` | once a day of the game a host leads through a show with singers, a circus and three acrobats | nothing |
| `FeedableBeasts` | the farm of older chronicles, whose beasts are nowhere in the world | deleted (§3) |

The first two: `Script` with `register(ScriptRegistration on)`, the services in the constructor, no `main`, the header and the authors of the
file stay. No loader names any of the three.

Whatever shares a package with a new script is judged by the rules of the new API. `BeastFarm` has its package to itself once `FeedableBeasts`
is gone, so it stays where it is, as `FrozenLabyrinth` does beside the folders of its NPCs. `TalentShow` moves into a folder of its own, as the
three other scripts of the Fantasy Isle have one.

> The owner decided this on 2026-12-25: the moves. That of `BeastFarm`, planned before, fell away with the deletion.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `pet.TamedBeasts` | gives a player a tamed beast (§4) | `BeastFarm` |
| `pet.BeastTamed` | the fact that a player has tamed a beast | quests 20 and 655 |
| `Scenes.select(Player player, Npc npc)` | the NPC is the target of the player from now on, as after a click; calls `player.setTarget` | `BeastFarm` |

Everything else exists: `Spawns`, `NpcAi`, `Movements`, `Speech`, `Drops`, `Timers`, `GestureShown`, `MusicPlayed`.

> 🤖 Machine decision, 2026-12-25: `Scenes.select`, instead of a method of `NpcAi`: it changes what the player sees selected, not what the
> NPC does. Not validated by a human.

## 3. The older farm goes

> The owner decided this on 2026-12-25: `FeedableBeasts` is deleted, not converted.

None of its 63 wild beasts (21451 to 21507, 21824 to 21829) is in the spawn data of High Five, and no other script brings one. It has no page,
no loader, no test and no text of its own.

**What goes from `TamedBeast`**, since only this script made a beast of the older kind:

- the constructor without `isFreyaBeast`, and `onReceiveFood`;
- the count of its minutes: `remainingTime` with its getter and setter and its two constants, and the half of `CheckDuration` that
  eats by the skills 2188 and 2189;
- what it did of its own accord: `CheckOwnerBuffs` with its task, and in `onOwnerGotAttacked` everything after the two questions whether the
  owner is in the game and near.

**What stays:**

- The beast of `BeastFarm`: it eats its spice once a minute or goes, follows, uses its abilities when told, and stays near an owner who is
  attacked.
- The NPC templates of the 63 beasts and of the six tamed ones: they are data of the client, and a game master can still call a wild one.
- The spices 6643 and 6644, their skills, and the lines the beasts said in `NpcStringId`: data of the client too.
- The class `FeedableBeast`: the beasts of `BeastFarm` are of it.

**What leaves the shop:** the Old Golden Spice (6643) goes from the three buy lists of Quigby (35628), the only ones that sell it. Nobody
sells the Old Crystal Spice (6644). The test reads the shipped buy lists and finds no list with either item.

> 🤖 Machine decision, 2026-12-25: Quigby stops selling the Old Golden Spice, instead of selling on an item that feeds no beast of the
> world. Who holds one keeps it. Not validated by a human.

**What waits for the merged tree** (task 6.2), since it reaches into `Player`, `Hostility` and a scene of the started server. From here on every
tamed beast is made with `isFreyaBeast` true: `Spawn` asks a class for a constructor with a template, `TamedBeast` has none, so nobody can call
one without an owner. The flag, `isFreyaBeast()` and the constructor with only an id go, `Hostility` answers `false` for every `TamedBeast`, and
`onOwnerGotAttacked` loses its attacker, whom it no longer looks at.

> 🤖 Machine decision, 2026-12-25: the unused half of `TamedBeast` goes with the script, instead of staying behind without a caller. Not
> validated by a human.

## 4. A beast is tamed

`TamedBeasts` is a bean in the root of the slice `pet`: a script may neither create a world object nor change one.
`tame(Player tamer, Location place, Beast beast)` gives the player a beast that eats `beast.food()` out of the bag of its owner.

- `Beast` is a record inside of it: `npcId`, `food`, `name`, `abilities` (a list of `SkillHolder`).
- In this order: the constructor of `TamedBeast` with `isFreyaBeast` true, the name, `broadcastInfo`, running, the abilities in their order, and
  at last the fact.
- `DomainEvents.publish(new BeastTamed(tamer))`. `BeastTamed(Player tamer)` is a `WorldFact`.

The quests hear of it in the same pass, quest 20 before quest 655, as they are called today:

- `on.happened(BeastTamed.class, tamed -> ...)` in `register` of each: the jewel (`findTheJewel`) and the crystals (`giveCrystals`) with the
  services of the quest itself. What they check and give stays.
- The static methods `checkJewelOfInnocence` and `checkCrystalofPurity` stay while an old script calls them. An old script tells no fact and the
  new one calls no quest, so nobody is paid twice in between. They go with the conversion of `BeastFarm`, their last caller.

> 🤖 Machine decision, 2026-12-25: a fact the quests listen to, instead of a call from the farm: the quests get their services through the
> constructor, and the farm need not know who asks for tamed beasts. Not validated by a human.

## 5. BeastFarm

**The beasts.** One table with four rows; the two ids of a cell are the beast fed with golden spice and the one fed with crystal spice.

| Kind | Baby | Young | Adult | Full grown | Tamed | Its name in the name of a tamed one |
| --- | --- | --- | --- | --- | --- | --- |
| Kookaburra | 18873 | 18874, 18875 | 18876, 18877 | 18878, 18879 | 18869 | Alpine Kookaburra |
| Cougar | 18880 | 18881, 18882 | 18883, 18884 | 18885, 18886 | 18870 | Alpine Cougar |
| Buffalo | 18887 | 18888, 18889 | 18890, 18891 | 18892, 18893 | 18871 | Alpine Buffalo |
| Grendel | 18894 | 18895, 18896 | 18897, 18898 | 18899, 18900 | 18872 | Alpine Grendel |

**The spices.** Each is a skill, and `skillSeen` of these 28 NPCs hears of it. Only a skill meant for the NPC itself counts
(`seen.targets().contains(seen.npc())`).

| Skill | Spice | Item |
| --- | --- | --- |
| 9049, 9050 | golden, crystal | 15474, 15475 |
| 9051, 9052 | blessed golden, blessed crystal | as the plain one: a beast tamed with it eats plain spice |
| 9053, 9054 | golden and crystal of the grade S | - |

**What happens.** First the beast shows that it eats: gesture 2, whatever comes of it. Then, with "its spice" for the kind it was raised with:

| Beast | Spice | Outcome |
| --- | --- | --- |
| Baby | golden, crystal | grows into the young one of that spice, always |
| Baby | blessed | 33 %: works, and then 75 % tamed, else the young one of that spice |
| Baby | grade S | 33 %: works, and then 75 % the full grown one of that spice, else the young one |
| Baby | blessed or grade S that does not work | the beast runs and attacks the feeder: `ai.attack(beast, feeder, 1)` |
| Young | its spice, plain | 40 %: grows into the adult one |
| Adult | its spice, plain | 20 %: tamed; if not, 25 %: grows into the full grown one |
| Young, adult | any other of the six | nothing |
| Full grown | any | it spits the food out: `ScriptText.BEAST_SPAT_OUT_FEED`, and one piece of the spice falls down for the feeder (`drops.drop`) |

- The data let the blessed ones and those of the grade S be used on a baby only, so the full grown never see them.
- **Growing:** `spawns.despawn(beast)`, the next one comes at its place with its heading (`spawns.spawn`), `ai.attack(next, feeder, 99_999)`
  and `scenes.select(feeder, next)`.
- **Tamed:** `spawns.despawn(beast)`, then `tamedBeasts.tame` at its place, with golden spice (15474) or crystal spice (15475) as its food,
  and one of six natures, each as likely as the others:

| Name | Abilities (level 1) |
| --- | --- |
| `<kind> of Focus` | 6432, 6668 |
| `<kind> of Guiding` | 6433, 6670 |
| `<kind> of Swifth` | 6434, 6667 |
| `Berserker <kind>` | 6671 |
| `<kind> of Protect` | 6669, 6672 |
| `<kind> of Vigor` | 6431, 6666 |

The spelling "Swifth" stays. The script keeps no state: what a beast is and what it was raised with is in its id.

> 🤖 Machine decision, 2026-12-25: a table with one row for each kind, instead of an entry for each of the 20 beasts that grow: the four kinds
> differ in their numbers only. Not validated by a human.

## 6. TalentShow

As `Parade` beside it: `Life world = Lives.begin()`, and in `whenLoaded`
`timers.with(world).every(GameTime.until(20, 30), Duration.ofMillis(GameTime.MILLIS_PER_IG_DAY), this::begin)`.

**The host** (32433) appears at (-56698, -56430, -2008), heading 32768. Everything below is one table of the script, counted in seconds from
there, and its timers belong to the host (`timers.with(host)`). Lines are shouted (`speech.shout`), numbered as in `MESSAGES` of the old class;
walks are `movements.moveTo`.

| At | What happens |
| --- | --- |
| 0 | line 0 |
| 30, 31, 37, 41, 46 | lines 1, 2, 3, 4, 5 |
| 49 | line 6, he walks to (-56511, -56647), music `NS22_F`, the singers come |
| 264 | line 7, he walks back to his first place |
| 276, 281 | lines 9, 10 |
| 286 | he walks to (-56483, -56665, -2034), music `TP05_F`, the circus comes |
| 386 | line 11, he walks back to his first place |
| 391, 396 | lines 12, 13 |
| 401 | the first acrobat (32439) at (-56700, -56385), for 49 seconds |
| 408, 413 | lines 14, 15 |
| 418 | line 16, the second acrobat (32440) at (-56700, -56340), for 32 seconds |
| 427, 432 | lines 17, 18 |
| 437 | the third acrobat (32441) at (-56703, -56296), for 13 seconds |
| 445, 450 | lines 19, 20 |
| 450.4 | he walks to (-56702, -56340), the staff comes |
| 453.2 | he walks to (-56730, -56340) |
| 455, 460 | lines 21, 22 |
| 465.4 | he walks to (-56702, -56340) |
| 467.2 | he walks to (-56730, -56340) |
| 471.3 | he goes |

**The others** come by `spawns.spawn`, and their timers belong to each of them (`timers.with(npc)`), counted from their own appearance. The
gesture is number 1 (`GestureShown.of`). Where each appears, and with which heading, is copied from the events 6, 10, 14, 17, 20 and 23 of the
old class.

| Who | Does | Goes after |
| --- | --- | --- |
| Leyla Mira (32431) and six singers (32432) | a gesture every 6 seconds; after 215 seconds no more of them, a walk to (-56594, -56064). Leyla Mira walks to (-56657, -56338) as she comes | 224 |
| Nine of the circus (32442 to 32446) | walk their rounds, below; after 100 seconds a walk to (-56343, -56330) | 101 |
| Three acrobats | a gesture after 2 seconds | above |
| Five of the staff (32424 to 32428) | a gesture after 5.5 seconds; after 19.7 seconds line 23 and a gesture | 20.9 |

**The rounds of the circus.** A round is a list of places, each with the time until the next one, copied from `WALKS` of the old class. The first
place is walked to at the time given here; after the last one the round begins again.

| Round | Who | First walk after | Places | Begins again at |
| --- | --- | --- | --- | --- |
| 1, 2 | 32442 | 3 s | 7 each | the first |
| 3, 4 | 32443 | 3 s | 10 each | the first |
| 5 | 32444 | 3.5 s | 6 | **the second** |
| 6, 7 | 32445 | 4 s | 10 each | the first |
| 8, 9 | 32446 | 3 s | 13 each | the first |

A round goes on until the NPC goes, so it may lead somebody away from the last walk in the last second, as today.

- Line 8 is never said, and the staff makes no gesture after 12.5 seconds although the old class writes one: a timer of that name runs already.
  Both stay so.
- The line in the log that says when the show begins goes, as it went from `Parade`.

> 🤖 Machine decision, 2026-12-25: the times of the host are counted from his appearance and stand in one table, instead of each step setting
> the timer of the next: the show can be read from top to bottom. A step no longer waits for the one before it, which is a matter of
> milliseconds. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: whoever performs gets the timers where the script calls them, instead of in a `spawn` hook with a field "the
> show has begun": nothing else in the data or the scripts brings these NPCs. Not validated by a human.

## 7. What players notice

- **Players:** the Old Golden Spice is gone from the buy list of Quigby. Nothing else: the places, chances, lines and times are those of the
  old classes; what they do oddly is kept.
- **A game master** who calls a wild beast of the older farm: it does nothing when it is fed. It no longer eats, talks, grows or is tamed, and
  the spice is spent.

## 8. How the old behaviour is kept

The recorder of the runbook plays quests only, so nothing is recorded here. The outcomes are read from the old class **before** it is
replaced, and the test of each script pins them with `ScriptPlay`. The old class stands in the worktree of the task until then; the tables
above were read from it, and where the two disagree the class is right and the task says so.

| Test | Pins |
| --- | --- |
| `TamedBeastsTest` | food, place, name, the abilities in their order; the fact, once and last |
| the tests of the quests 20 and 655 | what they pin today, with the fact in place of the call; a player without the quest gets nothing |
| `ScenesTest` | the NPC becomes the target of the player |
| `BeastFarmTest` | each of the 28 beasts with each spice it can be given; 33, 75, 40, 20 and 25 % at their borders; the food and all six natures of a tamed one, with the name of its kind; hate 1 and 99,999; the target only of one that has grown; the spice that falls down, golden and crystal; a skill meant for another beast; another skill |
| `TalentShowTest` | nothing before 20:30 of the game; every line of the host at its time and in its order; who comes, where and for how long; the gestures of each group, and that the singers stop; one whole round of each of the nine and where it begins again; nobody is left at the end; the next show a day of the game later |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`, as `PlainsOfLizardmanTest` does: the last number
  that hits and the first that misses.
- **Creating a `TamedBeast`** is caught with `mockConstruction`, as other tests of the server do; the real one is played by the scenes of the
  whip on the started server already.
- **The deletion** needs no test of its own: the compiler finds a caller that is left, `BeastOrderTest` and the scenes of the whip play the half
  of `TamedBeast` that stays.
- **`ScriptPlay` is not changed.**
- **Each converted script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. A script that has only been
  moved is a new name on the list of the old scripts, so group 1 never goes out without group 5. The last group cleans the lists.

> 🤖 Machine decision, 2026-12-25: no new scene on the started server. Its start already checks that every NPC a registration names exists. The
> ids of the show stand in no registration, so its test compares them with the list of §6. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: no delta specs, since no rule of the game changes. Not validated by a human.

## 9. Cost on the world loop

- **A spice** is told to every beast within 1,000 of the player, as today; all but the one it is meant for stop at the first question. That one
  costs a look into a table that is made once, up to two draws, a third for the nature of a tamed one, and at most one NPC gone and one come.
- **Tamed:** quest 655 walks over the members of the clan in the game, as today, once for each tamed beast.
- **Timers:** none in `BeastFarm`. The show sets some 25 for the host at once, every four hours, and one or two for each of at most nine others at
  a time. The check that ran once a minute from the first show on, and did nothing, goes.
- **Nothing grows with the players online.** What players call is bounded by them: one spice brings one beast at most.

## Open questions

None.
