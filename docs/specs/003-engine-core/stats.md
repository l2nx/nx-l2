# Stats

Part of [spec 003](spec.md). Built 2026-12-22 in place of `Calculator`, `functions/**` and the arithmetic of
`CreatureStat`.

## 1. Why

Each creature ran a sorted chain of function objects per stat on every read, and a formula needed a whole `Creature`, so
no formula had a test. Tests are the reason for the change (reading alone found
[#354](https://github.com/l2nx/nx-l2/issues/354) and [#355](https://github.com/l2nx/nx-l2/issues/355)), speed is a side
effect: stats took 4 % of the busy loop, with bots that had no buffs.

## 2. Model

`value = formula(SET or base, plus the sum of BASE) * product of MUL + sum of ADD`

`Stats` knows no creature, item or skill: a source puts its modifiers in and takes them out, a read names the stat and
brings the base.

- **`BASE` exists because worn items count before the formula.** A weapon replaces the base attack (`SET`), armour,
  enchant and accessories add to the base, STR and level multiply the result, and a buff's flat bonus (`ADD`) comes
  after both. The datapack writes both as `add`, told apart only by an order number of 0 or 30; with one `ADD` every
  dressed character would change.
- **No order numbers:** no file sets one, and inside one operation the order does not matter, except for `SET`: the
  source put last wins, and the one before it counts again when it goes.
- **A formula is a plain method over numbers** (`DerivedStats`), one per stat that has one.
- **What was a function without being a formula is a source:** henna, the armour set, and the bare defence of a covered
  slot (a negative `BASE` of the worn item).
- **What is worn gives its bonus as a whole:** `EquipmentBonus.of` reckons it anew from all worn items after a change, so taking
  off undoes nothing. A skill has its givers (`Skills.grant`, `revoke`, with a `SkillSource`): the highest level of all counts, and
  when that one goes the next is back. Rejected: listeners that undo what they did, five of them each with its own pair of
  branches; a second item with the same skill lost it.
- **A source is an object, compared by identity:** two worn items may carry the same augmentation, so the source is the
  item's own list and never the shared `Options`.

## 3. What is cached

**The four coefficients of a stat, not its value.** Most readers bring a base of their own (the power of a skill, the
exp of a kill). And nothing has to be told that something else changed: a cached P. Atk. must be dropped when STR, the
level, the henna or the transformation changes, and a forgotten case is a wrong number until relog. The formula runs on
every read, at most a table lookup and three multiplications.

An NPC skips passive modifiers that multiply by one or add nothing, so it mostly has none. A player keeps them: a
transformation asks whether a stat has a modifier.

## 4. Conditions

530 functions of the datapack have a condition. `When` has three kinds:

| Kind | Functions | Asked |
| --- | --- | --- |
| `Worn`: weapon or armour type | 455 | when the coefficients are folded; a change of equipment drops them |
| `State`: own HP, resting, moving, flying, night | 42 | at every read, on top of the coefficients |
| `From`: in front of or behind the target | 33 | at a read that names the side; computed only for a stat with such a modifier, since it costs trigonometry |

A condition refers to the creature through a supplier bound when the source is put, so it lives exactly as long as its
source.

## 5. Around it

- **Reading is immediate:** a hit in the same pass as the buff sees the buff.
- **A change settles once, at the end of the pass** (`StatChanges`): HP, MP and CP are cut to a lower maximum, for a
  dead creature too ([#400](https://github.com/l2nx/nx-l2/issues/400)), and the client is told
  ([effects.md §6](effects.md#6-stats-once-per-pass)). A source is often taken away and put back anew (a buff cast
  again, an item for another), and the moment between must cost no HP. So until the end of the pass a value may be above
  its maximum. Taking an item off and putting it on again as two actions does cost HP. A new level, class or
  transformation has no source and settles by name (`maximumsChanged`).
- **A creature regenerates only in the world** ([#407](https://github.com/l2nx/nx-l2/issues/407)): the timer would keep
  it in memory.
- **HP crossing a threshold is a change too** ([#372](https://github.com/l2nx/nx-l2/issues/372)): `recheck()` names the
  stats whose `State` flipped. The other states need no check today: posture changes only the regeneration, a
  transformation tells the client itself, nightfall applies its skill anew. A new `State` has to say how it is noticed.
- **Caps, raid and champion multipliers and class balance stay in the getters** of `CreatureStat` until combat moves,
  since some depend on the target; the Seven Signs multiplier of castle gates is a rule of the siege, in `Door`.
- **A servitor that shares its owner's stats** reads the owner at that moment. No value is cached, so the pair needs no
  link.
- **A script that changes a stat puts a source.**

## 6. How we know nothing else changed

- **Old and new ran side by side** in the booted server before the old code was deleted: 1,000 random creatures of the
  real datapack, 45.7 million values, no difference but three critical rates rounded to the next whole number.
- **500 of them stay as a golden file** (`stats-golden.txt`): the steps that made each one, by id, and its numbers. New
  items and skills leave it alone.
- **Intended differences,** each with a test: #354, #355; the flat HP and CP of skill 5743, which percent buffs
  multiplied; a shield without a defence of its own gives 0 instead of 1; the attack range is the weapon's and never a
  shield's; a buff cast again or an item for another costs no HP at full HP; two items with the same augmentation option
  both count; a servitor or an NPC has 0 CP.
- **A magic critical rate is rounded to a tenth of a percent, as a physical one is**
  ([#580](https://github.com/l2nx/nx-l2/issues/580)): the fraction was cut before, so WIT 21 gave no more than WIT 20.
  Decided by the machine, not by the owner and not from a source: every open table of the bonus of WIT has hundredths,
  and none says how the game rounds.

## 7. What is standard and what is ours

No Java library covers game attributes. The shape is the industry's: Unreal's Gameplay Ability System folds modifiers
into `(base + add) * mul`, other servers keep groups of base and total. Ours is the four-step formula of this game.

Rejected: a cached final value as in both (§3); a general expression engine, since the datapack uses four operations;
order numbers as data.
