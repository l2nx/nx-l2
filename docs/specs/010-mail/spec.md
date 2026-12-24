# 010 — Mail

The in-game postbox as a module shared by the chronicles: letters from players and the system with attachments, cash on
delivery, return, cancel, expiry, and a history that keeps every attachment as an item snapshot after the items were
taken. The first business module built on the canon of [spec 003](../003-engine-core/spec.md) and the first consumer of
value transactions ([persistence.md §3](../003-engine-core/persistence.md#3-value-transactions)). Issue:
[#150](https://github.com/l2nx/nx-l2/issues/150).

Companion: [client-protocol.md](client-protocol.md) — what the High Five client does with the mail packets and how
snapshots are shown in it.

## Summary

The module `engine/mail` owns the mail tables and the flows; a chronicle plugs in through an SPI with a world-loop side
(live characters and items) and a transaction side (SQL over its own tables) (§3). Every action that moves value (send,
receive, return, cancel, expiry, character deletion, system mail) is one value transaction of `engine/core` persistence
with an idempotency key: the world loop checks and reserves, the transaction runs off the loop, the outcome comes back
to the loop and is applied to memory without writing the database again (§4). A character takes part in at most one
value transaction at a time (D20). The database is the only store of mail; lists and open mail are asynchronous reads
(D2).

```mermaid
sequenceDiagram
  participant C as Client
  participant L as World loop
  participant T as Value transaction (executor)
  participant DB as PostgreSQL
  C->>L: mail command
  L->>L: rules, reserve items, begin in-flight
  L->>T: submit with idempotency key
  T->>DB: conditional updates, ledger rows
  T-->>L: Committed / Replayed / Refused / Failed
  L->>L: apply to memory, release marks, end in-flight (finally)
  L-->>C: view events
```

A refusal changes nothing and answers `MailRefused`; a failure before the commit releases the marks; an unknown commit
outcome is resolved by looking the key up (§3.5). Whatever the outcome handler does, the in-flight mark and the
reservation are released (D21). Expiry and the birthday gift are background jobs that use the same transactions (§4.5,
§4.7).

## 1. Decisions

| # | Decision | Why |
| --- | --- | --- |
| D1 | Module `engine/mail` (`app.l2nx.engine.mail`), shared by every chronicle with a postbox; a chronicle implements an SPI (§3) | the overlap is proven against the Mobius trees (below); Interlude has no postbox and does not include the module |
| D2 | The database is the source of truth; no mail is held in memory. Reads are asynchronous queries off the world loop; no JDBC on a loop thread | mail is rare and often addressed to an offline character; a cache would have to stay consistent with offline writes |
| D3 | The database row serializes concurrent changes: `UPDATE ... WHERE attachments = 'ATTACHED'` | a receive racing a cancel or an expiry has exactly one winner |
| D4 | Mail is not a global service ([spec 003 §3](../003-engine-core/spec.md)) | follows from D2 and D3: a single writer in memory would only add a cache |
| D5 | Every value move is a value transaction with an `idempotency_key` | one save point, no duplication or loss; a retry with the same key answers `Replayed` |
| D6 | Every attachment is stored as an item snapshot at send time and never changes; it is shown in the mail after the items were taken | attachment history |
| D7 | Deletion and expiry only hide a mail from a mailbox; the rows stay with the time and the reason | history for administration, duplication analysis and the platform |
| D8 | Rules are settings (`l2nx.mail.*`) with the retail values as module defaults; a chronicle overrides only what differs (Essence: no peace-zone rule, refused in combat and when dead) | one module, rules chosen by the operator |
| D9 | `custom_mails` and its polling manager are removed; scripts and the platform send through `MailService` | an outside writer sends a command ([persistence.md §6](../003-engine-core/persistence.md#6-schema-rules)) |
| D10 | The SPI has two sides: the world loop (live objects) and the transaction (SQL over the chronicle's tables: items, characters, block list); the module never writes a chronicle table itself | the chronicle owns those tables |
| D11 | An online side is written with absolute values from memory under an owner condition; an offline side by delta under `CHECK (count >= 0)` | the database lags an online character's memory until the next save |
| D12 | While a value transaction is in flight for a character, the character is not saved, and its world entry and logout wait; a pending item does not exist for gameplay: item container lookups, counts and mutations skip it, and only the mail SPI, the stackable merge, weight and the inventory list see it | a save of the pre-commit memory would undo a committed move ([persistence.md §3.1](../003-engine-core/persistence.md#31-online-and-offline-sides)) |
| D13 | The mail id on the wire is a session-local number (a table of at most two boxes of `mailbox-limit` entries), not a wire handle | mail takes nothing from the global allocator and nothing outlives the session |
| D14 | Snapshots go to the client with synthetic handles `slot + 1`, below the live handle range `0x10000000` | the client never sends attachment ids back and cannot confuse them with inventory items |
| D15 | Receive on a settled mail answers system message 3382, cancel answers 3030 | protocol 267 has no "already received" flag; the client shows the buttons whenever items are listed |
| D16 | Return creates a new mail to the sender with `returned_from_id` and copies of the snapshot rows | the original stays in the history as `RETURNED` |
| D17 | Deleting a character returns its received `ATTACHED` player mail to the live senders, destroys the attachments nobody can get (system mail, sender gone; ledger records it, the mail settles `DESTROYED`), drops the cash on delivery of its sent mail and nulls its id in the mail rows | the names captured at send keep the history readable |
| D18 | A claim that finds no live item left (destroyed outside mail) settles the mail `DESTROYED` without charging the cash on delivery | nobody pays for an empty mail ([#57](https://github.com/l2nx/nx-l2/issues/57)) |
| D19 | Engine modules ship their changelogs under `db/engine/<module>/`, included explicitly by the server changelog; `items.mail_id` gets its foreign key in a chronicle changeset after the include | a module cannot know a chronicle's `includeAll` directory ([spec 006 §2](../006-database.md#2-migrations)) |
| D20 | A character takes part in at most one value transaction at a time: a mail command whose actor or counterpart is in flight is refused `BUSY`, an expiry whose owner is in flight leaves the mail due | two transactions of one character check the same pre-commit state: two receives of one stackable template built two stacks and both passed the slot and weight checks ([#169](https://github.com/l2nx/nx-l2/issues/169)) |
| D21 | An outcome handler releases the reservation and ends the in-flight mark in `finally`; a character that left the world while a read was running ends the command silently | an exception in apply or in an event left the character in flight forever: no logout save, world entry waiting, marks never released ([#167](https://github.com/l2nx/nx-l2/issues/167)) |
| D22 | A claim settled `DESTROYED` answers the receiver with its own notice and tells the sender nothing; every deletion of a live mail item writes its ledger row, so the ledger of a mail holder always sums to the live items of the mail | no adena moved, so `COD_PAID` or "attachments taken" would lie; a bulk delete by template left the mail holder at +N forever ([#167](https://github.com/l2nx/nx-l2/issues/167)) |
| D23 | The expiry job starts one batch of due mails per poll, after a keyset cursor (`expires_at, id`) carried between polls, starting over when a batch comes back short, and defers a mail it could not expire with the module's backoff, in the job's memory | 200 mails refused forever held the fixed batch and no other mail expired; a deferral column would persist a retry policy nobody reads ([#167](https://github.com/l2nx/nx-l2/issues/167)) |
| D24 | `sendSystem` reports its outcome to the caller; the birthday gift selects every character whose last anniversary has passed and who got no birthday mail since it, off the loop, one character failing alone | the daily window `[now - 1d, now)` lost a day's gifts on a database failure or a late reset; the selection itself is the retry, the idempotency key keeps it safe ([#168](https://github.com/l2nx/nx-l2/issues/168)) |
| D25 | Retries with a pause (resolving `Unknown`, `runUntilAnswered`, the expiry deferral) use spring-core `BackOff` (`ExponentialBackOff`) through one helper of `engine/core` persistence | the framework type the GS-link already uses ([spec 008 §10](../008-network.md)); an own pause table was a second implementation |
| D26 | `Replayed` carries the recorded subject to the outcome handler; a replayed send notifies its receiver like a commit | the column was written in every transaction and read by nobody ([#170](https://github.com/l2nx/nx-l2/issues/170)) |
| D27 | High Five writes item rows through one `Item`-to-row mapping and one insert statement, shared by the legacy item repository and the mail store | the mail copy already differed (mana `-1` against `null`, slot outside the inventory); a new `items` column needed two edits ([#170](https://github.com/l2nx/nx-l2/issues/170)) |
| D28 | A character leaves memory (becomes offline for mail) only after its logout save committed; a failed save is logged with its stack trace, counted and retried on a loop timer with backoff, one retry at a time per character, while the character stays loaded and in the world, like a character whose client dropped | mail writes an offline character by delta (D11); releasing it after a failed save let the next save from stale memory overwrite that delta ([#183](https://github.com/l2nx/nx-l2/issues/183)) |

Rejected alternatives:

- **D20:** refusing only a second await of the same template, or queueing the second transaction behind the first. The
  first leaves the slot and weight checks of two receives racing; a queue holds a client action on the server with no
  answer, while the client already retries a refused action.
- **D22:** narrowing the reconciliation promise instead of recording the deletions: the ledger exists for audit and
  precise duplication removal ([persistence.md §3](../003-engine-core/persistence.md#3-value-transactions)), a known gap
  defeats it.
- **D23:** a `retry_after` column. Restart-safe, but a restart already retries every due mail once, which is the
  intended behaviour.
- **D24:** an in-process retry of `Failed` with backoff (lost on restart, and the next daily reset retries anyway), and
  a stored watermark of the last swept reset (a second state next to the mail rows, which already say who got a gift).
- **D26:** dropping `subject_id` until the outbox: the replayed send needed it now.

**Overlap proof (D1).** The Mobius High Five and Essence trees share the limits (name 16, subject 128, body 512, 8
attachments, 240 mails per box), the fee, the expiry, the rules of cash on delivery and the set of handlers, which
[spec 001 §4](../001-project-design.md#4-module-layout) asks for. They differ in where attachments are allowed (D8), in
what Essence adds (fee preview, unread counter, eleven types with commission) and in the packets. What Essence adds
lands as new types, a snapshot table of its chronicle and mappers of its own.

## 2. Model

The tables are in the changelogs of `engine/mail` and `engine/core`.

### 2.1 Tables of `engine/core` persistence

- **`value_transactions`** holds each committed transaction with its unique `idempotency_key` and its subject, which
  `Replayed` returns. The list of types grows with each consumer.
- **`value_ledger`** is append-only: every value a transaction moves, on both sides, the destruction of a live mail item
  included. **The sum of a mail's rows per item equals the live items in it** (D22). Inventory and warehouse have no
  such sum, since items enter them outside value transactions.
- **A purge of items by template** is submitted once every character with a transaction in flight has gone idle, so no
  move commits a purged template after it.

### 2.2 Tables of `engine/mail`

- **`mails`** keeps the names captured at send, so the history is readable after a deletion, and times by the wall
  clock, since a mail outlives the process.
- **`mail_attachments`** is the snapshot, written once at send from the live item and never changed. What only one
  chronicle has goes into a table of that chronicle keyed by `(mail_id, slot)`.
- **The live items of a mail stay `items` rows** with `location = 'MAIL'`, and none is loaded into memory. When they
  leave, the snapshot stays.

### 2.3 States

```mermaid
stateDiagram-v2
  [*] --> NONE: send without items
  [*] --> ATTACHED: send with items
  ATTACHED --> RECEIVED: receiver takes them, pays cash on delivery
  ATTACHED --> RETURNED: receiver returns the mail
  ATTACHED --> CANCELLED: sender cancels
  ATTACHED --> EXPIRED: expiry job
  ATTACHED --> DESTROYED: claim finds no live item
```

- **Return** makes a new mail to the sender, without cash on delivery and with an expiry of its own (D16). **Cancel**
  gives the items back and hides the mail from the receiver. **Expiry** moves them to the warehouse of who sent them,
  hides the mail from both boxes, and takes the receiver's warehouse for a system mail. A returned mail expires to its
  receiver, the original sender: whoever returned it gave the items up.
- A side may delete (hide) a mail only when its attachments are not `ATTACHED`.

### 2.4 Mail types

`PLAYER`, `SYSTEM`, `BIRTHDAY`. The type decides whom the client shows as sender; everything but `PLAYER` is system
mail, which can be neither returned nor replied to. The wire value is protocol code
([client-protocol.md §2](client-protocol.md#2-fields-and-their-meaning-in-the-client)).

### 2.5 Settings

`l2nx.mail.*`, retail values as defaults:

| Key | Default | Meaning |
| --- | --- | --- |
| `enabled` | `true` | the postbox at all |
| `attachments.enabled` | `true` | items and cash on delivery |
| `attachments.peace-zone-only` | `true` | attachment actions (send, receive, return, cancel) only in a peace zone |
| `attachments.deny-in-combat` | `false` | attachment actions refused in combat |
| `attachments.deny-when-dead` | `false` | attachment actions refused while dead |
| `fee.base` | `100` | adena per mail |
| `fee.per-attachment` | `1000` | adena per attachment |
| `mailbox-limit` | `240` | visible mails per box; protocol 267 refuses to start above 630 |
| `expiry` | `360h` | lifetime of a mail |
| `cod-expiry` | `12h` | lifetime of a mail with cash on delivery |
| `max-attachments` | `8` | attachments per mail, 1–8 (the snapshot has 8 slots; the client shows 8) |
| `send-interval` | `10s` | minimum time between two sends of a character (10 s on retail) |
| `expiry-poll` | `1m` | cadence of the expiry job |

The send interval is a Bucket4j bucket per character.

## 3. Module and contracts

The module keeps the slice layout of [wiring-layout §4](../003-engine-core/wiring-layout.md#inside-a-slice) and depends
on no chronicle. Commands enter through the chronicle's protocol adapter, view events leave through `ClientPort`.

### 3.1 Commands

The adapter resolves a wire number to the mail's UUID through the session's table (D13). An unknown number makes a
request about one mail malformed; a delete of several drops the unknown ones and deletes the rest, since the box may
have been shown again while the request was on its way.

### 3.2 View events

`MailRefused` and `MailDone` are the module's own events, since an engine module cannot depend on the chronicle's
`message` slice. They carry the action, so that the mapper picks the text its client has for it (D15).

### 3.3 Module API

- **`sendSystem`** creates the items inside the send transaction; a repeated key sends nothing again. An invalid mail
  (unknown template, blank subject) throws, since it is a bug of the caller and no outcome. The birthday gift is the
  first caller (§4.7), the platform adapter the next.
- **`hasAttached`** answers scripts that also look into the mailboxes.
- **`onCharacterDeleted`:** the row of the character goes only once it has answered.

### 3.4 Chronicle SPI

- **On the world loop** (`MailItems`, `MailParticipants`): what may be mailed, reserving and releasing, applying a
  commit to memory without writing the database, whether a character is in the world, busy, jailed or loading. `online`
  also finds one loaded but not yet in the world.
- **Inside the transaction** (`MailItemStore`): the chronicle's own tables. It reads nothing the loop owns; the access
  levels of `RECEIVER_GM_ONLY` come from an immutable set.
- **Every mail transaction names its participants as `holders()`,** offline ones too, so a login that races a commit
  waits ([persistence.md §3.1](../003-engine-core/persistence.md#31-online-and-offline-sides)). The registries behind it
  belong to the loop and fail from another thread
  ([execution.md §7.2](../003-engine-core/execution.md#72-locks-removed-from-game-state-e6)).
- **Nothing writes the rows of a loading character by delta** ([#204](https://github.com/l2nx/nx-l2/issues/204)): a
  receive that pays such a sender is tried again until it is built, an expiry into its warehouse stays due.
- **An item not stored yet travels with its whole row,** so a fresh item can be mailed at once. After a replay the
  ledger rows name what to apply to memory.
- High Five implements it in its `mail` slice; reservations and moves of item rows belong to its `item` slice, shared
  with freight ([persistence.md §3.2](../003-engine-core/persistence.md#32-which-transfers-are-value-transactions)).

### 3.5 Value transaction runner (`engine/core` persistence)

`ValueTransactionSubmitter` starts a transaction and hands its outcome to a `ValueOutcomeHandler`, resolving `Unknown`
by looking the key up (D25). Lists and opened mail go through `OwnerQueries`, one of a player at a time. Semantics:
[persistence.md §3](../003-engine-core/persistence.md#3-value-transactions).

## 4. Flows

Every refusal is answered. A request to receive, return or cancel a mail that is not in the player's box (settled
meanwhile, somebody else's or unknown, all alike) answers `ALREADY_RECEIVED`, one that cannot be read `FAILED`.

### 4.1 Send

What the loop can know is checked there (settings, access, jail, place, texts, attachments, adena, interval), then items
and fee are reserved and the snapshots taken. The transaction resolves the receiver by name, checks both boxes against
`mailbox-limit`, stores the mail and moves items and fee.

### 4.2 Mailbox and reading

Attachments are always shown from the snapshot; whether they can still be taken comes from the state. A box shows at
most `mailbox-limit` mails, newest first; when there are more, since returns are never refused, `ATTACHED` ones take the
places first, so no attachment drops out of the list.

### 4.3 Receive

- The row decides under the condition `ATTACHED`; before it the loop checks slots, weight and the adena to pay, and
  reserves the stacks to merge into. A template without a stack is reserved as awaited, so memory and database keep one.
- **A payment that would take the sender over the adena limit is refused** (`SENDER_ADENA_LIMIT`); the receiver can
  still return the mail.
- After a paid mail the client gets a fresh list, since it keeps the payment flag of the one it shows. A claim settled
  `DESTROYED` sends none and tells the sender nothing (D18, D22).

### 4.4 Return, cancel, delete

Only a player's mail that is `ATTACHED` and not itself a return can be returned (`NOT_RETURNABLE`). A delete of several
mails hides those it may and refuses the rest with `HAS_ATTACHMENTS`.

### 4.5 Expiry

- One batch per `expiry-poll` after a cursor, one transaction per mail, 50 ms apart: each saves its online owner first,
  and gifts of one event expire for everybody at once. A mail that could not expire waits by backoff in the job's
  memory, and the cursor moves past it (D23).
- **The warehouse has no capacity check here:** a refusal would hold the attachments in the mail for ever. Only adena
  over the limit keeps a mail due until there is room.
- The stacks of an online owner's warehouse are reserved first, as for a receive. When that character no longer exists,
  the attachments are destroyed (D17), those of a returned mail too, though the one who returned it is there.

### 4.6 Character deletion

One transaction settles the character's mail (D17), and the row is removed only once it has committed. A failed attempt
leaves the character, and the deletion is tried again the next time the list of characters is shown.

### 4.7 Birthday gift (High Five)

At the daily reset, for every character whose last anniversary (creation plus whole years, in UTC) has passed and who
has had no birthday mail since (D24). A gift lost to a failure or a restart comes with the next reset, and the key keeps
one from arriving twice. A blank subject or an unknown gift fails the start or the reload of the configuration, not the
reset.

## 5. Platform events (stage 5)

One event per committed transaction from the outbox ([persistence.md §5](../003-engine-core/persistence.md#5-outbox)),
with the mail id and the snapshots of what moved.

## 6. Verification

- **Against PostgreSQL:** a retry with the same key replays; receive against cancel and against expiry commit exactly
  one; after every flow, a purge and a deletion the ledger of each mail sums to its live items; a due mail expires
  behind a full batch that keeps failing.
- **An exception in apply or in an event** still releases the reservation and ends the mark (D21).
- **Architecture:** the chronicle sees only the root, `command/` and `view/` of the module. The loop side of the slice
  depends on no repository; since legacy item code reaches the database through long call chains a static rule cannot
  follow, the flows also run behind a probe that records the statements of loop threads and expects none.
- **On a real client:** send with enchanted, augmented and elemental items and cash on delivery, receive, open again and
  press Receive, return, cancel, delete, expiry; a double click on Receive of two mails with the same stackable gives
  one stack; a birthday gift.
