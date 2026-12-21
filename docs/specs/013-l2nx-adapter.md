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
| `options`      | map of any other adapter key without its `l2nx.` prefix, e.g. `[events.queue-capacity]`   |

- The adapter reads a properties file and JVM system properties only. Before its start the host sets the system
  property `l2nx.<key>` for each value. Rejected: a second configuration file for the operator, `l2nx.properties`.
- A missing required key fails the start of the server: a configuration error, unlike an unreachable platform.
- `l2nx-app.properties` stays a file of the adapter: it reloads while the server runs.

### Connections

The adapter gets a Hikari pool of its own with the URL, role and schema of `spring.datasource`. The game's pool equals
its executor, so that a started write never waits for a connection
([spec 006 §1](006-database.md#1-one-database-a-schema-per-server)); a database sync reading a window of 500,000 rows
would break that. The pool is not a `DataSource` bean, so Boot's own `DataSource` and the readiness group do not change.
Its `l2nx_*` tables live in the server's schema under the adapter's own Liquibase history tables.

## 3. Lifecycle

| Moment                                                | What happens                                                                           |
| ----------------------------------------------------- | -------------------------------------------------------------------------------------- |
| start, after the world phase, before the game port    | providers and the world loop as `hostExecutor` registered, `NxAdapter.start()`         |
| `ApplicationReadyEvent`                               | server started                                                                         |
| `ContextClosedEvent`, before any phase stops          | server stopping                                                                        |
| stop, after the game port, before the world phase     | the host executor refuses new work: a command after the world save would be lost       |
| stop, after the world phase, before the loops stop    | `NxAdapter.shutdown()`: events of the final logouts and saves are still delivered       |

- `start()` returns at once; migration and handshake run on the adapter's threads. A failure there leaves the adapter
  `FAILED` with an error in the log, and the server plays on.
- The two stop steps need two `SmartLifecycle` beans, since one bean has one phase.
- **Server started waits for the connection.** The adapter drops an event published before its handshake, so the module
  publishes it once both the server is ready and the module is connected, once per process, with an id that carries the
  time of readiness.
- **State** is a health contributor with the adapter state as a detail: `UP` when `ACTIVE`, otherwise `UNKNOWN`, which
  leaves the overall status and the readiness group as they are.

### What the adapter has to change first (release A1)

Additive; without them the host needs workarounds that would be thrown away:

1. **`l2nx.shutdown-hook`** (`true` by default). `start()` always registers a JVM shutdown hook. On SIGTERM hooks start
   in an unspecified order and run in parallel, so the adapter closes while Spring still saves the world, and the
   stopping event and the final events are lost. The host sets `false` and calls `shutdown()` itself.
2. **`ServiceProviders.register(spi, instance)`** next to `ServiceLoader`. Every provider is built by `ServiceLoader`
   through a constructor without arguments, so a Spring bean cannot be one. Every module looks providers up through this
   one class. Rejected: a static holder and a delegating class per provider, 25 of them with the catalogs.
3. **A refused host executor answers `UNAVAILABLE`,** as its timeout does, not `INTERNAL_ERROR`.

## 4. Threads

- **Into the game:** `hostExecutor` is the world loop's `Loop.execute`. A handler runs on the adapter's single command
  thread, translates ids (§5) there and hops to the loop. A handler that waits for a commit takes a `DeferredReply`, so
  one slow save does not hold the commands behind it. `host().sync` is never called on the loop.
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
- **Allocated in process** by `PlatformIds` (`engine/core`, `identity`) from one PostgreSQL sequence, by blocks of
  100,000 (the sequence's `INCREMENT`). The next block is fetched in the background when half is used, so the loop never
  waits. The rest of a block is lost at a restart; an id is never reused.
- **Given when the entity's row is first built,** not when the object is created: most drops are merged into a stack or
  vanish and never need one. Then it is kept in `IdentityRegistry` next to the UUID and the wire handle, and stored.
- **Stable for the life of the entity.** A dropped item leaves `items` for `ground_items` and comes back as a new row,
  so `ground_items` carries the column too.
- **Translation stays at the edge.** Game code keeps working with handles. A handler resolves a platform id of an
  entity in memory through the registry, any other by the unique index, off the loop.
- **Range.** The item and mail ids of offline fishing, private store lines and command receipts are `int` in the
  adapter, and the platform narrows ids for them. They become `long` there before the commands that carry them are
  built. On the JSON wire nothing changes.

Rejected:

- `GENERATED AS IDENTITY` on each table: a dropped and picked up item would come back with another id, a created item
  would have none until its save, and each table would count on its own.
- the wire handle: reused, and restarts with the process;
- a number derived from the UUID: 64 bits do not fit JavaScript numbers, and the database sync reads by ranges of the
  key, which needs dense keys;
- UUIDs in the platform's contract: it would change every service and the live servers.

The baseline changes in place, so existing development databases are recreated
([spec 006 §2](006-database.md#2-migrations)).

## 6. Events

- **Server started, stopping, online.** Online is a snapshot every 60 s, counted by a periodic system of the world loop
  in one pass over the players and published from it. Buckets: `TOTAL`, `UNIQUE` (distinct pairs of hardware id and
  address among connected players, unknown ones skipped), `OFFLINE_TRADE`, `FISHING`.
- **Events that follow from a value operation go through an outbox,** in the same transaction ([persistence
  §5](003-engine-core/persistence.md#5-outbox)). First candidate: the event publication registry of Spring Modulith (its
  JDBC starter, from the BOM the build already imports). It writes a publication in the business transaction, only when
  a listener exists, and marks it completed when the listener succeeds; the listener publishes through the adapter and
  waits for the broker's acknowledgement. With the adapter off there is no listener and no row. To be proven in that
  delivery: use inside the value transaction runner, order of the events of one entity, resubmission after a long
  outage. An own table is the fallback.
- **It needs release A2 of the adapter:** `NxEvents.publish` returns nothing and drops on overflow, so a relay cannot
  know that an event arrived. A2 adds a publish that completes on the broker's acknowledgement.
- Every other event (chat, login, deaths) may be lost on overflow; the queue is sized by a load run.

## 7. Sync

- **Game data and settings:** providers map the loaded templates. They return `null` until the world is loaded: an empty
  collection would delete the catalog on the platform.
- **Runtime state:** the adapter reads all live entities every 10 s on its own thread. A periodic system refreshes the
  immutable record of each player in slices spread over that period, 1,000 players a second at 10,000 online, instead of
  one long pass. `snapshot()` reads the published array. The cost of a slice is measured in a load run before it ships.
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
| 7   | outbox, mail first                                                                    | 1, 2, A2                    |
| 8   | player actions through scenarios                                                      | 1, 2, `long` ids, #28       |

**Tests.** Unit tests of the module against the adapter's public contracts. One end-to-end test in a JVM of its own (the
adapter is a static singleton that starts once): the real adapter, a stub of the platform's handshake over HTTPS, Kafka
and PostgreSQL in Testcontainers. It checks that the events arrive, that a command is answered, and that a server whose
platform refuses connections starts, plays and stops. The boot tests check that nothing of the adapter exists while it is
off.

**Open:**

- Events of accounts belong to the login server, and the platform names an account by its login, which the game schema
  does not store. Whether the login server hosts the adapter too is decided before delivery 5 reaches account commands.
