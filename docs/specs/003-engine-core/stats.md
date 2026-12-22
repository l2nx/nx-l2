# Stats

Part of [spec 003](spec.md). Built 2026-12-22. Replaces `mechanics/stats/Calculator`, `functions/**` and the
arithmetic of `CreatureStat` and its subclasses.

## 1. Why

Each creature ran a sorted chain of function objects per stat on every read, and a formula needed a whole `Creature`, so no
formula had a test. Reading alone found two bugs: [#354](https://github.com/l2nx/nx-l2/issues/354) and
[#355](https://github.com/l2nx/nx-l2/issues/355). Tests are the reason for the change, speed is a side effect: stats took 4 % of the
busy loop in the profile of 2026-11-10, with bots that had no buffs.

## 2. Model

```java
record Modifier(Stat stat, Op op, double value, When when) {}        // Op: SET, BASE, MUL, ADD; when: null = always

final class Stats {                                                  // knows no creature, item, skill
    List<Stat> put(Object source, List<Modifier> modifiers);         // the changed stats; a buff, everything worn, the henna
    List<Stat> remove(Object source);
    double get(Stat stat, double base, Position side, DoubleUnaryOperator formula); // side: null without a target
}
```

`value = formula(SET or base, plus the sum of BASE) * product of MUL + sum of ADD`

- **`BASE` is there because worn items count before the formula.** A weapon replaces the base attack (`SET`), armour, its enchant
  and an accessory add to the base (`BASE`), and STR and level multiply the result; a buff's flat bonus (`ADD`) comes after
  both. The datapack writes both as `add`; today only the order number 0 or 30 tells them apart. With one `ADD` every dressed
  character would change.
- **No order numbers.** Nothing in the datapack sets one, and inside one operation the order does not matter, except for `SET`:
  the source put last wins, and when it goes the one before it counts again.
- **A formula is a plain method** of `DerivedStats` over numbers (`maxHp(base, con)`, `pAtk(base, str, level)`), one per stat that
  has one: 14 of them. A stat without a formula uses the base as it is. The class replaces the 18 `Func*` singletons.
- **What was a function without being a formula becomes a source:** henna, the armour set bonus, and the bare defence of a
  covered slot (a negative `BASE` of the worn item, from the transformation when there is one; this closes #354).

## 3. What is cached

**The coefficients, not the value.** For a stat that has modifiers, `Stats` keeps four numbers: `set`, `base`, `mul`, `add`. `put` and
`remove` drop them for the stats of that source, and the first read folds them again. A read is then a few arithmetic operations.

The first plan was one cached value per stat. The coefficients win for two reasons:

- **Most readers bring their own base:** the power of a skill, the exp of a kill, the reuse of a skill, the speed in water. For
  them there is no single value to keep.
- **Nothing has to be told that something else changed.** A cached P. Atk. must be dropped when STR, the level, the henna, the
  transformation or the raid multiplier changes, and a forgotten case is a wrong number until relog. The formula runs on
  every read instead: at most a table lookup and three multiplications.

**An NPC without modifiers pays one small object:** `Stats` is a final field of its creature (`entities.md`), its arrays are created by the first
`put`. Almost every NPC template lists passive skills with modifiers, but two thirds of those multiply by one or add
nothing, and an NPC skips them. A player keeps them: a transformation asks whether a stat has a modifier.

**A source is an object, compared by identity.** Two worn items may carry the same augmentation or enchant option, so the source is the
item's augmentation or its own list of options, never the shared `Options`.

## 4. Conditions

530 functions of the datapack have a condition (counted 2026-12-22). `When` has three kinds:

| Kind | Functions | Asked |
| --- | --- | --- |
| `Worn`: weapon or armour type | 455 | when the coefficients are folded; a change of equipment drops the coefficients of every stat with such a modifier |
| `State`: own HP, resting, moving, flying, night | 42 | at every read, so the four numbers hold the rest and these are added on top |
| `From`: in front of or behind the target | 33 | at a read that names the side; only three critical stats. The side costs trigonometry, so it is computed only for a stat with such a modifier |

`Worn` and `State` carry a `BooleanSupplier` bound when the source is put, so `Stats` still knows no creature. The supplier refers to
the creature, so it lives exactly as long as its source: `remove` lets go of it, and nothing outside the creature refers to its `Stats`. The
condition classes stay.

## 5. Around it

- **Reading is immediate:** a hit in the same pass as the buff sees the buff.
- **A change settles once, at the end of the pass** (`StatChanges`): current HP, MP and CP are cut to a lower maximum, for a dead creature too
  (dying costs a level, [#400](https://github.com/l2nx/nx-l2/issues/400)), and the client is told, as [effects.md §6](effects.md#6-stats-once-per-pass) asks. Taking a
  source away and putting another in its place goes on in many places (a buff cast again, an item for another, a new level of a passive skill, an
  enchant), and the moment between must cost no HP. Until the end of the pass the current value may be above the maximum. Reading a maximum
  changes nothing. A creature regenerates only in the world ([#407](https://github.com/l2nx/nx-l2/issues/407)):
  leaving it stops the timer, which would keep the creature in memory, and the spawn starts it again if HP, MP or CP are missing.
- **A new level, class or transformation** changes the maximums without a source, so it settles by name (`maximumsChanged`).
- **HP crossing a threshold is a change too** ([#372](https://github.com/l2nx/nx-l2/issues/372)): `Stats` remembers what each `State` answered last, and `recheck()`, called when HP
  changes, names the stats that flipped. The other states need no check: posture changes only the regeneration, a transformation tells the
  client itself, and nightfall applies Shadow Sense anew.
- **The client is told by the replication phase:** `Creature.broadcastModifiedStats` only marks what changed
  ([replication.md §3.1](replication.md#31-changed-state)).
- **An item's own attribute** (fire attack of a weapon) is a modifier of its template and is also shown with the item.
- **The Seven Signs multiplier of castle gates** is in the getters of `DoorStat`: it is a rule of the
  siege, not a modifier.
- **Caps, raid and champion multipliers, class balance** stay in the getters of `CreatureStat` until combat moves: some depend on the target.
- **A servitor that shares its owner's stats** reads the owner at the moment of the read, as today. No value is cached, so the pair needs
  no link.
- **Scripts:** `calcStat(stat, base)` and the getters stay. A script that changes a stat puts a source.
- **Removed:** `getCriticalHitPos`, which nobody calls, `Calculator`, `AbstractFunction` and all `Func*`, `FuncTemplate` with its reflection, `StatFunction`, `FuncShare` (no user in the
  datapack), the shared NPC calculators.

## 6. How we know nothing else changed

- **A property test ran the old and the new calculation side by side** in the booted server: random class, level, henna,
  equipment with enchant, transformation, passive skills and buffs, all taken from the real datapack; every stat agreed within 1e-9.
  The old code was deleted after it.
- **The integer getters are compared too.** The order of the multiplications changes, so a value that ends on a whole number may be cut to the
  one below. Such a pair is allowed only when the doubles agree and the integers differ by 1, and the test prints how many there are; a getter
  where it happens on real characters gets its rounding fixed instead. The golden file stores the numbers of the new code for those pairs, so it does
  not turn red by chance.
- **Its result stays:** 500 of the generated creatures became a golden file (`stats-golden.txt`): the steps that made each one, by id, and its numbers. The
  test replays the steps, so new items and skills of the datapack leave it alone.
- **Intended differences,** each with its own test: #354 (bare defence under a transformation), #355 (random damage rolled once), the
  flat HP and CP of skill 5743 (its order number had the percent buffs multiply it), a shield without a defence of its own gives 0 instead of 1,
  the attack range is the weapon's (two shields of the datapack carry one, and the hand equipped last won), and a buff cast again or an
  item put on for another at full HP costs no HP. Taking an item off and putting it on again as two actions still does.
  Two items with the same augmentation option both count; the old code lost one of them when either was taken off. A servitor or an NPC has 0 CP
  even when a skill multiplies its CP by one: the old code answered 1.
- **The comparison of 2026-12-22:** 1,000 creatures (515 players, 186 servitors, 93 pets, 110 monsters, 96 raid bosses), up to 60 changes each, skills
  at their lowest, middle and highest level: 45.7 million values, 8.6 million of them changed by modifiers, no difference but three critical rates
  rounded to the next whole number.

## 7. What is standard and what is ours

There is no Java library for game attributes. The shape is the industry's: Unreal's Gameplay Ability System folds modifiers into
`(base + add) * mul`, TrinityCore keeps base and total groups per stat. JDK `EnumMap` and arrays hold the coefficients. Ours is the
four-step formula of this game.

Rejected: Unreal's or TrinityCore's cached final value (the dependencies of §3), a general expression engine (the datapack uses four
operations), order numbers kept as data (no file sets one).
