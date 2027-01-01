# Design

Fourteen tasks, one for each behaviour. Each repair sits where the fault is and adds no type. Each has a test that is red before it, but for the
cleanup of §4. In the paths below `effects/` is `scripts/handlers/skill/effects/`, `skills/` is `data/stats/skills/`, and the other classes are in the
server module.

## 1. Casts and their targets

### 1.1 Mass Resurrection with nobody selected (#873)

**Wrong.** A player presses Mass Resurrection (1254) with nobody selected. Two places ask for a selected target, though the target type `CORPSE_CLAN`
finds the dead by itself:

- `CastRules.targetOf` (`CastRules.java:151`) gives the selected target, and `isFit` (`:156`) refuses when there is none. The client is let go of the
  button without a word.
- `CastTargets.aimOf` (`CastTargets.java:47-62`) asks the same again when the cast begins. Behind the first refusal nobody has met it. With an item
  selected it is not met either: `PlayerAI.thinkCast` puts the first dead one in the place of the selected thing for the moment of the cast, but only
  when something is selected.

A selected gate of a castle that is not under siege also refuses the skill today, and so does a monster without the forced use (`:83`).

**Repair.** `CORPSE_CLAN` joins the types whose target is the player in `CastRules.targetOf`, and those whose aim is the first of the targets found in
`CastTargets.aimOf`. `findsItsTargetsItself` keeps the flag pole alone; its comment too.

The refusal of today lets the client go of the button. Allowed, the skill gets that far with nobody dead around too: `PressedSkills.use` hands no
target to `setIntentionCast`, and `CreatureAI.checkTargetLost` ends the intention without a packet. So `PressedSkills.use` sends `ActionCancelled`
when `targetOf` has found nobody. It still answers `true`, as today with an item selected.

> 🤖 Machine decision, 2026-12-26: the player as the target that the rules ask about, as for `CLAN` and `PARTY`, instead of an exception for a missing
> one. What is selected cannot matter then, a gate or a monster neither. Not validated by a human.

**Test.** `CastRulesTest` (new): the skill is allowed with nobody, an item, a gate and a monster selected. Red before for all but the item. A skill
for one target is still refused with nobody selected. `CastTargetsTest` (new): the aim of `CORPSE_CLAN` with nobody selected is the first of the found
ones, and nobody when none is found. Red before. `PressedSkillsTest` (new): the skill is allowed and finds nobody: the client is let go of the button
once, and the answer is `true`; red before. With a dead one found nothing of that kind is sent.

`cast-refusals.txt` holds the answers of a started server, and its test needs one. The five lines 962 to 966 become these eleven, which follow from
the rules and from the lines of `self-sacrifice`; the id of the skill is `e6040000`:

```
mass resurrection: begins
mass resurrection, paralyzed: refused released
mass resurrection, dead: refused released
mass resurrection, fishing: refused 1448(00000000)
mass resurrection, observing: refused 781(00000000) released
mass resurrection, sitting: refused 31(00000000) released
mass resurrection, feigning death: refused released
mass resurrection, five seconds to go: refused 2303(0200000004000000e6040000010000000100000005000000)
mass resurrection, two minutes to go: refused 2304(0300000004000000e60400000100000001000000020000000100000005000000)
mass resurrection, two hours to go: refused 2305(0400000004000000e604000001000000010000000200000001000000030000000100000005000000)
mass resurrection, held back: refused 48(0100000004000000e604000001000000)
```

The first line stays "begins" with nobody dead around: `CastRefusals.outcome` writes packets down only for a refusal.

**Noticed.** With nobody dead around nothing is cast and nothing is paid, as today with an item selected. Any other skill that is allowed and finds
nobody lets the client go of the button now too.

### 1.2 Who is provoked (#1013)

**Wrong.** `TargetMe.java:57-60` and `TargetMeProbability.java:58-61` select `effector.asPlayer()`. This is the player behind the caster: the owner of
a decoy or a servitor, and nobody for a monster. So the image of Decoy (525, which casts 5272) and Nightshade (4705, 4706) turn an enemy to their
owner. NPC Hate (4663) takes the target away, and Hate Aura (5832) besides locks the player to the monster (`TargetMe.java:64`).

**Repair.** Both select the `effector`. The player behind it is still the one `CastRules.mayLandOn` asks about.

**Why.** The lock of `TargetMe` takes the effector already, and the skill of the decoy is a "mirror image that distracts the enemy".

**Test.** `TargetMeTest` (new), for both effects: provoked by a player, a decoy, a servitor and a monster, the target is the one who provokes. Red
before for the last three. Where `mayLandOn` refuses, the target stays.

### 1.3 Charm (#1008)

**Wrong.** The power of Charm (15) is negative, -132 to -458. `AddHate.java:55` turns the sign and hands a positive number to `Attackable.reduceHate`,
which adds what it gets (`Attackable.java:1026`). `TransferHate.java:65` hands over a negative one, and `AttackableTest` holds that this lowers.

**Repair.** `AddHate` hands the negative number over, at most as much as the monster hates the caster (`getHating`). It does nothing when the monster
does not hate the caster.

> 🤖 Machine decision, 2026-12-26: down to none, instead of below. A hate below none would swallow the next blows of the caster, and the monster would
> not calm down: `reduceHate` ends the fight only when the number is not negative. `TransferHate` stops at none too. Not validated by a human.

**Test.** `AddHateTest` (new): a hate of 500 and a power of -132 leave 368. A hate of 100 leaves none, not -32. Without hate nothing is asked of the
monster. A positive power adds as today. The first two are red before.

### 1.4 An NPC summoned in an instance (#1016)

**Wrong.** The last branch of `SummonNpc.onStart` (`SummonNpc.java:131-160`) makes a `Spawn` and never tells it the instance. `Spawn.doSpawn` gives
the NPC the instance of the spawn (`Spawn.java:191`), which is 0. So Merchant Golem (831), the totems (22294 to 22297) and the cakes stand in the open
world, and the crystals or the item are gone.

**Repair.** The spawn gets the instance of the player before `doSpawn`. The decoy in the same class does so (`:102`), and an effect point takes the
instance of its owner. `doSpawn` answers `null` when the instance has closed meanwhile; then the effect ends.

**Test.** `SummonNpcTest` (new): a player in instance 7 gets the NPC there, a player in the open world gets it in 0. The first is red before. In an
instance that is closed nothing fails.

## 2. Power, chances and numbers

### 2.1 The numbers of the skill window (#855)

**Wrong.** The client shows the numbers of a skill from its own files, and the server uses others for 121 skills that a player learns or has in
another form. The "Cost" routes of the enchant are the worst: Force Storm +30 shows 52 MP and takes 85.

**Repair.** It is written, as five commits on the local branch `local/l2_7-skill-numbers-61`. They are carried over in this order with `git
cherry-pick`:

| Commit | What it does |
|---|---|
| a1e638fce3 | mana of 94 skills |
| 3b943dfe31 | casting time, range and health cost of six skills |
| e653225a9d | power and duration of 20 skills |
| 7990e6bcf1 | `SkillWindowTest` with `skill-window.txt` and `learned-skills.txt`, and their line in `REUSE.toml` |
| fb9211405a | ten skills of the transformations; `learned-skills.txt` becomes `player-skills.txt` |

They were made on an older main. What was checked for the new one:

- They merge without a conflict. Of their 17 data files only `01500-01599.xml` has changed on main since, in the target types of 1505 and 1553.
- The list of skills of a player is the same: 1325 in the skill trees and transformations of main, and 1325 lines in `player-skills.txt`. No number of
  them has changed on main meanwhile.
- `REUSE.toml` still needs its entry: the two lists are plain text without a header, and the check of the licenses in CI reads every file.
- `SkillWindowTest` has the header of GPL-3.0-or-later. It becomes Apache-2.0: `CONTRIBUTING.md` says that a new file is.

**Test.** `SkillWindowTest`: the repaired numbers are those of `skill-window.txt`, and no number of a skill of a player changes unnoticed. The first
is red without the changes of the data. A line of `player-skills.txt` is replaced only after its skill has been compared with the window.

### 2.2 The bonuses of physical skills (#1010)

**Wrong.** `EnergyDamage.java:134-137` uses the stat `PHYSICAL_SKILL_POWER` only when the target is a player. Physical Pose (5559), which Fighter's
Will (758) gives, adds 20 % to every physical skill, but not to the twelve that spend energy (5, 6, 7, 9, 17, 35, 54, 261, 284, 568, 569, 776) when
they strike a monster, a pet or a servitor. The stat `PVE_PHYSICAL_DMG` is missing there: Efficacy of Strength (6443) doubles the melee damage to the
monsters of the Seed of Annihilation, but not theirs.

**Repair.** `PHYSICAL_SKILL_POWER` counts for every target. `PVE_PHYSICAL_DMG` counts when the target is attackable and the weapon is no bow and no
crossbow, which `EnergyDamage` tells apart already. `PVP_PHYS_SKILL_DMG` stays for players.

**Why.** `Formulas.calcPhysDam` does both for every other physical skill (`Formulas.java:602-617`), and the texts of 758 and 6443 leave out none.

> 🤖 Machine decision, 2026-12-26: the bonus against monsters in the same task. It is the same place and the same omission. The bonus for bows is not
> taken over: ten of the twelve skills need a weapon for close combat, and the other two (568, 569) belong to a transformation. Not validated by a
> human.

**Test.** `EnergyDamageTest` (new): with a bonus of 1.2 the damage to a monster and to a player is 1.2 times that without. Against a monster a bonus
of 2.0 of `PVE_PHYSICAL_DMG` doubles it, against a player or with a bow it does nothing. Those against monsters are red before.

### 2.3 Chances (#1018)

**Wrong.** Five effects give up when `nextInt(100) > chance`: `TriggerSkillByAvoid.java:70`, `TriggerSkillByDamageDealt.java:121`,
`TriggerSkillByDamageReceived.java:89`, `TriggerSkillBySkill.java:76` and `RunAway.java:55`. The roll is 0 to 99, so a chance of 1 passes with two of
the rolls. In the data 16 skills have a chance of 1 % and 61 one of 2 %.

**Repair.** They give up when the roll is `>= chance`. `GetAgro.java:56`, `TargetMe.java:48` and the triggers of the options (`SkillTriggers.java:85`)
count so. A chance of 100 always works, as before.

**Why.** The number in the data is the percentage of the text. Sonic Mastery (992) and Force Mastery (993) say "Energy can be absorbed with a 15%
chance for regular physical attacks and 30% during a critical attack", and their data have a `chance` of 15 and 30
(`00900-00999.xml:2539, 2585`). Today they work in 16 % and 31 %.

**Test.** `TriggerChanceTest` (new), for each of the five: with a chance of 30 a roll of 29 works and one of 30 does not. The second is red before.

### 2.4 Attacks without power (#1012)

**Wrong.** `MagicalDamage` and `PhysicalDamage` take the power of the skill (`Formulas.java:524, 676`). Nine skills name it inside the effect, which
keeps it for nobody: 5716, 5717, 6263, 6602, 6608, 6744, 6747, 6759 and 6819. Their power is 0. Magic then does no damage, and a physical attack does
that of a plain blow. 6747 and 6759 name their critical chance there too. All but 6263 and 6819 call the strength of their attribute `attributePower`;
the server reads `elementPower`, as the 456 other skills write it.

Three of them are met in the game: Latana casts 5716 and 5717 (`PailakaInjuredDragon.java:206, 234, 269, 434`), and a Maluk Sniper casts 6759. 6263,
6602 and 6608 belong to the Gigantic Golem and its subordinates, whom only a game master brings. Nobody casts 6744, 6747 and 6819; they are repaired
for the test to hold all.

**Repair.** In the data: `<power>` and `<baseCritRate>` on the skill instead of in the effect, `<elementPower>` instead of `<attributePower>`, each
number as it is.

**Test.** `SkillPowerTest` (new) reads all files of skills: no `MagicalDamage` and no `PhysicalDamage` has a power or a critical chance of its own,
and no skill that names one of them has an `attributePower`. The nine have the power they name today. Red before for these nine alone.

**Noticed.** Latana's Fire Breath hurts, and her Stun hurts more, also in the scene before the fight.

### 2.5 The blessing of Elcadia (#1009)

**Wrong.** Berserker Spirit of Elcadia (6717, `06700-06799.xml:187`) multiplies P. Def. by 1.08, M. Def. by 1.16 and Casting Spd. by 1.16. Its text
reduces P. Def. by 8 % and M. Def. by 16 % and adds 8 % of Casting Spd.

**Repair.** 0.92, 0.84 and 1.08, as 6671 and 6812 have them under the same text. It is in the file of 2.4 and goes with it.

**Test.** In `SkillPowerTest`: the modifiers of 6717 are those of 6671. Red before. The stats of recorded creatures with this skill change:
`stats-golden.txt`, lines 343, 355 and 448. In 343 and 448 the servitor itself has the skill, in 355 its owner, who gives it a share of P. Def.,
M. Def. and Casting Spd. Line 185 names the skill too, but stays: there the owner of the scene has it, the numbers are those of a raid boss, and a raid
boss takes nothing from the owner. The file belongs to this task, but only a started server writes it: the numbers are recorded on the merged tree and
not worked out by hand.

### 2.6 Seduced Wizard's Help (#1015)

**Wrong.** Seduced Wizard's Help (5972, `05900-05999.xml:1173`) says "Increases Max MP". Its effect `ManaHealByLevel` gives 35 MP once and knows no
type `PER`. An investigator of the Rim Pailaka casts it every two minutes (`Investigators.java:72`).

**Repair.** An effect `Buff` with `<mul stat="maxMp">1.35</mul>`, as Blessing of Halloween (21130) and others have it.

**Why.** Seduced Knight's Help (5970, `:1130`), the blessing of the sister investigator in the same file, says "Increases Max HP". Its effect `MaxHp`
has the same power 35 and the same type `PER`, and that is a factor of 1.35 on the maximum, without a heal.

> 🤖 Machine decision, 2026-12-26: the maximum alone rises, instead of the MP with it. Seduced Knight's Help does so with the HP, and the other
> skills that raise the maximum MP by a modifier do so too. Not validated by a human.

**Test.** `MaxMpSkillsTest` (new) reads the skill of the datapack with the real effects: it multiplies the maximum MP by 1.35 and gives no MP. Red
before.

## 3. Cubics, servitors and pets

### 3.1 Life Cubic (#1011)

**Wrong.** `CubicHeal.java:86` leaves out who misses no more HP than `skill.getPower()`. Cubic Heal (4051, `04000-04099.xml:886`) names its power in
the effect alone, so the number is 0. The cubic has 20 heals, one every 13 seconds, and is dismissed after the last.

**Repair.** In the data: `<power>#amount</power>` on the skill beside the one in the effect. The heals of the baby pets (4717, 4718, 5195, 5590) have
it in both places for the same question.

**Test.** `CubicSkillsTest` (new, with the real effects): on every level the power of the skill is that of its heal. `CubicHeal` with an owner who
misses one HP heals nobody, and heals when the owner misses more than the power. The first two are red before.

**Noticed.** Who has less HP altogether than the heal has power (434 at most) is never healed by a strong cubic.

### 3.2 Attractive Cubic (#1005)

**Wrong.** The only effect of Cubic Hate (5115, `05100-05199.xml:256`) is `TargetMeProbability`, which acts on players and summons. The skill names a
hate of 2908 to 3444 as its `effectPoint`. Only casts of a creature give this number (`CastTargets.shareHate`), and a cubic does not cast.

**Repair.** In the data: a second effect `AddHate` with the numbers of `effectPoint`, positive. It reaches monsters alone and gives the hate for the
owner of the cubic.

> 🤖 Machine decision, 2026-12-26: `AddHate` with the number of the skill, instead of `GetAgro` as Aggression (28) has. `GetAgro` calls all monsters of
> the same clan around, every eight seconds, which no text of the cubic says. Not validated by a human.

**Test.** `CubicSkillsTest`: Cubic Hate of level 1 at a monster gives 2908 hate for the owner and no damage. Red before. At a player it still selects
the owner.

### 3.3 A summon that was to return (#1017)

**Wrong.** Who leaves the game with a servitor or a pet out has it back with the first action during the protection after the login, ten minutes by
default (`Player.java:2015-2032`). Until then `CharSummonTable` keeps an entry. Two of them stay: that of a player who does nothing for ten minutes,
and that of a dead pet whose body is gone by then (`CharSummonTable.java:135`). `ConditionPlayerCanSummon.java:53-58` takes the entry for a summon and
refuses every summoning skill.

**Repair.** The condition asks only whether a summon is there (`hasSummon`). The two questions to the table go.

With that a player can call servitor B while servitor A is still stored. `CharSummonTable.saveSummon` (`:198-212`) would keep B beside A when the
player leaves, and both rows are saved. After a restart of the server `init` (`:99-108`) has one place for each owner and reads the rows in no order,
so A could return instead of B. So `saveSummon` forgets what is stored for the owner (`StoredServitors.forget`) before it keeps the new row, when the
skill noted for the owner until then is another one. `servitors.put` answers with that skill.

**Why.** While the return can still come, the condition refuses anyway: during the protection it says no at once (`:48`). The action that ends the
protection brings the summon in the same moment, and then it is there.

> 🤖 Machine decision, 2026-12-26: the missed return is let go, instead of being made good with the first summoning skill. A condition that is asked
> for a skill should bring nobody into the world. Not validated by a human.

**Test.** `ConditionPlayerCanSummonTest` (new): an entry of a servitor or of a pet and no summon: allowed after the protection. Red before. Refused
during the protection, with a summon, and on a mount, as today.

`CharSummonTableTest`: a servitor is saved, then one of another skill: only the second is stored. Red before. The same servitor saved twice is stored
once, with the numbers of the second time. `PlayerLoadTest.SummonRows` stays as it is: there the table has noted no servitor for the owner, so nothing
is forgotten.

### 3.4 The MP of a baby pet (#1006)

**Wrong.** Four places of `BabyPet.CastTask` (`BabyPet.java:258, 267, 282, 315`) ask for `mpConsume`. `Summon.useMagic` (`Summon.java:605`) asks for
the consumption by the stats, with `mpInitialConsume`. In between `castSkill` tells "Your pet uses" and `useMagic` "Not enough MP", every two seconds.
The message comes whatever `useMagic` answers (`:211-215`).

**Repair.** One method of `BabyPet` asks for the whole MP in the way of `Summon.useMagic`, for all four. `castSkill` tells of the skill only when
`useMagic` has taken it.

**Test.** `BabyPetTest`: with the MP between the two numbers the pet tries nothing and tells nothing, with enough it casts and tells once. When
`useMagic` refuses, nothing is told of a skill. Red before.

### 3.5 The new level of a baby pet (#1007)

**Wrong.** `BabyPet.onSpawn` (`:81-133`) makes the lists of buffs and heals for the level of that moment. An Improved Baby Buffalo (16034) learns at
60, 65 and 70, and uses the old levels until it appears again.

**Repair.** The making of the lists becomes a method of its own that begins with empty ones. The pet remembers the level they were made for, and its
task makes them again when the level is another one.

> 🤖 Machine decision, 2026-12-26: the task looks at the level every two seconds, instead of a call from the change of the level. The comparison costs
> nothing, and a level that is lost counts as well. Not validated by a human.

**Test.** `BabyPetTest`: a pet that appears at 59 and reaches 60 casts the skills of 60 with the next turn of its task, and no list holds a skill
twice. Red before.

### 3.6 A restored pet (#1014)

**Wrong.** `PetManager.doRestore` (`PetManager.java:316-336`) gives the experience at which the level of the collar begins. The name is not asked for.
`doEvolve` beside it keeps both (`:236-262`), and the page of the manager 36478 promises the experience.

**Repair.** Before the collar is taken, the experience and the name are read from the pet kept on it (`item.getPet()`). The experience is at least
that of the smallest level, as in `doEvolve`. A collar without a kept pet goes by its level, as today.

**Why it is current.** The pet has to be sent away before (`:292`), and `Pet.storeMe` writes it onto the collar then.

**Test.** `PetManagerTest`, in `Return`: a pet with 80,990 experience named Rex comes back with both. Red before. One with less than the smallest
level gets that of the smallest level. The two cases without a kept pet stay.

## 4. The reader of the skills

### 4.1 Eight enchant routes (#582)

**Today.** `DocumentSkill.parseSkill` (`DocumentSkill.java:116`) has about 1,300 lines. The part that reads the numbers of an enchant route stands
there eight times, and so does the part that reads its conditions and effects. A comparison of the eight showed that they differ in the number of the
route, and in two slips about start effects that a route does not name: route 2 does not take them from the last level, and route 7 decides it by its
channeling effects. Flag Display (3318) is the only skill with start effects, and it has no routes.

**Repair.** One method for the numbers and one for the conditions and effects, with the route as a parameter, and one table from the name of an
element to its scope. The fields `enchsets1` to `enchsets8` become one list. The routes stay in their order, for the levels of a skill are counted
through. The checks for a "missmatch" of lengths go, as an array has the length it was made with.

**The behaviour stays** for every skill of the data. The two slips go, for all routes do what six of them do. A route gives the levels 101 to 130, 201
to 230 and so on. A number of `enchantN` comes from the step of the route, `subLevelNValues` too, all others from the last level of the skill. Each
kind of effects and the conditions come from the route when it names them, else from the last level.

**Test.** `DocumentSkillTest` (new) comes first and is green before and after. A small file of skills gives: a skill without routes; one with a table
and inline values by level; one with the routes 1, 4 and 8, of which one has effects and conditions of its own and the others none; the order of the
levels; the message of a skill that cannot be read. A route in the middle is there because 1 and 8 alone do not show a wrong place between them.

In the module `server` no effect is registered: `AbstractEffect.createEffect` then only warns and gives `null`, and the test would compare empty lists.
So the test registers an effect of its own in `EffectHandler` (`registerHandler`), with a parameter it keeps, and removes it at the end. It reads the
skills inside `EnchantSkillGroupsData.loadRoutes`, and it asks which effect with which parameter each level has, and that the lists are not empty.

**The comparison of the whole datapack** is what holds the behaviour, and it is a required step of the task (task 4.2). It needs the real effects, so
it runs in the module `scripts`:

1. Before the reader changes, a class `SkillListingTest` is written into `scripts/handlers/skill/` of the tests of that module. It loads the effects
   and the skills as `ItemsThatPayTest.loadTheDatapack` does (`EffectMasterHandler`, `loadRoutes`) and writes one line for each level of each skill into
   a file outside the repository: all numbers, conditions, effects of each kind with the values of their fields, and their modifiers. Nothing that
   differs from run to run is in it, such as the hash of an object.
2. `./gradlew :chronicles:high-five:scripts:test --tests '*SkillListingTest'` runs with the old reader and, into a second file, with the new one.
3. The two files are the same. The report of the task names the number of levels compared and the number of differences, which is 0.
4. The class is taken out again and is in no commit: every later change of the data would change its listing.

`ItemsThatPayTest`, which reads all skills with the real effects and is there already, stays in the test command of the task.

## Open questions

None.

## 6. What the review of the delivery changed

- **Nobody to cast on (§1.1).** Any skill that finds no target lets go of the button and leaves the player at what they do. Before, the intention to cast
  ended a running attack or a run without a word. So `cast-refusals.txt` says `refused released` also for Battle Force, Spell Force and Self-Sacrifice with
  nobody selected, and the eleven lines of §1.1 are one.
- **Life Cubic (§3.1)** looks among those who miss more than one heal gives. Before, the one with the least of its HP in percent could be a small one that
  never needs a heal, and nobody else got any.
- **A pet that returns (§3.3)** forgets a servitor that has missed its return, as another servitor does; a dead pet tells so when its owner leaves.
- **A dead pet (§3.6)** is not restored to its first form.

> 🤖 Machine decisions, 2027-01-01, all four. Not validated by a human.
