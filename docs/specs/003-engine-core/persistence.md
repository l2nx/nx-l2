# 003 — Engine core: identity and persistence

How game objects are identified, how values move without duplication, and how the rest of the state reaches PostgreSQL.
Part of [spec 003](spec.md). Database choice: [spec 001 §5.1](../001-project-design.md#51-database). Schemas, migrations
and repositories: [spec 006](../006-database.md).

## Summary

Every persistent object has a UUIDv7 key; the client sees short wire handles mapped to it (§1, §2). What moves between
holders in memory commits together as a linked move, what needs rows no memory holds is a value transaction (§3).
Everything is saved by aggregate every 30 s, only what differs from the last commit and off the loop (§4). Platform
events leave through an outbox (§5). A character's rows have one writer at a time: the partition while it is loaded, the
database while it is offline, and writers wait while it loads (§3.1, §6).

```mermaid
flowchart TB
    Loop["World loop (owns loaded characters)"] -->|"reserve, row-changes"| Exec["Persistence executor"]
    Exec -->|"commit move + ledger + outbox, saves"| DB[("PostgreSQL")]
    Exec -->|"outcome, loaded rows"| Loop
    DB -->|"outbox relay"| Platform["Adapter / Kafka"]
```

## 1. Persistent identity

- **Everything persistent is keyed by UUIDv7,** not by a `BIGINT` sequence: generated in process, so the loop can create
  an item without the database; unique across servers, so merging worlds renumbers nothing; ordered by time, so inserts
  into a B-tree stay local. The price is 8 bytes more per key.
- **Monotonic per RFC 9562** (`uuid-creator`), never reused.
- **Towards the platform** characters, clans, items and mails carry a second, numeric identity, since its contracts name
  entities by `long` ([spec 013 §5](../013-l2nx-adapter.md#5-platform-id)).

## 2. Wire handles

The protocol carries object ids as 32-bit integers, so persistent identity never goes on the wire.

- **A handle is given when an object is loaded or spawned,** by one allocator per process, so an entity keeps it across
  partitions. Range `0x10000000–0x7FFFFFFF`, as the client expects.
- **Reuse after `handle-quarantine`** (5 minutes), so a client that still shows an old NPC cannot address a new object
  with its id.
- **One object, one handle.** While two objects of one row exist, as after a value transaction whose outcome one side
  learns late, each has its own, and each releases only its own. The UUID resolves to the newer one.
- **An entity carries its own UUID,** and a save writes it as is. Asked by handle, an entity whose handle another object
  released would get a second UUID and with it a second row. A handle is resolved only for a reference to another
  entity.
- **Stored references are UUIDs** (shortcuts, pet and control item, item links in mail), resolved on load. Not confirmed
  on the client: that it keeps nothing by the object id of an item from one session to the next.

## 3. Value transactions

A transfer that writes rows no memory holds, or that delivers after a committed change (§3.2). The items are marked
`pending` in memory, one transaction moves them, and the outcome is applied on the loop. There is one save point, so
"one side saved, the other not, then a crash" cannot happen.

- **Balance plus ledger.** A stack keeps a balance with `CHECK (amount >= 0)`, and every movement writes an append-only
  ledger row in the same transaction. So a duplication can be removed precisely instead of rolling the world back. A
  holder whose every entry and exit is a value transaction (a mail) has a ledger that sums to its live items
  ([spec 010 D22](../010-mail/spec.md#1-decisions)).
- **Idempotency.** Each carries an `idempotency_key`, claimed before anything else: a repeated or concurrent request is
  not executed again and answers `Replayed` with what the first one did.
- **Outcomes:** `Committed`, `Replayed`, `Refused` (a condition failed, nothing changed), `Failed` (nothing changed,
  marks released), `Unknown` (the marks stay). `Unknown` is resolved by claiming the key: the claim waits for a commit
  still running on a lost connection, conflicts if it went through and otherwise makes sure that it never can.
- **Synchronous commit, `READ COMMITTED`,** so a conditional `UPDATE` that races another reads the row again instead of
  failing. On Boot's executor.
- **Retries pause 1 s, doubled up to 5 s and no more:** what waits holds characters, and with them everybody they traded
  with.
- **`BackgroundQueries`** runs database work that moves no value and hands the answer to the loop. Whoever holds state
  until the answer takes the failure too.

### 3.1 Online and offline sides

- **An online character's items are owned by the partition,** and the transaction writes their absolute state under an
  owner condition. **An offline character's items are owned by the database** and change by delta under
  `CHECK (count >= 0)`.
- **Memory is saved before a transaction writes from it** ([#434](https://github.com/l2nx/nx-l2/issues/434)). A stack
  may hold a change whose other end is not saved yet, and committing the stack alone would lose or double it in a crash.
  So a transaction names its `holders()`, and `ValueTransactionSubmitter`, the only way to start one
  (`ValueTransactionArchitectureTest`), marks all or none in flight, commits what they have not saved, and starts then.
  The caller captures its rows in the same loop task as the save, so both see the same memory: rows taken earlier would
  overwrite what is newer, and nothing checks it. Rejected: writing the difference to the stored count, which cannot pay
  from what the database does not know yet.
- **One write in flight per aggregate** (`InFlightAggregates`), a value transaction or a save (§4.3). Until its outcome
  the character is not saved, does not enter and does not leave: a save of the memory before the commit would undo the
  move, and a login would load rows about to change.
- **A loading character is neither online nor offline,** and every writer of its rows treats it as busy (§6): a change
  after the read would be lost with the next save, and a deleted item would come back
  ([#204](https://github.com/l2nx/nx-l2/issues/204)).
- **Settled** means in the world or gone from memory. Between the build and the entry
  ([#206](https://github.com/l2nx/nx-l2/issues/206)), and from leaving the world until the last save has committed
  ([#462](https://github.com/l2nx/nx-l2/issues/462)), writers wait. A waiting change holds no mark, so the release never
  waits for it.
- **Every character in memory is in `LoadedCharacters`,** however it came there, until its last save has committed
  ([#437](https://github.com/l2nx/nx-l2/issues/437)); only `CharacterLoader` creates a `Player`
  (`LoadedCharacterArchitectureTest`).
- **A change of two characters that moves no value** (the end of a friendship) takes the same hold without a value
  transaction. A row of a held character never goes into a linked save: the group would wait for the hold that only its
  own commit ends.
- **A pending item does not exist for gameplay:** every read of a container leaves it out, so scripts are covered too.
  Only the reads named `...IncludingPending` see it.
- **A stack the target does not have yet is reserved as well,** so that one created meanwhile merges into the committed
  row. An item not stored yet travels with its whole row.

### 3.2 Which transfers are value transactions

A transfer is a value transaction when one side is rows no memory holds, which a login may read meanwhile, or when it
delivers after a change that already committed. Every other transfer runs between holders in memory and is a **linked
move** (§4.2): all sides commit in one transaction, retried together. A crash keeps neither side or both, so it needs no
key and no ledger.

| Transfer | Mechanism | Why |
| --- | --- | --- |
| exchange, private store | linked move | both sides are in memory, an offline trader too |
| private warehouse, freight withdraw | one aggregate | parts of one character |
| clan warehouse, item auction bid | linked move | the warehouse and the bid are in memory |
| multisell, crafting, manufacture shop | one aggregate, linked move for the shop price and the clan's reputation | |
| mail | value transaction | [spec 010](../010-mail/spec.md) |
| freight send (`FREIGHT_SEND`) | value transaction | the receiver is offline: selected while a linked move waits for its retry, it would load the old stack and overwrite the merged one |
| item auction end (`ITEM_AUCTION_FINISH`) | value transaction | the state `FINISHED` committed first, and a crash before the winner's next save lost the item |

- **Freight send has one path,** for an online receiver too: a second one would be a second implementation of the same
  packet.
- **The end of an auction and its item are one transaction** under the condition `STARTED`, so the item exists exactly
  when the auction is finished. Bidding stops in memory before.
- **A test of a save allows no failed save** but the one it makes fail itself. The next try reconciles with the
  database, so the end is as it should be although the save was wrong: six cases of `HeldAgainTest` were green like that
  without the code they were written for.
- **A deal goes whole or not at all, in every window alike.** Containers change only through `ItemTransfers`
  (`ItemMovesArchitectureTest`), which checks everything before the first item moves: room and weight are counted on the result,
  so a player above a limit may still trade down. A game master is free of the weight only in diet mode. Rejected: line by line in
  a private store, another rule for one window.
- **A reward is no deal and is never refused:** it stays in a full bag above the limit, with a message. Only adena above its limit
  is lost, with a message and a line in the log. Rejected: laying it on the ground, where anybody may take it.

  > 🤖 Machine decision, 2026-12-22: both rules hold for the whole game. Not validated by a human.
- **Rejected: every transfer as a value transaction.** The key and the ledger would be the only gain, for a reservation,
  an apply and a refusal path per flow.

Consumers of the runner: mail ([spec 010 §3.5](../010-mail/spec.md#35-value-transaction-runner-enginecore-persistence)),
freight send and the item auction end.

### 3.3 Castle treasury and manor payments

**Threat model.** The attacker is a player with a clan privilege of the castle, or any player where a dialog has an
input field: everything typed or sent is theirs, any sign and size, repeated entries included. Out of scope: a changed
database, a GM.

- **The sign is not a direction** ([#320](https://github.com/l2nx/nx-l2/issues/320)): `deposit` and `withdraw` each take
  a non-negative amount and throw on a bad one, so a check missed in our own code fails instead of creating adena. Goods
  follow only when the treasury has paid. Rejected: checks at the callers only, which is how the hole appeared.
- **A player's own adena is never cut at the limit,** the move is refused. Income of the castle above it is cut and
  logged: refusing would stop the buyers of a whole town.
- **Goods are taken before anything is given for them,** so a request that names one item twice moves it once.
- **The manor is paid when its period starts** ([#321](https://github.com/l2nx/nx-l2/issues/321)): delivery, refund,
  payment and change of the period are one move, so a running period is always a paid one. A castle that cannot pay the
  whole plan has no manor that period, and the leader is told. The approval, hours earlier, only checks. Rejected:
  payment at the approval, since a server that is down at one of the two moments refunds an unpaid period or takes the
  money twice.
- **A period changes once, over a crash or a stop too:** `castle_states.manor_period_started_at` commits in the same
  move, and a start makes a missed change once. If our own code throws in the middle, the castle keeps the moment and an
  empty period, with an error in the log: a lost day is repaired by hand, a payment made twice is not. Rejected: a
  stored "paid" flag, a second state that says nothing about a missed change.
- **A plan belongs to the clan that made it** and is dropped with a change of the owner. The next plan is a copy, so
  sales of the current period do not change it.
- **`CastleManorManager` accepts a plan whole or not at all,** and not the packets, which change with the client. An
  empty plan cancels the stored one.
- **Constraints of the database are the last line only:** they refuse at the save, after the goods are handed out
  (§4.4), so the rule sits in the operation.

### 3.4 Clan hall sales, festival bonus and single moves

Threat model as in §3.3: any clan member, everything typed or sent.

- **Who may trade with the clan's money** ([#324](https://github.com/l2nx/nx-l2/issues/324)) is checked by
  `ClanHallAuction` with each command: a dialog opened earlier proves nothing.
- **Adena that does not fit moves nowhere.** A stack is cut at `MaxAdena`, so whoever pays asks `hasRoomForAdena` of the
  receiver first.
- **The stored bid is always what the clan has deposited** ([#325](https://github.com/l2nx/nx-l2/issues/325)): a clan
  owes the difference to its own bid and is recorded only once the warehouse paid.
- **Every deposit comes back once,** less the 10 % tax the client announces, and in full when the sale ends without a
  buyer's fault. What the warehouse cannot hold goes to the leader by system mail, sent only after the refund is
  committed: no failure returns a bid twice. A stop between the two loses the rest, and the log names hall, clan and
  both amounts.
- **A hall has one sale;** whatever frees it goes through `ClanHallAuctionManager.initNPC`. A sale whose end passed
  during a stop ends at the start.
- **The festival bonus is claimed once** ([#326](https://github.com/l2nx/nx-l2/issues/326)) by the parties of the
  winning cabal. A member gets the rest of the pool divided by those who have not claimed, so the shares are equal and
  the last empties it; adena, pool and claim are one move. Rejected: a share of the full pool, which needs its first
  size stored as well.
- **An item changes its place in one move, whoever moves it** ([#328](https://github.com/l2nx/nx-l2/issues/328)). A
  fresh drop of a monster has no holder and no row and needs none; a cursed weapon is the exception. What refers to an
  item over a restart stores its UUID.
- **The siege of a fort survives a stop before its hour, not one in its middle**
  ([#527](https://github.com/l2nx/nx-l2/issues/527)): begun again it would give the winner a second siege. A missed hour
  gets a new one after the start.

## 4. Write-behind

Position, experience, HP, effects, skills, quests, settings: what memory holds is compared with what was last committed,
and only the difference is written ([#69](https://github.com/l2nx/nx-l2/issues/69),
[#106](https://github.com/l2nx/nx-l2/issues/106)).

```mermaid
flowchart TB
    Timer["Window timer of the aggregate"] -->|"not in flight"| Take["Diff the small parts, take the others (loop)"]
    Take -->|"nothing changed"| Skip["Nothing to write"]
    Take -->|"maybe"| Diff["Diff rows against saved-rows (task executor)"]
    Diff -->|"empty"| Skip
    Diff -->|"row-changes"| Write["One transaction on the task executor"]
    Write -->|"commit"| Saved["Saved-rows replaced, in-flight ended (loop)"]
    Write -->|"failure"| Keep["Saved-rows kept, in-flight ended: next window writes it again"]
```

### 4.1 Aggregates and parts

- **An aggregate** is saved as a whole with a window of its own; every persisted row has exactly one owner aggregate at
  a time. **A part** is one table of it, immutable records by key, owned by the slice of the table, listed in
  parent-to-child order of the foreign keys.
- **Parts that depend on the class hold every class,** so a change of class needs no query. Cost: up to four sets in
  memory.
- **Pet data belongs to its control item** and moves with it; pet items are the master's items. Summoning reads nothing.
- **Items reserved by a value transaction are in the rows like any other:** the save before it (§3.1) needs them.
- **No instant of game time is stored,** since it restarts with the process. Effects store what is left and stand still
  offline ([effects.md §9](effects.md#9-persistence)); cooldowns store the wall-clock instant they end, so offline time
  counts.

### 4.2 Change detection

- **Snapshot diff, not dirty flags.** A missed mark is a silently lost write; the diff costs a comparison and has
  nothing to forget. An empty difference opens no transaction.
- **Saved-rows change only after a commit,** so a failed write needs no retry of its own: the next diff finds the same
  changes. A committed value transaction replaces the saved-rows it wrote.
- **The loop compares the small parts, the writer the large ones** (`PartDiff`), from a snapshot: on the loop references
  to values that never change, off the loop the rows built from them. What a snapshot refers to is replaced by a change
  and never changed itself (`SnapshotRules`). It goes with the commit
  ([#579](https://github.com/l2nx/nx-l2/issues/579)): kept, it took a sixth of the memory of an item (619 bytes with 100
  items per player). Rejected for now: one row object shared by the item and the snapshot. It would save some 3 % of the heap
  more, but changes the comparison that decides what is saved, where a mistake loses or doubles items; worth another look when
  bags hold 300 items and more on average.
- **The same reference is the same part** ([#340](https://github.com/l2nx/nx-l2/issues/340)). A part may name its state,
  one immutable value every change replaces whole; while it is the instance of the last commit, no row is built. It is
  no dirty flag, as the reference is the state.
  - It becomes the committed one with the changes of its save, not when the diff is taken, since memory may be newer by
    then. Rows written by a value transaction forget it.
  - An item destroyed since then always asks for the full comparison: one that came and went in between is in no list,
    but its row has to go.
  - A shortcut of an item exists only while the item is in the bag, or it would lose its row without a change of its
    own.
  - Measured (`CharacterDiffBenchmark`, 1,000 items, 800 skills): items 276 to 17 µs with nothing changed, skills and
    macros 55 to 0.05 µs. The whole of such a character, with 25 quests, 48 macros and full bars, costs 19 µs with
    nothing changed and 92 µs with ten changed rows; the target was 50 µs with nothing changed.
  - Rejected: a state that also names the items that changed, 2 % of the loop at 10,000 players for two hand-written
    walks where one overlooked item is a lost write.
- **Spring Data JDBC writes the rows,** one transaction per save, parents before children. Not Hibernate: a session is
  not thread-safe while the loop mutates and the executor flushes, a flush on the loop is JDBC on the loop, and `merge`
  reads every row before writing it. Set-based writes stay `JdbcClient` SQL in repositories.
- **An item is an aggregate root with `@Version` and its children** (augmentation, elementals, variables, pet),
  rewritten whole when one changed; for the hundreds of skill or quest rows of a character that is what the diff avoids.
  **The version is only on the item,** the only row that moves between aggregates.
  - Items of which only columns of their own changed go in one JDBC batch
    ([#421](https://github.com/l2nx/nx-l2/issues/421)), the one statement of ours: Spring Data took 106 round trips for
    100 items. The owner of a pet at play has 8 round trips in every save; if the database ever runs short, look here
    first.
  - A row in the database has a version of at least 1, so only an item created in memory (version 0) is inserted.
- **Items that move between loaded characters** move between their parts with their version. Of two saves in flight the
  stale one fails, rolls back and is made again: a window of delay, never a lost or doubled item.
- **The place of an item on the ground is a part of its row** ([#381](https://github.com/l2nx/nx-l2/issues/381)),
  written by whoever writes the item, so no crash finds it on the ground and in a bag, or in neither. The ground as an
  aggregate of its own lost seven whole items in one `kill -9`; joined to every drop, it would be compared whole each
  time.
  - **What a player lays down is always kept,** what a monster drops only with `l2nx.loot.ground.monster-loot-saved`, off out of the box
    ([#786](https://github.com/l2nx/nx-l2/issues/786)).
  - The dropper holds a dropped item while loaded, and the row is kept (owner `NULL`, `VOID`), so whoever picks it up
    makes a version-checked update.
  - A monster's drop is written after 30 s, since most are picked up sooner: a crash loses the fresher ones, a clean
    stop does not. Herbs are never written.
  - **`dropped_by` is the character that laid it down,** `NULL` for a monster. From it follow the lifetime, what a start
    without `l2nx.loot.ground.monster-loot-saved` deletes, and the limit of a character, which a new login would else get around. No
    reference, since what a deleted character has dropped lies on.
  - A start deletes the `VOID` rows without a place and what has run out meanwhile, then puts the rest back, 10,000 rows
    at a time. The time of a player's thing goes on, that of a monster's begins anew.
  - **No place** for what its own mechanic puts back (mercenary tickets, combat flags; it would come back twice,
    [#377](https://github.com/l2nx/nx-l2/issues/377)), for a cursed weapon, and for the drop of a monster in an
    instance. What a player drops in one comes back in the common world.
  - "An item with an owner has no place" is no constraint of the schema: it would take a second unique index paid by
    every write. The writes, their test and the crash test hold it.
- **A linked move** (`WriteBehind.move`) makes one group of everything a move between holders touched, saved in one
  synchronous commit and retried together; no member is saved alone meanwhile. A move of one holder links nothing.
- **No pass takes all members of a big group** ([#538](https://github.com/l2nx/nx-l2/issues/538)). With a database that
  does not answer, everybody who buys in a shop comes in through the treasury of the castle. Members are taken over
  several passes, 5 ms of every 20 for all groups (`l2nx.persistence.linked-share`), and a commit is handed back the
  same way.
  - **Each member is taken after the last move that touched it:** a move that touches one before the write begins joins
    with all it touches, and those already taken are taken again. So no save has one end of a move only.
  - From the first portion to the commit the members are in flight. A group that has taken each member four times over
    takes the rest in one pass, so it ends. The last saves take a group whole.
  - Not kept: the snapshot of a failed try. Finding who has not changed costs half of taking them all, and 2,500
    characters would hold about 100 MB through the pause.
- **The last saves of a stop wait for the moves timers still make:** one written later would delete the row of the loot
  without the gain of who picked it up. Pickups stop with them, or the auto-players would keep the stop waiting, and so
  do the things on the ground that vanish: the next start deletes what has run out.

### 4.3 Schedule and ordering

- **A window of 30 s per aggregate** (`write-behind-interval`), staggered by its id, each with a timer of its own. A
  walk over all once a second put 333 diffs into one pass at 10,000 characters, 40 to 195 ms (estimate); a global flush
  would be a load spike.
- **Work on thousands of unheld items waits for the database** (`WriteBehind.isBehind`): each item is a row of its own, and
  handed over faster than they are committed they would pile up without an end. What lies on the ground asks it before
  each portion that vanishes. Aggregates need no such question: a second change of one waits for its first save.
- **One write in flight per aggregate,** save or value transaction (§3.1). Different aggregates write in parallel.
- **The death of an epic boss is saved at once,** and so is what a player gets of its loot (`GrandBossManager`, `Loot`):
  with the window of 30 s a crash could keep one of the two without the other.
- **Every save waits for the disk** (`synchronous_commit=on` in the options of the connections, whatever the database is
  set to): the loop takes a row for stored once its commit is answered, and compares later changes with that.
  - What it costs, 10 connections and one save of two tables (`pgbench`, 4 cores, one run each): the disk of a CI runner
    6,800 saves a second instead of 9,850; a database 5 ms away 261 instead of 274, since seven round trips cost more than
    the disk. 10,000 characters that all change need 333. A slow disk was not measured.
  - Ten threads and 333 saves a second leave 30 ms for one, and a commit may wait for two writes of the disk: from about
    14 ms a write on the saves of 10,000 characters fall behind (calculated).
  - So a database 5 ms away carries about 7,800 characters, 8,200 without the wait (calculated). Such a server needs a
    longer window or more connections.
- **A character leaves memory only once its last save has committed** ([spec 010 D28](../010-mail/spec.md#1-decisions)).
- **The stop waits as long as saves succeed** ([#636](https://github.com/l2nx/nx-l2/issues/636)) and gives up after 60 s
  without a single commit (`l2nx.persistence.last-saves-stall-timeout`) or 140 s in all (`last-saves-timeout`). Without
  a commit nothing is gained by waiting; with them a slow disk is no reason to throw progress away. The last saves of
  10,000 characters took 8.1 s with 8 changed rows each and 24.9 s with 50 (one CI runner, one run each, without the
  diff on the loop).
  - From then on no save and no waiting group starts, so no move is written by one end. The windows start no save from
    the beginning of the stop on, since with 10,000 online one would always be running, and the last saves wait until
    none is. A save already in the database is waited for; a value transaction is not, it writes both ends or none.
  - The log names each holder of rows not known to be stored. The process ends with code 4, but not after a shutdown
    asked for in the game ([spec 002](../002-spring-boot-runtime.md#exit-codes)).
- **A loop that dies** writes no waiting group either. Not covered: an `Error` thrown in the middle of the move itself.
  The loop survives a `StackOverflowError` and a `LinkageError`, an `OutOfMemoryError` ends the process, and no code of
  ours throws another.
- **A crash loses at most one window of progress, never values;** the
  [crash test](../009-load-harness.md#91-crash-test-of-items-and-currency) checks the items. The platform sees saved
  state up to one window late, value operations at commit (§5).

### 4.4 Failures and metrics

- **While the database is away nobody tries to save** ([#841](https://github.com/l2nx/nx-l2/issues/841)). The first save that loses its
  connection or gets none says so (`AggregateWriter.isDatabaseAway`), and what is in the queue ends without asking for one.
  `WriteBehind` then takes no diff, a linked group and a last save ask again after their pause, a value transaction is
  refused. One question every 5 s finds out that the database is back; every aggregate is saved at the end of its own
  window, so not all of them in one pass. A save that was not tried needs no comparison with the stored rows.
  - The game goes on meanwhile, without a limit. A crash then loses all since the last commit, not one window.
- **A failed write rolls back whole and keeps the saved-rows;** the next window writes from memory again. A connection
  that stays silent fails by the driver's `socketTimeout`
  ([spec 006 §1](../006-database.md#1-one-database-a-schema-per-server)). An aggregate is never dropped, since that
  loses its data.
- **An update that finds no row fails like an optimistic lock** ([#632](https://github.com/l2nx/nx-l2/issues/632)).
  Spring Data does not look at the count for an entity without a version, and memory and database would differ without a
  word.
- **After a failure the next save compares with the database** and not with the saved-rows, in its own transaction: the
  failure may hide a commit that went through, and inserting the same rows would fail for ever.
  - **Memory wins** for every item the character holds. That is safe because a value transaction reaches memory before
    the next save, so memory is never behind the database. A row memory no longer holds and that was not destroyed has
    another holder now and is left alone.
  - The writer builds and compares the rows, not the loop: for a big group that stood the world still for seconds. It
    reads up to 200 characters or 10,000 rows at once ([#643](https://github.com/l2nx/nx-l2/issues/643)); one after
    another, 2,500 characters took 13 s. All are compared before the first is written, and rows are deleted last, since
    the row of an item takes the shortcuts to it along, of another member too.
  - Rejected: telling a certain rollback from an unknown outcome. The read covers both.
- **A destroyed item leaves a mark at its last holder** for as long as a row may exist. A save settles only the marks
  its own diff has seen; a reconciling save settles all it took. Members of a group reconcile together, all or none, and
  a new holder is saved with the former one (`WriteBehindThingsTest`, `LinkedMoveFlowsTest`).
- **A commit that ends late** ([#350](https://github.com/l2nx/nx-l2/issues/350)): the answer did not come, and the
  backend commits a minute later. A read before that misses an inserted item, and the late commit brings back what was
  used up. So every save first takes a transaction-level advisory lock on the id of each aggregate and unheld row it
  writes, in sorted order, and the next save waits for the end of the lost one, 5 s at most. The price is one or two
  short statements a save.
  - **An unheld item without a version** may have a row all the same. Used up meanwhile, it links a delete behind that
    write; taken by a character, it gets the version found.
  - **Across a restart** the start waits until the database has ended the transactions of our role that were open when
    it began (`EarlierWrites`), idle ones too, since their `COMMIT` may still be on the network
    (`idle_in_transaction_session_timeout` ends them after 60 s, nothing else bounds the wait).
  - Rejected: asking `pg_xact_status`, which needs the id of the transaction read in every save.
- **A refused value costs only itself** (`RefusedRows`). A save the database refuses twice for a value (SQLState class
  22 or 23) is written row by row with savepoints: all but the bad column, which stays as stored; a new row is left out.
  - An item keeps holder, place and count of memory together and falls back only in its attributes, and goes to the
    warehouse from a place the database refuses. So **the database never holds more of an item than memory**, nor of the
    points it was paid with.
  - A refusal is not final, since a foreign or unique key may only wait for the save of another aggregate; the next save
    tries again. It holds back neither a logout nor the stop. A row nobody holds is tried again when the item changes.
  - Each such save logs an ERROR with the values, and `l2nx.persistence.refused` counts it: a check before memory is
    missing. The last one before the character leaves is what it lost.
- **`l2nx.persistence.unsaved.age` is the signal that saves fail:** the age of the oldest change not committed. Beside
  it, by type of aggregate: `l2nx.persistence.save` (the transaction, by `outcome`), `l2nx.persistence.rows` (written,
  by `op`), `l2nx.persistence.diff` (what the loop does for a diff) and `l2nx.persistence.linked.members` (the size of a
  linked save, by `repeated`).
- **No JDBC on a loop thread** (`NO_JDBC_ON_LOOP_THREADS`): only in a lambda an off-loop runner takes, in a method
  marked `@StartupPass`, or in a type that runs off the loop by design. The rule cannot see which runner takes a lambda,
  so the integration tests count the statements of loop threads and expect none.

### 4.5 Executor and pool

**Writes run on Boot's `applicationTaskExecutor`,** shared with value transactions and queries, since the in-flight
registry already orders them. It has 10 threads, and the Hikari pool a connection for each of them and for the threads of
the lobby ([spec 006 §1](../006-database.md#1-one-database-a-schema-per-server),
[#104](https://github.com/l2nx/nx-l2/issues/104)): no game thread holds a connection.

### 4.6 The lobby

- **An entry does not stand behind the saves** (`EntryQueries`): the list of the characters, the load of the chosen one and the
  insert of a new one have four threads of their own. A load takes 25 queries and 6.5 ms for a character with 300 items
  and 600 skills; more threads hardly read faster (measured on 4 cores, with the database beside it: 273 a second with
  four, 341 with twelve).
- **Nobody waits without an end** (`LobbyQueries`): a client in that queue is disconnected when the database has answered
  nobody in it for 10 s. Counted from the choice, thousands who enter after a restart would be thrown out by a healthy
  database. Whoever waits for the save of its last exit has 10 s from the choice, and never gets the stored rows instead.
- The deletion of a character is a `BackgroundQueries` operation: it deletes an offline character, not an aggregate in
  memory.

### 4.7 World state off the loop

What a manager writes goes one of these ways, chosen by what memory holds
([#69](https://github.com/l2nx/nx-l2/issues/69)):

- **State held in memory is a world aggregate,** registered when the manager loads and never unregistered. What a move
  pays or buys (tax into a treasury, a clan's reputation, a lease) joins the running move (`WriteBehind.join`).
  - **One aggregate per entity a move or a value transaction may touch** (a clan; a castle, and beside it its siege, its
    manor and its mercenaries; a fort; a hall; an item auctioneer; a sale of a hall), since only one write per aggregate
    is admitted and unrelated clans would wait for each other. Every other manager is one aggregate for all its rows:
    nothing contends for it.
  - An entity keyed by static data gets a name-based UUID (`AggregateIds.named`), a key of the registries and never
    stored.
  - **The passes a period of the olympiad earns** are an aggregate of their own, stored in the commit that ends the
    period and removed in the one that puts the items into the bag, so nobody is paid twice or not at all
    ([#552](https://github.com/l2nx/nx-l2/issues/552)).
  - **Account premiums** are held in memory, since one is granted while its account is not loaded and a background write
    would race the load. The grant to an absent character carries an id (`grant_id`), so a write run again extends it
    once.
- **Items no loaded character holds** (clan warehouse, unloaded owner, ground) join the running move or get a linked
  save of their own row; never written on the loop.
- **A unique owner is checked at commit:** a castle, a fort or a hall is saved with the clan that loses it and the one
  that takes it (`Clan.saveWithResidence`), and the order of the rows is not fixed. A castle taken in the middle of a siege is saved
  with its siege too: the new owner, the fallen gates and the headquarters that go are one commit. So are the single bid of a clan and
  `clans_bid_fkey`.
- **A row whose key the database generates, or whose existence others depend on, is stored before memory shows it:** a
  clan, a crest, a couple, an announcement, an item auction. A creator who left meanwhile gets no clan, and the row is
  deleted again. A new clan's name and creator are reserved while the insert runs.
- **A dissolved clan leaves the write-behind once no save of it is in flight;** then its row goes, then its crests, and
  a start deletes crests nobody uses.
- **A deleted character leaves the memory of every manager** (`CharacterRowHolder`), or its rows would be saved again
  and fail on their foreign key in every window.
- **A loaded character's rows change in memory, an absent one's by `BackgroundQueries` under its in-flight mark**
  (`PlayerPersistenceManager.applyToCharacter`), so a selection waits for the write. A mark already in flight makes it
  decide again afterwards.
- **Rows memory never holds are written by `BackgroundQueries`** (diary entries, fights, petition feedback, unlocks):
  new keys nothing updates, so the order does not matter. A read that must see them waits for a mark of their own, never
  for the whole character.
  - **What a player paid for, earned or sent, and whose failure nobody is told of, is retried until it commits**
    (`runUntilCommitted`), so it is idempotent: the key is made before the first attempt and inserted
    `ON CONFLICT DO NOTHING`, or the write records what it applied. The row is fixed then too, references included, or a
    retry would store a handle's later owner. Only a failure that may pass or hide a commit is retried; any other is
    logged and given up, and never holds its readers. A write whose retry is still waiting when the server stops is
    given up too and logged as lost.
  - **When the player waits for the answer,** a failure is reported instead and the player tries again.
  - **The creation of a character is the exception** ([#843](https://github.com/l2nx/nx-l2/issues/843)): told as a failure, a commit whose answer was
    lost would leave a character without its first items. An insert whose failure may hide a commit is made again until the database answers, under the
    mark of the character and on the task executor. A taken name, a full account and a transaction that could not begin are told at once.
- **The daily reset** of offline characters is one such write under a mark a load waits for. The row records the day
  that lowered its counter (`daily_reset_on`), so a write or a day run twice lowers it once.
- **Punishments are rows written at once, though memory holds the active ones:** a later update needs the generated key,
  and ended ones stay in the table, which a diff would delete. A ban lives nowhere else and does not touch
  `access_level`, so one that ran out while the server was down is over. A start that cannot read the punishments fails.
- **The secondary password** is hashed and written off the loop while the session takes no input; the client gets its
  answer once it is stored ([spec 012 §3.7](../012-client-input.md)). The memos and favorites of the community board are
  read and written when asked ([spec 016](../016-community-board.md)).
- **What the server owns it answers from memory;** a query over data nobody holds (rankings, a lookup by name) runs in
  the background, and the client waits as for any reply.
- **The startup pass reads on the loop** ([execution.md §7.1](execution.md#71-work-routed-into-the-world-partition-e6)):
  nobody plays yet, and moving the reads would split constructors that arm timers.
- Rejected: **a write queue per manager,** which repeats what the write-behind gives, without the diff;
  **fire-and-forget writes of mutable rows,** where the older state can win.

## 5. Outbox

Events for the platform that follow from value operations are written in the same transaction and published after the
commit: neither lost after a commit nor sent for one rolled back. Mechanism:
[spec 013 §6](../013-l2nx-adapter.md#6-events).

## 6. Schema rules

- **Tables are owned by components,** with their migrations, named `{component}_{purpose}`.
- **No new entries in key-value tables;** existing keys move to typed tables when their feature is reworked. Flags that
  are only quest state may stay.
- **A missing value is `NULL`,** never an empty string (`CHECK (col <> '')`).
- **Outside writers never update the tables of an online character;** they send a command. A shop that inserts into
  `character_premium_items` for a loaded one would lose the rows, since a reconciling save (§4.4) deletes what memory
  does not hold.
- **A writer of a character's offline rows waits until the character is settled** (§3.1) and then decides online or
  offline again (`OfflineRows.whenSettled`):
  - value transactions of the mail wait only for the load, and are tried again after a pause
    ([spec 010 §3.4](../010-mail/spec.md#34-chronicle-spi));
  - the end of an item auction holds the winner until the outcome;
  - freight to somebody who is loading, or in memory without being in the world, is refused with
    `PLEASE_TRY_AGAIN_LATER`;
  - the lobby neither deletes nor restores a loaded character, whose save would overwrite the mark.
- **Whether a character is in the game is a column of its row,** written by its saves and by nothing else
  ([#482](https://github.com/l2nx/nx-l2/issues/482)): a write of its own was lost when the database did not answer. It
  is for readers outside the server and may be one window late; after a crash the start resets it.
- **What an account keeps has one instance per account** (`AccountState`: the points of the item mall and the
  hardware its client has reported), shared by all its loaded characters
  ([#206](https://github.com/l2nx/nx-l2/issues/206)). It leaves memory when no player holds it, no load pins it and it
  is saved: a load reads its snapshot off the loop, and a character released meanwhile saves after that read, so the
  build takes the live instance and not the stale snapshot. The secondary password has a table of its own
  (`account_secondary_passwords`), written at once by its feature and never loaded, so no stale copy exists.
