# Stats

Part of [spec 003](spec.md). Status: design, accepted by nx-l2 on 2026-12-22; nothing of it is built. Replaces `mechanics/stats/Calculator`, `functions/**` and the
arithmetic of `CreatureStat` and its subclasses.

## 1. Why

Each creature runs a sorted chain of function objects per stat on every read, and a formula needs a whole `Creature`, so no
formula has a test. Reading alone found two bugs: [#354](https://github.com/l2nx/nx-l2/issues/354) and
[#355](https://github.com/l2nx/nx-l2/issues/355). Tests are the reason for the change, speed is a side effect: stats took 4 % of the
busy loop in the profile of 2026-11-10, with bots that had no buffs.

## 2. Model

```java
record Modifier(Stat stat, Op op, double value, When when) {}        // Op: SET, BASE, MUL, ADD; when: null = always

final class Stats {                                                  // knows no creature, item, skill
    void put(Object source, List<Modifier> modifiers);               // a buff, a worn item, a passive skill, the henna
    void remove(Object source);
    double get(Stat stat, double base);                              // side unknown: modifiers with a side are left out
    double get(Stat stat, double base, Side side);                   // BEHIND, FLANK, FRONT of the target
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
`put`. Most NPCs never get one.

## 4. Conditions

530 functions of the datapack have a condition (counted 2026-12-22). `When` has three kinds:

| Kind | Functions | Asked |
| --- | --- | --- |
| `Worn`: weapon or armour type | 455 | when the coefficients are folded; a change of equipment drops the coefficients of every stat with such a modifier |
| `State`: own HP, resting, moving, flying, night | 42 | at every read, so the four numbers hold the rest and these are added on top |
| `Side`: in front of or behind the target | 33 | at a read that names the side; only three critical stats |

`Worn` and `State` carry a `BooleanSupplier` bound when the source is put, so `Stats` still knows no creature. The supplier refers to
the creature, so it lives exactly as long as its source: `remove` lets go of it, and nothing outside the creature refers to its `Stats`. A test
holds both. The condition classes stay.

## 5. Around it

- **Reading is immediate:** a hit in the same pass as the buff sees the buff.
- **Sending stays once per pass** ([effects.md §6](effects.md#6-stats-once-per-pass)), through the change mask of the entity
  ([entities.md](entities.md)): `Stats` marks the group `speed` or `combat stats` its changed stats belong to, the maximum HP, MP and CP the
  group of the vitals.
- **A state condition that flips is a change too.** Today only `put` and `remove` tell the client, and HP crossing 30 % has a special case, so
  the numbers of the 60 % skills and of the night stay old in the window ([#372](https://github.com/l2nx/nx-l2/issues/372)). `Stats` remembers what each
  `State` answered last; `recheck()` asks again and marks the groups that flipped. HP, posture, movement and nightfall call it, and it
  returns at once for a creature without such a modifier. The special case for 30 % goes.
- **The Seven Signs multiplier of castle gates** (`FuncGatesPDefMod`, `FuncGatesMDefMod`) moves to the getters of `DoorStat`: it is a rule of the
  siege, not a modifier.
- **Caps, raid and champion multipliers, class balance** stay in the getters of `CreatureStat` until combat moves: some depend on the target.
- **A servitor that shares its owner's stats** reads the owner at the moment of the read, as today. No value is cached, so the pair needs
  no link.
- **Scripts:** `calcStat(stat, base)` and the getters stay. The three script files that add functions put a source instead.
- **Removed:** `getCriticalHitPos`, which nobody calls, `Calculator`, `AbstractFunction` and all `Func*`, `FuncTemplate` with its reflection, `StatFunction`, `FuncShare` (no user in the
  datapack), the shared NPC calculators.

## 6. How we know nothing else changed

- **A property test runs the old and the new calculation side by side** (jqwik, already in the build): random class, level, henna,
  equipment with enchant, transformation, and up to 24 buffs, all taken from the real datapack; every stat must agree within 1e-9. It
  runs before the old code is deleted, in the same delivery.
- **The integer getters are compared too.** The order of the multiplications changes, so a value that ends on a whole number may be cut to the
  one below. Such a pair is allowed only when the doubles agree and the integers differ by 1, and the test prints how many there are; a getter
  where it happens on real characters gets its rounding fixed instead. The golden file stores the numbers of the new code for those pairs, so it does
  not turn red by chance.
- **Its result stays:** 500 of the generated characters with the numbers of the old code become a golden file that the new code
  must reproduce.
- **Intended differences,** each with its own test: #354 (bare defence under a transformation), #355 (random damage rolled once) and the
  flat HP and CP of skill 5743, which today is multiplied by the percent buffs because of its order number.

## 7. What is standard and what is ours

There is no Java library for game attributes. The shape is the industry's: Unreal's Gameplay Ability System folds modifiers into
`(base + add) * mul`, TrinityCore keeps base and total groups per stat. JDK `EnumMap` and arrays hold the coefficients. Ours is the
four-step formula of this game.

Rejected: Unreal's or TrinityCore's cached final value (the dependencies of §3), a general expression engine (the datapack uses four
operations), order numbers kept as data (no file sets one).
