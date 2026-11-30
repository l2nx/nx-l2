---
title: Stats
description: Canonical stat tokens of the L2NX game server and platform, their engine names and their Russian and English labels.
---

One token per stat across the game server, the gs-adapter `Stat` dictionary, the platform data and the frontends. The
term `stat` itself is in the [glossary](/core/glossary/#stat). The canon grows with the work: a stat is added when a
task touches it, and a stat missing here is not canonical yet, whatever token the code uses today.

## Rules

- **One stat, one token.** A token is `UPPER_SNAKE`. A template parameter and the `stat-function` that changes it are one
  stat with one token: the weapon `attack_range` and the `pAtkRange` stat that modifies it are both `P_ATK_RANGE`.
- **Normal (physical) attack takes the `P_ATK` prefix**, also where no magic counterpart exists: `P_ATK_SPD`,
  `P_ATK_RANGE`. The family then reads together with `P_ATK`.
- **Labels come from the game client**, they are not invented: the interface strings first, then skill and item
  descriptions. A label the client does not have is ours and is chosen not to collide with a client one.
- **Units:** range and radius in game units, angles in degrees.
- A `SET` `stat-function` on a weapon parameter replaces the parameter: the engine computes the attack range as
  `calcStat(pAtkRange, attack_range)` and the attack angle as `calcStat(pAtkAngle, damage_range[3])`. An unconditional
  `SET` is the value of the parameter, not a separate bonus.

## Attack

| Token             | Meaning                                                                             | Engine (datapack → stat)        | ru              | en          |
| ----------------- | ----------------------------------------------------------------------------------- | ------------------------------- | --------------- | ----------- |
| `P_ATK`           | Physical attack.                                                                    | `pAtk`                          | Физ. Атк.       | P. Atk.     |
| `M_ATK`           | Magic attack.                                                                       | `mAtk`                          | Маг. Атк.       | M. Atk.     |
| `P_ATK_SPD`       | Speed of the normal attack.                                                         | `pAtkSpd`                       | Скор. Атк.      | Atk. Spd.   |
| `P_ATK_RANGE`     | Distance from which the normal attack reaches its target.                           | `attack_range` → `pAtkRange`    | Дальность атаки | Atk. Range  |
| `P_ATK_RADIUS`    | Radius around the attacker within which the normal attack also hits nearby targets. | `damage_range[2]`               | Радиус атаки    | Atk. Radius |
| `P_ATK_ANGLE`     | Angle of the sector within which the normal attack also hits nearby targets.        | `damage_range[3]` → `pAtkAngle` | Угол атаки      | Atk. Angle  |
| `P_ATK_DIRECTION` | Turn of that sector away from the attacker's heading.                               | `damage_range[1]`               | -               | -           |

`P_ATK_DIRECTION` has no label: the client does not show it.

## Open

- The casting pair: casting speed (client «Скор. Маг.» / «Casting Spd.») and casting range.
