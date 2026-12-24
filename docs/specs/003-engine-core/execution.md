# 003 — Engine core: execution

How a partition runs: its loop, what wakes it, the order of work inside one pass, how client packets reach it in
order, how time and randomness enter, and which threads exist. Part of [spec 003](spec.md).

## 1. Partition loop

A partition is an event loop, not a fixed-rate tick.

- **It sleeps until the earliest of:** a message in its inbox, the next timer deadline, the next due periodic
  system.
- **Input has a minimum granularity** (`pass-min`, default 5 ms, configurable). Messages, session input and
  deferred work queued within `pass-min` of the previous pass wait for its end and are processed in one pass; this
  batches bursts, so a client flood never turns into hundreds of passes per second, without adding a fixed tick of
  latency. Work the loop hands to its own next pass (`execute` called on the loop) does not wait for it. A due timer or periodic system does not wait for `pass-min`: its pass runs when due, but at most one per
  millisecond, and processes the queued input too. The next pass is the earlier of the next deadline, no sooner than
  1 ms after the previous pass started, and, when input is queued, the end of `pass-min`. Deadlines are whole
  milliseconds, so the spacing makes no deadline fire later; it bounds the pass rate at 1000 per second, so a
  timer re-armed at the pass time or a backlog of overdue timers cannot run passes back to back.
- **Input latency is close to zero.** A packet is processed in the pass after it is decoded, not at the next tick
  boundary. A fixed tick of 100 ms or 50 ms would add up to that much to every action.
- **No catch-up.** A pass that overruns is followed by the next pass as soon as possible; missed periodic runs are
  not replayed in a burst (that is how loops spiral under load), neither for a periodic system nor for a fixed-rate
  timer. Deadlines that fell due run in order (§4).

## 2. Pass phases

One pass runs, in this order:

1. **Inbox:** session input (§3), messages from other partitions and global services, database results.
2. **Deadlines:** due timers in `(deadline, sequence)` order (§4).
3. **Periodic systems** that are due (§5).
4. **Side effects:** the deferred queue built during phases 1–3 ([entities.md §4](entities.md#4-events-and-side-effects)),
   then stat recalculation of creatures marked dirty ([effects.md §6](effects.md#6-stats-once-per-pass)).
5. **Replication:** coalesced state ([replication.md](replication.md)).
6. **Flush:** the network hand-off wakes once each event loop that got outbound drains during the pass
   ([replication.md §6](replication.md#6-network-hand-off)).

**Input is ordered against game timers by arrival time.** The session queue stamps an item on the IO thread with
monotonic time; before the item runs, the inbox phase fires the game timers whose deadline is not later than its
arrival. An attack that arrived at 1002 ms sees a stun that ended at 1000 ms as ended, one that arrived at 998 ms
still sees it, whenever the pass starts ([#45](https://github.com/l2nx/nx-l2/issues/45)). Decided with it:

- The stamp is monotonic time, not game time: game time is the loop's to read (§6). The loop converts it by its
  distance from the pass start, never later than the pass time.
- Wall-clock timers, inbox messages and periodic systems keep the pass time: none of them races a client's action
  within milliseconds.
- Timers fired ahead of input spend the same `deadline-budget` (§4). Once it is spent, input stops waiting for them:
  under overload responsiveness wins over sub-pass order.
- Input left over for want of time (§3) runs behind the timers of the pass that left it, even those due after its arrival.
- Their time counts as the deadlines phase in the meters.

Phases 1–4 may enqueue further work for the same pass (a triggered skill, a death caused by a damage tick); the
loop drains it before phase 5, with a depth limit per pass (`trigger-depth`, default 8 generations) so a trigger
chain cannot loop forever. The stat recalculation of phase 4 runs after the drain, and again only after a drain of
work it enqueued itself, so it sees what that work changed. Work still queued once the limit is reached is counted
and logged as an overflow and runs first in the next pass; a chain that ends exactly at the limit is no overflow.

## 3. Inbox and session queues

- **One FIFO per client session.** Netty binds a channel to one IO thread, so a session has exactly one producer:
  decoded commands (and legacy packets during the migration) go into the session's single-producer queue (JCTools
  `SpscUnboundedAtomicArrayQueue`, the field-updater variant like the partition inbox). At `inbound-queue-limit` items
  the server stops reading from the client until half of them have run, [spec 008 §5](../008-network.md#5-inbound-pipeline). The
  partition inbox (JCTools
  `MpscUnboundedAtomicArrayQueue`: the `MpscUnboundedArrayQueue` algorithm on field updaters, since the
  `sun.misc.Unsafe` variant warns on JDK 24 and later) receives only "this session has input".
- **A ready session is signalled once.** The producer enqueues, issues a full fence (`VarHandle.fullFence()`) and
  sets the session's signal flag, posting "has input" only when the flag was clear; the partition clears the flag
  once the queue is empty, issues a full fence and checks the queue again. A JCTools offer is only a release store,
  so without the two fences an item offered while the flag is cleared could stay in the queue unsignalled; with
  them either the producer sees the cleared flag or the partition sees the item. A session whose queue throws is
  reported and leaves the ready set until its producer signals again; the pass goes on.
- **Who drains it.** An authenticated session is an `InputSource` of the world partition: its producer signals the
  world loop, and the partition drains it in the inbox phase. Before authentication (key exchange, login) the session
  keeps its own drain on the `l2nx-game-packets` executor, one drain per session at a time. Until the E6 cutover every
  session is drained that way, so the order below already holds from stage 4.
- **A session closing while the loop stops** reaches the partition as an inbox message, not as session input: the
  drain passes of a stopping loop take no input but run messages, so the close still runs logout and save. Once the
  loop has terminated, the close runs on the closing thread: no single writer is left to race it, and the network
  stop phase waits for every session to close.
- **Packets of one client are processed strictly in arrival order.** Mobius ran them on a shared executor where two
  packets of one client could execute concurrently or reorder (trade confirm against an item move, target change
  against attack); that class of race and duplication disappears.
- **Order across clients is arrival order.** The pass runs the queued input of all ready sessions merged by arrival
  stamp, so when two players pick up the same item, the first to ask gets it; equal stamps keep the order in which the
  sessions became ready.
- **Flood control:** one session gives at most `packets-per-pass` (configurable, default 16) items per pass; the rest
  waits for the next pass. A flooding client delays only itself, and its order is kept.
- **The input of one pass has a time budget** (`input-budget`, default 10 ms, the timers ahead of an item not counted),
  checked after each item; at least one item runs. A count per client did not bound the pass: a crowd of 2,500 with one
  packet each ran within one pass, however long it took ([#574](https://github.com/l2nx/nx-l2/issues/574)). Measured on a
  warm JVM with such a crowd in one place (CI, 4 cores), one packet each: all at once 17 ms of walks or 26 ms of blows;
  with 10 ms the longest pass is 10 and 16 ms and the last client waits 19 and 36 ms, with 5 ms it waits 28 and 55 ms.
  Together with the timers (25 ms) 10 ms leave the other phases 15 ms of the pass budget. The rest waits
  for the next pass and goes first there: whoever has had a turn in the pass goes behind all who wait at its end, so
  under overload the order across clients is the order in which they began to wait, and a client with a hundred packets
  does not take pass after pass. The meter `l2nx.engine.pass.input.waiting` counts the clients left over; a wait of
  more than a second is logged.
- **A timer may overtake input that was left over**, though the input arrived before its deadline: the timers of the
  pass do not wait for it, or a crowd that keeps asking would slow the whole world down. Whoever gives up a cast in its
  last milliseconds then finds it ended, and whoever leaves the game on the way through a gate leaves from behind it.
  For the player it is the same as a packet that was a few passes longer on its way, which any connection does. It does no
  harm for the same reason: a handler decides by the state it finds when it runs, never by the one at the arrival, and
  nothing is promised to the client before it runs. The items of one client keep their order in any case.
- **One failure costs one item.** A session queue only hands out its next item; the partition takes the item off the
  queue and then runs it, so a handler that throws is reported with that item and the rest of the batch
  runs in the same pass. A taken item is gone whether it ran or failed, so it is never retried and a failing packet
  cannot keep the partition busy. Disconnecting a client whose packets keep failing is the session's decision, not
  the loop's.
- **Packets before authentication** (key exchange, login) are handled by the session outside the partition, in order.
  From authentication on, character selection included, the session is an input source of the world partition
  (§7.1). What a packet needs from the game (a selected character, a character in the world) is checked when it
  executes, not when it is read, and the packet is rejected when it is missing, so a packet queued right behind the
  one that selects a character sees that character ([spec 008 §8](../008-network.md#session-states)); on the world
  loop that check reads the player on its owner thread.
- **Entity transfer between partitions:** while a session is transferring, its queue keeps filling; after the
  target partition attaches the entity, the queue is drained there in the same order. Nothing is lost or reordered.
- **Character loading holds the session the same way:** from `CharacterSelect` until the selected character's rows
  are read and its player built (or the load fails) the partition takes no input of the session (§7.1); the queue
  keeps filling and is drained in the same order afterwards. A packet behind `CharacterSelect` still sees the
  selected character, and a repeated `CharacterSelect` runs after the first one with its usual checks
  ([#204](https://github.com/l2nx/nx-l2/issues/204)).
- **Coalescing is opt-in.** Only command types explicitly marked as intent, where only the latest matters (movement
  requests, position reports), may be collapsed; `nx-physics` already keeps the last intent. Every other command executes, and a
  legacy packet is never collapsed. A run is collapsed when its turn in a pass is ordered; one left over for want of time
  is collapsed again in the next pass and keeps its place there. The engine only decides to merge or to run both: it asks
  the later command (`CoalescableCommand.mergedWith`), which by default stands alone for the run, may keep what it needs
  of the earlier one, or answers `null` when each has to run. A command that keeps something bounds it by itself; a run
  cut there goes on as the next command, and the queue limit of the session holds a client that sends too many.

## 4. Timers

- **Two timer queues per partition,** one for game-time and one for wall-clock deadlines (§6): a binary
  heap of entries ordered by `(deadline, sequence)`, polled by the loop; no timer threads. The sequence is a
  per-queue counter, so equal deadlines keep registration order. The deadlines phase runs the game queue, then the
  wall queue. A timer armed on the queue that is firing never fires in the same run: its deadline becomes
  `max(requested, now + 1)`, with `now` the time of the running queue, so it sorts after every entry already due, a
  handler re-arming at its own deadline cannot loop inside one pass, and a handler re-arming into the past cannot
  starve the timers behind it under the time budget. `rearm` is the exception, for a handler that owes work at past
  deadlines: the firing entry goes back at a later deadline and may fire in the same run, in order. The queue keeps no clock of its own: a wall clock set back only
  lowers `now`, and no deadline fires early.
- **The earliest deadline is exact:** the head of the heap. An idle partition with timers minutes ahead runs no pass
  before the first of them.
- **Why a heap, not a timer wheel.** The partition ran Agrona's `DeadlineTimerWheel` before (1 ms tick, one turn of
  1024 ticks, buckets per later turn, an occupancy bitmap to find the earliest deadline, a sort of each due tick). A
  wheel does not order timers within a tick and cannot tell its earliest deadline, which the loop needs to sleep
  until it; the heap gives both by construction in about 200 lines instead of 560. Measured with JMH
  (`TimerComparisonBenchmark`, a batch of 1 000 timers scheduled and fired in one 5 ms pass while 1 000 / 100 000 /
  1 000 000 respawn-like timers are pending; JDK 25 in Docker): the wheel build and the queue build ran
  interleaved in one session, two rounds each. In the quiet first round the queue cost 85 / 134 / 169 ns per timer
  in a batch against 581 (±1050) / 387 / 361 ns of the wheel; a timer scheduled and fired one at a time cost
  73 / 262 / 3 143 ns against 78 / 224 / 1 143 ns, so the heap is slower per single timer at a million pending
  ones (the O(log n) sift). The second round ran under CPU load from other processes and is not usable for
  figures. A differential test (random chains of 200 actions, including handlers that arm timers while timers
  fire, against a list-based reference model) checks the order on every build.
- **Deadlines are absolute** in the partition's game time or wall-clock time (§6).
- **Fixed-rate timers keep their phase and do not catch up.** After a run the next deadline is the first point of
  the period grid after the pass time: `deadline + period × ((now − deadline) / period + 1)`. An attack every 333 ms
  stays 333 ms on average instead of drifting to the pass boundary, and a pass late by several periods runs the timer
  once, not once per missed period. Game logic that cares for the number of missed runs derives it from time, as an
  effect does for its owed ticks ([effects.md §5](effects.md#5-periodic-ticks)).
- **A cancelled entry leaves the heap at once** ([#406](https://github.com/l2nx/nx-l2/issues/406)). Every entry knows its place in the heap, so
  taking it out of the middle is one O(log n) move of the last entry, usually a short one: half of the entries sit on the
  lowest level. The heap is ours (`TimerHeap`) because the JDK's `PriorityQueue` searches for the entry it removes; the JDK's
  own `ScheduledThreadPoolExecutor` and Netty's event loop keep the place in the task for the same reason. Before, a cancelled
  entry was only flagged, and once half of the heap was flagged one pass rebuilt it: 16 ms with 300,000 live timers left and
  51 ms with 600,000 (JMH, 2026-12-22), the whole budget of a pass. Measured before and after (`TimerComparisonBenchmark`, two rounds each,
  interleaved, ZGC, 300,000 and 600,000 live timers): a timer of a batch costs the same within the noise (0.15 to 0.23 µs before, 0.17 to
  0.20 after), a batch in which every second timer is cancelled 0.18 to 0.21 µs before and 0.11 to 0.16 after,
  leaving out one iteration of 1.7 µs nobody explained. Cancelling a timer far in the future and scheduling it anew costs more, 0.25 to 0.28 µs before and 0.28 to
  0.54 after: the work the purge did later is paid at once. A handler may still
  answer that an entry is no longer current: a legacy task cancelled from another thread stops at once, and its entry leaves with
  the next inbox drain. Nothing of a dropped entry runs, so it takes no part of the time budget. While the world runs
  nothing walks all timers: the shutdown countdown keeps its steps and cancels them one by one.
- **Overdue timers** (deadline older than `pass-min` before the pass) execute in order and are counted.
- **The timers of one pass share a time budget** (`deadline-budget`, default 25 ms, half of `pass-budget`), checked
  after each firing; once it is spent, the rest keeps its place for the following pass, which is due 1 ms later rather
  than after `pass-min`, and client input runs in between. A count cap (4096 per queue before) did not bound the pass:
  at an estimated 20 to 50 µs per legacy task it allowed passes of 80 to 400 ms while all input waited
  ([#99](https://github.com/l2nx/nx-l2/issues/99)). Each queue fires at least one due timer per pass, so neither queue
  starves the other. How many timers a pass fires then depends on real time, so a recording (§9) has to hold that
  number too.
- **A timer scheduled at a past deadline** while no timer fires keeps that deadline, sorts by it and counts as overdue
  when it is older than `pass-min` before the pass.
- **Legacy code schedules on the partition** from the E6 cutover; the Mobius `ThreadPool` and its pools are gone,
  and every call site is rewritten to the loop. The loop does not implement `ScheduledExecutorService` as a whole
  (shutdown, `invokeAll` and `submit(Callable)` have no meaning for a partition, and Spring's `TaskScheduler` works
  in `Instant`s of the wall clock, not in game time), but the handle it returns is the JDK type, as in Netty's
  `AbstractScheduledEventExecutor`:
  - `schedule(task, delay)` and `scheduleAtFixedRate(task, initialDelay, period)` arm a timer on the game queue at
    the current time plus the delay; a fixed-rate timer keeps its phase and skips missed runs like every periodic timer. The
    Mobius priority variant maps to `scheduleAtFixedRate`: one thread has no priorities.
  - They return a `java.util.concurrent.ScheduledFuture<Void>`, so legacy fields and `cancel`/`isDone`/`getDelay`
    calls stay as they are. `cancel(mayInterruptIfRunning)` ignores the interrupt flag, there is no other thread to
    interrupt; `getDelay` counts from the current time; `get()` of an unfinished task on the loop thread throws
    `IllegalStateException`, since it would wait for itself (Netty's `checkDeadLock` throws
    `BlockingOperationException` for the same reason); `get()` of a finished one returns at once.
  - The handle's state changes by compare-and-set, as Netty's scheduled task does: a timer about to run makes
    itself uncancellable first, so `cancel` returns true exactly when the task will not run again, from any thread.
    A periodic task cancelled while it runs finishes that run and is not run again, as in the JDK.
  - A fixed-rate task that throws is reported and keeps its schedule, unlike the JDK and Netty, which stop it: one
    failure costs one run, as one failing packet costs one item (§3). A regeneration or AI task stopping for good on
    one bad target would be a silent outage, and the failure is already counted by the partition's meters (§8).
  - `cancel` takes the timer out of the queue at once, from another thread through the inbox, so a timer
    re-armed on every event does not pile up cancelled entries until their deadlines (the Mobius pools removed
    cancelled tasks too).
  - `execute(task)` runs the task in the next pass, through the inbox, from any thread; called on the loop, it runs
    1 ms after the pass started instead of after `pass-min`, so a chain of hops does not add up to visible latency; it is not deferred work of
    the current pass, so long chains of legacy asynchronous work (`notifyEventAsync`) do not run into
    `trigger-depth`.
  - Called from another thread, `schedule` and the removal after `cancel` are offered to the inbox and applied by
    the loop, as Netty does; the handle is returned at once. The delay counts from the pass that applies the
    message: game time cannot be read off the loop (§6), and the difference is one pass.
  - Tasks still pending when the loop stops end cancelled, so `get()` throws `CancellationException` instead of
    waiting for good, as Netty cancels its scheduled tasks on termination; `schedule` on a stopped loop throws
    `RejectedExecutionException`.

  E7 then turns these timers into subsystem deadlines (effect deadlines, [effects.md §5](effects.md#5-periodic-ticks))
  and periodic systems (§5) one subsystem at a time. `java.util.Timer`, `TimerTask` and every other executor or thread are forbidden in game code by ArchUnit
  rules (`ScheduledWorkRules`): a timer thread dies silently on the first exception, and any other thread is a
  second writer. The rules name their two exceptions: the static data loader's parse pool and the bridge to
  background tasks (§7.1). Calls that block the thread (`Thread.sleep`, `Object.wait`, `Thread.join`,
  `LockSupport.park*`, `CountDownLatch.await`, `Semaphore.acquire*`, `Future.get`, `CompletableFuture.join`) are
  forbidden in game code by the same rules, since one of them freezes every pass of the world: a legacy "do, wait,
  do" sequence becomes a chain of loop timers, each step scheduling the next and keeping the handle where a later
  call cancels it. Waiting is left to the partition bridges and the GS-link shutdown, which run on Spring lifecycle
  threads. Rewriting the call sites instead of keeping `ThreadPool` as a delegating facade (the seam spec 004
  once kept for this step) is deliberate: one static entry point to the world loop instead of two, and no legacy
  type left between game code and the engine.

## 5. Periodic systems

Systems that do work per entity regardless of input run on their own cadence, expressed in time, never in ticks:

| System          | Name              | Default cadence | Property                       | Note                                                                            |
| --------------- | ----------------- | --------------- | ------------------------------ | ------------------------------------------------------------------------------- |
| player movement | `player-movement` | 50 ms           | `l2nx.movement.player-cadence` | position is a function of time; checks for range, collision, arrival            |
| NPC movement    | `npc-movement`    | 100 ms          | `l2nx.movement.npc-cadence`    | every other moving creature; arrival is re-checked at this cadence              |
| AI think        | `ai-think`        | 1 s             | `l2nx.ai.think-cadence`        | how often each attackable with an active AI thinks; runs in slices, see below   |

Every cadence is a configuration property in whole milliseconds, `ai-think` in multiples of its 50 ms slice; the values above are starting points to be tuned
with bot load tests. The same holds for every other default in this spec. No game logic counts ticks or passes.

A system is registered on its loop with a name and a cadence (`Loop.addSystem`); the name tags its meters
(`l2nx.engine.system{system}`, `l2nx.engine.system.skipped{system}`) and its failures, and its first run is one
cadence after the pass time; systems installed in the startup pass count from the end of the load, so a start reports no
skipped runs. Each slice that owns a system installs it through a `WorldSystem` bean
(`partition.WorldSystem`); `WorldLifecycle` collects them and calls them in the startup pass, before the world loads,
so the slice stays free of the lifecycle. Today `ai-think` is installed by the `ai` slice
(`ai/system/AttackableThinkSystem`) and `player-movement` and `npc-movement` by the `movement` slice
(`movement/system/MovementSystems`); legacy callers that are not beans register through the root bridge
`movement.Movement`. Each system walks a copy of its entity set in insertion order, so a step that adds or removes
entities (a death, an arrival) is safe and the order of a pass is deterministic; a failing entity costs its own step,
logged, not the run of the others. A system outlives a world loop, so installing it clears the entities of the
previous one. Missed runs are skipped and counted in `l2nx.engine.system.skipped`, never replayed.

**AI think runs in slices** ([#340](https://github.com/l2nx/nx-l2/issues/340)). The attackables are spread over
`think-cadence` / 50 ms slices, and `ai-think` thinks one slice every 50 ms, so no pass thinks for all of them: at 10,000
players about 31,000 monsters are awake, estimated at 62 to 186 ms in one pass. The slices advance by runs, not by the
clock, so an overloaded loop stretches the interval and nobody misses a turn. Only the background think waits for its
slice: an attack, a cry for help or an aggression skill still sets the target at once. Rejected: a timer per monster,
31,000 insertions per second for nothing.

**Who looks for targets.** Only a monster that attacks on sight searches (39 % of the monster templates), and it
searches the players, summons and decoys of the regions around it, which each region keeps apart from its other objects
([#342](https://github.com/l2nx/nx-l2/issues/342)). Fake players, `isChaos` monsters, guards and faction guards attack npcs
too (a guard also the trap of an outlaw) and search everything. A decoy is kept apart because it is not a playable, yet draws monsters
in its owner's place. A boat no longer draws an aggressive monster.
Any search for players uses that set, not only the AI.

**Siege guards** have AI classes of their own with a timer per guard until the AI is redesigned. Their timers start at an
offset of the guard's id: a hit on a guard or a door still wakes the garrison in one pass, but from then on it no longer
thinks in one pass once a second. They look for enemies among players and summons, the only ones they may attack, and only healers look at players for the wounded.

Not periodic systems: per-creature work with its own rhythm (regeneration, effect ticks, attack intervals) is a deadline
per creature, not a scan.

## 6. Clock and randomness

- **`GameClock` per partition** gives game time and wall-clock time. Every mechanic is classified:
  - **game time:** cooldowns, casts, attack intervals, effects, regeneration, movement;
  - **wall-clock:** siege start and registration, olympiad periods, auctions, daily and weekly resets, scheduled
    restart times: anything a player checks against a real clock.

  Game time is monotonic (`System.nanoTime()` from process start) and is never persisted as an instant; how
  game-time state is stored is [persistence.md §4](persistence.md#4-write-behind). It starts at a fixed origin of
  2^32 ms, not 0, so the many legacy fields that hold 0 for "never" still read as long ago. Wall-clock time
  is epoch time with a zone (`java.time.Clock`). Today both run at the same rate; the split makes time dilation
  ([#20](https://github.com/l2nx/nx-l2/issues/20)) a clock policy rather than a redesign.

- **Legacy code not yet migrated** reaches the clock and RNG through a static bridge bound by a bean. Until the
  E6 cutover the bridge returns one process-wide `GameClock`, and the RNG delegates to `ThreadLocalRandom`, since
  legacy code still runs on many threads. From E6 the bridge answers by the calling thread:
  - **on a loop thread,** the time of the current pass (game and wall-clock, read once at pass start) and the seeded
    RNG of the partition or global service whose loop owns the thread. Every action of a pass sees one "now", and
    a recording of the pass takes its two clock
    readings (§9). The startup pass (§7.1) is the exception: it loads the world for minutes, so it reads the clock live and a timer counts from the moment it is armed, not from
    the start of the load. Timers that fall due during the load are overdue when it ends and run in the following
    passes in their order, within `deadline-budget` per pass;
  - **on any other thread,** wall-clock time only; game time and the RNG fail with `IllegalStateException`, since
    a caller off the loop that needs them is a second writer. Wall-clock time is not deterministic anyway, and a
    background task (§7) may stamp what it saves with it.

  The bridge is removed when its last caller receives the clock and RNG from its system (E7, E10).

- **RNG per partition**, a seeded `java.util.random.RandomGenerator` (`L64X128MixRandom`). The seed is logged at loop
  start and is part of what a recording needs (§9).
- **Forbidden in game code:** `System.currentTimeMillis()`, `System.nanoTime()`, `Instant.now()`,
  `LocalDateTime.now()`, `ZonedDateTime.now()`, `Calendar.getInstance()`, `new Date()`, `ThreadLocalRandom`,
  `Math.random()`, `new Random()`, `Collections.shuffle` without a generator. Step E5 replaces them and an ArchUnit
  test enforces the list in the game packages (`app.l2nx.highfive..`); only the chronicle's `clock` package is
  exempt there. Network, logging and metrics code lives outside the game packages, so the rule does not reach it.

## 7. Threads

| Thread           | Count                                                                                         | Touches                                                                                                                  |
| ---------------- | --------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------ |
| Netty IO         | Netty default                                                                                 | sockets, framing, cipher, decoders, session queues; never game state                                                     |
| Loop threads     | one per partition and global service                                                          | the loop pinned to it                                                                                                    |
| Background tasks | Spring Boot's auto-configured `TaskScheduler` and `applicationTaskExecutor`, platform threads | work with no game state (§7.1) and value transactions ([persistence](persistence.md) §3); results return through inboxes |
| Loop watchdog    | 1                                                                                             | reads only the start time of the running pass and the loop thread's stack                                                |
| Spring / Tomcat  | framework                                                                                     | management endpoints; reach game state only through inboxes                                                              |

- **A loop is pinned to one loop thread** for its lifetime, as a Netty channel is to its event loop, and the thread
  runs that loop only: it sleeps (`LockSupport.parkNanos`) until the loop's next inbox signal, deadline or periodic
  system. An offer to a sleeping loop's inbox wakes it; a loop that is awake is not woken again.
- **Every partition and global service has a loop thread of its own,** so a heavy partition delays only itself.
  When E9 brings more partitions than cores, sharing threads comes back as a change of its own, with measurements.

**Which failures end the loop** ([#98](https://github.com/l2nx/nx-l2/issues/98)). A `RuntimeException`, a
`StackOverflowError` and a `LinkageError` cost one task: they are counted, logged with their stack and the pass goes on.
A recursive script or a script class that cannot load must not drop every player, and after either the JVM is whole:
the stack is unwound to the loop, and only the class that failed is unusable. Loop code
that releases a mark, drains a queue, arms itself again or isolates one entity from the next therefore catches these
two as well. Every other `Error` stops the loop:
after an `OutOfMemoryError` the state of the JVM is unknown, and an `AssertionError` means a broken invariant of the
engine (assertions are off in production, so only tests and the test server see it).

A loop thread that dies (a fatal `Error`, a defect in the loop) stops its partition, draining it and running its
shutdown hooks, and the server exits with code 1 so that its supervisor restarts it
([spec 002](../002-spring-boot-runtime.md)).

A thread that is not the owner of a partition never reads or writes its mutable state. Two checks enforce it:

- **In game state without locks.** Every public method of a migrated class (§7.2), constructors and
  `toString`/`equals`/`hashCode` aside, first checks that the calling thread owns the loop of the object. Reads are
  checked as well as writes: a read of a plain collection while the owner writes it is a data race too. A violation
  throws at the caller, so the write does not happen, counts `l2nx.engine.ownership.violations` and logs the stack,
  at most once per call site and minute so a load run cannot flood the log. Without locks a missed second writer
  would corrupt state silently (duplicated or lost items); a failed task with a loud log is the lesser harm. This is
  the thread confinement check of the UI toolkits (Android `View.checkThread`, JavaFX `checkFxUserThread`) and
  Netty's `inEventLoop()`. Two strengths:
  - `WorldPartition.checkOwner()`, always on, where another thread can reach game state: the `World` registry,
    through which any lookup starts, and the partition bridges (write-behind marks, linked records).
  - `WorldPartition.assertOwner()` in every other method, on only with `-ea`: tests, load runs and the test server
    run with it, production does not. Always on, the per-method check cost 35-54% on the stat and skill paths
    ([#146](https://github.com/l2nx/nx-l2/issues/146)) and 7-21% on the hate list
    ([#164](https://github.com/l2nx/nx-l2/issues/164)), and it bred checked and unchecked API pairs to win it back,
    which are gone with it: every public method asserts, an override asserts and calls its parent, and the only
    unchecked reads left are the template and object id `toString` uses, since logging calls it from any thread;
    production is guarded by the entry checks and the build gates below, as Netty asserts inside its event loop and
    Unreal compiles `check(IsInGameThread())` out of shipping builds ([#261](https://github.com/l2nx/nx-l2/issues/261)).

  An ArchUnit rule reads the bytecode of every public method of a migrated class and requires one of the two as its
  first instruction, before any load, branch, allocation, call or field access. An abstract method has no body to check: its
  implementations carry it, since a subclass of a migrated class is migrated too (§7.2). A migrated class has no Lombok accessors, since a
  generated method cannot carry the check; they are written out.

- **Debug only, on the loop's own hot path.** The loop's owner-only methods (timers, systems, deferred work) assert
  the owner with Java `assert`, enabled (`-ea`) in tests and local runs.

Reads from other threads (meters, management endpoints) do not reach game state: they read values the partition
publishes once per pass (a flush hook writing a `volatile` field that a Micrometer gauge holds by a strong
reference), or they ask through the inbox. The online player gauge is the first of them.

**Waits of the world lifecycle** ([#97](https://github.com/l2nx/nx-l2/issues/97)). The start waits for the world load
without a limit, since no limit fits every world and disk; every two minutes it logs the loop thread's stack, because
the watchdog does not see the startup pass. The stop waits for the saves in flight and its own work as long as they
need, but gives up, without the save, once a pass of other work has held it longer than `spring.lifecycle.timeout-per-shutdown-phase`: a hung loop would
otherwise keep the process from ever exiting. The game server has two lifecycle beans on purpose: the port closes in
the first stop phase, the GS-link and the open connections in the last, after the save.

**A pass that does not end** (an endless loop in a legacy script) would freeze the world without a word, since
`pass-budget` is checked when a pass ends. A watchdog thread reads the start time of the running pass and, past a
threshold (`l2nx.engine.blocked-pass-warning`, default 2 s), logs the loop thread's stack once per threshold, as
Vert.x's `BlockedThreadChecker` does for its event loops. Past a second threshold (`l2nx.engine.blocked-pass-exit`,
off by default) it exits the process through `ServerExit` so the supervisor restarts it; the world cannot save from
a frozen loop, so this trades the changes since the last save for availability, which is why it is off unless an
operator turns it on. The startup pass is not watched (it loads the world for minutes); during stop the watchdog
keeps logging a blocked drain pass or shutdown hook, such as a save stuck on the database, but no longer exits, since the process is
already stopping. Nothing in the JDK or Micrometer watches a running iteration of a loop, so this stays our own:
one thread and a few lines. It replaces the Mobius `DeadlockWatcher` and its `RestartOnDeadlock` setting, which have
nothing to find once the world holds no locks; the countdown restart cannot serve, since its timers run on the loop
that is stuck.

### 7.1 Work routed into the world partition (E6)

From the E6 cutover the world partition is the only thread that touches world state; every entry into it is
listed here, and anything else is a defect found by the ownership check.

- **Client input** of sessions in the world (§3). A session enters the world when the game server has
  authenticated it: character list, creation, deletion and selection load and create world objects, so they run on
  the world loop too; selection reads the character's rows off the loop (below). Only the key exchange and the
  authentication stay in the session's own drain.
- **Legacy scheduled and immediate work:** every former `ThreadPool` call site of game code and scripts uses the
  loop API of §4, including the task managers, which moved unchanged in E6; the AI think and movement ones are periodic systems since
  E7 (§5).
- **The day and night cycle:** a timer on the wall queue at the next change of the game day, computed as today from
  the local time of day (with daylight saving), instead of a thread polling every 100 ms. Game time restarts with
  the process, so it cannot carry a cycle that must survive a restart.
- **The shutdown and restart countdown:** game-queue timers that announce the remaining time, instead of a thread
  that sleeps between announcements. They sit on the game queue because the steps are delays from the start, which
  must not follow a step of the wall clock.
- **The GS-link:** messages from the login server (authentication results, kicks) arrive on gRPC threads and are
  offered to the inbox.
- **Background task results** and **management endpoints** that act on the world: offered to the inbox.
- **World loading.** Static data and world loading run as the first message of the world loop, before the game
  port opens (the start order in [wiring-layout.md §3](wiring-layout.md#3-lifecycle-and-configuration)), because
  legacy constructors arm timers and use the partition RNG. That pass is a startup pass: it reads the clock live
  (§6), its length is logged, and it is neither timed by the pass meters nor counted against `pass-budget`: a
  one-off pass of minutes would pin the pass maximum and histogram after every start, and Boot reports the start time
  itself (`application.started.time`). Parsing static data files in parallel
  is CPU work, not world work: the loader may fan it out on a bounded platform pool that lives only while it loads
  (`Executors.newFixedThreadPool` in try-with-resources); a parser builds immutable data and never arms a timer or
  draws a random number.
- **The port waits until the world has caught up** ([#529](https://github.com/l2nx/nx-l2/issues/529)). The load leaves
  work behind: queued script events, timers that came due meanwhile, first saves. Run after the port opens, it held the
  first players for up to 300 ms. So `WorldLifecycle` returns only when the loop keeps up with its clock
  (`Loop.whenCaughtUp`): a few passes in a row within `pass-budget` and without an overdue timer. After 30 s the port
  opens nevertheless, with a warning that names the pass and its slowest task. Readiness follows by itself, since Boot
  reports it after the port has opened.
- **No file is read while the world runs** ([#532](https://github.com/l2nx/nx-l2/issues/532)): templates of instances and
  all dialog pages are in memory after the load, and the arenas of the Olympiad are made in it. An edited page needs
  `//reload htm`. The exceptions are commands of a game master that write a file; the ArchUnit rule `FileReadRules`
  names each.
- **A reload reads in the background and swaps in one pass** ([#417](https://github.com/l2nx/nx-l2/issues/417)):
  `Reload.read` makes the finished data off the loop, `Reload.swap` puts it in place on it, and `Reloads` runs one at a
  time, so an older state of a file never replaces a newer one. A bad file or value refuses the whole reload and is named
  to the game master; at the start the same readers skip it with a warning. The configuration is static fields of many
  classes with nothing to swap: the files are read in the background, one pass assigns the fields and puts the old
  values back when a value is bad. Rejected for it: a dry run, which needs a second copy of every settings class.

**Character selection and world entry read nothing on the loop** ([#204](https://github.com/l2nx/nx-l2/issues/204)).
The selection runs on the loop inside the in-flight registry's `whenIdle` ([persistence.md
§3.1](persistence.md#31-online-and-offline-sides)): its checks; for a character still in the world, the kick and the
synchronous save of the old session, so the read never sees rows older than that save; then the character is marked
loading in `LoadedCharacters` and the session's input is held (§3). One `BackgroundQueries` call reads every row of
the character into a `StoredCharacter` record (only data): the character, its subclasses, the names of the account's
other characters, the items of inventory, warehouse and freight with their augmentations and elementals in batches by
owner, skills, macros, shortcuts, hennas, bookmarks, recipes and the recipe shop list, premium items, whether pet items
exist, item variables, item reuse, friends, contacts with their names, the block list, player and account
variables, the premium end, transmog ids, rebirth skills, quests, recommendations and skill saves. The read starts
after the save of the character's previous player: it queues in the same `whenIdle` registry, in arrival order. It is
one read-only `REPEATABLE READ` transaction. On
the loop the `Player` is built from the record; wire handles are allocated then, not by the row mappers, so a
discarded result holds none ([persistence.md §2](persistence.md#2-wire-handles)). A failed read, or a read the
executor refuses, reaches the loop as a failure: the loading mark is cleared, the error is logged with the character
id, and the connection is closed with `ServerClosed`. A session that closed before the result discards it: nothing is
built and the mark is cleared.

The character list after authentication is read off the loop the same way: `CharacterSlots` through
`BackgroundQueries`, the session held until the list is sent (lobby, restart, delete, restore, create), and the wire
handles allocated on the loop when the list is built, not by the row mappers. A failed read closes the connection with
`ServerClosed`. The deletion of an expired character (`GameClient.deleteCharByObjId`) is a `BackgroundQueries`
operation of its own: it deletes an offline character, not an aggregate in memory.

**Background tasks** are the explicit exception: work that never reads or writes game state and never reads game
time or the partition RNG runs on Spring Boot's
auto-configured `ThreadPoolTaskScheduler` for delayed and periodic work and `applicationTaskExecutor` (a
`ThreadPoolTaskExecutor`) for immediate work, sized by `spring.task.scheduling.pool.size` and
`spring.task.execution.pool.*`, reached by legacy code through a static bridge bound by a bean, as the clock is. A
background task hands any result back through the inbox, so a job that needs both is split: the mail expiry job
finds due mails in the background and settles each through a value transaction, the precautionary restart reads CPU and memory in
the background and decides on the loop, the captcha image set is drawn in the background with its own generator and
swapped in on the loop. Saves are not background tasks: each reads live state the loop mutates, so write-behind
diffs on the loop and writes the frozen row-changes on `applicationTaskExecutor`
([persistence.md §4](persistence.md#4-write-behind)). The auto-configuration applies while
the context has no `TaskScheduler` or `ScheduledExecutorService` bean of its own and no other `Executor` bean. Platform threads, not `spring.threads.virtual.enabled`: with
virtual threads Boot builds a `SimpleAsyncTaskScheduler`, whose fixed-rate runs start on a new thread each time and
may overlap, while a periodic task on `ThreadPoolTaskScheduler` never overlaps itself; and the property would also
switch Tomcat and every other executor of the process, a decision of its own.

No JDBC runs on a loop thread after the startup pass (E4,
[persistence.md §4.4](persistence.md#44-failures-and-metrics)): every save is row-changes diffed on the loop and
written on the task executor, every read during play a load on the executor whose result returns through the inbox,
and the ArchUnit rule `NO_JDBC_ON_LOOP_THREADS` keeps it so. Until E4 a meter and a warning counted the JDBC the
legacy code ran on the world loop; the E0 runs gated its cost, and the meter went once a run measured it at 0.

Packet parsing (`read()`) runs on the Netty IO thread before the packet is queued; it decodes bytes only and never
reads world state, which the cutover verifies for every legacy packet.

### 7.2 Locks removed from game state (E6)

With one writer the locks and concurrent collections of game state only cost time. They are removed class by
class, each step a change of its own and in this order: `World` and `WorldRegion` (object registry, visibility),
`Creature`, then its non-player line `Npc`, `Attackable`, `Playable` and `Summon` (`Playable` as the parent `Summon`
and `Player` share); `WorldObject` with every subclass below the migrated ones (the `instance` package, `Tower`,
`Vehicle`, the subclasses in scripts), since an override in a class that is not migrated runs unchecked, and with its
event listener base `ListenersContainer`, which templates, zones, residences, the olympiad and the global event
containers share, so their listener API is loop-only too; `EffectList` with its entries `BuffInfo` and
`InvulSkillHolder`, state of the creature they sit on; `Item` with its `DropProtection` and the item containers
(`ItemContainer`, `Inventory`, `PlayerInventory`, `PetInventory`, `Warehouse`, `PlayerWarehouse`, `ClanWarehouse`,
`PlayerFreight`, `PlayerRefund`); `Player` with `PlayerWorldEntry`, the holders of a player's own state (shortcuts,
macros, contacts, block list, radar, duel, Nevit, auto-use and auto-play settings, subclasses, teleport bookmarks),
the `CreatureStat` and `CreatureStatus` hierarchies and the variables family (`AbstractVariables`, `PlayerVariables`,
`AccountVariables`, `ItemVariables`, `NpcVariables`, `GlobalVariablesManager`), which extended `StatSet` and now holds
one, since the public methods of a shared base cannot carry the check; the player groups (`AbstractPlayerGroup`,
`Party`, `CommandChannel`) with the party matching (`MatchingRooms`, `MatchingRoom`, `PartySeekers`), and the clan (`Clan` with its sub-units, `ClanMember`);
then the rest of `entity/`: zones with their settings and spawn territories, spawns and the
auto-spawn handler, the NPC holders (minions, walks, aggro, absorbers, damage done), the cubic tasks, instances with
their parameters and the instance worlds of the scripts, residences with their functions (clan halls, castles, forts,
siegeable halls), the clan hall and item auctions, cursed weapons, couples, the block checker teams, the player
appearance, the cast task and item attributes. Every world entity is then a single writer. Three kinds of type stay
outside by design: `Location` is a value type that static data builds in the parse pool, so it carries no check, and
the world-state subclass that extends it (`Spawn`) overrides all its getters and mutators with
the check while every holder hands its locations out as copies (`Location.copiesOf`); static data (templates,
geometry, holders with final fields) is built once and only read; and the global managers, data tables, mechanics,
task managers and scripts that keep their own collections are the next scope (§7.3). A class is
migrated when its methods carry the ownership check, runs show no violation, and its `synchronized` methods and
blocks, `Lock` fields, concurrent collections and atomics are gone (plain fastutil or JDK collections in their
place). Done: `World`, `WorldRegion`, `Creature`, `Npc`, `Attackable`, `Playable`, `Summon`, `WorldObject` with
`ListenersContainer`, `Vehicle`, `Tower`, the `instance` package, `EffectList` with `BuffInfo` and
`InvulSkillHolder`, `Item` with `DropProtection` and the item containers, and `Player` with `PlayerWorldEntry`, its
holders, the stat and status hierarchies and the variables family, the player groups with the party matching lists,
the clan, and the rest of `entity/` listed above. Their runs were the tests, client runs on the live
world and a JMH A/B of the hot paths (`WorldBenchmark` for visibility, `CreatureBenchmark` for zones, stat functions,
skills and reuse, `AttackableBenchmark` for the aggro list, `WorldObjectBenchmark` for positions and distances, `EffectListBenchmark` for adding,
stacking and stopping effects and their lookups, `ItemContainerBenchmark` for adding and removing items, lookups by
item and object id, the item snapshot and item counts, `VariablesBenchmark` for reading, writing and probing
variables, `ClanBenchmark` for member lookups by id and name, member walks, the online count and the war check, `ZoneBenchmark` for zone revalidation on a move); the
load-run check waits for the load harness to enter the world
([#68](https://github.com/l2nx/nx-l2/issues/68)), since a login storm that stops at `GAME_CONNECT` never touches it.
A caller that used to change a collection a getter handed out now calls a mutator or a lookup of the class (for
`Creature`: the attacker list, known relations, fake player drops, `getKnownSkill` instead of a scan; for
`EffectList`: `hasDispellableDebuff`, `isBlockedAbnormalType`, `collectStealable` and `collectDebuffs` instead of a
copied getter; for the item containers: `collectItems` with a filter for the item and warehouse list packets, the
paperdoll lookups for the expertise penalty, the pet weapon and the talisman mana, `getInventoryItemCount` for quest
item counts, `Item.hasElementals` and `elementalCount` instead of a copied attribute array; for `Player`: subclass,
friend, premium item, sell buff, manufacture and recipe lookups and counts, the auto-shot walks
`chargeAutoShots`/`disableAutoShots`, `forEachStatusListener` and the trait mutators of `CreatureStat`; for the
groups: `collectMembers` and `collectParties` into a scratch buffer, `containsPlayer`, `getMemberCount`,
`getMember(index)`, `getPartyCount`; for the clan: `collectMembers`, `collectWarList`, `collectAttackerList`,
`getSkill`; for zones: `collectCharactersInside`, `collectPlayersInside`, `hasPlayersInside`,
`getCharacterCount`, `isCharacterInZone`; for instances: `collectPlayers`, `collectNpcs`, `getPlayerCount`, `anyDoor`),
so the
snapshot rule below costs no copy on those paths. The `StampedLock` around `Creature.doAttack` was also a re-entry
guard (`tryWriteLock` fails on the thread that holds it), so an attack ordered from inside an attack is still
dropped, by a plain flag. A stat getter, a status change and a zone, group or listener walk are plain public methods
that assert first; an override asserts and calls its parent, and a stat reaches its creature's calculation through
the creature's public method ([#156](https://github.com/l2nx/nx-l2/issues/156)). JMH A/B of the split removal (3
interleaved rounds, medians, ns/op): without `-ea` `statCalc` 9.4 to 8.5 and the aggro, zone and skill paths unchanged
inside their error bars; with `-ea` the zone paths unchanged and `statCalc` 12.5 to 15.4, more assertions per
calculation, paid only where assertions run ([#261](https://github.com/l2nx/nx-l2/issues/261)). Every variables method checks too, about 2 ns per read
(tracked in [#146](https://github.com/l2nx/nx-l2/issues/146)), and the clan war check pays about 1 ns. The group
migration also closed holes the old code left open: only a party room's owner edits or dismisses it, a deleted room
resets only the members still in it, command channel leadership follows the party leader who takes over when the
leader leaves, and the server packets that listed rooms and waiting players no longer prune those lists while they
are written (the client-packet handlers do it first). Two walks stay on the live collection on purpose, on hot
paths where nothing the walk calls can change the collection: a region's zone list during revalidation on every move
(the enter and exit callbacks run zone logic, but only the zone loader adds or removes zones of a region), and the door checks of line of sight
(`WorldRegion.anyDoor`, `Instance.anyDoor`, whose predicate only reads door state). Zone revalidation on a move came
out about 1.8 times as fast (340 ns to 186 ns entering and leaving four zones, 136 ns to 75 ns staying inside them,
the move through the checked position setter included; the build before the step runs the same benchmark with the
zones put into the region's map by reflection, since `ZoneRegion.addZone` came with the step), since a region now
walks a dense list instead of a concurrent map; the checks on the aggro holders cost the aggro list 7–21%
(84 ns to 102 ns for a hate list read), tracked in [#164](https://github.com/l2nx/nx-l2/issues/164). With `WorldObject`
checked, its accessors carry the check too, so a region switch over 500 objects per region, about 6 000 checks, runs
about twice as long (23 µs to 54 µs; a build with the check emptied measures as before); the same issue tracks it.

**Iteration without concurrent collections.** Legacy code removes and moves objects while it iterates them, which the
weakly consistent iterators of `ConcurrentHashMap` tolerated and a plain collection does not (a JDK iterator throws
`ConcurrentModificationException`, a fastutil one silently skips or repeats elements). So a migrated class hands out
only read-only snapshots of its collections, and walks a live collection itself only when the loop body is a pure
filter that calls nothing able to move an object; any walk that calls out (packets, AI, a consumer or a caller's
predicate) runs over a copy. These copies go into reusable per-depth scratch buffers (`ScratchBuffers`: one list per
nesting level, since a callback may query the world again, and an `int` list for primitive id sets, which a boxed
copy would allocate on every walk), so they allocate nothing in a steady state; no standard
library offers single-threaded scratch buffers, and Netty's `Recycler` pools objects per thread. Region sets are
fastutil `ObjectArraySet`, a dense array whose copy is one `arraycopy`; adding and removing scan it, which happens
only when an object enters or leaves a region. The visibility paths measured 7–48% faster than with
`ConcurrentHashMap`. Rejected: deferring membership changes to a sync point of the pass
([#122](https://github.com/l2nx/nx-l2/issues/122)), which leaves two states of the world inside one pass, so the client
view ([replication.md §1](replication.md#1-client-view)) would disagree with the regions.

**Iteration order is deterministic.** A replacement collection keeps an order that does not depend on the JVM run,
since ties in hate, the drop owner and seeded random picks over a list follow it, and replay (§9) needs the same
choice from the same inputs. Keys of game objects compare by `equals` (the object id, as the concurrent maps did),
never by identity: identity hash order changes on every run. Where order decides an outcome, the map is a linked one
(`Attackable`'s aggro list is an `Object2ObjectLinkedOpenHashMap` in insertion order). Effect lists keep insertion order, which the client shows and stacking relies on (a buff that
replaces a stacked one goes to the end). A pass that stops effects walks a copy, and an effect's exit may add a new
buff behind it, which the concurrent queues' iterators reached at their tail: such a pass repeats while exits add buffs. An item container keeps its items by object id in the order they were added, the order of the
client's item list; a refund that overflows destroys its oldest item. `Item` saved under a lock of its own, which the
loop-only saves of §7.1 made redundant. Within one listener container the
listeners of a type are notified highest priority first and, at equal priority, in registration order; a creature's
event then goes to its own, its template's and its kind's global container in that order. The `PriorityBlockingQueue`
these lists replaced iterated in heap order, so priority held only for its head.

A migrated class carries the annotation `@SingleWriter`, the one list both build checks read, so a lock cannot
return: an ArchUnit rule over annotated classes (fields of any `java.util.concurrent` type, futures and
synchronizers included, enums such as `TimeUnit` aside; `volatile` fields; creating or obtaining a concurrent
object; `Collections.synchronized*` wrappers; lock calls; public non-final fields, whose writes cannot carry a
check; and the ownership check of §7 as the first instruction of every public method; a `ScheduledFuture` field
holding a timer handle of §4 and a bare `Executor`, where a callback is handed back to the loop, are allowed; and
`synchronized` methods and blocks). ArchUnit sees a `synchronized` modifier but does not import a block, so the rule
reads both from the bytecode with the JDK ClassFile API (`ACC_SYNCHRONIZED`, `monitorenter`), as the ownership check
reads first instructions; until #161 D9 PMD 7 read them from the source, and `synchronized` has kept one tool. The
annotation is not `@Inherited` and every check reads it on the class
itself, so one more ArchUnit rule requires it on every class that extends or implements an annotated type; otherwise
the overrides of an unannotated subclass (a script `extends Monster`) would write the state of their parent
unchecked. The subclasses that stay unannotated by design are an explicit list in the rules, pinned by size, that
only shrinks: the templates (`CreatureTemplate`, `ItemTemplate` and their subclasses), and static data whose
inherited listener API keeps the check of `ListenersContainer`. Every rule selects by the annotation and passes an empty selection,
so a test pins the number of annotated types: a removed annotation, which would take a class out of both checks
silently, fails the build, and a change that annotates or deletes a class updates the pin with it.

### 7.3 Single writer outside `entity/` (E6)

[#161](https://github.com/l2nx/nx-l2/issues/161) carries §7.2 past the world entities: the High Five game code
(`chronicles/high-five/server` and `chronicles/high-five/scripts`) keeps no concurrent collection, atomic, lock,
synchronizer, `volatile` field or `synchronized` method or block, outside an explicit allowlist of code that runs off
the world loop by design. On `origin/main` at the start (`6a6cc48c5`) 254 files outside `entity/` held one: managers
51, data tables 50, scripts 55, task managers 16, mechanics 26, handlers 12, AI 5 and the rest in network, login and
partition code. Status: done, D1 to D9 delivered; the punishment manager and its holder, the last frozen violations,
are left for [#241](https://github.com/l2nx/nx-l2/issues/241).

**The allowlist** is the code §7 gives other threads: the loop itself and its bridges (`partition`: the world and
game port lifecycles, `BackgroundTasks`; `ClockBridge`, which answers any thread), the published meter values
(`WorldGauges`, the unsaved age of `WriteBehindSystem`), the Netty and GS-link side of a connection
(`GameConnection`, `GameClient`, `LoginServerLink`, the login side under `login`) with the packets it encodes or
decodes on IO threads (`ServerPacket` broadcast serialization, `MailNumbers`), and the static data parse pool of
`IXmlReader`: sixteen types at D1, eighteen since D9 with the game port (`GameServer`, which the Spring lifecycle
starts and stops) and the shutdown (`Shutdown`, whose final steps run on the stopping thread), both missed at D1.
It is a list of types in the rules, pinned by size, that changes only by a decision recorded here; a type earns its place by a thread other
than the loop touching it, not by its package, so a game-state holder under `network` (a trade list, a partner
request) is migrated like any other.

**Live state** (managers, task managers, mechanics with state, the tables that change while the world runs such as
`CharInfoTable`, `CharSummonTable`, `SummonEffectTable`, `BotReportTable`, and the state of
scripts) follows §7.2 as is: `@SingleWriter`, the ownership check first in every public method, plain collections,
read-only snapshots out and scratch-buffer walks in, a deterministic order. `Olympiad` leaves the unannotated list.
The managers stay singletons reached through `getInstance()`: beans and slice services are E10
([#41](https://github.com/l2nx/nx-l2/issues/41)).

**Static data tables** (templates, skill trees, spawn data, everything a loader builds from XML or SQL and the game
only reads) carry no check and no annotation: the loader fills local collections and, when the load ends, publishes
immutable ones (`Map.copyOf`, `List.copyOf`, the unmodifiable views of fastutil maps for primitive keys) through plain
fields. The parse pool of `IXmlReader` only reads the XML into documents (`Future.get` hands each one over with the
happens-before edge it needs); `parseDocument` runs on the loop in file order, so no concurrent collection and no
`volatile` is involved. The few tables that reload live build a complete new copy and swap the fields on the loop in one step, so no reader
ever sees half of one. A table that game code changes after load (an admin command, a script) is live
state, whatever its package.

**One gate, frozen from the first delivery.** A package-wide ArchUnit rule over `app.l2nx.highfive`, allowlist aside,
forbids concurrent field types and `volatile` fields, creating concurrent objects, lock calls and
`Collections.synchronized*` wrappers, as §7.2 does for annotated types, and `synchronized` methods and blocks, read
from the bytecode with the JDK ClassFile API (`ACC_SYNCHRONIZED`, `monitorenter`), as the ownership rule already reads
first instructions. Its existing violations are frozen with `FreezingArchRule` in `src/test/archunit-store`, whose
store may only shrink (`allowStoreUpdate`, no store creation); every delivery takes its classes out of it. #161 is
done when the store holds no violation of this rule but those of the punishment manager and its holder, which
[#241](https://github.com/l2nx/nx-l2/issues/241) unfreezes. PMD then has nothing left that ArchUnit does not see, and
the `nx-l2.single-writer-conventions` plugin and its ruleset go, so `synchronized` keeps one tool.

**What reloads live.** Only a table that every use looks up by id and that holds no live state: html pages, localised
texts, multisell and buy lists (their stock stays, it is live state of its own), access levels, and the configuration
until its own design. Announcements have their own commands. Everything with live objects changes with a restart: npcs,
items, skills, spawns, doors, static objects, zones, instances, walkers, cursed weapons, enchant groups and the tables
beside them. Rejected: correct reloads for all of them, designed as five rules for every loader
([#87](https://github.com/l2nx/nx-l2/issues/87) and ten more bugs were one family): each kind is a second start order
that no test runs, for ever, and applying a spawn or a script set runs on the world loop in front of every player. What
is lost: a datapack author restarts the server to see a changed spawn.

**Zone identity (D1).** Residences, castles, forts, clan halls, olympiad tasks and scripts keep a zone id (or a
residence id, resolved through an index `load` builds) and look the zone up on use, so a holder depends on the id alone.
Outward the manager returns copies (`getAllZones`), never its registry. Rejected: explicit datapack ids for every zone a
holder keeps (2800 zones carry none, and the 40 copies of one arena differ only by order).

**Task manager walks (D2).** A task manager's periodic walk calls out into game code (decay, respawn, stance end,
animation, follow), and that code adds to or removes from the same collection. The walk goes over a scratch snapshot,
re-reads each entry before acting, and takes the entry out before the call, so an entry the callback puts back
stays with its new time and one it removes is not acted on later in the walk. The Mobius walks removed after the call
and lost an entry put back by it (an attack stance renewed while it ended, a re-decay); that is not kept. An npc its
own random animation removed gets no next animation. The clock arithmetic of game time (ticks, minutes of the in-game
day) lives in `GameTime`, a stateless class next to `ClockBridge` whose threading it inherits: the minutes of the day
read the wall clock and answer any thread (the client time packet encodes on an IO thread), ticks read game time on
the loop. `GameTimeTaskManager` keeps only day and night, a single writer like the other task managers. JMH A/B
(`AttackStanceBenchmark`, 1000 creatures in combat): the per-hit refresh and check fell from 27.8 to 10.8 ns (no
boxing in a fastutil long map), the once-a-second walk that finds nothing expired rose from 4.9 to 7.3 µs (the
snapshot copy), both inside wide error bars on a shared machine.

**Managers (D3).** The instance, raid boss, raid point, grand boss, day and night spawn, walking, duel and ground item
managers are single writers. Their saves to the database already ran on the loop (a loop timer, a game event, the
shutdown hook), so no save hands manager state to `BackgroundTasks`. The instance names and templates and the walking
routes are static data inside a live manager: a load fills loading maps from `parseDocument` and publishes read-only
copies at its end, and a walk resolves its route by name on every step. A walker's scheduled walk tasks leave the
manager when the walk ends, or is cancelled (the npc dies or decays), a pending one cancelled, and a one-shot task
leaves when it runs ([#237](https://github.com/l2nx/nx-l2/issues/237)). Outward the managers return read-only copies
(the instances, a player's instance times, the boss zones, a player's raid points, which a packet encodes on an IO
thread) and lookups (`RaidBossSpawnManager.getBoss`). A walk that spawns or deletes npcs (the day and night change) goes
over a scratch snapshot. The hot path is the instance lookup of every zone check (`Creature.isInsideZone`): JMH A/B
(`CreatureBenchmark.zoneEnterLeave`) 6.3 to 9.3 ns, inside overlapping error bars, the ownership check of the lookup and
of `getInstance` that §7.2 prices.

**Managers (D4).** The residence and siege managers (castle, fort, clan hall siege, siege, fort siege, territory war,
mercenary ticket, manor, clan hall auction), the mini-game managers (block checker, monster race, coliseum, lottery,
fishing championship), the transport managers (boat, airship) and the captcha, rebirth, anti-feed, couple, cursed
weapon and dimensional rift managers are single writers; all of them load in the startup pass of the loop. Their
static data (castles, forts, siege towers, commanders, flags, arenas, cursed weapons) is published read-only at the
end of a load, except the forts, which are published one by one, since a fort's npcs look up the forts built before it.
The territory war settings, mutable static fields before, and the fort siege settings, instance fields behind
unchecked Lombok getters before, are read through checked getters. The mercenary limit per castle, which the siege
manager wrote into a static array of the ticket manager, is a field of the ticket manager: the siege load sets it
through a checked setter before the tickets load. Unused reloads that would have doubled live state are deleted (clan
hall auctions, [#160](https://github.com/l2nx/nx-l2/issues/160), the dimensional rift, couples, mercenary tickets). A
disconnection stops the player's tasks and updates the anti-feed counters only on the loop: a session closed before
it authed, or after the loop has stopped, carries no world task. The monster race history, which grows by one race per
race, is read by race id and as its last races instead of copied whole. No touched path runs per tick (the captcha
counter only with captcha on, anti-feed on login, PvP and olympiad, the peace-zone check once per attack intent), so
D4 has no JMH A/B. The rest of the managers (ids, items, item auctions, scripts, character persistence, premium, daily
reset, event drops, recipes, prime shop, transmogrification and the small character managers) are single writers too:
every caller is on the loop, since the database work of loading and saving characters goes through the identity
registry, not the managers, and hands its outcome back to the loop. A finished premium timer leaves the manager. The account variables manager holds no state and is only a database facade,
used before a session is authed; it stays outside the single writers. The punishment manager is read by the IP ban check
on connection accept, off the loop by design, and waits for a banned-address set the loop publishes
([#241](https://github.com/l2nx/nx-l2/issues/241)). The managers the frozen gate could not see, since they hold no
concurrency primitive, are single writers too: petitions (ending one goes through the manager), Seed of Destruction, the
precautionary restart, the castle and fort siege guards (an immutable list replaced whole on every change) and Kratei's
Cube, whose arenas are static data published read-only in datapack order; the fake player chat and sell-buff managers
are static data tables, and the Seed of Infinity, town, PC café and server restart managers hold no live state. The
checks this part adds sit on per-action paths, not per tick (an item and its id per created item, the event drops per
kill, a quest lookup per quest event, the script walk per login), one owner compare each next to an allocation and a
registry insert, so this part has no JMH A/B either.

**Mechanics (D5).** The olympiad (olympiad, its manager, game manager, game tasks, games and participants, heroes, the
announcer), the sieges (castle and fort sieges, siege clans, combat flags, territory wards, tower spawns, the fort
updater, manor seed production and crop procure), Seven Signs and its festival, the dimensional rift and its rooms,
fishing, petitions, Kratei's Cube and the coliseum arenas, teams and points are single writers, the types the frozen
gate could not see included. Records, immutable values (fish, rods, spawn holders) and timer tasks that only call their
outer class stay unannotated. Their saves already ran on the loop; only the manor save hands rows to the write-behind,
so it takes value records built on the loop instead of the live seed and crop objects. Collections leave as read-only
copies; callers that changed them through a getter count, add or remove through the type, and olympiad pairing takes its
opponents from the manager instead of editing its waiting lists. Walks that call outside code go over a scratch
snapshot. The captcha image generator holds no state and runs on `BackgroundTasks` as a pure function. The festival
cycle is restored with the Seven Signs data instead of read in the constructor, where it was 0 until the next period
change. The olympiad registration window counts the waiting players of the class games, where it counted their classes.
Hot paths pay owner compares, no allocation: every regeneration reads the festival state and, in a siege zone, the
clan's first flag instead of a copy of its flags; an olympiad hit and a coliseum kill pay a few compares; a Kratei's
Cube kill builds one ranking map for its packet instead of two copies and a stream. A compare against the current thread
costs nanoseconds next to the regeneration period of seconds, so this part has no JMH A/B. The skill and stat part
follows. The stat calculator of that time was an immutable value, replaced on 2026-12-22 by the single writer `Stats`
([stats.md](stats.md)); a stat read paid no check and no lock (JMH `CreatureBenchmark`, ns/op before and after: `statCalc` 11.7 and 11.6, `statFuncAddRemove` 395.8 and
269.4). The buff timers ([effects.md §3](effects.md#3-timer-entries)), the channelized state of a creature and the
channelizer are single writers (`EffectListBenchmark.addRemove` 5107 and 4696 ns). A skill collects its effect types as
its effects attach during the load instead of in a lazy cache. The skill use event is a record built per cast for its
listeners instead of one mutable holder reused per creature, with a copy of the target list; it is built only when a
listener waits for it, which two scripts do, and replaces five setter calls under a lock, so it has no JMH A/B. A
limited product of a buy list is a single writer, and the buy list packets copy what they write when they are built,
since they are written on the network thread; a buy list packet now announces the number of products it writes, where a
sold out product made it announce one more. A creature is channelized when a channelizer holds it, where the check was
inverted, so a death, a removal, a class change, a logout or a party leave of the target now ends the channeling on it;
a channel tick releases the targets that left its area, so a later death of such a target no longer aborts the caster.
The quest part follows. A quest is not a single writer itself: its live state, the quest timers and the listeners it
registered, sits in single-writer holders it owns, so the hundreds of scripts that extend it carry no mark and no check.
The npc timer executor, the quest timer and the event listeners are single writers; a listener checks its owner when it
runs, about 0.6 ns per listener of a dispatch (JMH `EventDispatchBenchmark`, 1 listener 29 ns both before and after, 4
listeners 34 and 37 ns). The clan hall siege engine and its six conquerable hall scripts are single writers, and the
admin command and the quests that changed its attackers through a getter add, remove and count through the engine. Quest
sounds are an immutable table. Scripts load staged, once, at the start ([#86](https://github.com/l2nx/nx-l2/issues/86)):
the constructors run while the script manager is staging, and a staged construction only records what it registers
(listeners, quest timers, handlers, the quest itself). When the whole list is built, all scripts are registered and then
each script's activation hook runs, where spawns, own schedules, grand boss state, event schedules, global variable
writes and vehicles moved from the constructors, so a spawn on activation meets the listeners of the whole set. A staged
script that spawns, schedules on the loop, adds a listener directly, writes a global variable or registers a handler
fails the load even when it swallows the error, since the loop refuses its timers and tasks and every handler registry
and the global variables check the staging state. A failure of either step stops the start with one error that names
every script that failed. A script is never taken down: it lives as long as the server.

**Live tables (D6).** The tables that change while the world runs are single writers: characters' names and access,
summons and their stored effects, clans, clan halls, crests, announcements, bot reports, buffer schemes, spawns and
spawn groups. Their getters hand out copies (scheme names keep their case-insensitive order), and a walk that calls
outside code goes over a scratch snapshot. The stored summon effects of a character are dropped when it leaves memory
([#227](https://github.com/l2nx/nx-l2/issues/227)); the saved rows bring them back on the next load. A table that holds
only repositories and calls (pet names, access levels, offline play and offline trade) has no state of its own and stays
unannotated, as the stateless managers of D4 do.

**Static data tables (D7).** Every loader under `data` publishes at the end of its load, the reload of the few that have
one included, so a reader never sees half a table. A file that fails to parse is logged and skipped, as before, so its
table is published without it; settings read from one file (secondary auth, hit condition bonuses) are set only once
their file was read. Where the iteration order is visible (skill lists to the client, first match of a pattern, a
weighted random pick, packet order) the loading map is published through a read-only view, since `Map.copyOf` changes
its order from one JVM to the next and §7.2 asks for a deterministic one; elsewhere an immutable copy. A table one
loader builds while another parses is published with that loader: the fake player names at the end of the npc load, the
enchant routes with the skill load that collects them, the npc personal AI parameters with the spawn load, which reads
them from its loading map since spawns spawn while they parse. An unknown class id in the skill learn data and an
unknown npc in the soul crystal data are skipped with a warning instead of failing the load
([#270](https://github.com/l2nx/nx-l2/issues/270)). The live parts leave their static tables: the GMs in the world are
`GmListTable`, split from `AdminData` (the GM list packets are built by their callers, since only the p267 adapter
references server packets), the spawned fences keep `FenceData` a single writer, and `HtmCache` is a single writer too,
since its lazy mode fills it on reads and an admin reloads single pages. Access levels are read off the loop by the mail
repository (`isGm` of a receiver row): an immutable map behind a plain field gives that reader the previous levels at
worst. Geodata stays unchecked static data although an admin edits cells and reloads a region on the loop: a geodata
read sits on every movement and sight check, and a region reload builds a new region and replaces it only once it
parsed. Lookups go from concurrent or plain hash maps to immutable maps and from a volatile array read to a plain one,
with no check and no allocation added, so D7 has no JMH A/B. Rejected: `Map.copyOf` for every table (iteration order);
one `AdminData` with an unchecked live GM list inside a static table.

**Handlers, AI, utilities and scripts (D8).** The handler registries are filled by the scripts on the loop: they are
single writers, and no registry is read off the loop (packets serialize on the thread that sends them). The trade list
and the partner request, game state under `network`, are single writers of their player. AI, scripts, quests, the
community board and the per-client flood protector carry no mark and no check: an AI is reached through its creature, a
script through the quest holders and the dispatch that check, a flood protector through its client's packets, the board
through its registry. Their concurrent collections became linked ones where objects are keys or the order is walked
(§7.2 asks for a deterministic order; an identity hash is not), and hash ones for boxed ids nobody walks. A
copy-on-write list tolerated changes during its own walk, so a walk whose body removes from the list it walks (a
despawn, a logout) goes over a snapshot; the others were read one by one and walk the list
itself. Locks and the re-entry guards they served are gone, since one
thread never contended for them: the flag pickup of Capture the Flag, the siege guard aggro check, the character select,
which keeps its "player already set" check. A loop task handle is a `ScheduledFuture`, the adena formatter is a
stateless format, and the static bean bridges are plain fields published by the loop's inbox hand-off. Two event
outcomes now follow the spec instead of the hash order: Capture the Flag and Team vs Team split their shuffled players
into teams randomly, and a Deathmatch tie goes to the first registered player. No touched path runs per tick (a registry
lookup per command, packet or effect, a trade list change per trade action), one owner compare each, so D8 has no JMH
A/B.

**Gate pinned (D9).** The package-wide rule is the only single-writer tool: PMD and its convention plugin are gone,
since the rule reads `synchronized` methods and blocks from the bytecode, and a rule over `@SingleWriter` types reads
them too, so an allowlisted type that is annotated takes no monitor either. A bare `Executor` is no concurrent state:
it is where a callback is handed back to the loop (the mail participants give the mail engine `WorldPartition::offer`),
while an `ExecutorService` owns threads and stays forbidden. The frozen store holds only the punishment manager and its
holder, which [#241](https://github.com/l2nx/nx-l2/issues/241) takes out and then unfreezes the rule.

**Deliveries,** each one commit with its tests, the JMH A/B of the hot paths it touches and the frozen store shrunk;
a real-client run follows when the relay is free:

| #   | Scope                                                                                                            | Closes on the way                                                                                  |
| --- | ---------------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------- |
| D1  | the gate; `ZoneManager`                                                                                          | [#158](https://github.com/l2nx/nx-l2/issues/158), [#184](https://github.com/l2nx/nx-l2/issues/184) |
| D2  | task managers                                                                                                    | -                                                                                                  |
| D3  | managers: instances, spawns, raid and grand bosses, walking, duels, items on the ground                          | [#159](https://github.com/l2nx/nx-l2/issues/159)                                                   |
| D4  | managers: territory war, block checker, anti-feed, captcha, rebirth, clan hall auctions and the rest             | [#160](https://github.com/l2nx/nx-l2/issues/160)                                                   |
| D5  | mechanics: `Quest`, `Hero`, `Olympiad`, sieges, Seven Signs, skills and `Calculator`, `BuffFinishTask`, products | [#86](https://github.com/l2nx/nx-l2/issues/86)                                                     |
| D6  | live tables                                                                                                      | [#227](https://github.com/l2nx/nx-l2/issues/227)                                                   |
| D7  | static data tables, immutable after load                                                                         | [#270](https://github.com/l2nx/nx-l2/issues/270)                                                   |
| D8  | handlers, AI, community board, utilities, scripts                                                                | -                                                                                                  |
| D9  | allowlist pinned, store left to #241, PMD removed, this section and the roadmap rewritten as done                | -                                                                                                  |

Rejected: a check per class added only at the end (a lock could come back in a class not migrated yet, and progress
would be a count nobody keeps); the single-writer check on static tables (a read-only table needs no writer test,
and every lookup would pay one); making the managers slice services now (a slice boundary is a design of its own per
slice, E10).

## 8. Budget and metrics

- **Micrometer meters per partition:** pass duration (timer with p95, p99), time per phase and per periodic system,
  inbox depth, session queue depth, overdue timers, packets per pass.
- **A pass over budget** (`pass-budget`, configurable, default 50 ms) is counted and logged with the phase breakdown,
  the CPU time of the pass (`ThreadMXBean`; much less than its length means that the thread stood still, not that a task was heavy) and its slowest single task (message, input, timer or deferred work; by class, since its content may be player text), so a heavy task has a name without a profiler. No
  meter per task class: thousands of legacy lambdas would each be a series.
- **What thousands do or suffer at the same moment goes through `MassWork`:** a character that is built after it was read from the database (after a restart everybody comes back at once; 0.6 ms each on a warm JVM, up to 4.4 ms just after the start, measured in CI), an arrival after a teleport, the way to a village, a logout or a lost
  connection, the end of the 15 seconds a fighter stays after it, being thrown out by a ban or a game master (the connection ends at once, the character leaves in its turn), being sent out of a castle, a zone or an instance, the guards of a siege, a changed PvP flag, the creatures of day and night, a skill that hits more than 20, the items of an event that ends. A piece runs at once while all such work has taken
  less than 5 ms of the running 10 ms (25 ms while timers are late), so a single player notices nothing; otherwise it waits in the queue of its kind, served by a loop timer. The kinds
  (`PLAYER`, `LOGIN`, `CROWD`, `FLAG`, `HIT`, `LOOT`, `WAY`, `HOUR`) take turns, so a castle that is emptied does not hold up a traveller. Within a kind the order is kept, so whoever has to follow a crowd is a
  piece behind it: a siege opens when the last enemy is out and its guards stand, an instance ends when its last player has left. Each piece asks again
  when its turn comes, since the player may have left the place or the game. A piece may belong to a player and is then done before the player leaves. A
  stopping server does all of it at once, before the last saves. Portions of 5 ms and not more: the timers of a pass share 25 ms, and replication comes on top. Rejected: a queue inside
  every teleport, since callers rely on where the player stands afterwards; a budget of time for all messages of the inbox, since the next cast of a
  player or the end of a session would wait behind a crowd of logins, and input would overtake what waits, so an old queued skill would replace a newer click. The other messages are cheap: 2,500 answers of saves at once cost 16 to 20 ms
  (calculated from 1,002 measured), and only a loop that has stood still for seconds finds so many. `l2nx.mass.work.waiting{kind}` is a gauge of the pieces that wait; one that has waited for over a second since the world caught up after its start is a
  warning in the log: the crowd brings more than its share can do.
- **No single step reads hundreds of thousands of references.** After a garbage collection ZGC mends each reference at its first read, some 50 ns each (calculated), so a search or a
  shift through an array of players in each of 5,000 objects made the exit of one player from a crowd of 2,500 up to 64 ms long, warm code or not
  ([#660](https://github.com/l2nx/nx-l2/issues/660)). Numbers beside the references cost nothing of that kind.
- **A path search of a monster is such a piece** (`WAY`, [#364](https://github.com/l2nx/nx-l2/issues/364)). One search takes 2 ms at most, but one without a way takes 1.2 ms (p50, 18,000 searches
  between real spawn places), so a pack of 40 behind a fence took a whole pass. Without time left the monster stands, or goes on as it went, and its last order
  (`AwaitedWay`) is given again when its turn comes; the 40th of a pack waits 70 ms. An order in between takes the place of the one before and keeps its turn; a stop, a death or another
  intention ends the waiting. Waiting is neither arrival nor being stuck. Players and their summons do not wait: each has a limit of searches of its own.
- **A big map has its size from the start.** A map that is full copies all its entries in the thread that adds one, so in the pass of the world loop. Measured
  on a CI machine with 4 cores; the numbers of entries for 10,000 players are estimates, not measurements:

  | Map | Entries | Growing costs | |
  |---|---|---|---|
  | `IdentityRegistry` (concurrent) | every item stored or loaded since the start, millions | 77-134 ms at 0.8 million, 158-211 at 1.6, 308-613 at 3.1 | sized: the stored items and a million. Its two tables take 130 MB with 3 million stored items and 540 MB with 20 million, also for items whose owners are away: the price of a world that never stands still |
  | `LiveItems` | items in memory, 2-3 million | 22-40 ms at 1.6 million | sized for 3 million |
  | `CharInfoTable` | all characters of the server | 6-10 ms at 200,000, 15-44 at 400,000, 34-59 at 800,000 | sized: twice the stored characters |
  | `World`, all objects | 100,000 | 1-2 ms | grows |
  | Players, pets, `WriteBehind`, `LoadedCharacters`, `LoadedGameAccounts` | 10,000-20,000 | under 1 ms | grow |
  | Deaths of `AntiFeedManager`, counters of `CaptchaManager` | players since the start | 10-28 ms at 200,000 | grow |
  | Quarantine of `WireHandleAllocator` | up to a million | 1-3 ms | grows |

- **Replication takes what is left of a pass** (`Loop.passNanosLeft`), up to its own budgets, and at least one portion of each queue: after a pass full of input it
  sends little and goes on in the next one.
- **A running pass:** `l2nx.engine.pass.running{loop}`, a gauge of the seconds since the running pass started, 0
  between passes, since the pass timer records a blocked pass only once it ends.
- **Ownership violations** (§7): `l2nx.engine.ownership.violations`, a counter per partition; any value above zero
  is a defect.
- **Offers to a stopping loop:** an offer counts itself in flight, checks that the inbox has not terminated and
  enqueues; termination waits for the offers in flight. `true` therefore means the message will be processed, by a
  pass or by the stop drain; `false` means the inbox had terminated and the message was not taken. Messages left
  after the last drain (the drain gave up after its pass limit) are logged at WARN with their count; there is no
  meter, since the loop's meters are removed right after.
- **Baseline of the legacy execution (E1),** before partitions exist. The three task meters go with `ThreadPool` at
  the E6 cutover: from then on the same work is timed by the partition meters above (pass, phase, timers, failures),
  and the runbook compares the two. `l2nx.legacy.packet` stays while legacy packets exist:
  - `l2nx.legacy.task`: run time of every `ThreadPool` task, tagged with `pool` and the tag keys of Spring's
    `tasks.scheduled.execution`: `code.namespace` (the class that declares the task; a lambda, an anonymous or a
    local class counts as its declaring class, a JDK dynamic proxy is `proxy`, so labels stay stable across runs and builds), `outcome`
    (`SUCCESS`, `ERROR`), `exception` (simple class name, the binary name for an anonymous class, `none`); count, sum and max, no histogram;
  - `l2nx.legacy.task.all`: one histogram (p95, p99 via `histogram_quantile`) across all tasks, so the series stay
    bounded; a separate name, since a sentinel tag on `l2nx.legacy.task` would double every sum;
  - `l2nx.legacy.task.lag`: start delay of scheduled tasks against their planned time (fixed-rate: the previous
    plan plus the period), histogram per pool, read from the executor's own trigger time in
    `ScheduledThreadPoolExecutor.beforeExecute`. Neither Micrometer nor Spring has such a meter; `executor.idle`
    includes the planned delay and needs the `ExecutorServiceMetrics.monitor` wrapper that spec 002 rules out;
  - `l2nx.legacy.packet`: run time of every client packet, tagged with `type`, the packet's fully qualified class
    name as in [spec 008 §11](../008-network.md#11-metrics), and `outcome` and `exception` as `l2nx.legacy.task`;
    timed by the packet executor of `libs/network`, which knows only the class. From stage 4 measured by the
    session drain under the same name, next to `l2nx.session.command` for commands (tagged with the command type).
  - Histograms are enabled on the meters with a 1 µs minimum expected value (legacy tasks and lags take
    microseconds; the default 1 ms floor would put them all into the first bucket) and the default 30 s maximum;
    overridable by `management.metrics.distribution.*`. Queries and the recorded baselines:
    [runbook](../../runbooks/legacy-execution-baseline.md).
- **Bot load tests** with a siege scenario on the full local stack are the acceptance criterion for every migration
  step ([spec.md §6](spec.md#6-migration)). They run from a separate process (E0,
  [spec 009](../009-load-harness.md)); the E6 cutover lands on `main` only after its gate scenario passes
  ([spec 009 §8](../009-load-harness.md#8-gate)), with **every** world pass within `pass-budget`, not only the p99: players see the one pass that is longer. A pass over budget is a bug; it is analysed with JDK Flight Recorder and fixed in the hot
  code; returning work to shared pools is not a fix.

## 9. Replay

Deferred design; nothing is recorded yet. A partition would record its inputs: inbox messages and the items taken
from session queues with their pass number and order, the arrival stamp of each item, the number of timers each pass fired, the RNG seed and the clock readings per pass.
The stamps order input against timers (§2) and the count follows from a real-time budget (§4), so neither can be derived
again. An item is
recorded when it is taken, before it runs, so one that fails stays in the record in its place. A recorder failure is
reported and the work still runs; the replay of that pass is incomplete. Replaying the record against the same build
reproduces the partition's behaviour, which turns an incident into a test. The record is written with bounded
retention. The passes of the shutdown drain run no deadlines and no periodic systems, so the record marks them as
drain passes.

TODO: recording and replay are designed and built together as one change
([#44](https://github.com/l2nx/nx-l2/issues/44)): replaying a production incident needs inputs that can be written out
(raw packet bytes or command records instead of objects and lambdas) and the partition state at the start of the
record (a checkpoint). A recorder interface the loop called with nothing behind it was removed rather than kept as a
seam. What replay depends on is in place from E6: the partition's seeded RNG, one recorded time per pass (§6) and the
deterministic order of a pass.

## 10. Movement engine (`nx-physics`)

The movement engine already follows this model: time is passed in, network threads only submit the last intent,
state changes only in its step. To run inside the partition loop it needs:

- thresholds counted in ticks (stall detection, rescue after N rejects, N stalled steps) expressed in time;
- the step length as a parameter (the player movement cadence, §5) instead of a fixed 100 ms;
- its step called from the player movement system; its listeners (`onMoved`, `onEcho`, `onCorrect`, `onStop`)
  feed the replication phase.
