# A door is no creature

## Why

- `Door` extends `Creature` and switches most of it off: movement, casts, weapons, an AI of empty methods. Each of 1,301 doors holds an effect list, stats, trigger skills and zone counters it has no use for, 3,882 bytes; without it a door weighs 160.
- Whoever meets a creature has to remember that it may be a door: healing and mana effects ask for it, and so do target choice, movement and formulas. Who forgets lets a skill teleport a gate.

## What Changes

- `Damageable`, the target type of damage from spec 003, entities §1.2: what a blow, a skill that does damage and the conditions of skills read of a target. `Creature` and `Door` are damageable.
- `Door` extends `WorldObject`. What a skill does to a door is said by the effects that can do something to one.
- `DoorAI` and `DoorStat` are gone. The guards at the gate are called by the blow itself.
- A damaged door no longer regenerates: it was one point of health in five minutes, and a timer for each damaged door.
- An area skill can be aimed at a gate: the Swoop Cannon could not hit one (#615).

## Impact

- **Specs:** new capability `game/world/door`.
- **Code:** combat, formulas, conditions of skills, the AI of who attacks, thirteen effects that do damage and a few more, walks over the creatures of the world (tasks, section 3).
- **Players:** the same numbers and the same packets, but for the regeneration and the cannon.
- **Data:** none.
