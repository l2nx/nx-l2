# 013 — L2NX adapter host

How the game server hosts `nx-gs-adapter`, the library that connects a game server to the L2NX platform. Stage 5
([spec 001 §11](001-project-design.md#11-stages)), issue [#331](https://github.com/l2nx/nx-l2/issues/331). Status:
design, nothing is implemented yet.

## 1. Rules

- **The game never depends on the platform.** With the platform, Kafka or the adapter down, the server starts, plays,
  saves and stops as a server without it. No game code waits for the adapter.
- **Off by default.** Without `l2nx.adapter.enabled=true` there is no adapter thread, table, connection or periodic
  system.
- **Commands change the game only on the world loop,** like every other input
  ([spec 003, layout §4](003-engine-core/wiring-layout.md#ports)).
- **The adapter keeps what it already does:** handshake, reconnects, Kafka, heartbeat, its `l2nx_*` tables, change
  detection of every sync. The host adds only its data and its handlers.
- **Sized for 10,000 players online.**

## 2. Module

`engine/adapter` (`app.l2nx.engine.adapter`) is an auto-configuration under one condition,
`l2nx.adapter.enabled=true`. It holds the lifecycle, the settings, the connection pool, the game-independent events and
the outbox relay. The chronicle implements its SPI in the slices that own the data: `OnlineCounts` first, then catalogs,
runtime state, entity mappings and command handlers. The `app.l2nx:nx-gs-*` artifacts come from the `maven-oss`
repository that [#259](https://github.com/l2nx/nx-l2/issues/259) adds.

### Settings

`AdapterProperties` (`l2nx.adapter.*`), in the places every other setting has
([spec 002 §4](002-spring-boot-runtime.md#4-configuration)):

| Key            | Meaning                                                                                   |
| -------------- | ----------------------------------------------------------------------------------------- |
| `enabled`      | switch, `false` by default                                                                |
| `platform-url` | required when enabled                                                                     |
| `gs-key`       | required when enabled; a secret, normally `L2NX_ADAPTER_GSKEY` in the environment         |
| `pool-size`    | connections of the adapter's pool, 4 by default                                           |

- The adapter reads a properties file and JVM system properties only. Before its start the host sets the system
  properties of the values above and `l2nx.shutdown-hook=false`. Every other key of the adapter stays where the adapter
  documents it. Rejected: `l2nx.properties` as the operator's file, a second place for settings and for a secret.
- **A configuration error fails the start of the server,** unlike an unreachable platform: `start()` only logs it, so the
  host first resolves the configuration itself (`ConfigResolver.resolve()`), which rejects a malformed key or a URL that
  is not HTTPS. It also fails when a file the adapter reads sets one of the host's keys, since the file wins.
- `l2nx-app.properties` stays a file of the adapter: it reloads while the server runs.

### Connections

The adapter gets a Hikari pool of its own, against the advice of `JdbcConnectionSource` to share the host's, with the
URL, role and schema of `spring.datasource`. The game's pool equals its executor, so that a started write never waits
for a connection ([spec 006 §1](006-database.md#1-one-database-a-schema-per-server)); a database sync reading a window
of 500,000 rows would break that, and it holds its connection until Kafka has acknowledged the changes. The pool is not
a `DataSource` bean, so Boot's own `DataSource` and the readiness group do not change. Its `l2nx_*` tables live in the
server's schema under the adapter's own Liquibase history tables.

## 3. Lifecycle

| Moment                                                | What happens                                                                           |
| ----------------------------------------------------- | -------------------------------------------------------------------------------------- |
| start, after the world phase, before the game port    | providers and the world loop as `hostExecutor` registered, `migrateSchema()`, `start()` |
| `ApplicationReadyEvent`                               | server started, `runtimeSync().hostStarted()`                                          |
| `ContextClosedEvent`, before any phase stops          | server stopping                                                                        |
| stop, after the game port, before the world phase     | the host executor refuses new work: a command after the world save would be lost       |
| stop, after the world phase, before the loops stop    | `NxAdapter.shutdown()`: events of the final logouts and saves are still delivered       |

- The host migrates the adapter's tables itself, before `start()`: on the adapter's own thread a stop in the middle
  would leave the Liquibase lock taken, and every later start would fail. A failed migration is logged and leaves the
  adapter `FAILED`; the server plays on. The handshake runs on the adapter's threads.
- The two stop steps need two `SmartLifecycle` beans, since one bean has one phase. Rejected: one stop before the world
  phase. The logouts of the final save would not be sent, and the platform would estimate the end of those sessions.
- **Server started waits for the connection.** The adapter drops an event published before its handshake, so the module
  publishes it once both the server is ready and the module is connected, once per process, with an id that carries the
  time of readiness.
- **State** is a health contributor with the adapter state as a detail: `UP` when `ACTIVE`, otherwise `UNKNOWN`, which
  leaves the overall status and the readiness group as they are.

### What the adapter has to change first (release A1)

Additive: a host that does not use them notices nothing. Without them this host needs workarounds that would be thrown
away. Modules `kafka`, `commons`, `core`:

1. **`l2nx.shutdown-hook`** (`true` by default). `start()` and the adapter's Kafka client each register a JVM shutdown
   hook. On SIGTERM hooks start in an unspecified order and run in parallel, so the producer closes while Spring still
   saves the world, and the stopping event and the final events are lost. With `false` neither registers one, and the
   host calls `shutdown()`.
2. **`ServiceProviders.register(spi, instance)`** next to `ServiceLoader`. Every provider is built by `ServiceLoader`
   through a constructor without arguments, so a Spring bean cannot be one. Every module looks providers up through this
   one class. Rejected: a static holder and a delegating class per provider, 25 of them with the catalogs.

## 4. Threads

- **Into the game:** `hostExecutor` is the world loop's `Loop.execute`. A handler runs on the adapter's single command
  thread, translates ids (§5) on the adapter's IO pool and hops to the loop, which checks whether the entity is in the
  world. A handler that waits for a commit takes a `DeferredReply`, so one slow save does not hold the commands behind
  it. `host().sync` is never called on the loop.
- **A refused hop:** a handler answers `UNAVAILABLE` only when nothing of its command has run. In every other case the
  adapter's own answer stays, `INTERNAL_ERROR`, which the platform reads as an unknown outcome.
- **Out of the game:** `NxEvents.publish` only puts the event into a bounded queue, so the loop calls it directly.
- **Shared state** crosses only as an immutable snapshot the loop publishes (§7).
- **Commands are at most once:** the adapter commits the offset before it dispatches. The platform repeats an unanswered
  command, so a command that moves value passes its key as the `idempotency_key` of the value transaction
  ([persistence §3](003-engine-core/persistence.md#3-value-transactions)).

## 5. Platform id

The platform and the adapter name entities by `long`; the server by UUIDv7. Characters, clans, items and mails get a
second identity, `platform_id bigint NOT NULL UNIQUE`.

- **One id space for all kinds,** as object ids are in the game: `ItemDbDto.ownerId` is a character or a clan without
  saying which.
- **Assigned by the database:** the column default is `nextval` of one sequence. No insert names the column and no update
  writes it. One changeset after the engine modules' changelogs adds the sequence and the four columns, so existing
  databases migrate and nothing is recreated.
- **Lives as long as the row,** and a whole item keeps its row wherever it goes: inventory, warehouse, mail, another
  owner, the ground. A start deletes the rows of items on the ground, except those `ground_items` brings back: such an
  item is restored from its row, with everything it carries. A split is a new item. So is one sold to a merchant and
  bought back: the sale destroyed it.
- **Read where it is needed.** The database sync and the outbox read it by SQL. A character and a clan carry it in
  memory, loaded with their row, for runtime state and events. A handler resolves the id of a command by the unique
  index.
- **An entity without a row has no platform id,** and the platform does not know it. An event or an answer that names an
  item created since the last save leaves after the commit of its row, with the id. A command naming an id no row has is
  refused with `NOT_FOUND`.
- **Unique within one server only.** The platform names an entity by the server's id and `platform_id`. A merge of two
  servers keeps the UUIDs and gives the rows of the absorbed server new platform ids, so the platform sees them as new
  entities of the target server. Across servers only the UUID identifies an entity.
- **Range.** The item and mail ids of offline fishing, private store lines and command receipts are `int` in the
  adapter, and the platform narrows ids for them. How long 2^31 ids last at 10,000 players online around the clock,
  estimated from assumed rates of new stored rows (new stacks, splits, unstackable items, mails), not measured:

  | New rows per player and hour | Ids per day | `int` lasts |
  | ---------------------------- | ----------- | ----------- |
  | 10                           | 2.4 million | 2.4 years   |
  | 60                           | 14 million  | 5 months    |

  So the fields become `long` in the adapter and on the platform before a server of that size opens; a test server does
  not wait for it. On the JSON wire nothing changes. An id per created object instead of per stored row would use up
  `int` within days.

Rejected:

- ids allocated in the server by blocks, as the first version of this section had it. An id would exist before the row,
  but every insert, load and split has to carry it, a registry entry may exist for an entity whose row was never read,
  so a save could replace a stored id, and an allocator that fails after a reservation leaves items marked and the stop
  waiting for them;
- a sequence per table: `ItemDbDto.ownerId` would name a character and a clan with one number;
- the wire handle: reused, and restarts with the process;
- a number derived from the UUID: 64 bits do not fit JavaScript numbers, and the database sync reads by ranges of the
  key, which needs dense keys;
- UUIDs in the platform's contract: it would change every service and the live servers.

## 6. Events

- **Server started, stopping, online.** Online is a snapshot every 60 s, counted by a periodic system of the world loop
  in one pass over the players and published from it. Buckets: `TOTAL`, `UNIQUE` (distinct pairs of hardware id and
  address among connected players, unknown ones skipped), `OFFLINE_TRADE`, `FISHING`.
- **Events that follow from a value operation go through an outbox** ([persistence
  §5](003-engine-core/persistence.md#5-outbox)): a row in the transaction of the operation, sent after the commit and
  deleted after the broker's acknowledgement, at least once; the platform drops duplicates by the event id. Rows are
  written only while the adapter is enabled.
- **Library first:** [Namastack Outbox](https://github.com/namastack/namastack-outbox) (Apache 2.0, Spring Boot, JDBC,
  order per key, retries). Delivery 7 checks it against the points below and the load, and records the result here; an
  own table with one relay task is the fallback.
- **What the outbox has to hold,** whichever it is:
  - a value transaction and a linked move both write it. A linked move writes such a row as an `UnheldRow`; its id is made
    on the loop and the insert is `ON CONFLICT (id) DO NOTHING`, since a move whose commit answer was lost writes its
    rows again;
  - order per key (a character, a clan), with one unacknowledged send per key. The adapter sends private trades without a
    key, so those have no order;
  - an event the adapter can never deliver (`UndeliverableEventException`: no topic, no binding) is logged, counted and
    deleted, or it would block everything behind it;
  - an outage does not fill the disk: rows older than 3 days are deleted, counted and logged; a gauge shows the age of
    the oldest one.
- **Load,** estimated at 10,000 online with 20 such operations per player and hour: 56 rows a second, 280 at a fivefold
  peak, about 15 million rows after an outage of 3 days.
- **Acknowledged publish** exists in the adapter's core since 0.71.0 (`EventsPublisher.AcknowledgedEvents`).
- **Rejected: the event publication registry of Spring Modulith** (2.2.0, checked in its sources), a registry of listener
  calls and not a queue. It takes three commits per event; the listener starts on a persistence thread that still holds
  its connection and takes a second one, while the pool has as many connections as threads; a resubmitted event is not
  ordered against newer ones.
- **Facts come from the slices as domain events,** each added with the delivery that publishes it
  ([layout §4](003-engine-core/wiring-layout.md#4-layout)), raised after the change and carrying values, not live objects.
  Clan: created, disbanded, member joined and left (why, by whom), leader changed, level changed, war declared and ended
  (who, why). A chat line that was delivered, after the filter. The other facts of the contract (login, logout, death of
  a character or a boss, siege end, olympiad result, profession, trades, mail) follow the same rule.
- Every other event (chat, login, deaths) may be lost on overflow; the queue is sized by a load run.

## 7. Sync

- **Game data and settings:** providers map the loaded templates. They return `null` until the world is loaded: an empty
  collection would delete the catalog on the platform.
- **Runtime state:** the adapter reads all live entities every 10 s on its own thread. A periodic system of the world
  loop builds the immutable records of all players once in that period and publishes the array `snapshot()` reads. The
  pass is measured at 10,000 players before it ships; if it does not fit the budget, it is spread over the period.
- **Database sync** reads PostgreSQL after release A2 ([#13](https://github.com/l2nx/nx-l2/issues/13)): the same hash
  comparison, with `bit_xor` over a row hash, inside a `REPEATABLE READ, READ ONLY` transaction. Rejected: logical
  replication. It needs `wal_level=logical` and a role with `REPLICATION`, and its slot keeps the write-ahead log of a
  server whose platform is unreachable until the disk is full. The design lives in the adapter's repository.
- Database sync sees write-behind state up to 30 s late; what the platform must see at once is an event.

## 8. Commands

A command without a handler answers `UNSUPPORTED_COMMAND`, so they land in groups:

- **Server commands** (chat message, kick, ban, access level, character lock, system mail, item creation and removal)
  become commands of the slices that own them. Order: chat, kick, ban first.
- **Player actions** (mail, item use and equip, enchant, augmentation, shops, private stores) have no path of their own.
  A runner plays the adapter's 557 scenario of the command: its client packets enter through the same protocol 557
  adapter a client uses, and the packets that adapter would send go back to the scenario. The game rules stay in the
  handlers players already use. It starts after the 557 adapter is on `main`
  ([#28](https://github.com/l2nx/nx-l2/issues/28)) and gets its section here first: how a character without a client is
  loaded, and how the replies reach both the scenario and a connected player.

## 9. Threat model

| Attacker                                     | Controls                              | Answer                                                                                                                                      |
| -------------------------------------------- | ------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- |
| a player                                     | text and actions in the game          | reaches the platform only as data of an event; nothing a player sends becomes a command                                                     |
| someone on the network                       | traffic between server and platform   | the handshake is HTTPS only, enforced by the adapter; the broker's protocol and credentials come from it; the server opens no port          |
| someone who reads the server's configuration | the server key                        | the key is never logged, `env` and `configprops` stay closed ([spec 002 §7](002-spring-boot-runtime.md#7-http-management-surface))           |

Out of scope: the platform itself and the operator's own machine. An operator who enables the adapter trusts the platform
with administrator rights over the game, as with any hosted control panel.

## 10. Deliveries

| #   | Delivery                                                                              | Needs                       |
| --- | ------------------------------------------------------------------------------------- | --------------------------- |
| 1   | `engine/adapter`: settings, pool, lifecycle, health, server started, stopping, online | A1, #259                    |
| 2   | platform ids                                                                          | —                           |
| 3   | game data catalogs and settings                                                       | 1                           |
| 4   | runtime sync                                                                          | 1, 2                        |
| 5   | server commands: chat, kick, ban, then the rest                                       | 1, 2                        |
| 6   | database sync and its entity mappings                                                 | 1, 2, A2                    |
| 7   | outbox, mail first                                                                    | 1, 2                        |
| 8   | player actions through scenarios                                                      | 1, 2, `long` ids, #28       |

**Tests.** Unit tests of the module against the adapter's public contracts. One end-to-end test in a JVM of its own (the
adapter is a static singleton that starts once): the real adapter, a stub of the platform's handshake over HTTPS, Kafka
and PostgreSQL in Testcontainers. It checks that the events arrive, that a command is answered, and that a server whose
platform refuses connections starts, plays and stops. The boot tests check that nothing of the adapter exists while it is
off.

**Open:**

- Events of accounts belong to the login server, and the platform names an account by its login, which the game schema
  does not store. Whether the login server hosts the adapter too is decided before delivery 5 reaches account commands.
