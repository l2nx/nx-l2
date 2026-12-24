# 010 — Mail

The in-game postbox as a module shared by the chronicles: letters from players and the system with attachments,
cash on delivery, return, cancel, expiry, and a history that keeps every attachment as an item snapshot after the
items were taken. The first business module built on the canon of [spec 003](../003-engine-core/spec.md) and the
first consumer of value transactions ([persistence.md §3](../003-engine-core/persistence.md#3-value-transactions)).
Issue: [#150](https://github.com/l2nx/nx-l2/issues/150).

Companion: [client-protocol.md](client-protocol.md) — what the High Five client does with the mail packets and how
snapshots are shown in it.

## Summary

The module `engine/mail` owns the mail tables and the flows; a chronicle plugs in through an SPI with a world-loop side
(live characters and items) and a transaction side (SQL over its own tables) (§3). Every action that moves value
(send, receive, return, cancel, expiry, character deletion, system mail) is one value transaction of `engine/core`
persistence with an idempotency key: the world loop checks and reserves, the transaction runs off the loop, the outcome
comes back to the loop and is applied to memory without writing the database again (§4). A character takes part in at
most one value transaction at a time (D20). The database is the only store of mail; lists and open mail are
asynchronous reads (D2).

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

A refusal changes nothing and answers `MailRefused`; a failure before the commit releases the marks; an unknown
commit outcome is resolved by looking the key up (§3.5). Whatever the outcome handler does, the in-flight mark and the
reservation are released (D21). Expiry and the birthday gift are background jobs that use the same transactions
(§4.5, §4.7).

## 1. Decisions

| #   | Decision                                                                                                                                                                                                                                                                                                               | Why                                                                                                                                                                                                                      |
| --- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| D1  | Module `engine/mail` (`app.l2nx.engine.mail`), shared by every chronicle with a postbox; a chronicle implements an SPI (§3)                                                                                                                                                                                            | the overlap is proven against the Mobius trees (below); Interlude has no postbox and does not include the module                                                                                                         |
| D2  | The database is the source of truth; no mail is held in memory. Reads are asynchronous queries off the world loop; no JDBC on a loop thread                                                                                                                                                                            | mail is rare and often addressed to an offline character; a cache would have to stay consistent with offline writes                                                                                                      |
| D3  | The database row serializes concurrent changes: `UPDATE ... WHERE attachments = 'ATTACHED'`                                                                                                                                                                                                                            | a receive racing a cancel or an expiry has exactly one winner                                                                                                                                                            |
| D4  | Mail is not a global service ([spec 003 §3](../003-engine-core/spec.md))                                                                                                                                                                                                                                               | follows from D2 and D3: a single writer in memory would only add a cache                                                                                                                                                 |
| D5  | Every value move is a value transaction with an `idempotency_key`                                                                                                                                                                                                                                                      | one save point, no duplication or loss; a retry with the same key answers `Replayed`                                                                                                                                     |
| D6  | Every attachment is stored as an item snapshot at send time and never changes; it is shown in the mail after the items were taken                                                                                                                                                                                      | attachment history                                                                                                                                                                                                       |
| D7  | Deletion and expiry only hide a mail from a mailbox; the rows stay with the time and the reason                                                                                                                                                                                                                        | history for administration, duplication analysis and the platform                                                                                                                                                        |
| D8  | Rules are settings (`l2nx.mail.*`) with the retail values as module defaults; a chronicle overrides only what differs (Essence: no peace-zone rule, refused in combat and when dead)                                                                                                                                   | one module, rules chosen by the operator                                                                                                                                                                                 |
| D9  | `custom_mails` and its polling manager are removed; scripts and the platform send through `MailService`                                                                                                                                                                                                                | an outside writer sends a command ([persistence.md §6](../003-engine-core/persistence.md#6-schema-rules))                                                                                                                |
| D10 | The SPI has two sides: the world loop (live objects) and the transaction (SQL over the chronicle's tables: items, characters, block list); the module never writes a chronicle table itself                                                                                                                            | the chronicle owns those tables                                                                                                                                                                                          |
| D11 | An online side is written with absolute values from memory under an owner condition; an offline side by delta under `CHECK (count >= 0)`                                                                                                                                                                               | the database lags an online character's memory until the next save                                                                                                                                                       |
| D12 | While a value transaction is in flight for a character, the character is not saved, and its world entry and logout wait; a pending item does not exist for gameplay: item container lookups, counts and mutations skip it, and only the mail SPI, the stackable merge, weight and the inventory list see it      | a save of the pre-commit memory would undo a committed move ([persistence.md §3.1](../003-engine-core/persistence.md#31-online-and-offline-sides))                                                                       |
| D13 | The mail id on the wire is a session-local number (a table of at most two boxes of `mailbox-limit` entries), not a wire handle                                                                                                                                                                                         | mail takes nothing from the global allocator and nothing outlives the session                                                                                                                                            |
| D14 | Snapshots go to the client with synthetic handles `slot + 1`, below the live handle range `0x10000000`                                                                                                                                                                                                                 | the client never sends attachment ids back and cannot confuse them with inventory items                                                                                                                                  |
| D15 | Receive on a settled mail answers system message 3382, cancel answers 3030                                                                                                                                                                                                                                             | protocol 267 has no "already received" flag; the client shows the buttons whenever items are listed                                                                                                                      |
| D16 | Return creates a new mail to the sender with `returned_from_id` and copies of the snapshot rows                                                                                                                                                                                                                        | the original stays in the history as `RETURNED`                                                                                                                                                                          |
| D17 | Deleting a character returns its received `ATTACHED` player mail to the live senders, destroys the attachments nobody can get (system mail, sender gone; ledger records it, the mail settles `DESTROYED`), drops the cash on delivery of its sent mail and nulls its id in the mail rows                               | the names captured at send keep the history readable                                                                                                                                                                     |
| D18 | A claim that finds no live item left (destroyed outside mail) settles the mail `DESTROYED` without charging the cash on delivery                                                                                                                                                                                       | nobody pays for an empty mail ([#57](https://github.com/l2nx/nx-l2/issues/57))                                                                                                                                           |
| D19 | Engine modules ship their changelogs under `db/engine/<module>/`, included explicitly by the server changelog; `items.mail_id` gets its foreign key in a chronicle changeset after the include                                                                                                                         | a module cannot know a chronicle's `includeAll` directory ([spec 006 §2](../006-database.md#2-migrations))                                                                                                               |
| D20 | A character takes part in at most one value transaction at a time: a mail command whose actor or counterpart is in flight is refused `BUSY`, an expiry whose owner is in flight leaves the mail due                                                                                                                    | two transactions of one character check the same pre-commit state: two receives of one stackable template built two stacks and both passed the slot and weight checks ([#169](https://github.com/l2nx/nx-l2/issues/169)) |
| D21 | An outcome handler releases the reservation and ends the in-flight mark in `finally`; a character that left the world while a read was running ends the command silently                                                                                                                                               | an exception in apply or in an event left the character in flight forever: no logout save, world entry waiting, marks never released ([#167](https://github.com/l2nx/nx-l2/issues/167))                                  |
| D22 | A claim settled `DESTROYED` answers the receiver with its own notice and tells the sender nothing; every deletion of a live mail item writes its ledger row, so the ledger of a mail holder always sums to the live items of the mail                                                                                  | no adena moved, so `COD_PAID` or "attachments taken" would lie; a bulk delete by template left the mail holder at +N forever ([#167](https://github.com/l2nx/nx-l2/issues/167))                                          |
| D23 | The expiry job starts one batch of due mails per poll, after a keyset cursor (`expires_at, id`) carried between polls, starting over when a batch comes back short, and defers a mail it could not expire with the module's backoff, in the job's memory                                                               | 200 mails refused forever held the fixed batch and no other mail expired; a deferral column would persist a retry policy nobody reads ([#167](https://github.com/l2nx/nx-l2/issues/167))                                 |
| D24 | `sendSystem` reports its outcome to the caller; the birthday gift selects every character whose last anniversary has passed and who got no birthday mail since it, off the loop, one character failing alone                                                                                                           | the daily window `[now - 1d, now)` lost a day's gifts on a database failure or a late reset; the selection itself is the retry, the idempotency key keeps it safe ([#168](https://github.com/l2nx/nx-l2/issues/168))     |
| D25 | Retries with a pause (resolving `Unknown`, `runUntilAnswered`, the expiry deferral) use spring-core `BackOff` (`ExponentialBackOff`) through one helper of `engine/core` persistence                                                                                                                                   | the framework type the GS-link already uses ([spec 008 §10](../008-network.md)); an own pause table was a second implementation                                                                                          |
| D26 | `Replayed` carries the recorded subject to the outcome handler; a replayed send notifies its receiver like a commit                                                                                                                                                                                                    | the column was written in every transaction and read by nobody ([#170](https://github.com/l2nx/nx-l2/issues/170))                                                                                                        |
| D27 | High Five writes item rows through one `Item`-to-row mapping and one insert statement, shared by the legacy item repository and the mail store                                                                                                                                                                         | the mail copy already differed (mana `-1` against `null`, slot outside the inventory); a new `items` column needed two edits ([#170](https://github.com/l2nx/nx-l2/issues/170))                                          |
| D28 | A character leaves memory (becomes offline for mail) only after its logout save committed; a failed save is logged with its stack trace, counted and retried on a loop timer with backoff, one retry at a time per character, while the character stays loaded and in the world, like a character whose client dropped | mail writes an offline character by delta (D11); releasing it after a failed save let the next save from stale memory overwrite that delta ([#183](https://github.com/l2nx/nx-l2/issues/183))                            |

Rejected alternatives:

- **D20:** refusing only a second await of the same template, or queueing the second transaction behind the first. The
  first leaves the slot and weight checks of two receives racing; a queue holds a client action on the server with no
  answer, while the client already retries a refused action.
- **D22:** narrowing the reconciliation promise instead of recording the deletions: the ledger exists for audit and
  precise duplication removal ([persistence.md §3](../003-engine-core/persistence.md#3-value-transactions)), a known
  gap defeats it.
- **D23:** a `retry_after` column. Restart-safe, but a restart already retries every due mail once, which is the
  intended behaviour.
- **D24:** an in-process retry of `Failed` with backoff (lost on restart, and the next daily reset retries anyway), and
  a stored watermark of the last swept reset (a second state next to the mail rows, which already say who got a gift).
- **D26:** dropping `subject_id` until the outbox: the replayed send needed it now.

**Overlap proof (D1).** [Spec 001 §4](../001-project-design.md#4-module-layout) moves a mechanic into `engine/` once
the chronicles are proven identical in it. The Mobius High Five and Essence trees share the limits (name 16, subject
128, body 512, 8 attachments, 240 mails per box), the fee (100 + 1000 per attachment), the expiry (360 h, 12 h with
cash on delivery), the expiry task, the cash-on-delivery rules and the handler set. They differ in where attachments
are allowed (High Five: peace zone; Essence: not in combat and not dead, peace zone for cancel), in Essence additions
(fee preview, unread counter, eleven mail types with commission blocks) and in the packets, which live in the protocol
adapters. Every SPI method below was checked against the Essence tree; what Essence adds lands as new mail types, an
extra snapshot table of its chronicle and its own protocol mappers.

## 2. Model

Every closed vocabulary is a Java enum stored by `name()` in a `text` column with `CHECK (col IN (...))`
([spec 006 §3](../006-database.md#3-schema)).

### 2.1 Tables of `engine/core` persistence

```sql
CREATE TABLE value_transactions (
    id uuid PRIMARY KEY,
    idempotency_key uuid NOT NULL UNIQUE,
    type text NOT NULL CHECK (type IN ('MAIL_SEND', 'MAIL_RECEIVE', 'MAIL_RETURN', 'MAIL_CANCEL', 'MAIL_EXPIRE',
        'MAIL_CHARACTER_DELETE', 'ITEM_TEMPLATE_PURGE', 'FREIGHT_SEND',
        'ITEM_AUCTION_FINISH')),
    -- the main entity of the transaction (a mail); returned on Replayed
    subject_id uuid,
    committed_at timestamptz NOT NULL
);

CREATE TABLE value_ledger (
    id uuid PRIMARY KEY,
    transaction_id uuid NOT NULL REFERENCES value_transactions (id),
    holder_type text NOT NULL CHECK (holder_type IN ('INVENTORY', 'WAREHOUSE', 'FREIGHT', 'MAIL')),
    -- a character for INVENTORY, WAREHOUSE and FREIGHT, a mail for MAIL
    holder_id uuid NOT NULL,
    item_template_id integer NOT NULL,
    item_id uuid NOT NULL,
    delta bigint NOT NULL CHECK (delta <> 0)
);

CREATE INDEX value_ledger_transaction_id_idx ON value_ledger (transaction_id);
CREATE INDEX value_ledger_item_id_idx ON value_ledger (item_id);
```

The `type` list grows with each consumer; `ITEM_TEMPLATE_PURGE` is the chronicle's bulk removal of items by template
(an ended event, a template dropped from the datapack) for the rows it finds in mail; it is submitted once every
character with a value transaction in flight at the purge went idle, so no move commits a purged template after it,
and a failed purge is submitted again with the same key. The ledger records every value
move: adena (fee, cash on delivery on both sides), stackable items on each side of a move, a non-stackable item as
`±1`, the destruction of a live mail item; append-only. Every item enters and leaves a mail through a ledger row, so
the sum of the ledger of a `MAIL` holder per item equals the live count of that item in the mail (D22). Inventory
and warehouse holders have no such sum: items enter them outside value transactions (drops, crafting) until E3
covers those flows.

### 2.2 Tables of `engine/mail`

```sql
CREATE TABLE mails (
    id uuid PRIMARY KEY,
    type text NOT NULL CHECK (type IN ('PLAYER', 'SYSTEM', 'BIRTHDAY')),
    -- NULL: system mail, or the sender was deleted
    sender_id uuid REFERENCES characters (id) ON DELETE SET NULL,
    -- captured at send; NULL for system mail, the protocol shows its system sender
    sender_name text CHECK (sender_name <> ''),
    receiver_id uuid REFERENCES characters (id) ON DELETE SET NULL,
    receiver_name text NOT NULL CHECK (receiver_name <> ''),
    subject text NOT NULL CHECK (subject <> ''),
    body text CHECK (body <> ''),
    cod_adena bigint CHECK (cod_adena > 0),
    attachments text NOT NULL CHECK (attachments IN
        ('NONE', 'ATTACHED', 'RECEIVED', 'RETURNED', 'CANCELLED', 'EXPIRED', 'DESTROYED')),
    returned_from_id uuid REFERENCES mails (id),
    sent_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL,
    read_at timestamptz,
    -- when the attachments left ATTACHED
    settled_at timestamptz,
    sender_deleted_at timestamptz,
    receiver_deleted_at timestamptz,
    -- processed by the expiry job; both boxes hide the mail
    expired_at timestamptz,
    CHECK ((cod_adena IS NULL) OR (attachments <> 'NONE'))
);

CREATE INDEX mails_inbox_idx ON mails (receiver_id) WHERE receiver_deleted_at IS NULL AND expired_at IS NULL;
CREATE INDEX mails_outbox_idx ON mails (sender_id) WHERE sender_deleted_at IS NULL AND expired_at IS NULL;
CREATE INDEX mails_due_idx ON mails (expires_at, id) WHERE expired_at IS NULL;
-- the birthday gift's check for a gift since the last anniversary
CREATE INDEX mails_birthday_idx ON mails (receiver_id, sent_at) WHERE type = 'BIRTHDAY';
-- full indexes for the ON DELETE SET NULL actions, dropping cash on delivery and returned-mail lookups
CREATE INDEX mails_sender_id_idx ON mails (sender_id);
CREATE INDEX mails_receiver_id_idx ON mails (receiver_id);
CREATE INDEX mails_returned_from_id_idx ON mails (returned_from_id);

-- the item snapshot of an attachment, written once at send
CREATE TABLE mail_attachments (
    mail_id uuid NOT NULL REFERENCES mails (id),
    slot smallint NOT NULL CHECK (slot BETWEEN 0 AND 7),
    item_template_id integer NOT NULL,
    count bigint NOT NULL CHECK (count > 0),
    enchant_level integer NOT NULL,
    custom_type1 integer NOT NULL,
    custom_type2 integer NOT NULL,
    mana_left integer,
    item_expires_at timestamptz,
    augmentation_option1 integer,
    augmentation_option2 integer,
    attack_element smallint,
    attack_element_power integer,
    fire integer,
    water integer,
    wind integer,
    earth integer,
    holy integer,
    dark integer,
    enchant_option1 integer,
    enchant_option2 integer,
    enchant_option3 integer,
    PRIMARY KEY (mail_id, slot)
);
```

- Instants are wall clock: a mail outlives the process.
- The snapshot is taken on the world loop from the live item. Fields only one chronicle has (Essence soul crystal
  options, visual id, blessed, pet evolution) go into a table of that chronicle keyed by `(mail_id, slot)`, written by
  its SPI in the same transaction; High Five has none.
- The live items of a mail stay `items` rows with `location = 'MAIL'` and `mail_id`; no item of a mail is loaded into
  memory. When they leave the mail, the snapshot rows stay.
- High Five: the mail tables leave `000-baseline.sql`, `custom_mails` is dropped, and a chronicle changeset adds the
  foreign key `items.mail_id → mails (id)` after the module's include (D19).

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

- **Return** creates a mail to the sender (`returned_from_id` = original, the original's type, no cash on delivery,
  its own expiry); the live items move to it, its snapshot rows are copies (D16).
- **Cancel** moves the items back to the sender and hides the mail from the receiver.
- **Expiry** moves the items to the sender's warehouse (system mail: the receiver's) and hides the mail from both
  boxes; a mail without attachments expires by hiding only.
- A side may delete (hide) a mail only when its attachments are not `ATTACHED`.

### 2.4 Mail types

`MailType`: `PLAYER`, `SYSTEM`, `BIRTHDAY`. The type decides whom the client shows as sender: the player, the
system, or the birthday sender of the client (High Five shows Alegria). A mail is system mail when its type is not
`PLAYER`; system mail cannot be returned or replied to. The set grows with the chronicles (the Essence types when
Essence arrives); the wire value of each type is protocol code ([client-protocol.md §2](client-protocol.md#2-fields-and-their-meaning-in-the-client)).

### 2.5 Settings

`l2nx.mail.*`, a `@ConfigurationProperties` record of the module with the retail values as defaults, replacing `AllowMail`, `AllowAttachments`, the
`SendMail` flood protector and the constants of the legacy classes:

| Key                           | Default | Meaning                                                                  |
| ----------------------------- | ------- | ------------------------------------------------------------------------ |
| `enabled`                     | `true`  | the postbox at all                                                       |
| `attachments.enabled`         | `true`  | items and cash on delivery                                               |
| `attachments.peace-zone-only` | `true`  | attachment actions (send, receive, return, cancel) only in a peace zone  |
| `attachments.deny-in-combat`  | `false` | attachment actions refused in combat                                     |
| `attachments.deny-when-dead`  | `false` | attachment actions refused while dead                                    |
| `fee.base`                    | `100`   | adena per mail                                                           |
| `fee.per-attachment`          | `1000`  | adena per attachment                                                     |
| `mailbox-limit`               | `240`   | visible mails per box; protocol 267 refuses to start above 630           |
| `expiry`                      | `360h`  | lifetime of a mail                                                       |
| `cod-expiry`                  | `12h`   | lifetime of a mail with cash on delivery                                 |
| `max-attachments`             | `8`     | attachments per mail, 1–8 (the snapshot has 8 slots; the client shows 8) |
| `send-interval`               | `10s`   | minimum time between two sends of a character (10 s on retail)           |
| `expiry-poll`                 | `1m`    | cadence of the expiry job                                                |

The send interval is a per-character Bucket4j bucket (the standard rate limiter, already an `engine/core` dependency),
not an own timer map.

## 3. Module and contracts

```
app.l2nx.engine.mail
  (root)       MailService, MailRules, UnreadMail, MailType, AttachmentState, MailRefusal, MailSettings, the SPI
               interfaces and their value types
  command/     commands and their handlers
  view/        view events and the read-only views of a mail and a snapshot
  system/      MailExpiry
  repository/  MailRepository, MailAttachmentRepository, MailRow, one class per value transaction (SendTransaction,
               SystemSendTransaction, ReceiveTransaction, CancelTransaction, ReturnTransaction, ExpireTransaction,
               CharacterDeletedTransaction) and MailWriter, the helpers they share
```

The module keeps the slice layout of [wiring-layout §4](../003-engine-core/wiring-layout.md#inside-a-slice), checked
by `SliceLayoutRules` (§6), and depends on no chronicle. Its commands enter
through the chronicle's protocol adapter; its view events leave through `ClientPort`.

### 3.1 Commands

```java
record SendMail(String receiverName, String subject, @Nullable String body, List<ItemCount> items,
        @Nullable Long codAdena) implements Command {}
record ItemCount(int itemHandle, long count) {}

record ListMailableItems() implements Command {}
record ListReceivedMail() implements Command {}
record ListSentMail() implements Command {}
record OpenReceivedMail(UUID mailId) implements Command {}
record OpenSentMail(UUID mailId) implements Command {}
record ReceiveAttachments(UUID mailId) implements Command {}
record ReturnMail(UUID mailId) implements Command {}
record CancelMail(UUID mailId) implements Command {}
record DeleteReceivedMail(List<UUID> mailIds) implements Command {}
record DeleteSentMail(List<UUID> mailIds) implements Command {}
```

Every handler runs in the world context. The protocol adapter resolves a wire mail number to its UUID through the
session's table (D13); a number it does not know makes a single-mail request malformed (a decode error); a delete of several mails drops
its unknown numbers one by one and deletes the known ones, since the box may have been shown again while the request
was on its way.

### 3.2 View events

```java
record ReceivedMailList(List<MailSummary> mails) implements ViewEvent {}
record SentMailList(List<MailSummary> mails) implements ViewEvent {}
record MailSummary(UUID mailId, MailType type, @Nullable String counterpartName, String subject, Instant expiresAt,
        boolean unread, boolean codPending, boolean attachmentsTakeable, boolean returnable, boolean returned) {}

record ReceivedMailOpened(MailView mail) implements ViewEvent {}
record SentMailOpened(MailView mail) implements ViewEvent {}
record MailView(UUID mailId, MailType type, @Nullable String senderName, String receiverName, String subject,
        @Nullable String body, @Nullable Long codAdenaPending, AttachmentState attachments, boolean unread,
        boolean returnable, boolean returned, List<AttachmentSnapshot> snapshots) {}

record AttachmentSnapshot(int slot, int itemTemplateId, long count, int enchantLevel, int customType1,
        int customType2, @Nullable Integer manaLeft, @Nullable Instant itemExpiresAt,
        @Nullable Augmentation augmentation, @Nullable Elements elements, List<Integer> enchantOptions) {}

record MailableItems(List<Integer> itemHandles) implements ViewEvent {}
record MailArrived(boolean fresh) implements ViewEvent {}   // false: the notice at world entry
record MailSent() implements ViewEvent {}
record MailStateChanged(MailBox box, List<MailChange> changes) implements ViewEvent {}
record MailChange(UUID mailId, MailChangeType type) {}   // DELETED, READ, ATTACHMENTS_TAKEN
record MailRefused(MailAction action, MailRefusal reason, @Nullable String param) implements ViewEvent {}
record MailDone(MailNotice notice, @Nullable String name, long adena) implements ViewEvent {}
// MailAction: SEND, RECEIVE, RETURN, CANCEL, DELETE, READ
// MailNotice: SENT, RECEIVED, RETURNED, CANCELLED, ATTACHMENTS_DESTROYED (to the actor); COD_PAID, ATTACHMENTS_TAKEN, RETURNED_TO_YOU,
//             EXPIRED_RETURNED (to the sender); CANCELLED_BY_SENDER (to the receiver)
```

`MailRefused` and `MailDone` are the module's own events: an engine module cannot depend on the chronicle's `message` slice, so the
protocol mapper turns them into the client's system messages; the action lets it pick the text the client has for
that action (a settled mail answers 3382 on receive and 3030 on cancel). `MailRefusal`:

| Group    | Values                                                                                                                |
| -------- | --------------------------------------------------------------------------------------------------------------------- |
| settings | `DISABLED`, `ATTACHMENTS_DISABLED`, `NOT_IN_PEACE_ZONE`, `IN_COMBAT`, `DEAD`                                          |
| sender   | `BUSY` (trading, store, enchanting), `ACCESS_DENIED`, `JAILED`, `SEND_INTERVAL`, `NOT_ENOUGH_ADENA`                   |
| content  | `TOO_MANY_ATTACHMENTS`, `ITEM_NOT_MAILABLE`, `COD_WITHOUT_ATTACHMENTS`, `COD_AMOUNT_INVALID`, `INVALID_TEXT`          |
| receiver | `RECEIVER_NOT_FOUND`, `RECEIVER_SELF`, `RECEIVER_BLOCKED`, `RECEIVER_GM_ONLY`                                         |
| limits   | `RECEIVER_MAILBOX_FULL`, `SENDER_MAILBOX_FULL`, `INVENTORY_FULL`, `WEIGHT_LIMIT`, `ADENA_LIMIT`, `SENDER_ADENA_LIMIT` |
| state    | `ALREADY_RECEIVED`, `NOT_RETURNABLE`, `HAS_ATTACHMENTS`                                                               |
| system   | `FAILED` (the transaction failed before its commit)                                                                   |

### 3.3 Module API

```java
public interface MailService {
    void sendSystem(SystemMail mail, Executor resultLoop, Consumer<SystemMailOutcome> outcome);
    void hasAttached(UUID characterId, IntSet itemTemplateIds, Executor resultLoop, Consumer<Boolean> result);
    // the character's row is removed only once done got true
    void onCharacterDeleted(UUID characterId, UUID idempotencyKey, Executor resultLoop, Consumer<Boolean> done);
    void onWorldEntered(MailActor actor);
}

record SystemMail(UUID receiverId, MailType type, String subject, String body, List<NewItem> items,
        UUID idempotencyKey) {}
record NewItem(int itemTemplateId, long count, int enchantLevel) {}
// SENT (committed or replayed), REFUSED (with the reason), FAILED (nothing changed, the caller may send again)
record SystemMailOutcome(SystemMailResult result, @Nullable MailRefusal refusal) {}
```

- `sendSystem` creates the items in the mail inside the send transaction; a repeated key sends nothing again. It
  validates the mail against static data before the transaction and throws for an invalid one (unknown template,
  blank subject): that is a caller bug, not an outcome. The outcome reaches the caller on `resultLoop`; an `Unknown`
  commit is resolved first. The High Five birthday gift is the first caller (§4.7) and derives its key from character
  and anniversary year; the platform adapter calls it at stage 5.
- `hasAttached` answers the ownership checks of scripts and events that also look into the mailboxes.
- `onWorldEntered` tells a character entering the world about unread mail.

### 3.4 Chronicle SPI

On the world loop, over live objects:

```java
public interface MailItems {
    List<Integer> mailable(int characterHandle);
    // marks the items and the fee pending, captures their rows and snapshots; ITEM_NOT_MAILABLE, NOT_ENOUGH_ADENA, BUSY
    ReserveResult<Reservation> reserve(int characterHandle, List<ItemCount> items, long adena);
    void release(Reservation reservation);
    void applyOutgoing(Reservation reservation);            // after commit, without writing the database
    // room for incoming items, the stacks they merge into marked pending; adena is the signed change of the adena row
    // holder: INVENTORY, or WAREHOUSE for expired attachments of an online owner
    ReserveResult<IncomingTargets> incomingTargets(
            int characterHandle, HolderType holder, List<AttachmentSnapshot> items, long adena);
    void release(IncomingTargets targets);
    void applyIncoming(IncomingTargets targets, List<CommittedItemRow> committedRows);
    long adenaLimit();
}

public interface MailParticipants {
    ContextResolver<MailActor> context();                   // the character a mail command acts for
    Executor loop();                                        // where results and outcomes are delivered
    Optional<ParticipantState> state(int characterHandle);   // empty: the character is not in the world
    Optional<MailActor> online(UUID characterId);
    boolean loading(UUID characterId);                      // rows being read for a selection: write nothing by delta
    boolean refusesMailFrom(String receiverName, UUID senderId);   // an online receiver's block list or refusal mode
}

record MailActor(int characterHandle, UUID characterId, String name, ClientPort port) {}
record ParticipantState(boolean peaceZone, boolean inCombat, boolean dead, boolean busy, boolean tradeAllowed,
        boolean mailBlocked, boolean transactionsBlocked, boolean gm) {}
```

`busy` covers trading, store mode and enchanting; `mailBlocked` and `transactionsBlocked` are the chronicle's jail
rules (no mail at all; no attachments or cash on delivery). `online` also finds a character loaded into a session but
not yet in the world.
Each mail transaction names its participants as `holders()`, offline ones included, so a login racing a commit waits. The
submitter saves and holds them before the transaction starts
([persistence.md §3.1](../003-engine-core/persistence.md#31-online-and-offline-sides)) or answers `busy`, and the handler ends the hold in `finally` (D21). The registries behind
it (in-flight characters, pending items, awaited stacks) are owned by the world loop: their accessors check the
owner like every single-writer state ([execution.md §7.2](../003-engine-core/execution.md#72-locks-removed-from-game-state-e6)), so a call from another thread
fails instead of corrupting the marks that guard value. A character leaves memory only after its logout save
committed (D28), so mail never writes by delta a character whose memory is still to be saved; a selection of that
character waits until it is saved and released, then loads the saved rows. A command whose actor left the world while
its read was running (`state` empty) ends silently (D21).
A character whose rows are being read for its selection is loading
([persistence.md §3.1](../003-engine-core/persistence.md#31-online-and-offline-sides)): `loading(UUID)` answers for
it, `online` keeps its meaning, and nothing writes its rows by delta. A receive whose cash on delivery goes to a
loading sender is tried again after a pause (`BackgroundQueries.runAfter`) until the sender is built and then pays it
as online; an expiry into a loading owner's warehouse leaves the mail due for the next poll
([#204](https://github.com/l2nx/nx-l2/issues/204)).

Inside a value transaction, over the chronicle's tables:

```java
public interface MailItemStore {
    Optional<Recipient> findRecipient(String name);
    Optional<Recipient> findRecipient(UUID id);
    boolean isBlocked(UUID receiverId, UUID senderId);
    List<ItemMovement> toMail(UUID mailId, List<ReservedItem> items);
    CreatedItems createInMail(UUID mailId, List<NewItem> items);
    // online: the stacks of an online target, absolute; null: an offline target, by delta with merge
    ItemTransfer toCharacter(UUID mailId, Holder target, List<ItemRowState> online) throws ValueRefusal;
    List<ItemMovement> toMailOf(UUID fromMailId, UUID toMailId);
    ItemTransfer adena(Holder holder, long delta, ItemRowState online) throws ValueRefusal;
    int liveItemsInMail(UUID mailId);
    List<ItemMovement> destroyInMail(UUID mailId);          // a mail nobody can get any more
    List<CommittedItemRow> rows(List<UUID> itemIds);        // committed rows, outside a transaction (replay)
    void checkCreatable(List<NewItem> items);               // static data only; sendSystem validates before the transaction
}
```

An item created after the character's last save has no row yet: its `ItemRowState` carries the whole row
(`unstoredRow`) and the store inserts it before moving it, so a fresh item or fresh adena can be mailed at once.
Every `ItemMovement` goes to the runner, which writes its ledger row. A replayed transaction carries its ledger rows
(`Replayed.movements`): the module reads the rows they name through `rows` and applies them to an online character as
after a commit. Moving a mail item into a character's memory after a commit never writes the database: a part of the
memory stack that is already gone is dropped from memory only. The transaction side reads nothing the loop owns: the
`RECEIVER_GM_ONLY` check reads the access levels from an immutable set the chronicle publishes on load and reload.
High Five implements the three interfaces in its `mail` slice: `WorldMailItems` and
`WorldMailParticipants` on the loop, `MailItemRepository` in the transaction, the item rows through the shared
mapping (D27). The reservation of item rows, their apply after commit and the moves of character rows are the
chronicle's `item` slice (`ItemReservations`, `ItemRows`), shared with freight
([persistence.md §3.2](../003-engine-core/persistence.md#32-which-transfers-are-value-transactions)). The mapping of `MailType` to the wire, the system sender name and the inventory refresh after a move
are protocol code of the chronicle's adapter.

### 3.5 Value transaction runner (`engine/core` persistence)

```java
public interface ValueTransactions {
    <R> void submit(ValueTransaction<R> tx, Executor resultLoop, Consumer<ValueOutcome<R>> onOutcome);
    // resolves an Unknown outcome: Replayed when the key committed, Failed when it did not and now cannot
    void lookup(ValueTransactionType type, UUID idempotencyKey, Executor resultLoop,
            Consumer<ValueOutcome<Void>> onOutcome);
}

public interface ValueTransaction<R> {
    ValueTransactionType type();
    UUID idempotencyKey();
    R execute(ValueContext context) throws ValueRefusal;
}

sealed interface ValueOutcome<R> permits Committed, Replayed, Refused, Failed, Unknown {}
```

`ValueTransactionSubmitter` submits a transaction and dispatches its outcome to a `ValueOutcomeHandler`
(committed, replayed with the recorded subject (D26), refused, failed), resolving `Unknown` by lookup with spring-core
`ExponentialBackOff` (D25); `BackgroundQueries` runs read-only
queries off the loop and delivers them to it; the lists and letters a player opens go through `OwnerQueries`, one of a player at a time. All are `engine/core` beans used by every slice. The runner executes `execute` in one `TransactionTemplate` on Boot's task executor, records the transaction and its
ledger rows, and offers the outcome to `resultLoop`; semantics in
[persistence.md §3](../003-engine-core/persistence.md#3-value-transactions).

## 4. Flows

Every refusal is a `MailRefused` to the acting character. A request to receive, return or cancel always gets an answer
while the character is in the world: a mail that is not in its box (settled meanwhile, somebody else's or unknown, all
alike) answers `ALREADY_RECEIVED`, one that cannot be read `FAILED`.

### 4.1 Send

1. **On the world loop:** postbox and attachments enabled; access level allows trade; attachment rules from the
   settings; not busy; not jailed (`mailBlocked`, or `transactionsBlocked` with attachments); an online receiver does
   not refuse the sender (`refusesMailFrom`); text bounds (name 1–16, subject 1–128, body up to 512); at most 8 attachments, each mailable and
   owned in that count; cash on delivery only with attachments and within the adena limit; fee affordable; send
   interval. Then the items and the fee are reserved and the snapshots taken; the partition creates the key.
2. **In the transaction:** resolve the receiver by name (`RECEIVER_NOT_FOUND`, `RECEIVER_SELF`, `RECEIVER_BLOCKED`,
   `RECEIVER_GM_ONLY`); the receiver's inbox and the sender's sent box below `mailbox-limit`; insert the mail
   and its snapshot rows; move the items (a whole row to `MAIL`, a part of a stack as a new row); take the fee.
3. **On commit:** apply to the sender, `MailSent` to the sender, `MailArrived` to the receiver if online.

### 4.2 Mailbox and reading

Lists and open mail are read-only queries off the loop; the result returns to the partition and is emitted as a view
event. Opening an unread received mail sets `read_at` (a conditional write) and emits `MailStateChanged`. Attachments
are always shown from the snapshot rows; whether they can still be taken comes from `attachments`. At world entry an
unread count query emits `MailArrived` when it is above zero. A box holds at most `mailbox-limit` visible mails, newest
first; when more are visible (returns are never refused), `ATTACHED` mails take the places first, so no attachment
drops out of the list.

### 4.3 Receive

1. Read the mail and its snapshot rows off the loop.
2. **On the loop:** attachment rules; the mail is the receiver's and `ATTACHED` (else `ALREADY_RECEIVED`); inventory
   slots and weight for the snapshot items; adena for the cash on delivery; reserve the receiver's adena and the stacks
   to merge into; take the sender's adena state if the sender is online.
3. **In the transaction:** condition `attachments = 'ATTACHED'`; move the live items to the receiver; pay the cash on
   delivery to the sender (online absolute, offline delta or a new adena row); settle `RECEIVED`, or `DESTROYED`
   without charging when no live item is left (D18).
4. **On commit:** apply to both characters, system messages to both, `MailStateChanged`; after a paid mail a fresh
   received list, since the client keeps the payment flag of a list it already shows. A claim settled `DESTROYED`
   (D18, D22) answers the receiver `MailDone ATTACHMENTS_DESTROYED` and `MailStateChanged`, tells the sender nothing,
   moves nothing and sends no fresh list.

A payment that would take the sender's adena over the adena limit is refused with `SENDER_ADENA_LIMIT` (the client's
"the opponent cannot accept the adena"); the receiver can still return the mail. A stackable template the receiver
(or the paid sender) has no stack of is reserved as awaited (`IncomingTargets.newStackTemplates`): a stack of it
created during the transaction is not saved and merges into the committed row, so memory and database keep one stack.

### 4.4 Return, cancel, delete

- **Return** (receiver): attachment rules; `ATTACHED`, not a returned mail, a `PLAYER` mail (else `NOT_RETURNABLE`);
  creates the returned mail (D16) and notifies the sender.
- **Cancel** (sender): attachment rules; `ATTACHED` (else `ALREADY_RECEIVED`); the items back to the sender with
  merge; hides the mail for the receiver.
- **Delete** (either side, several mails at once): hides each mail whose attachments are not `ATTACHED`, refuses the
  rest with `HAS_ATTACHMENTS`, and reports every hidden mail.

### 4.5 Expiry

`MailExpiry` runs on the background executor every `expiry-poll`: each poll reads one batch of due mails ordered by
`(expires_at, id)` after a cursor carried between polls, starting over when a batch comes back short, and runs one
expiry transaction per mail of it, started 50 ms apart: each saves its online owner first, and gifts of one event expire for everybody at once. A mail it could not expire (refused, failed, or held by an owner in flight or
loading) is deferred in the job's memory with the module's backoff and skipped until its pause is over, and the cursor
moves past it, so neither a mail that keeps failing nor a full batch of them stops the others; a restart forgets the deferrals and tries each due mail once more. A failure is logged
once per attempt with its stack trace, a refusal at debug. Attachments still `ATTACHED` move to the warehouse of the sender (the receiver for system mail),
merged into existing stacks, whether the owner is online or not; an online owner's loaded warehouse is updated on
commit. An offline receiver of an expired system mail no longer leaves orphaned item rows, a defect of both Mobius
trees. For an online owner the job first reserves the stacks of the loaded warehouse on the loop, like a receive; a
stack another transaction holds leaves the mail due for the next poll. The warehouse has no capacity check here, as
in the legacy return: a refusal would hold the attachments in the mail forever. Adena over the adena limit is refused
(`ADENA_LIMIT`) and the mail stays due until there is room. A returned mail expires to its original sender (its
receiver); a mail whose owner no longer exists has its attachments destroyed (D17).

### 4.6 Character deletion

The deletion of a character calls `MailService.onCharacterDeleted` before its row is removed: one transaction
returns its `ATTACHED` received player mail to the live senders, destroys the attachments of the rest (system mail,
sender gone) and drops the cash on delivery of its sent mail; the foreign keys then null its id (D17). Expiry treats a
mail whose warehouse owner no longer exists the same way. The character row is removed only once the mail transaction committed; a failed attempt
leaves the character, and the deletion is tried again the next time the character list is shown (a due deletion is
`now >= deleteAt`, an immediate one sets `deleteAt = now` first).

### 4.7 Birthday gift (High Five)

The script `CharacterBirthday` runs at the daily reset. Off the loop (`BackgroundQueries`), it selects every character
created at least one year ago whose last anniversary (creation time plus whole years, in UTC) has passed and who has
no `BIRTHDAY` mail sent at or after that anniversary; for each it sends a `BIRTHDAY` system mail with the configured
gift, keyed by character and anniversary year. A gift lost to a failure, a late reset or a restart is picked up by the
next reset, and the key keeps a gift sent twice from arriving twice. One character's send that throws or fails is
logged with its stack trace and does not stop the rest. A blank subject or an unknown gift template fails at start
(the template check runs once item templates are loaded) and fails an admin config reload, not the reset.

## 5. Platform events (stage 5)

The adapter will publish one event per committed transaction from the outbox
([persistence.md §5](../003-engine-core/persistence.md#5-outbox)): sent, received, returned, cancelled, read, deleted,
expired, with the mail id and the snapshot rows of the items that moved. The outbox table and its publisher come with
the adapter; the transactions above are where they are written.

## 6. Verification

- **Unit:** every handler on `WorldLoopExtension`, each refusal and each setting; an exception in apply or in an
  event still releases the reservation and ends the in-flight mark; a second command of a character in flight is
  refused `BUSY`; a `DESTROYED` claim with an online sender emits only the receiver's notice; an actor gone after the
  read ends the command silently; the registry accessors fail off the loop. The High Five snapshot of an item with
  enchant, augmentation, attack and defence elements, enchant options, mana and a time limit (`ItemSnapshots`); the
  reserve gameplay checks against a real `Player` with a pending item; a failed logout save keeps the character
  loaded and retries.
- **PostgreSQL integration (Testcontainers):** the repositories and every transaction; a retry with the same key
  replays; receive against cancel and receive against expiry commit exactly one; a transaction whose connection is
  killed before commit changes nothing; offline receive and expiry with stack merge; after every flow, a purge by
  template and a character deletion, the ledger of each mail holder sums to the live items of its mail; the expiry
  job expires a due mail behind a full batch of mails that keep failing; the birthday selection picks a missed
  anniversary, skips a character already gifted since it and computes the anniversary year at the New Year boundary;
  the mail item rows written by the mail store and by the legacy repository are the same row.
- **Architecture:** `SliceLayoutRules` runs its layout rules over `app.l2nx.engine.mail` (fixed subpackages,
  commands and handlers, view events, ports, repositories, `engine/core` kept off the module's internals), and one
  more rule holds every class of the chronicle root `app.l2nx.highfive` (the protocol adapter, the `mail` slice,
  scripts) to the module's root, `command/` and `view/`: none depends on `system/`, `model/`, `template/` or
  `repository/`. No Spring Modulith verify runs over the engine root: it holds one module, so the verify would compare
  nothing, and the consumers live in the chronicle root. The module depends on no chronicle by its Gradle
  dependencies. The loop side of the High Five mail slice is every implementation of `MailItems` and `MailParticipants`
  (found by type, not listed by name) and depends on no repository, `JdbcClient` or `DataSource`; since legacy item
  code reaches the database through long call chains a static rule cannot follow, the High Five mail flows also run
  against PostgreSQL behind a test probe that records the statements of loop threads and assert there are none.
- **Real client (relay):** send with enchanted, augmented and elemental items and cash on delivery, receive, open the
  mail again and see the snapshot, press Receive on it, return, cancel, delete, expiry; a double click on Receive of
  two mails with the same stackable item gives one stack; a birthday gift; screenshots for the dev portal page.

## 7. Out of scope

- **The legacy repository's own bulk deletes outside mail** (inventory, warehouse) write no ledger rows: those holders
  have no ledger sum yet (§2.1); they join when E3 moves their flows onto value transactions
  ([#155](https://github.com/l2nx/nx-l2/issues/155)).
- **One transaction per character save** ([#106](https://github.com/l2nx/nx-l2/issues/106)): D28 keeps a failed save
  from being followed by a delta write; making the save itself atomic is its own issue.
- **Queueing a command behind a transaction in flight** (D20): refused instead, the client retries.

## 8. Open questions

None.

## 9. Documentation

Dev portal page `docs/public/{en,ru}/features/mail.md` (l2nx.dev `/core/features/mail/`): the functional part with
in-game screenshots and the technical part (module, value transactions, snapshot, history). The diagrams are
generated by `docs/diagrams/mail/` (shared helpers in `docs/diagrams/svgkit.py`).

## 10. Deferred

- Outbox and adapter commands for mail (stage 5, [#13](https://github.com/l2nx/nx-l2/issues/13)).
- A client patch that hides Receive and Cancel on a settled mail ([#154](https://github.com/l2nx/nx-l2/issues/154),
  [client-protocol.md §4](client-protocol.md#4-snapshot-in-the-mail-window)).
- Trade, warehouses and stores on value transactions (E3, [#155](https://github.com/l2nx/nx-l2/issues/155)).
