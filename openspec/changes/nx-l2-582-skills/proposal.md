# Skills, cubics, servitors and pets do what their texts say

## Why

Faults of skills and summons, found while reading the code and the data. None of them was played:

- Mass Resurrection does nothing while nobody is selected (l2nx/nx-l2#873);
- 121 skills of a player have other numbers than the skill window shows, most of them in mana (l2nx/nx-l2#855);
- Charm raises the hate it should lower (l2nx/nx-l2#1008);
- who is provoked by a decoy or a monster selects its owner or nobody (l2nx/nx-l2#1013);
- an NPC that a player summons in an instance stands outside it (l2nx/nx-l2#1016);
- Sonic and Force skills get no bonus of skill power against monsters (l2nx/nx-l2#1010);
- triggered skills go off one percent too often (l2nx/nx-l2#1018);
- nine attacks of NPCs have no power (l2nx/nx-l2#1012), a blessing of Elcadia raises what it should lower
  (l2nx/nx-l2#1009), and Seduced Wizard's Help gives 35 MP once
  (l2nx/nx-l2#1015);
- Life Cubic spends its heals on scratches (l2nx/nx-l2#1011), and Attractive Cubic draws no monster
  (l2nx/nx-l2#1005);
- a summoner who stays idle after the login can call no servitor (l2nx/nx-l2#1017);
- a baby pet announces buffs it cannot cast (l2nx/nx-l2#1006) and keeps the skills of its old level
  (l2nx/nx-l2#1007);
- a restored pet loses its name and experience (l2nx/nx-l2#1014).

Besides, the class that reads the skills has the same two pieces of code eight times, once for each enchant route.

## What Changes

- Mass Resurrection finds the dead of the clan by itself, whoever is selected. With nobody dead around the client is let go of the button.
- 121 skills have the mana, the casting time, the range, the power and the duration of the skill window. A test holds them.
- Charm lowers the hate of a monster, down to none.
- Who is provoked has the one who provokes as the target.
- A summoned NPC stands in the instance of the player.
- The bonuses of physical skills count for Sonic and Force skills against monsters, pets and servitors.
- A chance of 1 % works in 1 % of the cases.
- Nine attacks of NPCs have the power, critical chance and attribute that their data name. Berserker Spirit of Elcadia lowers P. Def. and M. Def.
  Seduced Wizard's Help raises the maximum MP by 35 %.
- Life Cubic heals who misses more HP than its heal has power. Cubic Hate gives a monster hate for the owner of the cubic.
- Only a summon that is there keeps a player from calling another. The servitor a player leaves with is the one that returns.
- A baby pet begins a skill when it has all of its MP, and has the skills of a new level at once.
- A restored pet keeps its name and all of its experience.
- The eight enchant routes are read by one piece of code. Nothing changes in the game.

> 🤖 Machine decision, 2026-12-26: no delta spec, instead of one for each area. The living spec of casts (`game/combat/cast`) holds nothing about these
> skills, and the repairs add no rule: they make the server do what the texts of the skills and its own code say. Not validated by a human.

## Impact

- **Players:** 121 skills cost, last or reach what the window says, some more and some less than before. The rest is what the list above says.
- **Code:** `CastRules`, `CastTargets`, `PressedSkills`, ten effects of skills, `ConditionPlayerCanSummon`, `CharSummonTable`, `BabyPet`, `PetManager`,
  `DocumentSkill`.
- **Data:** 25 files below `data/stats/skills`.
- **Tests:** two lists in the resources of the scripts, `skill-window.txt` and `player-skills.txt`. After a change of a skill that a player has, its
  line in the second one is replaced on purpose.
- **Recorded files:** eleven lines of `cast-refusals.txt` take the place of the five about Mass Resurrection. Three lines of `stats-golden.txt` get
  other numbers.
- **Database, settings, API, other repositories:** none.

## Out of scope

- Chain Heal (l2nx/nx-l2#809). How much weaker each next heal is stands nowhere.
- Skills of items and NPCs whose numbers differ from the client. #855 is about the skills of a player.
- Six more skills that name `ManaHealByLevel` or `MpConsumePerLevel` for the maximum MP: 5762, 5775, 5941, 6105, 6106 and 23091, and 5981, whose text
  speaks of the maximum HP. Nobody casts them and no item has them.
- The attribute of 5134 and 5532, which do no damage.
- A servitor that has missed its return after the login. Its owner calls a new one.
