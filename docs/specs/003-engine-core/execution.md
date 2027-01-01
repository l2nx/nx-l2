# 003 — Engine core: execution

How a partition runs: its loop, the order of work inside one pass, how client packets reach it in order, how time and
randomness enter, and which threads exist. Part of [spec 003](spec.md). It holds decisions, their reasons and what must
stay true; how it is done is in the code of `engine/core`.

## 1. Partition loop

- **An event loop, not a fixed-rate tick.** It sleeps until the earliest of a message, a timer deadline or a due
  periodic system. A packet runs in the pass after it is decoded; a tick of 50 or 100 ms would add up to that much to
  every action.
- **Queued input waits for `pass-min`** (5 ms) after the previous pass, so a burst becomes one pass and a flood never
  hundreds of them. Work the loop hands to its own next pass does not wait for it.
- **A due timer or system does not wait for `pass-min`,** but passes start at least 1 ms apart. Deadlines are whole
  milliseconds, so nothing fires later for it, and a timer re-armed at the pass time cannot run passes back to back.
- **No catch-up.** After an overrun the next pass starts at once, and missed periodic runs are skipped: replaying them
  is how loops spiral under load.

## 2. Pass phases

1. **Inbox:** session input (§3), messages of other partitions and global services, database results.
2. **Deadlines:** due timers in `(deadline, sequence)` order (§4).
3. **Periodic systems** that are due (§5).
4. **Side effects:** the deferred queue of phases 1 to 3 ([entities.md §4](entities.md#4-events-and-side-effects)), then
   the stats of creatures marked dirty ([effects.md §6](effects.md#6-stats-once-per-pass)).
5. **Replication:** coalesced state ([replication.md](replication.md)).
6. **Flush:** each event loop with outbound is woken once ([replication.md §6](replication.md#6-network-hand-off)).

**Input is ordered against game timers by arrival** ([#45](https://github.com/l2nx/nx-l2/issues/45)). An item is stamped
on the IO thread, and before it runs the game timers due by then fire: an attack that arrived at 1002 ms sees a stun
that ended at 1000 ms as ended, one of 998 ms still sees it, whenever the pass starts.

- The stamp is monotonic time, since game time is the loop's to read (§6). The loop converts it, never past the pass
  time.
- Wall-clock timers, inbox messages and periodic systems keep the pass time: none of them races a client within
  milliseconds.
- Timers fired ahead of input spend the same `deadline-budget` (§4). Once it is spent, input stops waiting for them:
  under overload responsiveness wins over sub-pass order. Input left over for want of time runs behind the timers of its
  pass.

**Work a pass makes for itself runs in the same pass** (a triggered skill, a death by a damage tick), at most
`trigger-depth` generations (8), so a chain of triggers cannot loop forever. What is left is counted, logged and runs
first in the next pass. Stats are calculated after that work, so they see what it changed.

## 3. Inbox and session queues

- **One FIFO per session, packets of one client strictly in arrival order.** Mobius ran them on a shared executor, where
  two packets of one client could overlap or swap (trade confirm against an item move): that class of races and
  duplicated items is gone. A channel has one IO thread, so the queue has one producer (JCTools; the variants on field
  updaters, since those on `sun.misc.Unsafe` warn from JDK 24 on). At `inbound-queue-limit` items the server stops
  reading ([spec 008 §5](../008-network.md#5-inbound-pipeline)).
- **A ready session is signalled once,** and both sides need a full fence between queue and flag: an offer is only a
  release store, so without the fences an item offered while the flag is cleared could stay unnoticed.
- **Order across clients is arrival order:** of two players who pick up one item the first to ask gets it. Equal stamps
  keep the order in which the sessions became ready.
- **From authentication on the session is an input source of the world partition** (§7.1), character selection included.
  Before it the session drains itself outside the partition, in order. What a packet needs from the game is checked when
  it runs, not when it is read, so a packet right behind the one that selects a character sees that character
  ([spec 008 §8](../008-network.md#session-states)).
- **A session that closes while the loop stops is a message, not input:** a stopping loop takes no input but runs
  messages, so logout and save still happen. After the loop has ended, the closing thread does it: no writer is left to
  race.
- **Two bounds of a pass.** A session gives at most `packets-per-pass` items (16), so a flood delays only itself. All
  input together has `input-budget` (10 ms), checked after each item, at least one runs: a count per client did not
  bound a pass, a crowd of 2,500 with one packet each ran in one ([#574](https://github.com/l2nx/nx-l2/issues/574)).
  Measured with that crowd (CI, 4 cores): all at once 17 ms of walks or 26 ms of blows; with 10 ms the longest pass is
  10 and 16 ms and the last client waits 19 and 36 ms, with 5 ms it waits 28 and 55 ms. With 25 ms of timers, 15 ms of
  the pass budget are left to the rest.
- **Messages have no bound,** all that wait at the begin of a pass run in it: answers of the database and of other
  threads, and what a task puts off to the next pass. So only what is short goes there. What is done for a crowd, or
  for many at the same moment, is a timer or a piece of `MassWork` (§8).
- **Whoever has had a turn goes behind all who still wait,** so under overload the order is the one in which clients
  began to wait. `l2nx.engine.pass.input.waiting` counts them.
- **A timer may overtake input that was left over,** or a crowd that keeps asking would slow the world down. For the
  player it is a packet a few passes longer on its way. It does no harm, because **a handler decides by the state it
  finds when it runs,** never by that at the arrival, and nothing is promised to the client before.
- **One failure costs one item.** It is taken off the queue before it runs, so it is never retried and cannot keep the
  partition busy. Closing a client that keeps failing is the session's decision.
- **A session waits while its character is loaded or moves to another partition:** the queue keeps filling and is
  drained in the same order afterwards ([#204](https://github.com/l2nx/nx-l2/issues/204)).
- **Merging is opt-in** (`CoalescableCommand`): only commands of which the latest matters, such as steps and position
  reports. The later command decides whether it stands for both, keeps something of the earlier one (and bounds that
  itself), or both run. A legacy packet is never merged.

## 4. Timers

- **Two queues per partition,** game time and wall clock (§6), in this order, each a binary heap by
  `(deadline, sequence)`: equal deadlines keep the order they were armed in. Deadlines are absolute. No timer threads.
- **A timer armed while its queue fires never fires in the same run** (`max(requested, now + 1)`), so a handler can
  neither loop inside a pass nor starve the timers behind it. `rearm` is the exception, for a handler that owes work at
  past deadlines ([effects.md §5](effects.md#5-periodic-ticks)).
- **A heap, not a timer wheel.** A wheel (Agrona's, used before) keeps no order within a tick and cannot tell its
  earliest deadline, which the loop sleeps until; the heap gives both in 200 lines instead of 560.
  `TimerComparisonBenchmark`: a timer of a batch of 1,000 costs 85 / 134 / 169 ns with 1,000 / 100,000 / 1,000,000
  pending against 581 / 387 / 361 ns of the wheel; a single one is slower at a million (3,143 against 1,143 ns).
- **A cancelled entry leaves the heap at once,** O(log n), since each entry knows its place
  ([#406](https://github.com/l2nx/nx-l2/issues/406)). The JDK's `PriorityQueue` searches for it, therefore `TimerHeap`
  is ours. Rejected: flagging entries and rebuilding the heap once half of it is flagged, 16 ms with 300,000 live timers
  and 51 ms with 600,000. Now such a timer costs 0.28 to 0.54 µs to cancel and set anew instead of 0.25 to 0.28. While
  the world runs nothing walks all timers.
- **Fixed-rate timers keep their phase and skip missed runs:** the next deadline is the first point of the period grid
  after the pass time, so an attack every 333 ms stays 333 ms on average. Logic that needs the number of missed runs
  derives it from time.
- **The timers of a pass share `deadline-budget`** (25 ms, half of `pass-budget`). What is left keeps its place for the
  next pass, 1 ms later, and input runs in between. A cap by count (4,096) allowed passes of 80 to 400 ms
  ([#99](https://github.com/l2nx/nx-l2/issues/99)). Each queue fires at least one due timer, so neither starves the
  other.
- **Legacy code schedules on the loop,** and every call site was rewritten instead of keeping `ThreadPool` as a facade:
  one entry to the world loop, and no legacy type between game code and engine. The loop is no
  `ScheduledExecutorService` (shutdown and `invokeAll` mean nothing for a partition), and Spring's `TaskScheduler`
  counts in wall-clock `Instant`s, but the handle is the JDK's `ScheduledFuture`, with the rules of Netty's scheduled
  tasks:
  - `cancel` returns true exactly when the task will not run again, from any thread; it interrupts nothing.
  - `get()` of an unfinished task on the loop throws, since it would wait for itself.
  - From another thread `schedule` and `cancel` go through the inbox, and the delay counts from the pass that takes
    them.
  - Tasks still pending when the loop stops end cancelled; a stopped loop refuses new ones.
  - Unlike the JDK and Netty, **a fixed-rate task that throws keeps its schedule:** a regeneration that ends for good on
    one bad target is a silent outage, and the failure is counted (§8).
  - `execute` runs in the next pass, 1 ms after this one when called on the loop. It is no deferred work of the pass, so
    long chains do not run into `trigger-depth`.
- **Other threads and blocking calls are forbidden in game code** (`ScheduledWorkRules`): a timer thread dies silently
  on the first exception, any other thread is a second writer, and one blocked call freezes the world. "Do, wait, do" is
  a chain of loop timers. The exceptions are named by method, so a new method beside them is held to the rule: the
  parse pool of the static data, the GS-link, the wait for the load and the end of the world, and two readers of the
  configuration that ask the network before the world gets the values.

## 5. Periodic systems

Work per entity that needs no input runs at its own cadence, in time and never in ticks. No game logic counts ticks or
passes. The cadences, like every other default in this spec without a measurement beside it, are starting points to be
tuned by load runs.

| System          | Name              | Default cadence | Property                       | Note                                                              |
| --------------- | ----------------- | --------------- | ------------------------------ | ----------------------------------------------------------------- |
| player movement | `player-movement` | 50 ms           | `l2nx.movement.player-cadence` | position is a function of time; checks range, collision, arrival  |
| NPC movement    | `npc-movement`    | 100 ms          | `l2nx.movement.npc-cadence`    | every other moving creature                                       |
| AI think        | `ai-think`        | 1 s             | `l2nx.ai.think-cadence`        | in slices of 50 ms, see below                                     |

- **A slice installs its system through a `WorldSystem` bean,** in the startup pass, so it stays free of the lifecycle.
  Installing it clears the entities of an earlier loop: a system outlives one.
- **A run walks a copy of its set in insertion order:** a step that adds or removes entities is safe, and the order of a
  pass is deterministic. A failing entity costs its own step.
- **Missed runs are skipped** and counted in `l2nx.engine.system.skipped`.
- **AI thinks in slices** ([#340](https://github.com/l2nx/nx-l2/issues/340)): at 10,000 players about 31,000 monsters
  are awake, an estimated 62 to 186 ms in one pass. The slices advance by runs, not by the clock, so under overload the
  interval stretches and nobody misses a turn. Only the background think waits: an attack or a cry for help sets the
  target at once. Rejected: a timer per monster, 31,000 insertions a second for nothing.
  The data of an NPC have no flag "never sleeps": sleep stops the thinking alone, healing, respawn, timers and patrols go on, and
  the bosses that had the flag play no different without it.
- **Only a monster that attacks on sight searches,** and only among the players, summons and decoys of the regions
  around it, a set each region keeps ([#342](https://github.com/l2nx/nx-l2/issues/342)); any search for players uses
  that set. Those who attack npcs too (guards, faction guards, `isChaos` monsters, fake players) search everything.
- **Siege guards keep a timer each** until the AI is redesigned, offset by the guard's id: a hit on a door wakes the
  garrison in one pass, but it does not go on thinking in one.
- **Not a system:** work with its own rhythm per creature (regeneration, effect ticks, attacks) is a deadline of that
  creature, not a scan.

## 6. Clock and randomness

- **Two times, and every mechanic belongs to one.** *Game time:* cooldowns, casts, attack intervals, effects,
  regeneration, movement. *Wall clock:* sieges, olympiad periods, auctions, daily and weekly resets, restarts: what a
  player checks against a real clock. Both always run at the same rate. Rejected: to slow game time down while a
  partition is over its budget ([#20](https://github.com/l2nx/nx-l2/issues/20)), since the world never stands still.
  Work that is too big for one pass goes in portions instead (§8).
- **Game time is monotonic and never stored as an instant** ([persistence.md §4](persistence.md#4-write-behind)). It
  starts at 2^32 ms and not at 0, so the legacy fields that hold 0 for "never" still read as long ago.
- **One "now" per pass:** both clocks are read once at its start, and a recording needs only those two readings (§9).
  The startup pass is the exception, it lasts minutes and reads the clock live.
- **Off the loop only the wall clock answers;** game time and the generator throw, since a caller there is a second
  writer. A background task may stamp what it saves.
- **One seeded generator per partition** (`L64X128MixRandom`), its seed logged at the start (§9).
- **Game code never asks the system for time or randomness,** an ArchUnit test holds the list; only the chronicle's
  `clock` package is exempt. Legacy code reaches both through a static bridge that goes with its last caller (E7, E10).

## 7. Threads

| Thread           | Count                                                       | Touches                                                                                                                    |
| ---------------- | ----------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------- |
| Netty IO         | Netty default                                               | sockets, framing, cipher, decoders, session queues; never game state                                                       |
| Loop threads     | one per partition and global service                        | the loop pinned to it                                                                                                      |
| Background tasks | Spring Boot's `TaskScheduler` and `applicationTaskExecutor` | work without game state (§7.1), value transactions ([persistence](persistence.md) §3); results return through the inbox      |
| Path search      | 2                                                           | places and the terrain, never game state; answers return through the inbox into `MassWork` (§8)                            |
| Loop watchdog    | 1                                                           | the start of the running pass and the stack of the loop thread                                                             |
| Spring / Tomcat  | framework                                                   | management endpoints; game state only through the inbox                                                                    |

- **Every partition and global service has a loop thread of its own,** pinned for its life, so a heavy partition delays
  only itself. Sharing threads comes back with more partitions than cores (E9), with measurements.
- **Only the thread of the world loop has the highest priority.** The thread that wakes the event loops has the normal one, or it
  would inherit it, and the loop hands over to it by a queue without a lock (`LinkedTransferQueue`), since a thread that has
  lost its processor may hold one. On Linux the JVM ignores priorities.
- **A thread that does not own a partition neither reads nor writes its state.** Reads count too: reading a plain
  collection while its owner writes is a data race. Without locks a missed second writer duplicates or loses items
  silently, so a failed task with a loud log is the lesser harm. The check comes before the write, as in Android's
  `View.checkThread` or Netty's `inEventLoop()`:
  - `WorldPartition.checkOwner()`, always on, where another thread can come in: the `World` registry and the partition
    bridges.
  - `WorldPartition.assertOwner()` first in every other public method, only with `-ea`, so in tests, load runs and on
    the test server. Always on it cost 35 to 54 % on the stat and skill paths
    ([#146](https://github.com/l2nx/nx-l2/issues/146)) and bred checked and unchecked twins of methods
    ([#261](https://github.com/l2nx/nx-l2/issues/261)). Only what `toString` reads is unchecked, since logging calls it
    from any thread.
  - An ArchUnit rule reads the bytecode: one of the two is the first instruction. Therefore a migrated class has no
    Lombok accessors.
- **Other threads get values the partition publishes once per pass** (gauges), or ask through the inbox.
- **What ends the loop** ([#98](https://github.com/l2nx/nx-l2/issues/98)). A `RuntimeException`, a `StackOverflowError`
  and a `LinkageError` cost one task: after them the JVM is whole, and a recursive script must not drop every player.
  Any other `Error` stops the partition, and the server exits with code 1 for its supervisor
  ([spec 002](../002-spring-boot-runtime.md)): after an `OutOfMemoryError` nothing is certain. **Loop code that releases
  a mark, drains a queue, arms itself again or isolates one entity from the next therefore catches `StackOverflowError`
  and `LinkageError` too,** not only `RuntimeException`. No build rule holds that.
- **The start waits for the world load without a limit,** since none fits every world and disk, and logs the stack of
  the loop every two minutes. **The stop waits for the saves,** but gives up without them once a pass of other work
  holds it longer than `spring.lifecycle.timeout-per-shutdown-phase`, or a hung loop would keep the process for ever
  ([#97](https://github.com/l2nx/nx-l2/issues/97)). The port closes in the first stop phase, the GS-link and the
  connections in the last, after the save.
- **A pass that does not end is named by a watchdog,** as in Vert.x: `pass-budget` is checked only at the end of a pass.
  Past `l2nx.engine.blocked-pass-warning` (2 s) it logs the stack. Past `l2nx.engine.blocked-pass-exit` it ends the
  process; that is off by default, because a frozen loop cannot save, so it trades the changes since the last save for
  availability. It does not see the startup pass, which is why the start logs the stack itself; during a stop it names a
  pass that hangs but no longer ends the process.

### 7.1 Work routed into the world partition (E6)

The world partition is the only thread that touches world state. Every entry goes through its inbox or its timers:
client input from authentication on, legacy scheduled work, the GS-link, results of background tasks, management
endpoints.

- **Day and night follow the wall queue,** since they must survive a restart; the countdown of a shutdown is on the game
  queue, since its steps must not follow a step of the wall clock.
- **The world loads in the first message of the loop,** before the port opens
  ([wiring-layout.md §3](wiring-layout.md#3-lifecycle-and-configuration)), because legacy constructors arm timers and
  draw random numbers. That pass is not timed: minutes would pin the maximum of every meter. Only the reading of the XML
  fans out, on a pool that lives while it loads. `parseDocument` runs on the loop in the order of the files, so what it
  does needs no lock.
- **The port waits until the loop has caught up** ([#529](https://github.com/l2nx/nx-l2/issues/529)): what the load
  leaves behind held the first players for up to 300 ms. After 30 s it opens nevertheless, with a warning.
- **No file is read while the world runs** ([#532](https://github.com/l2nx/nx-l2/issues/532)): dialog pages and
  templates of instances are in memory, an edited page needs `//reload htm`. `FileReadRules` names the exceptions,
  commands of a game master.
- **A reload reads in the background and swaps in one pass** ([#417](https://github.com/l2nx/nx-l2/issues/417)), one at
  a time, so an older state never replaces a newer one. A bad file or value refuses the whole reload and is named; at
  the start a bad XML file stops the server ([spec 002 §4](../002-spring-boot-runtime.md#4-configuration)), and a bad value
  of an `.ini` is skipped with a warning. The configuration is static fields: one pass assigns them and puts the old
  values back when one is bad. Rejected: a dry run, which needs a second copy of every settings class.
- **No JDBC on a loop thread after the startup pass** (`NO_JDBC_ON_LOOP_THREADS`): a save is a diff made on the loop and
  written on the executor, a read during play runs there and comes back through the inbox
  ([persistence.md §4.4](persistence.md#44-failures-and-metrics)).
- **Character selection, the character list and world entry read nothing on the loop**
  ([#204](https://github.com/l2nx/nx-l2/issues/204)). The read is one read-only `REPEATABLE READ` transaction into a
  record of data, queued behind the saves of the previous player
  ([persistence.md §3.1](persistence.md#31-online-and-offline-sides)), so it never sees older rows. The session's input
  is held meanwhile (§3). The player is built and its wire handles are allocated on the loop, so a discarded result
  holds none ([persistence.md §2](persistence.md#2-wire-handles)). A failed read closes the connection; a session that
  is gone discards the result.
- **Where a character enters the game is settled before the client learns its place** (`EntryPlace.settle`), so the client loads one
  part of the world and not two. It is asked once more when the character is in the world, for what has closed meanwhile.
- **Background tasks never touch game state, game time or the partition's generator.** A job that needs both is split:
  the expiry of mail finds the letters in the background and settles each on the loop. They run on Boot's
  auto-configured executors, on platform threads: with `spring.threads.virtual.enabled` fixed-rate runs may overlap
  themselves, and it would switch every executor of the process. Boot makes them only while the context has no
  `TaskScheduler`, `ScheduledExecutorService` or `Executor` bean of its own: such a bean takes them away without a word.
- **`read()` of a packet decodes bytes on the IO thread** and never reads the world.

### 7.2 Locks removed from game state (E6)

With one writer, locks and concurrent collections only cost time. Every world entity is a single writer.

- **A single-writer class carries `@SingleWriter`,** the one list the build checks read: no lock, monitor, atomic,
  `volatile` or concurrent collection, no public non-final field, the ownership check first in every public method (§7).
  A `ScheduledFuture` as a timer handle and a bare `Executor` for the way back to the loop are allowed. `synchronized`
  is read from the bytecode, since ArchUnit does not see a block.
- **Every subclass carries it too,** or the overrides of a script's `extends Monster` would write the state of their
  parent unchecked. The exceptions (templates, static data) are a list that only shrinks, and a test pins the number of
  annotated types, so a removed annotation is noticed. Outside the chronicle no class may carry it, since the checks do
  not read it there.
- **`Location` stays outside:** a value that static data builds in the parse pool. Holders hand out copies.
- **Collections leave as read-only snapshots, and a walk that calls out goes over a copy.** Legacy code removes and
  moves objects while it iterates; a JDK iterator throws then, a fastutil one silently skips. The copies live in
  reusable `ScratchBuffers`, one per nesting level, so they allocate nothing. The live collection itself is walked only
  where nothing called can change it: the zones of a region on a move, the doors on a line of sight.
- **Rejected: deferring changes of membership to a sync point of the pass**
  ([#122](https://github.com/l2nx/nx-l2/issues/122)): two states of the world in one pass, and the client view
  ([replication.md §1](replication.md#1-client-view)) would disagree with the regions.
- **Iteration order is deterministic,** since ties in hate, the owner of a drop and random picks follow it and replay
  (§9) needs the same choice. Keys compare by `equals`, never by identity; where order decides, the map is a linked one.
  Effects keep insertion order, which stacking and the client rely on, items the order they were added in, listeners
  priority and then registration.
- **An attack ordered from inside an attack is dropped,** as the lock did before by failing to be taken twice.
- What it brought and cost, by JMH: visibility 7 to 48 % faster, a move through four zones 340 to 186 ns, the hate list
  84 to 102 ns with the checks on ([#164](https://github.com/l2nx/nx-l2/issues/164)).

### 7.3 Single writer outside `entity/` (E6)

The same holds for all High Five game code, scripts included ([#161](https://github.com/l2nx/nx-l2/issues/161)): one
package-wide rule (`SingleWriterRules`) forbids every concurrency primitive. Nothing is
frozen under it.

- **The allowlist** (`OFF_LOOP_TYPES`) names types another thread touches by design, not packages: `WorldPartition`,
  `BackgroundTasks` and `ClockBridge`, which any thread calls; the lifecycles of the world and of the game port,
  `GameServer` and `Shutdown`, run by Spring's thread and the stopping one; `WorldGauges` and `WriteBehindSystem`, read
  by the meters; `GameConnection`, `GameClient` and `MailNumbers`, used by the IO threads;
  `BannedAddresses`, which the loop fills and a network thread asks for each new connection;
  `LoginServerLink`, `LoginService`, `OnlineAccounts` and `ServerListing`, by those of the GS-link; `IXmlReader` with
  its parse pool; `PathSearchThreads` with the threads that search ways, and the request of `PathSearches`, whose mark
  tells them that nobody waits for it any more. It is pinned by size and changes only by a decision recorded here.
- **Live state** (managers, task managers, mechanics, tables that change while the world runs) follows §7.2, whatever
  its package.
- **Static data carries no check:** a loader fills local collections and publishes immutable ones at its end, so no
  reader sees half a table, and a lookup pays nothing. Where the order is visible (lists for the client, first match,
  weighted picks) it is a read-only view of a linked map: the order of `Map.copyOf` changes from one JVM to the next.
  Geodata counts as static, though an admin edits cells: its reads sit on every step.
- **Not marked, since they are reached through something that checks:** AI (its creature), scripts and quests (the quest
  holders and the dispatch), the flood protector (its client's packets), the community board (its registry).
- **A zone is held by its id and looked up on use,** never as an object. Rejected: explicit ids in the datapack, 2,800
  zones have none and the 40 copies of an arena differ only by order.
- **A walk of a task manager goes over a snapshot, reads each entry again before it acts, and takes it out before it
  calls out,** so an entry the callback puts back stays with its new time. Mobius removed it afterwards and lost, for
  one, an attack stance renewed while it ended.
- **What reloads live** is only what every use looks up by id and what holds no live state: html pages, texts, multisell
  and buy lists (their stock stays), access levels, the configuration. Npcs, items, skills, spawns, doors, zones and
  instances change with a restart. Rejected: correct reloads for all ([#87](https://github.com/l2nx/nx-l2/issues/87)):
  each is a second start order no test runs, on the loop in front of every player. The price: an author restarts to see
  a changed spawn.
- **Scripts load staged, once, at the start** ([#86](https://github.com/l2nx/nx-l2/issues/86)): constructors only record
  what they register, and the activation hooks run when the whole set is registered, so a spawn meets all listeners. A
  constructor that spawns, schedules or writes a global variable fails the start with the name of every script that did.
  A script lives as long as the server.
- **What a network thread encodes is copied when the packet is built** (buy lists, raid points), since live state may
  change until then.

Rejected: a check per class added only at the end, since a lock could come back meanwhile; the check on static tables,
since a read-only table needs none; managers as slice services in the same step, a design of its own per slice
([#41](https://github.com/l2nx/nx-l2/issues/41)).

## 8. Budget and metrics

- **Every pass stays within `pass-budget` (50 ms), not only the p99:** players see the one that is longer. A pass over
  it is a bug, to be fixed in the hot code; giving work back to shared pools is no fix. It is logged with its phases,
  its CPU time (much less than its length means that the thread stood still) and its slowest task by class, never by
  content, which may be the text of a player. No meter per class of task: thousands of lambdas would each be a series.
  - **The rule ends when a stopping server takes no more input.** The world stands still on purpose from then on, and one
    snapshot of everybody is truer than one in pieces between which the world lives on. Until then, the whole countdown
    of a stop included, the rule holds.
  - The snapshot of 1,000 players took one pass of 152 ms, by calculation about 1.5 s for 10,000. They are still
    connected then and are sent off 2 to 3 s after the signal. A client bears that silence: a real one that stood
    still kept its connection through 10 s and walked on.
- **What thousands do or suffer at once goes through `MassWork`:** characters built after a restart, arrivals, logouts,
  a castle that is emptied, the NPCs of a siege or an event, changed PvP flags, day and night, a skill that hits more than 20, the
  items of an event.
  - It has 5 ms of every 10 (of 25 while timers are late), so a single player notices nothing. Not more, since the
    timers of a pass have 25 ms and replication comes on top.
  - What decides a fight goes first: hits, PvP flags, the way of a monster. While it lasts, the other kinds keep a
    quarter of the time and take turns, so an emptied castle does not hold up a traveller. A player on its own who looks
    at a screen has three turns, whoever is gone without a connection has one. Only what is spent while both wait counts
    for the quarter: what the others took in a quiet hour is not held against them, nor a fight that went alone.
    Those that wait, of either side, have a quarter of the share in every interval, whatever runs at once beside them:
    blows that would take all of it hold nobody up, neither who leaves nor the hits of the blow before.
  - Within a kind the order is kept: whoever has to follow a crowd is a piece behind it, so a siege opens when the last
    enemy is out.
  - Exits that wait right behind each other, 32 at most, do their own part one after another and then leave the lists of
    the others together, one list after the next, the first to leave the first who is done. Each list lies somewhere
    else in memory, so a visit for each of them cost most of an exit
    ([#739](https://github.com/l2nx/nx-l2/issues/739)). Nobody is waited for; one alone goes as before.
  - The limits ([#719](https://github.com/l2nx/nx-l2/issues/719)): a hit lands within 1 s whatever else happens;
    whoever goes back to its characters is there within 15 s while the loop is busy up to 80 %, beyond that it may
    take longer but always goes on. Measured in a fight of 2,500 that 500 leave at once, half of them without a
    connection, the loop busy 45 to 64 %: the last hit after 0.2 to 0.3 s, the last one back at its characters after 4
    to 7 s, the last one gone after 5 to 9 s. When all kinds took turns, the last hit came 6 to 9 s late.
  - What has to be noted at once, whom a blow has struck or who leaves a castle together, is done by `MassWork.begin`
    with the pieces it asks for. Its time is taken from theirs, so after a long one they begin in the next interval
    ([#757](https://github.com/l2nx/nx-l2/issues/757)). Nothing that waited before runs within it, since its caller may
    be in the middle of anything: the end of a siege of a hall would have begun once more within itself.
  - Each piece asks again when its turn comes, since the player may have left. A stopping server does all of it before
    the last saves. A piece that belongs to a player is done before the player leaves, so nothing it was owed is lost.
  - Whoever brings or takes away a list of NPCs, flags or items does it through `InTurns`, one for each list
    ([#710](https://github.com/l2nx/nx-l2/issues/710)): one NPC shown to 2,500 players costs over 1 ms, so 40 in one
    pass are too many. A new change drops who has not come yet, never who has still to go. No test can find a loop over
    spawns, so this sentence is the rule.
  - What is due by itself in one second, bodies that decay and monsters that come back, goes in turns too (`DueInTurns`). One
    that is cancelled between its time and its turn stays cancelled, and each waits once.
  - The NPCs of an instance that closes leave in portions. While one waits for its turn nothing can hurt it: for its script the
    run is over, and its death would still count.
  - A script brings a group of more than about twenty NPCs of an instance by `ReflectionScope.spawnGroupInTurn`
    ([#384](https://github.com/l2nx/nx-l2/issues/384)): 57 before the eyes of 36 players took a pass of 52 to 72 ms. What needs the whole
    group, a door that opens or the count of the fallen, is a piece behind it (`TimerScope.inTurn`). Who still waits when the
    instance closes or is cleared does not come.
  - The tick of a zone that puts effects on a crowd takes ten people at a time and looks at the clock between them. Rejected:
    a hundred, which did not.
  - `l2nx.mass.work.waiting{kind}` counts what waits; over a second is a warning.
  - Rejected: all that is left of a pass up to a line of 30 or 40 ms instead of 5 ms of 10. Hits and exits are faster
    still (0.1 s, 4 to 5 s), but a click waits 24 to 33 ms (p99) instead of 9 to 11 and timers are 44 to 69 ms late
    instead of 14 to 20. The same line for the timers changed nothing that two machines agree on.
  - Rejected: a queue inside every teleport, since callers rely on where the player stands afterwards. A time budget for
    all inbox messages, since the next cast of a player would wait behind a crowd of logins, and input would overtake
    what waits, so an old queued skill would replace a newer click. The other messages are cheap: 2,500 answers of saves
    cost 16 to 20 ms (calculated from 1,002).
- **A path search of a monster is such a piece** ([#364](https://github.com/l2nx/nx-l2/issues/364)). Its bound is a
  number of nodes (`NodeBuffer.MAX_ITERATIONS`, 7,000) and not a time; a search without a way took 1.2 ms (p50 of 18,000
  between real spawns), so a pack of 40 behind a fence took a whole pass. While it waits, the monster stands or goes on
  as it went, and that is neither arrival nor being stuck. A newer order takes the turn of the older one, a stop or a
  death ends the waiting. A summon does not wait, it has the limit of searches of
  its owner. The way of a click is searched beside the loop, by two threads that get two places and the terrain
  ([#821](https://github.com/l2nx/nx-l2/issues/821)): its answer goes before the searches of monsters, within the same
  bound. The loop counts what it hands out, and beyond 256 a player walks as far as the straight way is open.
- **No single step reads hundreds of thousands of references** ([#660](https://github.com/l2nx/nx-l2/issues/660)): after
  a collection ZGC mends each at its first read, some 50 ns (calculated), so a search through an array of players in
  each of 5,000 objects made one exit from a crowd of 2,500 up to 64 ms long. Numbers beside the references cost nothing
  of that kind.
  - Rejected: one walk over a list of viewers for all who leave together, by the numbers of their views. For 32 who leave
    500 lists of 2,500 it takes 8.2 to 8.4 ms, a search for each in its own group 5.6 to 6.3
    ([#739](https://github.com/l2nx/nx-l2/issues/739)).
- **A big map has its size from the start,** since a full one copies all its entries within a pass. Measured in CI on 4
  cores; the numbers of entries for 10,000 players are estimates:

  | Map | Entries | Growing costs | |
  |---|---|---|---|
  | `IdentityRegistry` | every item stored or loaded since the start, millions | 77-134 ms at 0.8 million, 308-613 at 3.1 | sized: the stored items and a million; 130 MB with 3 million stored items, 540 MB with 20 million |
  | `LiveItems` | items in memory, 2-3 million | 22-40 ms at 1.6 million | sized for 3 million |
  | `CharInfoTable` | all characters of the server | 6-10 ms at 200,000, 34-59 at 800,000 | sized: twice the stored characters |
  | Deaths of `AntiFeedManager`, counters of `CaptchaManager` | players since the start | 10-28 ms at 200,000 | grow |
  | `World` | every object, a million with the things on the ground | 31-73 ms at 0.7 million, when it shrank | sized for 1.5 million |
  | Quarantine of handles | whatever left the world in the last minutes, up to a million | 15 ms at 0.5 million, 34 at 0.8 | a queue in linked chunks, which moves nothing |
  | Players, pets, `WriteBehind`, loaded characters and accounts | 10,000 | up to 3 ms | grow |

- **Replication takes what is left of a pass,** up to its own budgets, and at least one portion of each queue.
- **`l2nx.engine.ownership.violations` above zero is a defect** (§7). `l2nx.engine.pass.running` shows a pass that has
  not ended, which the pass timer cannot.
- **An offer to a stopping loop tells the truth:** `true` means that the message will run, in a pass or in the stop
  drain, `false` that it was not taken.
- **Load runs with a siege accept every step of the migration** ([spec.md §6](spec.md#6-migration),
  [spec 009 §8](../009-load-harness.md#8-gate)). The numbers of the time before partitions are in the
  [runbook](../../legacy-execution-baseline.md).

## 9. Replay

TODO: nothing is recorded yet, recording and replay are one change ([#44](https://github.com/l2nx/nx-l2/issues/44)). The
same build fed the same record shall repeat the behaviour of the partition, so that an incident becomes a test.

- **What a record needs:** every inbox message and input item in its order with its arrival stamp, the number of timers
  each pass fired, the seed, the two clock readings of each pass, and a checkpoint of the state it starts from. Stamps
  and counts depend on real time (§2, §4) and cannot be derived again. Inputs have to be written out as bytes or
  records, not as objects and lambdas.
- An item is recorded when it is taken, before it runs, so one that fails keeps its place. Passes of the shutdown drain
  are marked: they run no timers.
- **In place already:** the seeded generator, one time per pass, the deterministic order of a pass. An unused recorder
  interface was removed instead of kept as a seam.

## 10. Movement engine (`nx-physics`)

Time is passed in, network threads only submit the last intent, state changes only in its step. To run inside the loop
it needs its thresholds in time instead of ticks (stalls, rescue after rejected steps), its step length as a parameter
(the cadence of §5), and its step called by the player movement system, with the listeners feeding replication.
