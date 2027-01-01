# Design

## 1. What the scripts are

| Script | In plain words | Remembers |
| --- | --- | --- |
| `KrateisCube` | a monster killed in Kratei's Cube is worth points to the player who killed it | nothing |
| `HandysBlockCheckerEvent` | the four Entrance Managers put whoever clicks them on the list of their arena | nothing |
| `Shadai` | the blacksmith of Hellbound stands in one place by day and in another by night | nothing |
| `SecretArea` | Soldier Ginby leads a player to Lelrikia, and she sends the player back | nothing |
| `EkimusMouth` | four mouths at the Seed of Infinity, open or closed by its stage, tell the way into the halls | nothing |
| `DragonValley` | monsters of the valley call others when they are struck, and a spoiled one strengthens the party that killed it | on the monster |
| `MonasteryOfSilence` | the Solinas attack whoever carries a weapon, and the knights train on scarecrows | on the monster |

All of them: `Script` with `register(ScriptRegistration on)`, the services in the constructor, no `main`, the header and the authors of the
file stay. `GraciaLoader` and `HellboundLoader` lose the lines of the converted classes: a loader makes its scripts without services.

`KrateisCube` and `HandysBlockCheckerEvent` lie beside `TalentShow`, which stays old. Whatever shares a package with a new script is judged
by the rules of the new API, so the two move into folders of their own first. The other five have theirs.

## 2. What the common code gets

| Where | What | For |
| --- | --- | --- |
| `KrateiCube.countMonster(Player killer)` | the arena the killer plays in counts one monster for them; nothing for anybody else | `KrateisCube` |
| `BlockChecker.openArenas()` | the waiting lists of the four arenas, once at the start | `HandysBlockCheckerEvent` |
| `BlockChecker.register(Player player, int arena)` | puts the player on the list, or says why not (§4) | `HandysBlockCheckerEvent` |
| `Scenes.showAsSummoned(Npc npc)` | who sees the NPC from now on sees it appear like a summoned one; calls `SummonAnimation.show` | `DragonValley` |

`KrateiCube` and `BlockChecker` are beans of the slice `minigame` already; the three methods are instance methods, so a script takes them
through its constructor. Everything else exists: `Spawns`, `NpcAi`, `Casting`, `Death`, `Drops`, `Movements`, `Neighbours`, `Parties`,
`Reflections`, `Speech`, `Timers`, `SeedOfInfinity`.

> 🤖 Machine decision, 2026-12-25: the rules of joining an arena go into `BlockChecker`, instead of a service that only hands out the
> manager. A script may not call `HandysBlockCheckerManager.getInstance()`, and who may join belongs to the game, not to the NPC. Not
> validated by a human.

> 🤖 Machine decision, 2026-12-25: `KrateiCube.countMonster`, instead of the script asking for the arena and changing its points: the same
> slice counts the players killed. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: `Scenes.showAsSummoned`, beside `changeLook`, instead of a call of the static `SummonAnimation` in the
> script. Not validated by a human.

## 3. KrateisCube

- `on.npc(18579 to 18600).kill(kill -> cube.countMonster(kill.player()))`.
- The points go to the killer alone, also when their summon struck last; a player in no arena gets none.
- `countMonster` finds the arena with `arenaOf` and calls `addPoints(killer, false)`; how many points that is stays in `KrateisCube.xml`.

## 4. HandysBlockCheckerEvent

With `l2nx.block-checker.enabled` off the script registers nothing, as `MonumentOfHeroes` does without the Olympiad. The setting is read at
the start only.

- `on.whenLoaded(blockChecker::openArenas)`.
- The managers 32521 to 32524 are the arenas 0 to 3: `firstTalk(talk -> blockChecker.register(talk.player(), arena))`. No page is opened.

`BlockChecker.register`, in this order:

1. Twelve players on the list: `YOU_CANNOT_REGISTER_BECAUSE_CAPACITY_HAS_BEEN_EXCEEDED`.
2. A match in the arena: `THE_MATCH_IS_BEING_PREPARED_PLEASE_TRY_AGAIN_LATER`.
3. `addPlayerToArena`, which has refusals and messages of its own and stays as it is. Refused: nothing more.
4. The player is shown both teams (`Teams`).
5. Both teams have `min-team` players or more: `updateEvent()`, then both teams are asked whether they are ready (`ReadyAsked`) and shown
   ten seconds (`StartsIn(10)`). This happens again for each player who joins later.

## 5. Shadai

- `on.npc(32347).spawn(...)`: `timers.with(shadai).every(1 minute, ...)`. The timer ends with the NPC, a respawn begins a new one.
- Each time: the place of the hour is (16882, 238952, 9776) by day and (9064, 253037, -1928) by night (`GameTime.isNight()`). When his x is
  another one, `spawns.moveSpawnPoint` and `movements.teleport` to it. So he follows the hour within a minute, and a minute after a respawn.
- Both places are written without a heading, as today.

> 🤖 Machine decision, 2026-12-25: the look once a minute stays, instead of a new fact "the night has begun": one NPC in the world asks, and
> a respawn at the wrong hour would need the look all the same. Not validated by a human.

## 6. SecretArea

- `area = reflections.of(TEMPLATE_ID, Object.class, Object::new)` with the template 117; the run has no state.
- The link `enter` of Ginby (32566): `area.enter(player, (-23758, -8959, -5384))`, then the page `32566-01.html`. The page is shown after a
  refusal too ("in another instance zone"), as today.
- The link `exit` of Lelrikia (32567): `movements.teleportNear(player, (-185057, 242821, 1576))`, then `32567-01.html`. The player stays a
  member of the run, which closes a second after it is empty (its template).
- The links stand on pages of the quests 10270 and 10272. They name the script `SecretArea`, so the name stays, and no page changes.
- `InstanceTermsTest` lists 117 as a dungeon without a lock already.

## 7. EkimusMouth

- `on.whenLoaded(() -> show(seed.stage()))` and `on.happened(SeedOfInfinityStageBegan.class, began -> show(began.stage()))`;
  `SeedOfInfinity` comes through the constructor.
- `show(stage)`: every mouth that stands goes (`spawns.findAll` of 32537 and 32538, `spawns.despawn`), then four appear at the four places
  of today: open ones (32537) at the stages 1 and 4, closed ones (32538) at any other.
- The open mouth: `firstTalk("32537.htm")` and two links.

| Link | Stage 1 | Stage 4 | Any other |
| --- | --- | --- | --- |
| `hos_enter` | `32537-1.htm` | `32537-2.htm` | nothing |
| `hoe_enter` | `32537-3.htm` | `32537-4.htm` | nothing |

- A visitor no longer gets a quest state with the name of the script: nothing reads it.

> 🤖 Machine decision, 2026-12-25: the mouths are found by their kind, instead of being kept in a `ScriptState`: nothing else in the data or
> the scripts brings these two kinds, and what is not remembered cannot be wrong. Not validated by a human.

## 8. DragonValley

**Told of a kill at once.** The Exploding Orc Ghost (22818), the Necromancer of the Valley (22858) and the sixteen monsters that react to
spoiling (22822 to 22834, 22860 to 22862) get `death.tellOfTheKillAfter(npc, Duration.ZERO)` when they appear. Three of them (22823, 22826,
22828) appear like summoned ones: `scenes.showAsSummoned`.

**The necromancer calls ghosts.** State on the NPC: `Necromancer { int ghosts }`, at most 2 in its life.

- A blow that leaves it alive calls with a chance of 1 %, its death with 20 %, while `ghosts` is below 2.
- One Exploding Orc Ghost comes, with the animation, 20 above the place of the necromancer and with its heading. If it was the first ghost,
  a Wrathful Orc Ghost (22819) comes too in half of the cases, without the animation. Each attacks who struck (`attack.attacker()`,
  `kill.attacker()`: the player, or the summon).
- A blow that kills is no call of its own: the script hears of it when the NPC is dead already.

**The ghost explodes.** Only one that was called: a ghost from elsewhere has nobody to watch.

- The script notes the object id of the enemy where it calls the ghost, and `timers.with(ghost).every(3 seconds, ...)` looks for it with
  `World.findObject`.
- The enemy is within 250 (with the height): the looks end, `ai.pause(ghost)`, `casting.cast(ghost, SELF_DESTRUCTION)` (6850). Farther away:
  the next look. The enemy has left the world: the looks end.
- `castFinished` with the skill 6850: `death.kill(ghost, cast.target())`.

> 🤖 Machine decision, 2026-12-25: the timer begins where the ghost is called and keeps the id of the enemy itself, instead of a timer for
> each ghost that appears and a `ScriptState` with the enemy. Not validated by a human.

**The drakos call assassins** (22822, 22824, 22862). State on the NPC: `Drakos { boolean hasCalled }`. A blow that leaves it alive and below
half of its HP calls with a chance of 5 %, once in its life: 3 to 5 Drakos Assassins (22823) near it (`spawns.summonNear`), 20 above, each
attacks who struck.

**A spoiled monster.** The sixteen of above, killed while spoiled (`npc instanceof Attackable monster && monster.isSpoiled()`):

- It drops one herb for the killer (`drops.drop`): 8604 or 8605, half and half.
- A party of three or more gets Morale Boost (6885) by the sum of its points. A member counts from level 80 on, with a third class, less
  than 1,500 from the body. A sum of 1, 2 or 3 gives the level 1, 2 or 3; below 1 there is none. Every member less than 1,500 away gets it,
  counted or not (`casting.strikeEach`).

| Points | Classes |
| --- | --- |
| 1.5 | Arcana Lord |
| 1.4 | Elemental Master, Spectral Master |
| 0.9 | Fortune Seeker |
| 0.8 | Eva's Templar, Shillien Templar |
| 0.7 | Dreadnought, Maestro |
| 0.6 | Hell Knight, Phoenix Knight |
| 0.5 | Trickster |
| 0.4 | Soul Hound (both), Spectral Dancer, Sword Muse |
| 0.3 | Archmage, Mystic Muse, Soultaker, Storm Screamer, Titan |
| 0.2 | Adventurer, Dominator, Doombringer, Duelist, Ghost Hunter, Ghost Sentinel, Grand Khavatari, Moonlight Sentinel, Sagittarius, Wind Rider |
| 0.1 | Doomcryer, Judicator |
| 0 | Hierophant |
| -0.6 | Cardinal, Eva's Saint, Shillien Saint |

The table is a `switch` over `PlayerClass` with one line for each number. The sum stays a `double`, added in the order of the party.

> 🤖 Machine decision, 2026-12-25: the sum is not turned into whole tenths, although 0.6 + 0.3 + 0.1 is a little less than 1 today and such a
> party gets nothing. That is a change of the game, for an issue of its own. Not validated by a human.

## 9. MonasteryOfSilence

**A scarecrow** (18912) cannot be hurt (`death.prevent`) and does nothing (`ai.pause`). Every 30 seconds it looks at the living within 400
(`neighbours.of`) who do not fight:

- a knight (18909) runs and attacks it with a chance of 30 %: `ai.attack(knight, scarecrow, 100)`;
- a captain (18910) says one of three lines with a chance of 3 % and calls no knight for the next ten seconds.

**Struck by a player.** "Hates most" is `ai.enemyOf(npc) == attack.player()`, "can" is `casting.canCast`.

| Who | Chance | Asks | Does |
| --- | --- | --- | --- |
| Knight 18909 | 10 % | hates the player most, can | 6311 at the player |
| Captain 18910 | 20 % | alive, below half of its HP, not `isBusy` | 6313 on itself if it can; says "For the glory of Solina" in the general chat; a knight comes where it stands and attacks the player; `isBusy` |
| Guide 22789 | 3 % | hates the player most, can | 6303 at the player |
| Seeker 22790 | 33 % | hates the player most, can | 6305 on itself |
| Ascetic 22793 | always | hates the player most, not `isWatching` | watches the player |

**Who carries a weapon.** Guide, Seeker, Savior (22791) and Ascetic attack on sight only a player with a weapon in the hand:
`attacksOnSight(player -> player.getActiveWeaponInstance() != null)`. Such a player, or the summon, comes into the aggression range:

1. The skill, if it can: Guide 6304 with 3 %, Seeker 6306, Savior 6308, Ascetic 6310 with 3 %. The Ascetic begins to watch the player
   besides.
2. It says "You cannot carry a weapon without authorization" if it does not fight yet.
3. It attacks the player, also when the summon came near.

**State on the NPC.**

- `Captain { boolean isBusy; TimerScope calm }`: set by the call of a knight and by a line at the scarecrow. Only the line sets a timer of
  ten seconds that clears it; while that one runs, another line starts none.
- `Ascetic { boolean isWatching }`: watching means one timer, `timers.with(ascetic, player).after(20 seconds, ...)`. With 3 % the Ascetic
  then casts 6310 at the player, if it can, and may watch again. Otherwise it stays `isWatching` until it dies.

**The Divinity clan** (22794, 22795): a skill that provokes (`EffectType.AGGRESSION`) and is aimed at the NPC itself
(`seen.targets().contains(seen.npc())`) makes it say one of two lines with the name of the caster and attack the caster.

> 🤖 Machine decision, 2026-12-25: the captain cries out while he is busy too, and an Ascetic that has missed its 3 % never tries again. Both
> look like slips of the old script; they are kept, instead of being repaired in silence. Not validated by a human.

## 10. What players notice

- **Secret Area:** a player arrives at the very place, today up to 50 beside it. The way out keeps its spread.
- **Dragon Valley:** a ghost whose enemy has left the game, or was a summon that is gone, does not explode any more; today it does when it
  stands near the place where the enemy was last.
- **Dragon Valley:** a dead member of the party gets no Morale Boost.
- **Dragon Valley:** a monster called by a blow of a summon that is gone by now attacks the owner; today the script fails there, and the
  monster has no enemy.

Nothing else. The first comes from the common entry, the third from `strikeEach`; both are so in the scripts converted before, too.

The owner has accepted these four, and the two moves of group 1 (2026-12-25). What the old scripts do oddly and this change keeps is filed
as issues and repaired by tasks of their own after the conversion.

## 11. How the old behaviour is kept

The recorder of the runbook plays quests only, so nothing is recorded here. The outcomes are read from the old class **before** it is
replaced, and the test of each script pins them with `ScriptPlay`. The old class stands in the worktree of the task until then; the tables
above were read from it, and where the two disagree the class is right and the task says so.

| Script | Its test pins |
| --- | --- |
| `KrateisCube` | first and last monster count; a player in no arena gets nothing (`KrateiCubeTest`), the arena is told of a monster, not of a player |
| `HandysBlockCheckerEvent` | each manager leads to its arena; nothing is registered with the setting off. In `BlockCheckerTest`: full, running, refused by the manager, one player short of the minimum in either team, minimum reached |
| `Shadai` | nothing before the first minute; night, day and back; no move while he stands right; nothing after he is gone |
| `SecretArea` | entry into a new run and back into the own one, a refusal, both pages, the way out into the open world |
| `EkimusMouth` | the five stages at the start of the server; a change of the stage leaves four; both links at 1 and 4 and at a stage between |
| `DragonValley` | every chance at its border; two ghosts at most, by one call or by two; the enemy is the summon when the summon struck; a ghost at 249 and at 250; the enemy leaves; 3 and 5 assassins, never twice; no herb without spoil; the points of all 36 classes; level 79, second class, distance 1,500, a party of two; the borders 1, 2 and 3 |
| `MonasteryOfSilence` | every row of the tables of §9 at its border; armed and unarmed; the line at the scarecrow holds the captain back for ten seconds; the Ascetic after 20 seconds with and without its 3 %, and when the player has left; a skill that provokes somebody else |

- **Chances** are played with a `RandomGenerator` of the test bound by `FixedClockBinding`, as `PlainsOfLizardmanTest` does: the last number
  that hits and the first that misses.
- **State:** a second NPC of the kind and a respawn begin fresh, for each of the four state classes.
- **`ScriptPlay` is not changed.** `finishCast` tells of no target; that the player gets the credit for a ghost is played by firing
  `OnNpcSkillFinished` at the listeners of the template in the test.
- **Each script is broken once on purpose:** a test turns red for that reason, or the test is made stronger.
- **The frozen lists** of `archunit-store` are not touched by a task: fewer violations than listed are allowed. A script that has only been
  moved is a new name on the list of the old scripts, so group 1 never goes out without groups 2 and 3. The last group cleans the lists.

> 🤖 Machine decision, 2026-12-25: no new scene on the started server. Its start already checks that every NPC and page a registration names
> exists and that no two scripts answer the same first talk; the pages only a handler opens are opened by the tests. Not validated by a
> human.

> 🤖 Machine decision, 2026-12-25: no delta specs, since no rule of the game changes; the four points of §10 are listed here only. Not
> validated by a human.

## 12. Cost on the world loop

- **No timer for a blow.** A blow costs a draw and a look at the state of the NPC. Timers belong to: Shadai (one a minute), the four
  scarecrows of the data (one in 30 seconds each), a called ghost (one in 3 seconds until it explodes or dies), an Ascetic that watches
  (one), a captain that has cried out (one).
- **Nothing grows with the players online.** A scarecrow walks over the NPCs within 400; `spawns.findAll` asks an index by kind; a party has
  nine members at most, and its boost goes through `MassWork`.
- **What is called is bounded by its caller:** a necromancer calls two ghosts in its life, a drakos five assassins at most.
- A change of the stage moves eight NPCs in one pass.

## Open questions

None.
