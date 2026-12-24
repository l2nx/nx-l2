# 003 — Engine core: identity and persistence

How game objects are identified, how values move without duplication, and how the rest of the state reaches
PostgreSQL. Part of [spec 003](spec.md). Database choice: [spec 001 §5.1](../001-project-design.md#51-database). Schemas, migrations and repositories:
[spec 006](../006-database.md).

## Summary

Every persistent object has a UUIDv7 key; the client sees short wire handles mapped to it (§1, §2). Items and adena
move only through value transactions: the partition reserves the items in memory, the persistence executor commits
the move and the ledger, the partition applies the outcome (§3). Everything else is saved write-behind: each
aggregate (a character, an account's variables) is taken on the loop and compared with its last committed rows every 30 s,
and only the difference is written off the loop through Spring Data JDBC in one transaction (§4). Platform events
leave through an outbox in the same transaction (§5). A character's rows have one writer at a time: the partition while the character is loaded, the database while
it is offline, and writers wait while it loads (§3.1, §6).

```mermaid
flowchart TB
    Loop["World loop (owns loaded characters)"] -->|"reserve, row-changes"| Exec["Persistence executor"]
    Exec -->|"commit move + ledger + outbox, saves"| DB[("PostgreSQL")]
    Exec -->|"outcome, loaded rows"| Loop
    DB -->|"outbox relay"| Platform["Adapter / Kafka"]
```

## 1. Persistent identity

- **Everything persistent is keyed by UUIDv7:** accounts (the login server's table gets a UUIDv7 key; game tables
  reference it instead of `account_name`), characters, clans, items, mail, value
  operations, ledger entries, and every component table row that needs its own key.
- **Why UUIDv7 and not a `BIGINT` sequence:**
  - generated in process, without a database round trip or block allocation, so an item can be created on the
    simulation thread (drop, craft);
  - unique across servers: merging worlds and transferring characters copy rows without renumbering the ledger and
    every reference;
  - time-ordered, so B-tree inserts stay local like a sequence's.

  The cost is 16 bytes instead of 8 per key, negligible at this database size.

- **Generation** is monotonic per RFC 9562 through an established library (`uuid-creator`); ids are never reused.
- **Introduced in the PostgreSQL baseline** (stage 3, migration step E2): the schema is written once with UUIDv7
  keys rather than migrated twice. This replaces the `int` character id in about sixty tables and in scripts, and the
  Mobius start-up scan that loads every used object id into a bit set.

- **Towards the platform** characters, clans, items and mails carry a second, numeric identity, since the platform's
  contracts name entities by `long` ([spec 013 §5](../013-l2nx-adapter.md#5-platform-id)).

## 2. Wire handles

The protocol carries object ids as 32-bit integers in every chronicle in scope (Interlude, High Five, Essence).
Persistent identity therefore never goes on the wire.

- **A wire handle** (`int`) is allocated when an object is loaded or spawned: a character at login, its items with
  it, an NPC at spawn. Packets, the partition registry and entity references use it.
- **One allocator per process,** shared by all partitions, so an entity keeps its handle across partitions.
- **Range** `0x10000000–0x7FFFFFFF` (about 1.88 billion), as the client expects.
- **Reuse after quarantine.** A released handle returns to the pool only after `handle-quarantine` (configurable,
  default 5 minutes), so a client still holding an old NPC's id cannot address a new object with it.
- **One object, one handle.** While two objects of one row exist, as after a value transaction whose outcome one side
  learns late, each has its own handle, given where an item is built from its row (`Item.restoreStored`). Both resolve
  to the UUID, the UUID resolves to the newer one, and each object releases only its own
  (`IdentityRegistry.renewHandle`).
- **An entity carries its own UUID** (`Player`, `Clan`, `Item.getPersistentId`), given once at its birth or read with
  its row. A save writes it as is: asked by handle, an entity whose handle another object released would get a second
  UUID, and with it a second row. A handle is resolved only for a reference to another entity (`References`), which
  fails when nobody has it.
- **What changes for stored references:** everything the server stores by object id (shortcuts, pet ↔ control item,
  item links in mail and auctions) stores the persistent UUID and resolves the handle on load.
- **To verify on the client before E2 ships:** whether the client keeps anything keyed by an item's object id across
  sessions (UI state, caches). A different handle on the next login must not break it.

## 3. Value transactions

A transfer of items or currency that writes rows no memory holds, or that delivers after a committed change (which
transfers these are, and why the others need none: §3.2):

1. the partition marks the involved items `pending`: they cannot be used, dropped, sold or transferred;
2. one PostgreSQL transaction on the persistence executor applies the transfer: conditional `UPDATE` of ownership
   (`WHERE owner = expected`), balances, ledger rows, outbox rows;
3. the result returns to the partition inbox; on commit the partition applies the change and confirms to the
   players; on failure it rolls back the `pending` marks and tells the players.

Duplication by "two save points" (one side saved, the other not, then a crash) is structurally impossible: there is
one save point.

- **Balance plus ledger:** stackable values (adena, stackable items) keep a balance with `CHECK (amount >= 0)`; every
  movement also writes an append-only ledger row in the same transaction. The balance serves reads; the ledger serves
  audit and lets a duplication be removed precisely instead of rolling the world back. A holder whose every entry and
  exit is a value transaction (a mail) has a ledger that sums to its live items; a destruction of such an item is a
  movement too ([spec 010 D22](../010-mail/spec.md#1-decisions)).
- **Idempotency:** every value transaction carries an `idempotency_key` (`idempotencyKey` in code), the platform's
  name for a business identity stable across retries. The partition creates it (UUIDv7) for a client action; a script
  or the platform passes its own. A committed transaction is recorded in `value_transactions` (its own `id`, the
  key under a unique constraint, type, subject); a repeated request with the same key is not executed again and
  answers `Replayed` with the recorded subject and its ledger rows, so the caller can bring an online character's
  memory to the committed state. The runner claims the key before executing, so a concurrent request
  with the same key waits for the first one and replays it instead of finding its items already moved.
- **Outcomes** return to the partition inbox: `Committed`, `Replayed`, `Refused` (a condition failed inside the
  transaction, nothing changed), `Failed` (an error before the commit, nothing changed; the partition releases its
  marks) or `Unknown` (the commit outcome is not known; the partition keeps its marks and resolves it by looking the
  key up). The lookup claims the key itself under a short lock timeout: the claim waits for a transaction still
  committing on a lost connection, conflicts when it committed (`Replayed`) and otherwise is rolled back (`Failed`: the
  original can no longer commit); no answer within the timeout is `Unknown` again.
- **Durability:** value transactions commit synchronously.
- **Runner:** `engine/core` `persistence` runs the transaction on Boot's task executor in a `TransactionTemplate` at
  `READ COMMITTED`, so a conditional `UPDATE` racing a committed one re-reads the row instead of failing to serialize;
  no own executor or pool. Meter `l2nx.value.transaction` (timer, tags `type`, `outcome`). Every retry after a pause
  (resolving `Unknown`, `runUntilAnswered`, a consumer's deferral) takes its pauses from spring-core `BackOff`
  (`ExponentialBackOff`) through one helper of this package: 1 s, doubled up to 5 s and no more. What waits holds
  characters, and a failed group keeps everybody they traded with: neither saved nor let in until it commits.
- **Background queries:** `BackgroundQueries` runs database work that moves no value on the same executor and hands
  the result to a loop. `run(query, resultLoop, onResult)` logs a failure and delivers nothing, for a caller that
  holds nothing until the answer; `run(query, resultLoop, onResult, onFailure)` delivers the failure (a query error or
  a task the executor refuses) to the loop, for a caller that holds state until the answer, such as character
  loading; `runAfter(pause, query, resultLoop, onResult)` runs a query once after a pause on the scheduler, for a
  retry that waits for state on the loop (mail for a loading character); `runUntilAnswered` reads what memory must
  follow after a commit again until the database answers ([#204](https://github.com/l2nx/nx-l2/issues/204)).

### 3.1 Online and offline sides

- **An online character's items are owned by the partition;** the database lags them until the next save. The
  transaction writes their absolute state taken from memory under an owner condition and the ledger records the
  delta.
- **Memory is saved before a transaction writes from it** ([#434](https://github.com/l2nx/nx-l2/issues/434)). A stack in memory may hold a change whose other end is not
  saved yet: a part dropped, given to the pet or put into the private warehouse, or taken from there. A move inside one character is no linked
  move (§4.3), so nothing else keeps its ends together, and a transaction that committed the stack alone would lose or double the
  part in a crash before the next save. So every transaction names its `holders()`, the aggregates it writes from memory, and
  `ValueTransactionSubmitter`, the only way to start one, holds them first (`AggregateHolds`): it marks all or none in flight, commits what
  they have not saved in one transaction, and starts the value transaction after that commit. The caller captures its rows in the same
  loop task as the save, so both see the same memory. The reserved stacks can only grow until the outcome, and what they
  took in is applied on top and goes with the next save. Nothing unsaved means no extra commit; for a character at play it is one diff and one synchronous commit per transaction. A holder in another write, or a save that failed, answers
  `busy` with nothing held. An ArchUnit rule (`ValueTransactionArchitectureTest`) refuses a transaction started elsewhere and an
  in-flight mark that game code takes itself, except for rows no memory holds. Rejected: writing the difference to the stored count, which cannot pay from what the database does not
  know yet, such as adena just taken from the warehouse.
- **An offline character's items are owned by the database:** the transaction changes them by delta under
  `CHECK (count >= 0)`, merging into an existing stack or inserting a row.
- **In-flight registry** (`InFlightAggregates`): an aggregate has at most one write in flight, a value transaction or
  a write-behind save (§4.3); a second value transaction is refused before it begins
  ([spec 010 D20](../010-mail/spec.md#1-decisions)). While a transaction is in flight for a character, the partition
  does not save the character and holds its world entry and logout until the outcome. The outcome
  handler ends the mark in `finally`, and the registry accessors check the loop owner. A save of the pre-commit memory would otherwise undo
  a committed move, and a login would load rows the commit is about to change.
- **Loading:** from the selection until `loadEnded` (the player built from its rows and handed to its session, or the
  load failed), `LoadedCharacters` marks the character loading
  ([execution.md §7.1](execution.md#71-work-routed-into-the-world-partition-e6)); building the player (`loaded()`)
  does not end the mark. Selections queued behind a running load re-enter `whenLoaded` one at a time: a queued
  selection that starts a load again leaves the ones behind it waiting for that load, in arrival order. Its rows
  are being read off the loop, so nobody may change them: a change after the read would be lost on the next save
  from memory, and a deleted item would come back. A loading character is neither online nor offline; every writer
  of its offline rows treats it as busy (§6). The in-flight registry does not cover this window: it holds a load for
  a transaction, not a transaction for a load ([#204](https://github.com/l2nx/nx-l2/issues/204)).
- **Settled:** a character is settled once it has entered the world or left memory. Between the build and world
  entry the player owns its rows but is not in the world, where the loop writers look, so they wait for the settled
  state, not for the build ([#206](https://github.com/l2nx/nx-l2/issues/206)). The same holds from the moment it leaves the world until its last save has
  committed ([#462](https://github.com/l2nx/nx-l2/issues/462)): a save repeated after a change of the rows would write them from memory over it. A waiting change holds no
  in-flight mark, so the release never waits for it; a last save that keeps failing holds up only the changes of that character.
- **Every character in memory is in `LoadedCharacters`,** whichever way it came there: selected, just created, or put into the world by the server
  itself at the start (offline traders and offline play) ([#437](https://github.com/l2nx/nx-l2/issues/437)). It stays there until its last save has committed. A selection waits for that, and the
  outcome of a value transaction finds the player there once it has left the world. `CharacterLoader` registers all three, and an ArchUnit
  rule (`LoadedCharacterArchitectureTest`) lets nobody else create a `Player`.
- **A change of two characters that moves no value,** such as the end of a friendship, takes the same hold without a value transaction: hold both, write the rows of both in one statement until it commits, let the memory of whoever is loaded
  follow, end the hold. Two characters in the world can be linked instead (§4.2). A row of a held character never goes into a linked save: the group would wait for the hold that only its own commit ends.
- **Pending marks** are checked in the mutating operations of the item containers, so every path that uses, drops,
  sells, destroys, equips or moves an item is covered, scripts included.
- **Awaited stacks:** a stackable template the target has no stack of at reservation is reserved too; a stack of it
  created meanwhile is not saved and merges into the committed row, so one stack exists in memory and in the database.
- **Unstored rows:** an item created after the last save travels with its whole row, and the transaction inserts it
  before moving it.
- **Apply after commit** changes memory without writing the database again, then releases the marks.

### 3.2 Which transfers are value transactions

A transfer is a value transaction when one of its sides is rows no memory holds, which a login may read meanwhile (an
offline character), or when it delivers after a change that already committed, so a crash between the two keeps one
of them. Every other transfer runs between holders in memory and is a linked move (§4.2): all its sides commit in one
transaction, retried together until it commits; a crash before the commit keeps neither side, after it both. Nothing
retries it from outside and nothing is delivered after its commit, so it needs no `idempotency_key` and no ledger.

| Transfer                                 | Mechanism                                                  | Why                                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| ---------------------------------------- | ---------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| exchange of two characters               | linked move                                                | both inventories in memory                                                                                                                                                                                                                                                                                                                                                                                                                                     |
| private store sell, buy, package sell    | linked move                                                | the seller is in memory, in offline trade too                                                                                                                                                                                                                                                                                                                                                                                                                  |
| private warehouse, freight withdraw      | one aggregate                                              | the inventory, the warehouse and the freight are parts of one character                                                                                                                                                                                                                                                                                                                                                                                        |
| clan warehouse deposit and withdraw      | linked move                                                | the clan warehouse is in memory; its rows join the move as unheld rows, and a whole row that moves to the character is one row whose owner the character's save changes                                                                                                                                                                                                                                                                                        |
| item auction bid and cancel              | linked move                                                | the adena and the bid row commit together                                                                                                                                                                                                                                                                                                                                                                                                                      |
| multisell, crafting, manufacture shop    | one aggregate, linked move for the shop price and the clan | ingredients, products, fame and PC points are the customer's, a clan reputation price is the clan aggregate's; the price moves between two characters in memory                                                                                                                                                                                                                                                                                                |
| mail                                     | value transaction                                          | [spec 010](../010-mail/spec.md)                                                                                                                                                                                                                                                                                                                                                                                                                                |
| freight send (`FREIGHT_SEND`)            | value transaction                                          | the receiver is another character of the account, offline: its rows were read on the loop when the packet came, and its selection waits only for its own in-flight mark, not for the sender's move. Selected while that move waits for its retry, it loads the old stack, and its next save reconciles with memory winning (§4.4), overwriting the merged freight; the value transaction's in-flight mark on the receiver holds the selection until the commit |
| item auction end (`ITEM_AUCTION_FINISH`) | value transaction                                          | the state `FINISHED` committed first and the item reached the winner's warehouse only with the winner's next save; a crash between them lost the item the winner had paid for, and nothing delivered it again                                                                                                                                                                                                                                                  |

- **Freight send** writes the receiver's `FREIGHT` rows by delta, merging a stackable item into its stack and
  checking the freight capacity in SQL, where a new adena stack takes a row like any other stack, the same count the
  packet makes for an online receiver; the packet refuses a count below 1 and an equipped item, which only an
  inventory row can leave; an online receiver's freight is taken from memory like any online side
  (§3.1). One path for both receivers: a linked move for an online receiver would be a second implementation of the
  same packet.
- **Item auction end** moves the state from `STARTED` to `FINISHED` under that condition and creates the item in
  the winner's warehouse in the same transaction, so a retry or a second finish is refused by the state and the item
  exists exactly when the auction is finished. An auction found `STARTED` past its end at load is finished by the
  same transaction. Bidding stops in memory before the transaction, so no bid changes the winner meanwhile; the
  finish waits until the winner is settled, holds it in flight, and is tried again after a pause (`ScheduledRetry`)
  while the winner is in another write or the transaction failed.
- **A test of a save allows no failed save** but the one it makes fail itself: it counts them and expects none. The next try
  reconciles with the database and puts the rows right, so the end is as it should be although the save was wrong. Six
  cases of `HeldAgainTest` were green like that without the code they were written for.
- **Each linked-move transfer is pinned by a test of its own flow:** a failed write leaves every side at its
  committed state and the retry commits all of them, so the move neither loses nor duplicates an item.
- **Rejected:** every transfer on value transactions (the first E3 plan). Where a linked move already commits all
  sides at once, the key and the ledger would be the only gain, at the cost of a reservation, an apply after commit
  and a refusal path per flow (mail alone is 86 files).

Consumers of the runner: mail ([spec 010 §3.5](../010-mail/spec.md#35-value-transaction-runner-enginecore-persistence)),
freight send and the item auction end. They share the chronicle's item reservation (loop) and item row moves
(transaction) taken out of mail's implementation.

### 3.3 Castle treasury and manor payments

**Threat model.** The attacker is a player with a clan privilege of the castle (vault or manor), or any player where a
dialog has an input field: everything typed into a dialog or sent in a packet is theirs, any sign and size, repeated
entries included. Out of scope: a changed database, a GM.

- **The sign is not a direction** ([#320](https://github.com/l2nx/nx-l2/issues/320)). `Castle` has `deposit` and
  `withdraw`, and `depositTax` for taxes shared with Aden or Rune; each takes a non-negative amount. `withdraw`
  answers whether the treasury paid, and what is bought happens only then. The tax is 0 to 100. What a player typed or
  sent is checked before and refused with an answer to the player; the methods throw on a bad value, so a check missed
  in our own code fails instead of creating adena. Rejected: checks at the callers only, which is how the hole
  appeared.
- **A player's own adena is never cut at the limit.** A deposit the treasury cannot hold and a withdrawal the player
  cannot hold are refused before the move. Income of the castle above the limit is cut: taxes, sold seeds, the refund
  of unsold crops, the fee of a contracted fort. Refusing it instead would stop the buyers of a whole town because one
  treasury is full; the log says how much was cut.
- **Goods are taken before anything is given for them.** A crop leaves the seller before the castle's stock goes down
  and before the reward, so a request that names one item twice moves it once.
- **The manor is paid when its period starts** ([#321](https://github.com/l2nx/nx-l2/issues/321)): for each castle the
  delivery of the crops, the refund of the unsold ones, the payment of the new period and the change of the period are
  one move, so a running period is always a paid one. A castle that cannot pay the whole plan starts the period
  without a manor: nothing is bought, nothing is refunded later, and the clan leader is told that the funds are short.
  The approval, hours earlier, only checks: with too little money, the refund still to come included, or too little
  warehouse room the plan is dropped and the leader is told. Rejected: payment at the approval, as before, since a
  server that is down at the approval or at the start of the period then refunds an unpaid period or takes the money
  twice.
- **A period changes once, also over a crash or a stop.** `castle_states.manor_period_started_at` holds the scheduled
  moment of the last change and commits in the same move, so after a crash the change is there whole or not at all.
  The start of the server makes a change whose moment passed meanwhile, once, however many were missed; a castle that
  never had a period takes the last scheduled moment without a change. If our own code throws in the middle, the
  castle keeps the new moment and an empty period and the error is logged with what is left to settle: a lost manor
  day is repaired by hand, a payment or a delivery made twice is not. Rejected: a stored "paid" flag, a second state
  to keep in step, which also says nothing about a missed change.
- **A plan belongs to the clan that made it.** When a castle passes to another clan its next plan is dropped, since
  the new owner's treasury would pay it; the running period is paid and stays.
- **The next period's plan is a copy** of the current one, not the same objects, so sales of the current period do not
  change it.
- **The manager accepts a plan whole or not at all.** `CastleManorManager` refuses a plan that names a crop or seed
  twice, names one of another castle's manor, or holds an amount, a price or a kind of reward outside the seed data;
  the stored plan stays and the player gets an answer. An empty plan is a plan: it cancels the stored one. The rule is
  not in the packets, which change with the client protocol.
- **From the framework:** PostgreSQL refuses a negative treasury, a tax outside 0 to 100, a wrong reward kind and a
  repeated crop (`CHECK` and primary keys of the castle tables), but only at the save, after the goods are handed out,
  and what it refuses is lost with the next restart (§4.4). The rule therefore sits in the operation; the constraints stay as the last line.

### 3.4 Clan hall sales, festival bonus and single moves

Threat model as in §3.3: any clan member, everything typed or sent.

- **Who may trade with the clan's money** ([#324](https://github.com/l2nx/nx-l2/issues/324)). Every command of the
  auctioneer that spends, returns or risks money of the clan warehouse needs the hall auction privilege, and
  `ClanHallAuction` checks it itself with the other conditions of a bid: clan level 2, no hall of its own, no bid at
  another sale. A dialog the player opened earlier proves nothing.
- **Adena that does not fit moves nowhere.** A stack of adena is cut at `MaxAdena`, so whoever pays asks
  `ItemContainer.hasRoomForAdena` of the receiver before anything is taken, and is told when there is none.
- **A sale has a positive starting price and lasts 1, 3 or 7 days,** as the client dialog offers. A bid is at least
  the starting price and above the highest one.
- **A clan owes the difference to its own bid** ([#325](https://github.com/l2nx/nx-l2/issues/325)), whether it still
  leads or was outbid, and the bid is recorded only when the warehouse paid. The stored bid is therefore always what
  the clan has deposited.
- **Every deposit comes back once.** The winner's bid pays the hall; each other bidder gets its bid less the 10% tax
  the client text announces, at the end and when the seller cancels, also one that owns another hall by then. A sale
  that ends without a buyer's fault, since its seller was dissolved, lost the hall or an admin gave the hall away,
  refunds in full. A bid the clan cancels itself stays until the clan warehouse can take all of it back. The other
  refunds cannot be refused, so what the warehouse cannot hold above the adena limit goes to the clan leader by system
  mail, sent only once the refund is committed: no failure returns a bid twice. A stop of the server between the two
  loses the rest, and a line in the log names the hall, the clan and both amounts.
- **A hall has one sale.** Whatever frees a hall ends its running sale before the NPC sale starts, at one place,
  `ClanHallAuctionManager.initNPC`. A hall counts as paid only when the clan warehouse gave the fee; a fee of zero in
  the data is paid, since a warehouse refuses to take zero.
- **The end is scheduled when the sale is stored** and at each start of the server; a sale whose end passed during a
  stop ends at the start.
- **The festival bonus is claimed once** ([#326](https://github.com/l2nx/nx-l2/issues/326)). Paid are the parties of
  the winning cabal, as the bonus is its prize, and nobody on a tie. A member gets the rest of the pool divided by the
  members who have not claimed, so the shares are equal, the last claim empties the pool and the remainder of the
  division goes to it; a share of zero is a claim too, otherwise the rest could never be paid. The ancient adena, the
  pool and the claim (`seven_signs_festival_scores.paid_member_ids`) are one move. Rejected: a share of the full pool,
  which needs the pool's first size stored as well.
- **An item changes its place in one move, whoever moves it** ([#328](https://github.com/l2nx/nx-l2/issues/328)): a
  pickup by a pet links a ground item somebody held like a pickup by its owner (a fresh monster drop has no holder and
  no row, and a move for it would diff the whole party for nothing, whoever picks it up; a cursed weapon is the
  exception, its row keeps the karma of its holder), and an item mall purchase takes the points, gives the items and
  records the purchase together, retried together until it commits. What refers to an item over a restart stores its
  UUID, never the wire handle: the certification books.
- **The siege of a fort survives a stop before its hour, not one in its middle**
  ([#527](https://github.com/l2nx/nx-l2/issues/527)). Clans whose hour passed while the server was down get a new one
  an hour after the start, or after the territory war it would run into. A siege already begun ends with the stop and
  its fee is not returned: begun again from the start it would give the winner a second siege and the losers a second
  attempt.
- **From the framework:** PostgreSQL refuses a starting price or a bid that is not positive and a second bid of a clan
  (`CHECK`, `UNIQUE`), only at the save; see §3.3.

## 4. Write-behind

Everything that is not a value transfer: position, experience, HP and MP, effects, skills, quest progress, settings.
It is saved by aggregate on a window: what memory holds is compared with what was last committed, and only the
difference is written, by the task executor through Spring Data JDBC repositories in one transaction ([#69](https://github.com/l2nx/nx-l2/issues/69),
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

- **An aggregate** (`Aggregate`) is a UUIDv7 entity saved as a whole, with its own window: a character, the variables
  of a game account. Every persisted row has exactly one owner aggregate at a time.
- **An aggregate part** (`AggregatePart<K, R>`) is one table of an aggregate: `Map<K, R> rows()` of immutable records
  keyed by the row's key, each record a Spring Data JDBC entity of that table (§4.2). A part belongs to the slice that owns its table (§6, E10); the aggregate lists its parts
  in parent-to-child order of their foreign keys.
- **Class-dependent parts hold every class of the character** (skills, shortcuts, henna, skill reuse saves): the load
  reads the rows of all subclasses, and a class change switches the active set without a query. Cost: up to four sets
  in memory instead of one.
- **Pet data belongs to its control item:** the `pets` row and the pet's skill saves are children of the control
  item (§4.2), held by the character that owns the item now, loaded with it and moved with the item. Pet items are stored
  under the master's id and are the master's items. Nothing about a pet is read on the loop when it is summoned.
- **Items reserved by a value transaction** (`pending`, §3) are in `rows()` like any other: the save before their transaction (§3.1)
  needs them, and no other save of the character runs until the outcome.
- **Game-time state is stored without game-time instants,** since game time restarts with the process:
  - effects store their remaining duration and tick phase and stand still while the player is offline
    ([effects.md §9](effects.md#9-persistence));
  - cooldowns of skills and items store the wall-clock instant they end, so offline time counts; on load the
    remaining part becomes a game-time deadline.

### 4.2 Change detection

- **Saved-rows** (`SavedRows`) are the last committed copy of each part. The rows the load read become the first
  saved-rows; the same record type is read and written.
- **Row-changes** (`RowChanges<K, R>`) are the keyed difference of `rows()` against the saved-rows: a new or changed key
  is an upsert, a key that disappeared is a delete. A new item is a new key. An empty difference opens no transaction.
  The records are immutable, so the write off the loop reads the same frozen rows the diff saw.
- **Who compares** (`PartDiff`): the loop does for the small parts, whose rows it builds anyway, so a save with nothing to
  write ends there. A part taken as a snapshot is compared by the writer: its rows are most of a character, and a
  linked group has many of them. The saved-rows are lent to the writer meanwhile. The loop
  changes them in place only when it takes the answer; rows committed elsewhere in between go into a copy
  (`committedElsewhere`).
- **An unchanged item is compared, not rebuilt.** The diff asks what an item stores whether it still equals the saved row,
  field by field, and gets that row back if it does (`ItemRow.isStoredAs`); only a changed item builds a new one. It
  stays an exact comparison with no mark to forget, and a test over the components of `ItemEntity` fails when a column is
  left out of it.
- **A part is taken as a snapshot** (`Snapshot`): on the loop references to values that never change, off the loop the
  rows built from them. What a snapshot refers to is replaced by a change, never changed itself, so the writer reads the
  moment the loop took while the game goes on. `SnapshotRules` holds each of them to final fields of values all the way
  down, and a test of each changes the character before the rows are built. Items, skills, shortcuts and macros are taken
  this way; the small parts still build their rows on the loop.
- **The snapshot of the items goes with the commit** ([#579](https://github.com/l2nx/nx-l2/issues/579)). The answer hands the versions back to the items
  and nobody needs it any more; after a failed save it stays until the next one. Kept for as long as the character plays, it took a sixth of the memory
  of an item. A loaded item takes 619 bytes, measured with 100 items per player. That is the number to compare with: with 1,000 it is 677, as the tables
  of the maps are filled less at that size.
- **The same reference is the same part** ([#340](https://github.com/l2nx/nx-l2/issues/340)). A part may name its state: an immutable value that every
  change replaces whole. While it is the instance of the last commit, no row is built. It is no dirty flag: the reference is the
  state, there is nothing to forget to mark. A part without a state compares its rows as described above.
  - The state travels with the changes of a save and becomes the committed one with them, not when the diff is taken: the part is
    also asked for its changes while a save runs, and memory may be newer than the rows being written.
  - Rows written by a value transaction forget the state, so the next save compares the rows again.
  - **Items:** what is stored of an item is one immutable value (`ItemRow`: owner, place, count, elements, variables, pet, place on
    the ground), which `Item.store` alone replaces; the version stays outside, as every save changes it. The state of the items part is
    the list of these values, the same list while each of them is the instance the last save saw. An item destroyed since then always
    asks for the full comparison: one that came and went in between is in no list, but its row has to go.
  - The learned skills (`LearnedSkills`), the macros and the shortcuts are one value each. A shortcut of an item is there
    only while the item is in the bag, in every class of the character: kept longer, it would lose its row without a change of
    its own. The small parts follow; quests once the
    scripts no longer change `QuestState` in place. The target is at most 50 µs for a character with nothing changed.
  - Measured 2026-12-22, before and after on one CI runner (`CharacterDiffBenchmark`, 1,000 items, 800 skills): items 276 → 17 µs
    with nothing changed and 278 → 87 µs with one item changed; skills and macros 55 → 0.05 µs. A change of a count costs
    15 ns and 80 bytes instead of 2 ns.
  - Rejected: a state that also names the items that changed, 19 µs with one changed. At 10,000 players it would save 2% of the
    loop more, for two hand-written walks over the lists where one item overlooked is a lost write.
- **Saved-rows change only after a commit.** A failed write leaves them as they were, so the next diff finds the same
  changes again: no retry of its own. A value transaction that commits replaces the saved-rows of the rows it wrote,
  so the next diff neither writes them again nor reverts them.
- **No dirty flags:** `storedInDb`, `existsInDb`, `lastChange` of items and the `changed` / `deleted` fields of
  `AbstractVariables` go away; every mutation path is covered by the diff without remembering to mark anything.
- **Spring Data JDBC writes the rows,** all parts of one save in one `TransactionTemplate`, parents before children
  on insert and update, children before parents on delete.
  - **A row that never leaves its aggregate** (skills, quests, shortcuts and the other character tables) maps to one
    entity: an immutable record with `@Table`, `@Id` (`@Embedded` where the key is composite), no version. The diff
    knows a new key from a changed one, so the part writes through `JdbcAggregateTemplate` `insertAll`, `updateAll`
    and `deleteAll`; the in-flight registry already keeps a second writer out.
  - **An item is a Spring Data JDBC aggregate root** with its children as collections: augmentation, elementals,
    variables, and for a pet's control item the `pets` row with the pet's skill saves. `@Version` on the root lives
    in the `Item` object, as in JPA, and the loop writes the committed version back into it; every
    save checks it. An item whose count, place or another column of its own has changed is written alone, all of a save in one JDBC batch
    ([#421](https://github.com/l2nx/nx-l2/issues/421)): the one statement of ours here, since Spring Data updates a root with a version one by one and clears every table beside it
    first, 106 round trips for 100 items. An item whose children have changed goes through Spring Data, which rewrites them whole (a few rows per item): enchanting with an element or
    a pet at play, a row or two of a save. The owner of a pet in the world has one in every save, 8 round trips instead of 1: if the database ever runs short, look here first. The writer knows it from the saved row that each changed one replaces (`PartWriter.update(rows, replaced)`). Every `items` row in
    the database has a version of at least 1 (column default 1, also for rows inserted by plain SQL such as mail and
    freight), so any item loaded from the database is an existing entity: its save is a version-checked update, and
    only an item created in memory (version 0) is inserted.
  - **A dropped item stays held by its dropper** while the dropper is loaded, written as owner `NULL`, location
    `VOID`; the row is kept, not deleted, so the character who picks the item up writes it with a version-checked
    update.
  - **Where an item lies is a part of its row** ([#381](https://github.com/l2nx/nx-l2/issues/381)): with
    `SaveDroppedItem` an item on the ground has a `ground_items` child (place, drop time, protection), written with the
    item by whoever writes the item, so no crash finds it on the ground and in a bag, or in neither. A start puts the
    items with a place back and deletes the other `VOID` rows; with saving off it deletes them all. Before, the ground
    was an aggregate with copies of the items: one `kill -9` in the crash test cost seven whole items, dropped but not
    yet copied. Rejected: joining that aggregate to every drop and pickup, which compares the whole ground each time.
  - **Without a holder** (a monster's drop, or the dropper has left) the item is an unheld row. A monster's drop is
    written once it has lain for 30 s, since most are picked up sooner and never reach the database; a crash loses the
    fresher ones, a clean stop writes them. Herbs are never written, they are gone within a minute. A pickup joins the row to its move, so it waits for a first write still
    running and takes its version.
  - **The last saves of a stop wait for the moves timers make meanwhile,** as the characters are unregistered next and a
    move written after that would delete the row of the loot without the picker's gain. Pickups stop with the last
    saves, or the auto-players would keep the stop waiting.
  - **No place** for what nobody dropped, a mercenary ticket or a combat flag: its own mechanic puts it back, so it
    would come back twice ([#377](https://github.com/l2nx/nx-l2/issues/377)). None for a cursed weapon: it is gone
    after a restart and free to appear with a monster again. None for what a monster drops in an instance, as the
    instance does not survive a restart either; what a player drops in one is his property and comes back in the common
    world, at the same coordinates.
  - **"An item with an owner has no place" is not a constraint of the schema.** A foreign key could say it only over
    `(id, location)`, a second unique index paid by every write of an item. The writes, their test and the crash test
    hold the rule.
- **Items move between aggregates** when one changes owner between loaded characters (trade, warehouse, drop and
  pickup): the giver's part drops it from its current and saved rows, the receiver's part gains it as current with
  its version. Two saves of the moved item in flight at once cannot both win: the stale one fails with
  `OptimisticLockingFailureException`, rolls back, and the next window diffs memory again, where the item is no
  longer the giver's. The cost is one window of delay for that aggregate, never a lost or duplicated item.
- **A linked move** (`WriteBehind.move`) links the aggregates and the unheld rows a move between holders touched (a
  clan warehouse row, a bid row) into one group, saved in one synchronous-commit transaction before their windows and
  retried together; no member is saved alone meanwhile, so a crash keeps both ends of the move or neither. A move
  that touched one holder and no unheld row links nothing and waits for that aggregate's window.
- **No pass takes all members of a big linked group** ([#538](https://github.com/l2nx/nx-l2/issues/538)). A group is as big as what its members trade while it waits for the database: with one
  that does not answer, everybody who buys in a shop comes in through the treasury of the castle. So its members are taken over several passes, 5 ms of every 20 for all groups together
  (`l2nx.persistence.linked-share`; one member a group in any case), and a commit is handed back to them the same way. Left in one pass, at the start and at the end of the write, are the
  marks and the lists of the group.
  - **Each member is taken after the last move that touched it.** A move that touches a member before the write begins joins the group with all it touches, and those already taken are
    taken again. So no save has one end of a move only. It rests on nothing but the link that every move between holders makes anyway.
  - What a member does alone after it is taken belongs to the next save, as during a write. From the first portion to the commit the members are in flight: a value transaction is refused, a logout waits.
  - **It ends.** After the first round only those are left whom a move has touched meanwhile, or all of them again when a group that failed has joined. Members would have to move faster than they are taken, about 75 in 20 ms for characters with 1,000 items;
    a group that has taken each of its members four times over takes the rest in one pass, as long as that is.
  - The last saves, at a stop or after the death of the loop, take a group whole, and a commit that is still being handed back reaches the rest of its members first.
  - Not kept: the snapshot of a failed try for the next one. To find out who has not changed costs half of taking them all, and the snapshots of 2,500 characters with 1,000 items would hold about 100 MB through the pause.

### 4.3 Schedule and ordering

- **Window 30 s per aggregate** (`write-behind-interval`, configurable), staggered by an offset from the aggregate's
  id so saves spread evenly. Each aggregate has its own entry on the loop's game timer queue: at 10,000 characters
  about 333 windows end per second, a few in every pass, and `deadline-budget` bounds the pass. A walk over all
  aggregates once a second put all 333 diffs into one pass, estimated at 40 to 195 ms. Characters who log in together
  save apart, since the offset comes from the random part of the id.
- **One write in flight per aggregate** (`InFlightAggregates`, the in-flight registry of §3.1 generalized from
  characters): a save and a value transaction share it, and a value transaction occupies every aggregate it touches.
  An aggregate whose window ends while it is in flight is asked again a second later, a member of a linked move starts
  its whole group. Different aggregates write in parallel.
- **Commit mode:** a periodic save runs `SET LOCAL synchronous_commit = off`, so a PostgreSQL crash may lose a fraction
  of a second of them; logout, unload and shutdown saves commit synchronously. Values are not affected: value
  transactions always commit synchronously (§3).
- **Logout and unload** save before the character leaves memory; a failed save keeps it loaded and is retried by
  `ScheduledRetry` ([spec 010 D28](../010-mail/spec.md#1-decisions)).
- **Shutdown waits until every aggregate is saved,** retrying failures through `ScheduledRetry`, for as long as saves succeed
  (spec 002 stop order: engine stop saves players). It gives up ([#636](https://github.com/l2nx/nx-l2/issues/636)) after 60 s without a single commit
  (`l2nx.persistence.last-saves-stall-timeout`) and after 140 s in all (`last-saves-timeout`), counted from the first wait of the stop: the loads, the value
  transactions in flight, the saves, and the writes the shutdown starts itself.
  - From then on no save begins and no waiting group starts, so no move is written by one end. A save that is in the database is waited for up to the 140 s. A value
    transaction is not: it writes both its ends or none, and with the database away it is tried again without end.
  - The windows start no save from the beginning of the stop on: with 10,000 online one of them would always be running, and the last saves wait until none is.
  - The log names each holder of rows not known to be stored, with tables, keys and the last failure, and says "the outcome is unknown" of one the database has not
    answered or whose connection was lost. The process ends with code 4, on SIGTERM too, but not after a shutdown asked for in the game ([spec 002](../002-spring-boot-runtime.md#exit-codes)).
  - Measured for the numbers: the last saves of 10,000 characters took 8.1 s with 8 changed rows each and 24.9 s with 50 (one CI runner, PostgreSQL beside it with fsync on,
    10 connections, one run each), without the comparison on the loop, about 3 s more by the benchmark. Without a commit nothing is gained by waiting; with them
    a slow disk is no reason to throw progress away.
- **A loop that dies** starts what can start and writes no waiting group, so both ends of a move stay as they were. One case is not covered: an `Error` thrown in the middle of the
  move itself. The loop survives a `StackOverflowError` and a `LinkageError`, and an `OutOfMemoryError` ends the process at once; no code of ours throws another.
- **A crash loses at most one window** of progress, never values; the [crash test](../009-load-harness.md#91-crash-test-of-items-and-currency) checks the items.
- **Change capture lags by the window.** The adapter's change capture reads the database, so the platform sees
  write-behind state up to one window late; value operations reach it at commit through the outbox (§5).

### 4.4 Failures and metrics

- **A failed write** (database down, lost connection, constraint violation, optimistic lock) rolls the transaction
  back whole, keeps the saved-rows and ends the in-flight mark; the next window writes from memory again. An optimistic
  lock failure is a moved row, logged at `WARN`; any other failure is logged at `ERROR`. A connection that stays silent
  for the driver's `socketTimeout` ([spec 006 §1](../006-database.md#1-one-database-a-schema-per-server)) fails the
  same way, so no write is in flight without a limit.
- **An update that finds no row fails like an optimistic lock** ([#632](https://github.com/l2nx/nx-l2/issues/632)), and the log names the table and the key.
  Spring Data does not look at the number of changed rows of an entity without a version, so memory and database would differ from then on without a word.
  The next save compares with the database and inserts the row.
- **Reconciliation after a failure.** A failure may hide a commit that went through (the connection dropped after
  `COMMIT`), and then the saved-rows lag the database: an insert of the same rows would fail on the key in every
  window. So the next save of an aggregate that failed reads its rows from the database first, in the write's own
  transaction through the same repositories, and diffs memory against them instead of the saved-rows. For items the
  read covers the character's own rows and the ids its memory holds (a `VOID` row has no owner). Memory wins for
  every item the character holds: the database version goes into the live `Item` and the row is overwritten with
  memory. That is safe because the in-flight mark makes a value transaction's apply reach memory before the next
  save, so a holder's memory is never behind the database. A row of the character that memory no longer holds and
  that was not destroyed has another holder now and is released, with no write. After a committed save the diff
  runs against the saved-rows again. The loop only takes the snapshots: the writer builds the rows, compares them, and
  once they are written puts together the next saved-rows, which the loop swaps in. A failure makes every row of every
  member of a linked group a row to compare, and on the loop that stood the world still for seconds. A group reads each table of its characters
  once for up to 200 of them or 10,000 rows (`StoredTable`, [#643](https://github.com/l2nx/nx-l2/issues/643)): one after another, 2,500 characters took 13 s. All members are compared before
  the first of them is written, and rows are deleted last of all, since the row of an item takes the shortcuts to it along, of another member too. Telling a certain rollback from an unknown outcome is not attempted: the read
  covers both, and it runs only after a failure. A commit still running at the read
  is the next point. The other two write paths have the same case: a value transaction
  answers `Unknown` and is resolved by its key (§3), and `runUntilCommitted` repeats an idempotent write (§4.7). Tests:
  `WriteBehindTest` (`save_shouldDiffAgainstTheDatabaseRows_whenTheLastSaveFailed`), `JdbcValueTransactionsTest`
  (`submit_shouldReportUnknown_whenTheCommitFails`,
  `lookup_shouldReplayAfterTheCommit_whenAnotherTransactionHoldsTheKey`), `BackgroundQueriesTest`
  (`runUntilCommitted_shouldWriteAgainAfterAPause_whenTheFailureMayPassOrHideACommit`). A permanent failure (a bug)
  repeats every window with a counted failure until it is fixed; the aggregate is never dropped, since dropping it
  loses its data.
- **What a save settles of the destroyed items.** A destroyed item leaves a mark at its last holder, whose save deletes
  the row. A mark lives as long as a row may exist:
  - A save settles only the marks its own diff has seen; a later one waits for the next save.
  - After a reconciling save every mark it took is settled, whether it deleted the row or found none, and an item still
    alive (sold to a merchant, who gives it back) forgets the version of that row.
  - Members of a group and of a hold reconcile together, all or none.
  - A new holder is saved with the former one. An item whose row still waits for its write links whoever takes it to that
    write, wherever it is taken from (`Item.setHolder`).

  Tests: `WriteBehindThingsTest`, random orders of moves, uses, sales and saves that fail or lose their answer;
  `LinkedMoveFlowsTest` on the containers of the game.
- **A commit that ends late** ([#350](https://github.com/l2nx/nx-l2/issues/350)). A failure may also hide a commit still
  running: the answer did not come, the connection was closed, and the backend commits a minute later. A read before that
  misses an inserted item, and the late commit brings back what the player already used up. So every save first takes a
  transaction-level advisory lock on the id of each aggregate and each unheld row it writes (`pg_advisory_xact_lock`, keys
  sorted), and the next save waits for the end of the lost one before it reads. The wait is bounded by `lock_timeout`
  5 s, as in the value lookup (§3), so a stuck transaction holds one more connection for seconds, not a minute; the save
  fails and is retried. The cost is one
  short statement for a periodic save and two for a synchronous one.
  - **An unheld item with no version yet** may have a row all the same: its first write is still running or its answer was
    lost. Used up meanwhile, it links a delete behind that write, and the retry looks the row up by id; taken by a
    character meanwhile, it gets the version found, so its holder's save updates or deletes the row. The retry deletes the
    row itself when that holder has used the item up or sold it already.
  - **Across a restart** no lock helps the loads, since the managers and the character loader read without a save. The
    start waits instead until the database has ended the transactions of our role that were open when it began
    (`EarlierWrites`), value transactions included. An idle one counts too, since its `COMMIT` may still be on the network;
    `idle_in_transaction_session_timeout` ends it after 60 s at most. The bean runs while the context is built, and
    every load belongs to a later lifecycle phase.
  - Rejected: telling a rollback from a lost answer (a driver error does not say which), and asking `pg_xact_status`
    for the id of the lost transaction (the id must be read in every save, and the poll is our own code).
- **Meters** (Micrometer, tag `aggregate` = type): `l2nx.persistence.save` (timer of the transaction, tag
  `outcome`), `l2nx.persistence.rows` (counter, tag `op` = `upsert` | `delete`), `l2nx.persistence.diff` (timer of what
  the loop does for a diff: the snapshots and the small parts) and `l2nx.persistence.unsaved.age` (gauge: age of the oldest change not yet committed, the
  signal that saves fail). `l2nx.persistence.linked.members` (histogram, tag `repeated`) counts the aggregates of a linked
  save. `l2nx.persistence.refused` (counter, tags `table` and `constraint`) counts repeated saves the
  database refused for a value in them: a check before memory is missing.
- **A refused value costs only itself** (`RefusedRows`). A save that fails is repeated against the rows of the database; refused
  again for a value (SQLState class 22 or 23), it is written row by row with a savepoint for each.
  - Of a refused row all is written but the bad column, which stays as stored; with more of them each column the database takes
    (`LesserRow`). Columns one constraint ties together then stay as stored. A new row has nothing to fall back to and is left
    out.
  - An item keeps its holder, place and count of memory together and falls back only in its attributes; from a place the
    database refuses it goes to the warehouse of its owner, new or not. An item with a count no item may have loses its row. So
    **the database never holds more of an item than memory**, nor of the points or the treasury it was paid with.
  - A refusal is not final: the next save of the aggregate compares with the database and tries again, for a foreign or a unique
    key may only wait for the save of another aggregate. It holds back neither a logout nor the stop of the server. A row nobody
    holds (clan warehouse, ground) has no next save of its own: its bad value is tried again when the item changes.
  - A constraint deferred to the commit names no row there, so the save is tried once more with that constraint checked at
    each row.
  - Each such save logs an ERROR with the values: the last one before the character leaves is what it lost.
- **No JDBC on a partition thread.** A synchronous query on a loop thread is a defect. The ArchUnit rule
  `NO_JDBC_ON_LOOP_THREADS` (`LoopSideJdbcRules`, `chronicles/high-five/boot`) lets game code call the database only
  inside a lambda, which an off-loop runner takes (`BackgroundQueries`, a part writer or reader, a value transaction,
  `applyToCharacter`), in a method marked `@StartupPass` (it runs only in the startup pass, before the game port
  opens, so its reads stall nobody), or in a type that runs off the loop by design (listed in the rule with its
  reason). The rule cannot see which runner a lambda is handed to; the integration tests of the off-loop flows count
  the statements of loop threads with a test probe and expect none. The E0 run of 2026-12-21 measured no JDBC on the
  world loop after the startup pass in seeding, `load-crowd-pvp` and `load-login-storm`, after which the meter that
  counted it in production went ([#69](https://github.com/l2nx/nx-l2/issues/69)).

### 4.5 Executor and pool

- **Writes run on Boot's `applicationTaskExecutor`,** shared with value transactions and background queries; no
  executor of its own, since the in-flight registry already orders writes per aggregate.
- **The executor and the Hikari pool are sized together and explicitly** (`spring.task.execution.pool.*`,
  `spring.datasource.hikari.maximum-pool-size`): no game thread holds a connection, so the pool serves only the
  executor, and both are 10, sized from the E0 run in
  [spec 006 §1](../006-database.md#1-one-database-a-schema-per-server) ([#104](https://github.com/l2nx/nx-l2/issues/104)).

### 4.6 Steps and decisions

- **E4 first step: the whole character.** The mechanism, every character part, the removal of every immediate write
  of character rows (about seventy call sites: item `updateDatabase`, skills, shortcuts, macros, quest variables,
  relations, summons) and of the class-change reads. Then managers by groups with their runtime reads (§4.7), and
  finally the meter at 0 under the E0 run with the ArchUnit rule against JDBC on loop threads switched on (#69).
- **The lobby's character deletion** stays a separate `BackgroundQueries` operation: it deletes an offline character,
  not an aggregate in memory.
- **Snapshot diff, not dirty flags.** Flags (item `storedInDb` / `lastChange`, the `changed` field of variables) need
  every mutation path to mark the state, and a missed mark is a silently lost write; the diff costs a comparison of
  immutable records per window, measured by `l2nx.persistence.diff`.
- **Spring Data JDBC, not hand-written SQL and not Hibernate.** Spring Data JDBC is Spring's standard data access for
  immutable entities without a session: repositories, `@Version` optimistic locking, transactions, no own SQL per
  table. It has no dirty tracking by design (`save` always writes), so the keyed diff (§4.2) is the one piece of own
  code between the loop and the repositories. Hibernate would bring dirty tracking, but only for entities managed in a
  session: a session is not thread-safe while the loop mutates and the executor flushes, a flush on the loop is JDBC
  on the loop, and `merge` of detached copies reads every row before writing it. Set-based writes Spring Data does
  not express (value transactions with an owner condition, bulk resets, purges by template) stay `JdbcClient` SQL in
  repositories.
- **Child collections only under the item.** Spring Data JDBC rewrites child collections by delete-all and insert-all
  on every save; for an item's few child rows that is the price of saving the item atomically under one version, for
  a character's hundreds of skill or quest rows it is what the diff exists to avoid.
- **`@Version` only on the item:** it is the only row that moves between aggregates. A version on rows that never
  move would need its current value kept beside the saved-rows and stamped into every row, own code that protects
  against nothing.
- **One window per aggregate, staggered, not one global flush:** a global flush writes every character at once and
  turns the window into a load spike.
- **No statement or lock timeouts as a stopgap** ([#104](https://github.com/l2nx/nx-l2/issues/104)): they only guarded
  the loop against JDBC that this step removes; nobody plays on the build meanwhile.

### 4.7 World state off the loop

E4 steps 2 and 3 ([#69](https://github.com/l2nx/nx-l2/issues/69)): the managers that write state and the reads the
loop runs during play. Each manager moves by one of four routes, chosen by what memory holds:

- **State a manager holds in memory is a world aggregate.** Clans, castles, forts, clan halls, sieges, Seven Signs,
  the olympiad, bosses and the other managers that load their tables and change them in play become aggregates on the
  write-behind of §4.1 to §4.4: parts built from the rows memory holds, registered when the manager loads, never
  unregistered, saved by `saveAll` at shutdown. Their immediate writes go, and so does the unheld record a move linked by hand (`LinkedRecord`, removed): a state a
  move pays or buys (tax into a castle's treasury, a clan's reputation, a hall's lease, the manor's stock) joins the
  running move (`WriteBehind.join`), the same synchronous joint save an unheld row got.
  - **One aggregate per entity a move or a value transaction may touch** (a clan, a castle, a fort, a clan hall): the
    in-flight registry admits one write per aggregate, so a shared aggregate would serialize unrelated clans. Every
    other manager is one aggregate for all its rows (Seven Signs, the olympiad, grand bosses): nothing contends
    for it, and one aggregate per row would only multiply registrations.
  - **Id:** an entity with a UUIDv7 key (a clan) uses it; an entity keyed by its static data id (castle 5) or alone
    of its type (the territory war) uses a name-based UUID (`AggregateIds.named`), since the aggregate id is only the
    key of the write-behind and in-flight registries and is never stored.
  - **Residences** (E4 group G2) are one aggregate per owner and entity: a castle (state, functions, door upgrades),
    its siege (registered clans, trap upgrades), its manor and its mercenaries; a fort and its siege; an auctionable
    clan hall (state, functions); a siegable hall with its siege (state, functions, attackers, flag war attackers and
    members, the Rainbow Springs attackers); the territory war. A mercenary gets a UUIDv7 key in memory, since it is a
    row of its castle's mercenaries before it is stored.
  - **Olympiad, heroes, Seven Signs, bosses, raid points and the fishing championship** (E4 group G3) are one aggregate
  per manager. The olympiad holds the last period's ranking (`olympiad_nobles_eom`) in memory as a part, so the
  leaderboards, hero candidates and last-period points answer from memory. The passes a period earns its nobles
  (`olympiad_passes`) are an aggregate of their own, so that a claim does not compare every noble: they are stored in the
  commit that ends the period, with the heroes, and removed in the commit that puts the items into the bag. So nobody is
  paid twice or not at all ([#552](https://github.com/l2nx/nx-l2/issues/552)). A spawned boss is saved with its live HP,
  MP and position, so the last state survives a stop without a save of its own; a runtime respawn rebuilds from memory,
  since the database lags it.
- **Items no loaded character holds** (a clan warehouse, an unloaded owner, a ground item that vanishes) join the
  running move or linked save and otherwise get a linked save of their own row through the write-behind; they are
  never written on the loop. An item loads with its children (augmentation, elementals, variables, pet), so no read
  is left for its first use. Buy list stock, cursed weapons, the lottery (all of it in memory, so the
  next number comes from memory), monster race bets and the coliseum's best teams are aggregates of their managers
  (E4 group G5); race results are append-only.
- **Auctions** (E4 group G7) are one aggregate per item auctioneer and per clan hall sale, bids included; a bid or a
  cancel joins its adena move. A new item auction takes its id from the database, so it is inserted by
  `BackgroundQueries` and enters its aggregate as saved; the end of an item auction stays a value transaction (§3),
  whose commit marks the finished row as saved, so a save neither reverts nor repeats it. A clan moves its single bid
  between halls in one linked save, so `clan_hall_auction_bids`' unique clan is checked at commit. So is the unique
  seller of `clan_hall_auctions`: a clan may sell its next hall before the end of its last sale is stored.
- **A deleted character leaves every manager's memory:** the lobby's deletion calls each manager that holds rows of
  characters (`CharacterRowHolder`), or its rows would be saved again on every window and fail on their foreign key.
- **A unique owner across aggregates is deferred:** a castle, a fort or a clan hall is saved in one transaction with the clan that
    loses it and the clan that takes it (`Clan.saveWithResidence`), so a clan that takes another one, in the same moment or
    before the loss of the first is stored, commits both together. The order of the rows is not fixed, so the unique owner of
    `castle_states`, `fort_states`, `clan_hall_states` and `siegable_clan_hall_states` is checked at commit.
  - **Memory now carries what the old SQL did beside it:** the old immediate writes changed rows memory never saw (the
    first castle freed by a second win, the fort contract reset on an owner change, territory registrations at the
    war's end, Rainbow Springs decree counts); those changes are made in memory, which the save then writes.
  - **World managers** (E4 group G4) are one aggregate each for all their rows: global variables, airship licenses,
    couples, announcements. A row whose key the database generates (a couple, an announcement) is inserted by
    `BackgroundQueries` under the aggregate's in-flight mark and enters memory once stored, as a crest does; the two
    players of a wedding are held meanwhile. A variable with an empty value has no row, since the column refuses an
    empty string. A dissolved clan's airship license leaves memory with the clan, whose handle a new clan may get.
  - **Account premiums** (account-wide mode) are one aggregate per account that has one, held in memory: a premium is
    granted or read while its account is not loaded, and a background write would race the account's load. In the
    per-character mode a premium is a character's row (`applyToCharacter`); the grant to an absent character takes an
    id in memory, stored with it (`grant_id`), so the write run again after a lost commit answer extends it once.
  - **Punishments** stay rows written by `BackgroundQueries`, though memory holds the active ones: the insert returns
    the `bigint` key the later end-time update needs, so the update waits for it, and ended punishments stay in the
    table, which an aggregate's diff would delete. The holders are filled at once, so the IP ban check at connection
    accept, which reads them off the loop, sees a new ban as before ([#241](https://github.com/l2nx/nx-l2/issues/241)).
    A ban lives nowhere else: it does not touch `characters.access_level`, where a negative level is only what an
    administrator set, so a ban that runs out while the server is down is over at the next start, and a start that
    cannot read the punishments fails. The character list and the restore of offline traders ask the punishments too. A
    skill that blocks chat or party is no punishment but an effect flag, so neither ends the other.
  - **The memos and favorites of the community board** are in no aggregate: `BackgroundQueries` reads and writes them when
    the player asks, one query per owner at a time ([spec 016](../016-community-board.md)).
  - **Rows that reference a character** and live in a world aggregate (couples) leave memory when the lobby deletes the character (`CharacterRowHolder`), since the database cascade
    removes their rows and a save of the stale memory would fail on the foreign key in every window.
  - **The daily reset** of offline characters' skill reuse and recommendations is one `BackgroundQueries` write under a
    named in-flight mark that a character load waits for, so a character that logs in meanwhile reads the reset rows;
    loaded and settling characters are reset in memory or through `applyToCharacter`, a busy character whose handle is
    gone by the same retried write as the offline ones under its own in-flight mark. The write is retried until it
    commits (route below); the deletes repeat harmlessly, and the recommendations row records the day of the reset that
    lowered its received count (`daily_reset_on`, the server's local date), which the statement skips when it is
    already that day. A character reset in memory carries the day in memory, and its save stores it with the counts,
    so a reset of that day skips it in memory and in the row alike. The day counts as reset (`DAILY_TASK_RESET`) only
    once the offline rows committed, so a server that stops before runs it again at the next start; a retry after a
    lost commit answer and the day run again at a start both lower the count once.
  - **The secondary password** of the lobby is hashed and written off the loop by `SecondaryPasswords`, not by
    `BackgroundQueries`, while the session takes no input; the client gets its answer once the write is stored
    ([spec 012 §3.7](../012-client-input.md)).
- **Rows memory never holds are written by `BackgroundQueries`.** An append-only row (a hero diary entry, an olympiad
  fight, petition feedback, a transmog unlock) is a new key that nothing updates, so the order of its write
  against other writes does not matter. Holding them in an aggregate would keep every row ever written in memory.
  Bulk set-based writes over rows no aggregate holds (the hero items of absent owners at the olympiad period's end)
  go the same way. An append-only write a later read must see holds an in-flight mark until it is stored, retries
  included, and that read waits for the mark: the recent products of a character wait for its purchases (a mark per
  character's purchases, so they never hold the character itself), and a character load waits for the transmog
  unlocks of its account (the account's mark).
  - **A write that keeps what a player paid for, earned or sent and whose failure no one is told of is retried until it
    commits** (`BackgroundQueries.runUntilCommitted`, the pauses of `ScheduledRetry`): lost progress is worse than a
    late write (§4.3). A retry may follow a commit whose answer was lost, so the write is idempotent: an append row
    gets its UUIDv7 key in memory before the first attempt and is inserted `ON CONFLICT DO NOTHING` (a transmog unlock
    is unique by owner and item template already), and a set-based write that is not idempotent by itself records what
    it applied and skips it the second time (the daily reset above). The row is fixed in memory before the first
    attempt, references included: a retry minutes later stores the characters the handles named then, never a
    handle's later owner. Only a failure the next attempt may pass, or one that may hide a commit, is retried: a
    timeout, a lost or refused connection, a database that is down (`TransientDataAccessException`,
    `RecoverableDataAccessException`, `DataAccessResourceFailureException`) and a lost transaction begin or commit
    (`CannotCreateTransactionException`, `TransactionSystemException`). Any other failure (a constraint refusal, bad
    SQL, a bug) would fail the same way again: it is logged at `ERROR` and the write is given up, as is a write whose
    retry is still pending at shutdown. A caller that holds an in-flight mark for the write ends it in `onRefused`,
    so a refused write never holds its readers or the shutdown wait.
  - **Interactive creates stay on `BackgroundQueries.run`** with their failure callback: a couple, an announcement, a
    memo or a favorite of the community board. The player
    waits for the answer and learns of a failure, so the player tries again, not the server.
- **A loaded character's rows are changed in memory, an absent character's by `BackgroundQueries` inside the
  in-flight registry** (§3.1): `PlayerPersistenceManager.applyToCharacter` waits until the character is settled
  (§6), applies the change in memory when it is in the world, and otherwise begins the character's in-flight mark,
  writes off the loop and ends the mark when the write is done, so a selection meanwhile waits for it instead of
  reading the rows before the write commits. A mark already in flight (a value transaction of an offline character)
  makes it decide again once that write ends: a selection queued before it may have loaded the character.
- **Runtime reads:** a read of data the server owns and can hold (item variables) is loaded with its owner, at start or with the character, and answered from memory. A query over
  data no one holds (olympiad rankings, lottery results, memos of the community board, a premium or account lookup by name, a pet name taken) runs
  through `BackgroundQueries.run` and the loop answers in its callback; the client waits for that answer as for any
  server reply.
- **The startup pass reads on the loop.** World loading runs as the first message of the loop before the game port
  opens ([execution.md §7.1](execution.md#71-work-routed-into-the-world-partition-e6)): nobody plays yet, so its reads
  stall nothing, and moving them off the loop would split the legacy constructors that arm timers. "No JDBC on a loop
  thread" means none after it.
- **A row whose existence others depend on is stored before memory shows it.** A new clan's row is inserted by
  `BackgroundQueries` and the clan enters memory and the write-behind once it is stored: its members' characters,
  castles and sieges reference it and are saved on their own windows. A creator who left meanwhile gets no clan and
  the row is deleted again; the name and the creator are reserved while the insert runs. A crest, whose id the
  database generates, is created the same way and is deleted again when its clan was dissolved meanwhile.
- **A dissolved clan leaves the write-behind once no save of it is in flight;** its row is then deleted (its tables
  cascade) under the clan's in-flight mark, the same write as an absent character's. Its crests go after the row: a server
  that dies in between deletes at its start the crests nobody uses.
- **A move that links a clan with a bid** writes the clan's aggregate before the bid row, while the clan row
  references the bid: the foreign key `clans_bid_fkey` is deferred to the commit.
- **A `TransactionTemplate` on the loop** (clan war removal, admin repair, cursed weapon removal from an absent
  character) becomes one `BackgroundQueries` operation or part of an aggregate save, by the routes above.
- Rejected: **an ordered write queue per manager** instead of aggregates, since it is own code that repeats what the
  write-behind already gives (ordering per aggregate, retry, shutdown wait) without the diff; **fire-and-forget writes
  of mutable rows on the executor**, since two writes of one row may run in either order on the pool and the older
  state can win.

## 5. Outbox

Events for the platform (adapter, Kafka) that follow from value operations are written into an outbox table in the
same transaction and published from there after commit. An event is neither lost after a commit nor sent for a
rolled-back operation. Mechanism: [spec 013 §6](../013-l2nx-adapter.md#6-events).

## 6. Schema rules

- **Tables are owned by components:** each component or feature slice owns its typed tables and their Liquibase
  migrations, named `{component}_{purpose}`.
- **No new entries in key-value tables** (`character_variables`, `account_gsdata` and similar). Existing keys move to
  typed tables when their feature is reworked; flags that are only quest state may stay key-value.
- **A missing value is `NULL`,** never an empty string: text columns get `CHECK (col <> '')`.
- **Outside writers** (web, admin tools) do not update the tables of an online character; they send a command to the
  server, which applies it in the owning partition. This includes delivery into `character_premium_items`: the server
  has no deliverer today, and a shop that inserts rows by database for a loaded character would lose them, since the
  reconciliation after a failed save (§4.4) deletes rows that memory does not hold.
- **Writers of a character's offline rows** check both `LoadedCharacters` and the world before they write by
  database, and a loading or built but unsettled character (§3.1) is never written as offline
  ([#204](https://github.com/l2nx/nx-l2/issues/204), [#206](https://github.com/l2nx/nx-l2/issues/206)):
  - **value transactions** (mail: the cash on delivery of a receive, expiry into a warehouse): busy only while the
    character loads, since mail's `online` finds a built player; tried again after a pause
    ([spec 010 §3.4](../010-mail/spec.md#34-chronicle-spi));
  - **loop writers that pick the database for an absent character** (clan member removal and dissolution, pledge
    type, power grade, leader change, apprentice and sponsor resets, academy master assignment, castle circlet
    removal, hero items, cursed weapon removal,
    `destroyItemsOfTemplate`, admin teleport, repair, clan penalties, access level): wait
    until the character is settled, then decide online or offline again, so a character in the world takes the
    in-memory path (`OfflineRows.whenSettled`); the offline path writes off the loop under the character's in-flight
    mark (`PlayerPersistenceManager.applyToCharacter`, §4.7), so a selection waits for the write and a writer meeting
    a mark in flight decides again once it ends; `destroyItemsOfTemplate` deletes the rows of settled owners at once
    and runs a per-owner step for each busy owner once it settles;
  - **item auction end** (a value transaction, §3.2): the won item is created when the winner is settled, so no world
    object waits unowned, and the winner stays in flight until the outcome;
  - **freight send** (a value transaction, §3.2): a receiver that is loading, or in memory without being in the
    world (an offline trader of the account), owns its freight there, and the sender gets `PLEASE_TRY_AGAIN_LATER`
    with nothing begun; an offline receiver is written by delta and held in flight until the outcome, so its selection
    waits; a receiver in the world takes the items into its loaded freight after the commit;
  - **character deletion and restore** from the lobby are refused while the character is loaded, since its save
    would overwrite the mark (`OfflineRows.isLoaded`), as is the expiry deletion of a marked character;
  - **daily resets on the loop** (skill reuse, recommendations): skip a busy character and apply
    to it once it is settled, since its read may predate the bulk write;
  - not affected: tables a manager owns whole (heroes, nobles, Seven Signs, raid points, fishing championship,
    grand boss zones, couples), which the load does not read; offline traders, which are loaded players; the start-up
    cleanup, which runs before any load.
- **Whether a character is in the game is a column of its row** (`online_status`, with `last_access_at`), written by its saves
  and by nothing else ([#482](https://github.com/l2nx/nx-l2/issues/482)): a write of its own at the login and the logout was lost when the database did not
  answer. For readers outside of the server only, so it may say so up to one save window after the login; the server asks its
  memory. The last saves of a server that stops say "not in the game"; after a crash the start resets it.
- **Account variables have one instance per account** in the partition, shared by every loaded character of the
  account (an offline trader and a character in play, two offline traders), so a change made through one character
  is the state the others read and save ([#206](https://github.com/l2nx/nx-l2/issues/206)). `LoadedGameAccounts`
  holds, per account, the instance, the players holding it and the pins:
  - **attach:** building a player takes the live instance of its account and drops the snapshot its load read; with
    no live instance the snapshot becomes it. No other code creates account variables;
  - **detach:** releasing a player from memory (`Disconnection`, or a build that fails) saves the instance and drops
    the player from it; the instance leaves memory when no player holds it, no load pins it and it is saved. A failed
    save keeps it and is retried every 5 s at most, so the next load takes it instead of the older row;
  - **pin:** a character load pins its account from `startLoading` until `loadEnded`. The load reads its snapshot off
    the loop, so a character of the account released meanwhile saves after that read; the pin keeps the released
    instance, and the build attaches it instead of the stale snapshot. Loads read on the loop at start-up (offline
    traders, offline play) need no pin;
  - **the secondary password** (`secauth_*`) is owned by `SecondaryPasswords`, which reads and writes it by
    database in the lobby; account variables do not load these names, so no stale copy sits in memory.
