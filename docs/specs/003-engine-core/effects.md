# 003 — Engine core: effects

Buffs, debuffs, toggles, dances, triggered and passive effects on the partition loop. Part of [spec 003](spec.md).

In Mobius, a shared task scans every active buff once a second and counts its seconds, so a buff lasts between N and
N+1 seconds and ends on a pool thread; every periodic effect has its own fixed-rate task; the effect list is six
concurrent queues mutated from packets, AI, timers and combat on different threads. All of that is replaced.

## 1. Ownership

- **The effect list is a component of its creature,** mutated only on the owning partition thread. Plain arrays or
  lists replace the concurrent queues; there are no locks.
- **An effect refers to its effector by handle.** If the effector or the target is gone, the effect does nothing
  that needs them (no reflected damage to a despawned caster).

## 2. Time

- **Absolute deadlines in game time:** a buff (one applied skill with its effects, `BuffInfo`) has an end; each of its
  periodic effects has the time of its next tick and a period (`ticks × effect tick period` from the skill data).
- **Durations are exact.** A 20-minute buff lasts 20 minutes, not "20 minutes plus up to a second".
- **No per-effect tasks and no scan.** Both deadlines are one entry on the partition's game timer queue
  ([execution.md §4](execution.md#4-timers)).

## 3. Timer entries

- **A buff owns one entry at a time** (`BuffTimer`), at the next tick of its effects or at its end, whichever comes
  first. One entry per buff rather than per effect: the effects of a skill start and end together, and one entry
  orders the last tick against the end by itself.
- **Cancellation is lazy:** removing a buff flags its entry, which the queue skips when it comes up. The queue's own
  cancel does this in O(1), so no generation counter is kept.
- **Insertion is O(log n)** on the queue's binary heap: an area buff on hundreds of players in a siege inserts
  hundreds of entries at a logarithmic cost each.
- **Changing the duration of a running buff** moves its entry.

## 4. Last tick and end

A tick and the end never compete for one deadline: the single entry fires once, applies every tick due by then, and ends
the buff when its end has come. The last damage tick of a poison is therefore applied before the poison ends. Across
buffs, `(deadline, sequence)` order applies.

## 5. Periodic ticks

- **The next tick is the last one plus the period,** so ticks do not drift with pass timing.
- **A late pass applies every tick it owes at that tick's own deadline.** The entry fires at one deadline, applies what is
  due then and arms itself again at the next one, which may be due in the same run (`TimerQueue.rearm`). A second poison
  tick of a late pass therefore does not overtake a cure or a heal that came before it
  ([execution.md §2](execution.md#2-pass-phases)). Owed damage and healing are applied, not lost, none after the end;
  `deadline-budget` bounds the catch-up of a pass. A failed tick costs neither the next ticks nor the end.
- **A creature that leaves the world stops its buff timers,** and a buff that lands on it afterwards gets none, so no
  entry holds an object that is gone. If the same object spawns again, ticks go on on their old grid, the ones of the
  time away are not owed, and the ends stay where they were.
- **Toggles** consume MP per tick through the same mechanism; a tick that cannot pay ends the toggle.

**What is standard and what is ours.** The queue is a JDK `PriorityQueue` ([execution.md §4](execution.md#4-timers)
compares it with timer wheels). Ours is the rule for owed ticks: `ScheduledExecutorService.scheduleAtFixedRate` runs
every missed execution back to back, unordered against other work and without an end, and our own fixed-rate timers skip
missed runs. Neither can tie a last tick to an end.

**Load at 10,000 players** (estimate from the datapack: 20 buffs of mostly 1,200 to 3,600 s and 12 dances of 120 s each,
half of the players fighting): about 320,000 pending buff entries, but only about 1,200 buff insertions and 3,000 ticks
per second of some 30,000 timers per second, most of which are hits and casts. The cost of a buff depends on its own
ticks and end, never on how many players are online.

## 6. Stats once per pass

- Adding or removing an effect marks the creature's stats dirty. The stat calculator runs once per pass in the
  side-effect phase; what the clients get (`UserInfo`, `CharInfo`, effect icons) is only marked there and goes out in the
  replication phase, at most once per interval ([replication.md §3.1](replication.md#31-changed-state)).
- A buffer applying twenty buffs costs one recalculation and one update instead of twenty of each, which matters
  most in sieges.

## 7. Reactive effects

- **On-hit, on-skill, reflect, vampiric, triggered skills by chance** are called synchronously from the combat or
  casting system while it handles the hit or cast, in a fixed order. They are deterministic for a given RNG state.
- **A skill a trigger casts** is queued as work of the same pass ([execution.md §2](execution.md#2-pass-phases)),
  not executed recursively; the `trigger-depth` limit ([execution.md §2](execution.md#2-pass-phases)) stops
  trigger chains.
- **Auras, cubics and channelized skills** run on the same deadlines; their targets are found through the partition
  registry and visibility at the moment of the tick.

## 8. Partition transfer

When a creature moves to another partition ([entities.md §6](entities.md#6-entity-transfer)), the effect list moves
with it. Each buff's end and next ticks are converted to the remaining duration in the source clock and re-anchored to
the target clock, and the entries are registered on the target partition's
queue.

## 9. Persistence

On save, an effect is stored with its remaining duration (its end minus now, in game time) and its tick phase; on load,
deadlines are rebuilt from them, so an effect does not run down while the player is offline. Effects that do not
survive logout are not stored. Effects that must keep running in real time while their owner is offline:
[#31](https://github.com/l2nx/nx-l2/issues/31).

## 10. Global effects

Effects that come from global state (clan skills, siege and territory effects, world events) are owned by the
global service. It publishes the state as a snapshot; partitions apply or remove the effects on their own entities
when they receive the change.

## 11. Effect handlers

The effect handler API stays: `onStart`, `onActionTime` (one tick), `onExit`, called on the partition thread. The
handlers in `scripts` change only where they schedule their own tasks on the loop (`schedule`, from the E6 cutover); those become deadlines.
