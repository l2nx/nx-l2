# 003 — Engine core: effects

Buffs, debuffs, toggles, dances, triggered and passive effects on the partition loop. Part of [spec 003](spec.md).

## 1. Ownership

The effect list is a component of its creature, mutated only on the owning thread. An effect refers to its effector by
handle: when one of the two is gone, it does nothing that needs them.

## 2. Time

**Absolute deadlines in game time, and durations are exact:** a 20-minute buff lasts 20 minutes. In Mobius a shared task
counted the seconds of every buff, so one lasted up to a second longer, and every periodic effect had a task of its own.

## 3. Timer entries

**A buff owns one entry at a time** (`BuffTimer`) on the game timer queue ([execution.md §4](execution.md#4-timers)), at
its next tick or its end, whichever comes first. One per buff and not per effect: the effects of a skill start and end
together, and one entry orders the last tick against the end by itself. Removing the buff takes it out of the queue.

## 4. Last tick and end

The entry applies every tick due by then and ends the buff when its end has come, so the last tick of a poison comes
before the poison ends. Across buffs `(deadline, sequence)` applies.

## 5. Periodic ticks

- **The next tick is the last one plus the period,** so ticks do not drift with the passes.
- **A late pass applies every tick it owes at that tick's own deadline** (`TimerQueue.rearm`): a second tick of a poison
  does not overtake a cure that came before it ([execution.md §2](execution.md#2-pass-phases)). Owed damage and healing
  are applied, none after the end. This rule is ours: the JDK runs missed executions back to back, our own fixed-rate
  timers skip them, and neither can tie a last tick to an end.
- **A failed tick costs neither the next ones nor the end.**
- **A creature that leaves the world stops its buff timers,** and one that lands on it afterwards gets none. Spawned
  again, it goes on in its old rhythm: the ticks of the time away are not owed, the ends stay.
- **A toggle that cannot pay its tick ends.**

At 10,000 players (estimate): 320,000 pending buffs, 1,200 insertions and 3,000 ticks a second. The cost of a buff
depends on its own ticks and end, never on how many players are online.

## 6. Stats once per pass

An effect changes the stats at once ([stats.md](stats.md)); what the clients get is only marked and goes out in the
replication phase ([replication.md §3.1](replication.md#31-changed-state)). Twenty buffs cost one update.

## 7. Reactive effects

- **On-hit, reflect, vampiric and triggered skills are called synchronously** while the hit or cast is handled, in a
  fixed order: deterministic for a given state of the generator.
- **A skill a trigger casts is queued as work of the same pass,** not executed recursively, and `trigger-depth` stops a
  chain ([execution.md §2](execution.md#2-pass-phases)).
- **Auras, cubics and channelized skills** find their targets at the moment of the tick.

## 8. Partition transfer

The effect list moves with the creature ([entities.md §6](entities.md#6-entity-transfer)); ends and next ticks go as the
time left and are armed against the target's clock.

## 9. Persistence

An effect is stored with what is left of it and its tick phase, so it does not run down while the player is offline.
Those that must go on in real time: [#31](https://github.com/l2nx/nx-l2/issues/31).

## 10. Global effects

Effects of a global state (clan skills, sieges, world events) are owned by the global service; partitions apply them to
their own entities when they learn of the change.

## 11. Effect handlers

The API is `onStart`, `onActionTime` (one tick) and `onExit`, called on the loop. A handler that schedules a task of its
own is to become a deadline.
