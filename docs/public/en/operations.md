---
title: Operations
description: Configure, monitor, containerize and restart the nx-l2 login and game servers.
---

Both servers run on Spring Boot. This page covers what an operator sets and watches. The login settings are
`l2nx.login.*` keys of `application.yaml`, the network settings of both servers `l2nx.network.*`, the link between
the servers `spring.grpc.*` and `l2nx.gslink.*`, the postbox `l2nx.mail.*` ([mail](/core/features/mail/#settings)), the
game server itself `l2nx.game.*` ([below](#game-server)); the other game settings stay in the `.ini` files of `config/`.

## Configuration

| Where                     | What                                                                                                                                                          |
| ------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `config/*.ini`            | game settings (game server only)                                                                                                                              |
| `config/application.yaml` | database, management port and address, logging, `l2nx.login.*`, `l2nx.network.*`, the GS-link (`spring.grpc.*`, `l2nx.gslink.*`), the postbox (`l2nx.mail.*`) |
| environment variables     | override the Spring Boot keys of the file and of the built-in defaults                                                                                        |

`config/application.yaml` sits in the distribution (next to the `.ini` files of the game server); Spring Boot reads it without extra flags and
it overrides the built-in defaults. Environment variables win over the file: `SPRING_DATASOURCE_URL`,
`SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `SERVER_PORT`, `SERVER_ADDRESS`.

A misspelt name under `l2nx` stops the start. The server names it with its file and line:

```text
The server has no setting with this name:
    l2nx.network.auth-timeot (URL [file:config/application.yaml] - 6:18)
```

The `.ini` files move to `application.yaml` one after another. While a file that has moved still lies in `config/`, the game
server does not start: it lists what you have changed in it, under the new names. Copy that and delete the file.
`Development.ini` (`l2nx.development.*`), `GeoEngine.ini` (`l2nx.geo.*`), `Server.ini` (`l2nx.game.*`) and five files of `Custom/` have moved.

`//reload config` takes all changed settings or, when one is wrong, none. It names those that only a start reads. Packet
logging switched by `//debug packets` stays as the game master has set it until the server stops. Without the command it is a
level of the log: `logging.level.packets.server: debug` for what the server sends, `packets.client` and
`packets.extended-client` for what comes in, and `packets.server.UserInfo: "off"` leaves one packet out.

### Game server

The names stand under `l2nx.game`. `//reload config` changes `listing`, `names`, `accounts` and `hardware-id`; the others need a
start. What a game master has set by command for the server list holds until the server stops.

| Setting                              | Default     | What it does                                                                                                     |
| ------------------------------------ | ----------- | ---------------------------------------------------------------------------------------------------------------- |
| `client.host`                        | `0.0.0.0`   | address for players, no name; every IPv4 address by default                                                      |
| `client.port`                        | `7777`      | `0` takes a free one, the login server is told which                                                             |
| `registration.server-id`             | `1`         | id asked for at the first registration; it also decides the name in the server list, `1` is Bartz                |
| `registration.accept-other-id`       | `true`      | whether another id will do when this one is taken                                                                |
| `listing.types`                      | `free`      | labels in the server list: `normal`, `relax`, `test`, `no-label`, `restricted`, `event`, `free`                  |
| `listing.age`                        | `0`         | `15` or `18` shows an age limit                                                                                  |
| `listing.brackets`                   | `false`     | `[]` before the name of the server                                                                               |
| `listing.max-players`                | `2000`      | players at the same time                                                                                         |
| `names.character`                    | `.*`        | regular expression for names of characters, such as `"[A-Z][a-z]*"`                                              |
| `names.pet`                          | `.*`        | the same for pets                                                                                                |
| `names.clan`                         | `.*`        | the same for clans and their subunits                                                                            |
| `accounts.max-characters`            | `7`         | characters of one account, `0` for no limit; High Five shows 7 at most                                           |
| `hardware-id.enabled`                | `false`     | whether the hardware id is checked; only a modified client sends one                                             |
| `hardware-id.required`               | `false`     | who sends none has to leave                                                                                      |
| `hardware-id.max-players`            | `0`         | players of one computer, `0` for no limit; a limit makes the hardware id required                                |
| `hardware-id.fresh`                  | `false`     | it has to come at every entry, one from an earlier entry does not count                                          |
| `hardware-id.check-delay`            | `5s`        | time the client has to send it                                                                                   |
| `datapack.folder`                    | `.`         | where the datapack lies                                                                                          |
| `datapack.parse-in-parallel`         | `false`     | a shorter start for more load on the processor                                                                   |
| `restart.scheduled.enabled`          | `false`     | restart by schedule                                                                                              |
| `restart.scheduled.times`            | `08:00`     | times of day, such as `"08:00, 20:00"`                                                                           |
| `restart.scheduled.days`             | `wednesday` | days of the week, empty for every day                                                                            |
| `restart.scheduled.countdown`        | `10m`       | how long before it players see the countdown                                                                     |
| `restart.scheduled.announced`        | `false`     | tells a player at the entry when the next one is                                                                 |
| `restart.under-load.enabled`         | `false`     | restart when the server uses too much                                                                            |
| `restart.under-load.cpu`             | `true`      | looks at the processor of the machine                                                                            |
| `restart.under-load.memory`          | `false`     | looks at the memory of the server                                                                                |
| `restart.under-load.percentage`      | `95`        | in use, above which it restarts                                                                                  |
| `restart.under-load.interval`        | `1m`        | time between two looks                                                                                           |
| `restart.under-load.wait-for-events` | `true`      | no restart during a siege, nor while a player fights a raid boss, in the Olympiad, at an event or in an instance |

| Setting                                          | Default     | What it does                                                                                        |
| ------------------------------------------------ | ----------- | --------------------------------------------------------------------------------------------------- |
| `l2nx.character.creation.races`                  | all six     | races a new character may be of: `human`, `elf`, `dark-elf`, `orc`, `dwarf`, `kamael`               |
| `l2nx.players-per-address.in-game`               | `0`         | players from one address, `0` for no limit                                                          |
| `l2nx.players-per-address.olympiad`              | `0`         | the same for the Olympiad                                                                           |
| `l2nx.players-per-address.event`                 | `0`         | the same for an event                                                                               |
| `l2nx.players-per-address.offline-play`          | `0`         | the same for characters that hunt without their players, `offline-play-premium` for premium players |
| `l2nx.players-per-address.count-offline-traders` | `false`     | whether a store that goes on without its player keeps the place                                     |
| `l2nx.players-per-address.allowlist`             | `127.0.0.1` | addresses that may have more: `203.0.113.7` as many as they like, `example.org+2` two more          |

### Rates and additions

A rate in `config/Rates.ini` may be a fraction. For `QuestItemDropAmountMultiplier`, the items a monster drops for a quest, the
fraction is the chance of one more: `0.5` gives one item in two kills, `1.5` gives one or two. Whole numbers multiply as they are,
`0` gives none, and nobody gets more than the quest asks for. The rate multiplies quest items only: what a hunt gives that can be
sold comes as written.

**What this server adds to the official game is switched off out of the box.** To switch an addition on, set its key to `True` and
restart:

| Addition                                                              | Where                                                                   |
| --------------------------------------------------------------------- | ----------------------------------------------------------------------- |
| A private store or workshop goes on after its player has left         | `Custom/OfflineTrade.ini`: `OfflineTradeEnable`, `OfflineCraftEnable`   |
| Monsters appear at a random place near their own                      | `Custom/RandomSpawns.ini`: `EnableRandomMonsterSpawns`                  |
| `.expoff` and `.expon`: a player gains no experience for a while      | `Custom/ExperienceCommand.ini`: `EnableExperienceCommand`               |
| `/time` also shows the time of the server                             | `Custom/ServerTime.ini`: `DisplayServerTime`                            |
| Nevit's Blessing is not limited by hunting time                       | `Player.ini`: `NevitIgnoreAdventTime`                                   |
| Songs and dances are kept when a player leaves                        | `Player.ini`: `AltStoreDances`                                          |
| The buffs of a clan hall cost no MP                                   | `Feature.ini`: `AltClanHallMpBuffFree`                                  |
| Everybody may trade with the Merchant and the Blacksmith of Mammon    | `Feature.ini`: `StrictSevenSigns`, here `False` is the addition         |
| Anything else in `Custom/`: auto play, premium, champions and the like | the file of its name                                                    |

Four additions are on, each for a reason:

| Addition                                                                 | Where                                                                   | Why it is on                              |
| ------------------------------------------------------------------------ | ----------------------------------------------------------------------- | ----------------------------------------- |
| Whoever lost the connection comes back into the instance                 | `General.ini`: `RestorePlayerInstance`                                  | a broken line throws nobody out of a raid |
| Private stores keep a distance of 50 from each other and 100 from an NPC | `l2nx.trade.private-store-distance`: `from-player`, `from-npc`          | the towns stay passable                   |
| Four languages, asked for at the first login and changed with `.lang`    | `l2nx.languages`: `offered.p267`, `offered.p557`, `fallback`, `command` | they change texts and no rule             |
| Tools for the staff, as chat bans by voiced commands                     | `l2nx.chat.moderation.commands`, `GMStartup*` in `General.ini`          | no player can use them                    |

A match of the Olympiad needs 11 registered players, as in the official game. A small server lowers `OlympiadClassedParticipants` and
`OlympiadNonClassedParticipants` in `Olympiad.ini`, or it never begins.

**What players may leave on the ground** has two limits in `config/General.ini`: `MaxDroppedItemsPerPlayer`, 1,000 of one character, and
`MaxDroppedItemsPerRegion`, 250 in one square of 2,048. At a limit nobody can drop more there. What a death takes falls down all the
same, and vanishes as what a monster drops. `0` switches a limit off; thousands of things in one place slow the server down.

The shared defaults of both servers:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/l2nx
server:
  address: 127.0.0.1
```

The user and the schema are set per server: `l2nx_login` and `login` for the login server, `l2nx_game` and `game` for
the game server (`spring.datasource.username`, `l2nx.database.schema`). The pool holds 5 connections on the login
server and 14 on the game server (`spring.datasource.hikari.maximum-pool-size`). There is no
default password: set `spring.datasource.password` in `config/application.yaml` or `SPRING_DATASOURCE_PASSWORD`. If the
database asks for a password and the server has none, the server stops at start and names both.

The login server listens on one port per client protocol variant (`l2nx.login.client.ports`, a list of
`{port, variant}`; the shipped one is `2106` for `c621`, High Five clients; port `0` binds a free port and logs it). Its blocking work (decrypting the
credentials, the account lookup) runs at most `l2nx.login.client.max-concurrent-tasks` tasks at
once across all connections (default `32`); the others wait their turn. Logins that wait for their password check do not count towards it,
so the work of the game servers does not wait behind passwords. When too many wait (`l2nx.password.max-queued-hashes` below), a login is answered "system error, log in later".

Addresses banned for good are listed in `l2nx.login.ban.addresses`: a CIDR range such as `203.0.113.0/24`, or a single
address (an IPv6 address bans its whole /64); a malformed entry stops the login server from starting. It replaces the
`banned_ip.cfg` file of older servers.

An address that fails to log in `l2nx.login.ban.failed-logins` times (default `5`) is banned for
`l2nx.login.ban.duration` (default `15m`, `0` bans permanently); an IPv6 address counts and is banned as its whole /64.
The failures count as one streak while each comes within `l2nx.login.ban.failed-logins-window` of the previous one
(default `15m`); a longer pause starts the count over, a successful login does not.

A wrong password also slows down the next attempts on that account from the same address: the first wait is
`l2nx.login.login-backoff.initial` (default `1s`), each further failure doubles it up to `l2nx.login.login-backoff.max`
(default `15m`), and the client is told to try again later. A successful login ends it. Other addresses are not
affected, so a player still logs in from their own while someone guesses at their account; only more than
`l2nx.login.login-backoff.account-failures-per-minute` failures (default `20`) from all addresses hold the account for
`l2nx.login.login-backoff.account-backoff` (default `5s`), for every address except that of its last successful login.

Account passwords and the secondary password of the character selection are stored as Argon2id hashes with the
parameters OWASP recommends (19 MiB of memory, 2 iterations); weaker account hashes are replaced at the next login. One
hash takes about 20 ms of one core and 19.8 MiB of heap, so both servers bound them:

| Key                                   | Login server | Game server | Meaning                                                                                          |
| ------------------------------------- | ------------ | ----------- | ------------------------------------------------------------------------------------------------ |
| `l2nx.password.max-concurrent-hashes` | `0`          | `2`         | hashes that run at once; the others wait their turn. `0` takes half of the processors, at most 4 |
| `l2nx.password.max-queued-hashes`     | `1000`       | `256`       | hashes that may wait; one more is told to try again                                              |

The heap decides how many hashes a second the login server does, because each one leaves 19.8 MiB for the collector.
Measured on a desktop processor with nothing else running, hashes a second:

| At once | `-Xmx256m` | `-Xmx512m` (default) |
| ------- | ---------- | -------------------- |
| 1       | 48         | 49                   |
| 4       | 105        | 129                  |
| 8       | 100        | 158                  |

**When more than 1,000 players log in at the same time,** as after a restart of a full server, give the login server more
threads: set `l2nx.password.max-concurrent-hashes` to `8`, if it has eight processor cores to spare. Eight were
measured alone only, in the table above, not in such a rush of players. The default heap is enough for them; for more than 8 raise the heap too, for example `LOGIN_SERVER_OPTS=-Xmx768m`, and the
[container's memory limit](#memory) with it, or the threads only wait for the collector.

`max-queued-hashes` decides how long a player may wait before the login server says "try again". When 1,000 players came
back within five seconds, on the same processor with the game server and the database at work beside it, the login server
did about 85 a second and the last player waited 8 seconds. On a slower processor lower the number in proportion: with four
processors, half of them busy with other work, the login server does about 43 a second, so the last of 500 waits 12 seconds
and the last of 1,000 about 23. The start of the server logs how many it checks at once. The wait is the timer `executor.idle` with
the tag `name=l2nx-password`, the hashes waiting the gauge `executor.queued`.

Both servers take their network limits and timeouts from `l2nx.network.*`; a key marked "game server" applies to the
game server only. The defaults suit a public server:

| Key                                                       | Default          | Meaning                                                                                                                                             |
| --------------------------------------------------------- | ---------------- | --------------------------------------------------------------------------------------------------------------------------------------------------- |
| `l2nx.network.transport`                                  | `auto`           | `auto` (epoll on Linux, NIO elsewhere), `epoll`, `nio`, `io-uring`                                                                                  |
| `l2nx.network.max-frame`                                  | `16KB`           | largest packet a client may send (login: `2KB`)                                                                                                     |
| `l2nx.network.handshake-timeout`                          | `10s`            | time from the connection to the protocol version (game server) or `AuthGameGuard` (login server)                                                    |
| `l2nx.network.auth-timeout`                               | `60s`            | time from the connection to a completed login or game server authentication                                                                         |
| `l2nx.network.ping-interval`                              | `30s`            | game server, once the account is accepted: silence that sends the client a ping                                                                     |
| `l2nx.network.ping-misses`                                | `3`              | game server: unanswered pings in a row that close the connection                                                                                    |
| `l2nx.network.inbound-queue-limit`                        | `256`            | game server: packets of one client that wait before the server stops reading from it; it reads on when half have run                                |
| `l2nx.network.rate-limit.packets.burst` / `.per-second`   | `200` / `100`    | packets one client may send at once / per second (the login server's own settings: `16` / `8`); over it the server stops reading the client until it catches up |
| `l2nx.network.rate-limit.bytes.burst` / `.per-second`     | `256KB` / `64KB` | the same in bytes (login: `16KB` / `8KB`); the burst is at least `max-frame`                                                     |
| `l2nx.network.rate-limit.paused-before-close`             | `30s`            | how long within a minute the server may not read a client because of its rate before it disconnects it as a flood                |
| `l2nx.network.packets-per-drain`                          | `16`             | game server: packets of one client run in one turn before other clients get theirs                                                                  |
| `l2nx.network.max-concurrent-drains`                      | `32`             | game server: clients whose packets run at the same time                                                                                             |
| `l2nx.network.decode-error-limit.count` / `.window`       | `10` / `60s`     | game server: malformed packets in the game, and failed packets at any stage, tolerated per client within the window before the connection is closed |
| `l2nx.network.connections-per-ip`                         | `10`             | concurrent connections from one IPv4 address or IPv6 /64                                                                                                           |
| `l2nx.network.accept-per-ip-per-second`                   | `5`              | new connections per second from one IPv4 address or IPv6 /64                                                                                                       |
| `l2nx.network.max-connections`                            | `10000`          | concurrent connections per server                                                                                                                   |
| `l2nx.network.flush-interval`                             | `25ms`           | average time between two sends to one client in a crowd: longer saves CPU, shorter shows events sooner; a client that gets few packets never waits  |
| `l2nx.network.outbound-limit`                             | `1MB`            | unsent data per connection before it is closed                                                                                                      |
| `l2nx.network.worker-threads`                             | `0`              | network threads; `0` takes half of the available processors, at most 8 (see [Processors](#processors))                                              |
| `l2nx.network.write-buffer-low` / `write-buffer-high`     | `32KB` / `128KB` | unsent data per connection above which the client counts as slow (`high`) and below which it recovers (`low`); see `slow-client-timeout`            |
| `l2nx.network.slow-client-timeout`                        | `10s`            | how long a connection may stay over `write-buffer-high` before it is closed                                                                         |
| `l2nx.network.shutdown-quiet-period` / `shutdown-timeout` | `2s` / `15s`     | on shutdown: quiet time before the event loops stop, and the bound of each network stop step (see [Docker](#docker))                                |

After authentication a login session is no longer bound by `auth-timeout`: it stays open for at most 5 minutes in
total, then the server tells the client the session has expired and closes it, so the client returns to the login
screen.

## Login and game server link

The game server registers on the login server over the GS-link, a gRPC stream on the login server's port `9014`. Both
servers need the same secret of at least 32 characters (256 bits), printable ASCII without spaces, and refuse to start
without it or with a shorter one. Generate it with `openssl rand -base64 32` (44 characters) and pass it as an
environment variable:

```sh
export L2NX_GSLINK_SECRET=<the generated secret>
```

The login server listens on `127.0.0.1:9014` (`spring.grpc.server.address` and `.port`), and the game server connects
to `static://127.0.0.1:9014` (`spring.grpc.client.channel.login.target`), so two servers on one host need nothing else.
Plaintext is allowed on loopback only. Any other address needs TLS, or the server refuses to start: the secret would
travel in clear. TLS comes from a Spring Boot SSL bundle; the game server checks the login server's certificate and
the host name it connects to, and refuses to start with `bypass-certificate-validation`:

```yaml
# login server, config/application.yaml
spring:
  ssl:
    bundle:
      pem:
        gslink:
          keystore:
            certificate: file:config/gslink.crt
            private-key: file:config/gslink.key
  grpc:
    server:
      address: 0.0.0.0
      ssl:
        bundle: gslink
```

```yaml
# game server, config/application.yaml
spring:
  ssl:
    bundle:
      pem:
        gslink:
          truststore:
            certificate: file:config/gslink-ca.crt
  grpc:
    client:
      channel:
        login:
          target: static://login.example.org:9014
          ssl:
            bundle: gslink
```

`gslink-ca.crt` is the certificate of the authority that signed the login server's certificate, or that certificate
itself when it is self-signed ([Docker](#docker) shows how to create one).

Both ends send gRPC keepalive pings every 15 seconds and drop a peer that has not answered for 10 more
(`spring.grpc.server.keepalive.*`, `spring.grpc.client.channel.login.keepalive.*`). The game server opens a new stream
1 second after one ended, doubling the delay up to 30 seconds (`l2nx.gslink.reconnect-delay.initial` and `.max`). The
login server closes a stream that does not register within `l2nx.login.game-server.registration-timeout` (default
`10s`). A game server that registers with the hex id of a live stream is refused until that stream ends; a dead stream is closed
by keepalive within about 25 seconds. On shutdown the login server ends every
stream and waits up to 15 seconds for them (`spring.grpc.server.shutdown.grace-period`). The login server's port also
serves the standard gRPC health check, without the secret.

## Database

The servers need PostgreSQL 18 or newer. Every server process owns one schema in a shared database, and a role that
owns only that schema. Create the roles and schemas yourself, as a database administrator; a server never creates
them. If the schema is missing, the server stops at start and names the schema and the role to create.

```sql
CREATE ROLE l2nx_login LOGIN PASSWORD 'change-me';
CREATE SCHEMA login AUTHORIZATION l2nx_login;

CREATE ROLE l2nx_game LOGIN PASSWORD 'change-me';
CREATE SCHEMA game AUTHORIZATION l2nx_game;
```

The servers create their tables at start with Liquibase, inside their own schema; there is no SQL to run by hand.
Nothing reads across schemas and there are no foreign keys between them, so the login server can move to its own
database or host by changing its `spring.datasource.url`.

A connection that stays silent for 60 seconds is closed and its work fails, so a dropped network never holds the server
or its shutdown; saves are repeated until they succeed. The limit is the PostgreSQL driver's `socketTimeout`, set
with `tcpKeepAlive` under `spring.datasource.hikari.data-source-properties`; change it in `config/application.yaml`:

```yaml
spring:
  datasource:
    hikari:
      data-source-properties:
        socketTimeout: 120
```

The migrations at start run on a connection of their own without this limit. It uses the URL, user and password of
`spring.datasource.*`; set `spring.liquibase.user` and `spring.liquibase.password` to migrate as another role.
Put the settings both connections need, TLS above all (`sslmode`, `sslrootcert`), into the URL: the migration connection
does not see `data-source-properties`.

Several game servers can share one database. Give each its own schema and role (`game_1` and `l2nx_game_1`, `game_2`
and `l2nx_game_2`, ...) and set the schema on that server with `l2nx.database.schema` (environment variable
`L2NX_DATABASE_SCHEMA`) together with `spring.datasource.username`. A schema name matches `[a-z_][a-z0-9_]{0,62}`.
Character and clan names are unique within a game schema; game servers that share a database do not share names.

Account logins, character names and clan names are compared without regard to case, through an ICU collation that
each schema creates for itself.

**Upgrading the servers.** Before 1.0 each server has one baseline schema that is edited in place, so moving between
pre-1.0 versions means creating the database anew; the release notes say when. A Liquibase checksum error at start
means exactly this. From 1.0 on, changes arrive as new migrations that run at start and only move forward: back up the
database before you upgrade, a downgrade is not supported.

**Upgrading PostgreSQL or its ICU library.** A new ICU version can order collated values differently, and a unique
index built under the old order may then be wrong. After such an upgrade, run for each schema, as a user that owns it:

```sql
REINDEX SCHEMA game;
ALTER COLLATION game.case_insensitive REFRESH VERSION;
```

and the same for `login`. PostgreSQL warns about a collation version mismatch in its log until you do.

### Game loop (game server)

The game server runs the world on partition loops. The `l2nx.engine.*` keys of `application.yaml` tune them; the
defaults are starting points to be tuned under load; [load testing](/core/load-testing/) shows how to measure them.

| Key                                | Default       | Meaning                                                                                                         |
| ---------------------------------- | ------------- | --------------------------------------------------------------------------------------------------------------- |
| `l2nx.engine.pass-min`             | `5ms`         | minimum gap between passes run for input; due timers and systems never wait                                     |
| `l2nx.engine.pass-budget`          | `50ms`        | a longer pass is counted and logged with its phase breakdown, CPU time, slowest system and slowest task                                   |
| `l2nx.engine.trigger-depth`        | `8`           | generations of same-pass follow-up work drained in one pass                                                     |
| `l2nx.engine.packets-per-pass`     | `16`          | items one ready input source gives per pass                                                                     |
| `l2nx.engine.deadline-budget`      | `25ms`        | time the timers of one pass may take together; the rest waits for the next pass                                 |
| `l2nx.engine.input-budget`         | `10ms`        | time the client input of one pass may take together; the rest goes first in the next pass                       |
| `l2nx.engine.blocked-pass-warning` | `2s`          | a longer pass gets the loop thread's stack logged, once per multiple                                            |
| `l2nx.engine.blocked-pass-exit`    | not set (off) | a pass running longer exits the server so its supervisor restarts it; set it longer than `blocked-pass-warning` |

Durations are whole milliseconds, at least `1ms`; counts are positive. A wrong value stops the server at startup.
Stopping the loops is bounded by the standard `spring.lifecycle.timeout-per-shutdown-phase` (30 seconds by default).

The periodic systems of the world loop take their cadences from their own keys:

| Key                            | Default | Meaning                                                  |
| ------------------------------ | ------- | -------------------------------------------------------- |
| `l2nx.ai.think-cadence`        | `1s`    | how often each monster thinks; a multiple of `50ms`       |
| `l2nx.movement.player-cadence` | `50ms`  | position updates of moving players                       |
| `l2nx.movement.npc-cadence`    | `100ms` | position updates of every other moving creature          |

What clients see of a creature's state is throttled: a first change goes out at once, further ones wait and go as one.

| Key                                    | Default | Meaning                                                                          |
| -------------------------------------- | ------- | -------------------------------------------------------------------------------- |
| `l2nx.replication.interval`            | `50ms`  | shortest time between two updates of HP, own stats or effect icons of a creature |
| `l2nx.replication.movement-interval`   | `100ms` | the same for the movement and the target of a player and the movement of its summon, as others see them |
| `l2nx.replication.appearance-interval` | `100ms` | the same for how others see it, the largest packet                               |
| `l2nx.replication.pass-budget`         | `10ms`  | time one pass may spend on these updates; the rest waits for the next pass       |

In a crowd a client is not told everything about everybody. Once more players see a character than `near-viewers`, only
the nearest see each of its hits, casts and turns and a change of its equipment or speed at once. The others see it walk,
take the combat stance, die and get up, and get its new looks when they come near. Whoever has selected the character,
is in its party or is under its attack sees all of it from any distance, and so do game masters.

| Key                                   | Default | Meaning                                                                                                    |
| ------------------------------------- | ------- | ---------------------------------------------------------------------------------------------------------- |
| `l2nx.replication.crowd.near-viewers` | `400`   | how many of the nearest see everything; a number above the players online switches the crowd rules off     |
| `l2nx.replication.crowd.near-refresh` | `2s`    | how often the nearest are chosen again                                                                     |

Whoever comes to a place with more than 100 players sees the nearest at once and the others within seconds, nearest first, so
that a mass teleport neither stops the server nor floods the clients.

| Key                                  | Default | Meaning                                                                                                             |
| ------------------------------------ | ------- | ------------------------------------------------------------------------------------------------------------------- |
| `l2nx.replication.view.fill-rate`    | `36MB`  | bytes a second for showing crowds to all clients together; raise it on a line faster than one gigabit, see below    |
| `l2nx.replication.view.unsent-limit` | `512KB` | a client that has more than this still to take is passed over for a moment; below `l2nx.network.outbound-limit` |

How long a crowd takes to appear when everybody arrives at once is set by this rate: characters shown × about 500 bytes / `fill-rate`. At 36 MB, a third of a gigabit line:

| Players in one place | Each client knows its 400 nearest | Everybody knows everybody |
| -------------------- | --------------------------------- | ------------------------- |
| 500                  | about 3 s                         | about 4 s                 |
| 1,000                | about 6 s                         | about 14 s                |
| 2,500                | about 14 s                        | about 90 s                |

Twice the rate halves the times and takes twice the line, and more of the processor while a crowd arrives. Leave room for the fight itself: a siege sends its own traffic at the same moment.

A watchdog thread checks the running pass every 500 ms. A pass that never ends (an endless loop in a script) freezes
the world, and the world cannot save from a frozen loop: `blocked-pass-exit` gives up the changes since the last save
for availability, which is why it is off by default. The exit stops the server in order but without saving the world, and the
frozen loop holds that stop for at most twice `timeout-per-shutdown-phase`: once for the world, once for its thread. While the server stops, a blocked pass (a save stuck on the database)
still gets its stack logged, but it never triggers the exit. The startup pass that loads the world is not watched.

### Background tasks (game server)

Work that never touches the world, such as the mail expiry job or measuring CPU and
memory load for the precautionary restart, runs off the world loop on Spring Boot's standard task scheduler and
executor; its result goes back to the world loop. The standard `spring.task.*` keys tune them:

| Key                                         | Default                 | Meaning                                          |
| ------------------------------------------- | ----------------------- | ------------------------------------------------ |
| `spring.task.scheduling.pool.size`          | `2`                     | threads for delayed and periodic background work |
| `spring.task.scheduling.thread-name-prefix` | `l2nx-background-`      | name prefix of the scheduler threads             |
| `spring.task.execution.pool.*`              | Spring Boot defaults    | the executor for immediate background work       |
| `spring.task.execution.thread-name-prefix`  | `l2nx-background-exec-` | name prefix of the executor threads              |

Leave `spring.threads.virtual.enabled` unset: with virtual threads Spring Boot builds a scheduler whose periodic runs
may overlap, and the key switches every other executor of the server too.

### When the database goes away

The game goes on: whoever plays keeps playing, and nothing is saved until the database answers. Whoever enters is refused,
at once or after about 10 seconds. The log says `The database does not answer` once, and `The database answers again after … s`
when it is back. The server asks every 5 seconds, and each character is then saved at the end of its own 30 seconds, so
everything is stored within about 35 seconds.

**There is no limit to this.** A server that crashes meanwhile loses everything since its last save, not only the last 30
seconds. Watch `l2nx_persistence_unsaved_age_seconds`, the age of the oldest change that is not saved: with a healthy
database it stays below a minute.

### Where the database stands

Keep the database in the same data center as the game server, less than 1 ms away. A save takes several round trips, so the way
there counts more than the disk. By calculation from a measurement with 10 connections, a database 5 ms away stores what about
7,800 players change; with more of them the saves fall behind for good, and `l2nx_persistence_unsaved_age_seconds` grows.

Every save waits until the disk of the database has it, so give the database a disk with a fast `fsync`: up to 5 ms, which
`pg_test_fsync` shows (the line `fdatasync`, on the disk of the data). From about 14 ms on, the saves of 10,000 players fall
behind. Both numbers are calculated, not measured.

## Health and metrics

Each server runs a small HTTP server that serves Spring Boot Actuator and nothing else. It listens on `127.0.0.1`:
port `8106` for the login server, `8777` for the game server. There is no authentication; the protection is the
loopback address. Do not publish the port to a public network.

| Endpoint               | Purpose                                                                                         |
| ---------------------- | ----------------------------------------------------------------------------------------------- |
| `/actuator/health`     | liveness and readiness (`/health/liveness`, `/health/readiness`); readiness checks the database |
| `/actuator/info`       | build, git, Java, OS and process information                                                    |
| `/actuator/prometheus` | metrics for a Prometheus scrape                                                                 |
| `/actuator/loggers`    | read and change log levels at runtime, without a restart                                        |
| `/actuator/threaddump` | thread dump without `jstack`                                                                    |

While the datapack loads, liveness is `UP` and readiness is `OUT_OF_SERVICE`; readiness turns `UP` when the server
accepts clients. On shutdown it turns to refusing traffic first.

Then every connected client is told before its connection closes: the game server sends the server-close message (also
to players still on character selection), and the High Five client shows "You have been disconnected"; the login server
sends a login failure with the maintenance reason, shown as "We are currently undergoing game server maintenance" on
the login screen and on the server list. Clients get up to `l2nx.network.shutdown-timeout` (15 seconds) to receive it,
one wait for all the ports of a server; the game server's wait for the sessions to close shares that time.

```sh
curl -s http://127.0.0.1:8777/actuator/health/readiness
curl -s -X POST -H 'Content-Type: application/json' -d '{"configuredLevel":"DEBUG"}' \
  http://127.0.0.1:8777/actuator/loggers/org.example
```

Metrics are the standard Spring Boot ones (JVM, process, system, log events, `hikaricp.*`, `tomcat.*`, `executor.*`
for the thread pools; `name=l2nx-path-search` are the two that look for ways around obstacles, `executor.queued` the clicks that wait there, 256 at most), tagged with `application`, plus `l2nx.network.*` (connections, bytes, drops, closes by reason, `l2nx.network.outbound.handoffs`: outbound drains handed to an event loop, per loop; `l2nx.network.outbound.flushes`: sends to a socket; `l2nx.network.view.events` and `l2nx.network.view.deliveries`: what the game shows its clients by kind, how often it was written and to how many clients it went),
`grpc.server.*` / `grpc.client.*` for the GS-link, `l2nx.players.online`, `l2nx.items.live`, `l2nx.session.backlogs` (times the server stopped reading a client because it was behind), `l2nx.session.queue.depth` (items in a
client's input queue after each packet it sends, one histogram across all clients for p99 and maximum) and, on the game server, the `l2nx.engine.*` loop metrics (pass time and phases, passes over
budget, `l2nx.engine.pass.running` (seconds the running pass has taken so far, 0 between passes, so a blocked pass shows before it ends), inbox depth, timers, failures, calls from a thread that does not own the loop) and `l2nx.legacy.packet` (run time per client
packet), `l2nx.session.input` (time of a client input from its arrival in the queue to the end of its handling, by input class) and `l2nx.value.transaction` (run time of value transactions such as a mail send or receive, tagged `type` and
`outcome`).

Set an alert on these; each should stay at 0 (the names are those of Prometheus):

| Metric                                                     | Above 0 means                                                                                                   |
| ---------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------- |
| `l2nx_session_backlogs_total`, its increase                | the world loop is behind by hundreds of packets of one player, the first sign that the world stands still; or that one client sent a burst |
| `l2nx_engine_pass_over_budget_total{loop="world"}`, its increase | a pass of the world took over 50 ms                                                                         |
| `l2nx_engine_ownership_violations_total`                   | a thread touched state that belongs to the loop: a defect                                                        |

## Logs

The server writes to the console and to files in `./log` relative to the distribution root:

- `server.log`: everything the console shows;
- `error.log`: events at `WARN` and above;
- one file per channel: `accounting`, `audit`, `chat`, `enchant.items`, `enchant.skills`, `gmaudit`,
  `gmvalues`, `item`, `olympiad`, created on first use;
- `gc.log`: the garbage collector and the pauses of the JVM, 5 files of 20 MB. When the world stood still, look here first.

Files roll daily and at 100 MB and are compressed; compressed files older than 30 days are deleted, except those of `gmaudit` and `gmvalues`. To replace the
configuration, set the standard `logging.config`. For JSON on the console set `logging.structured.format.console` to
`ecs`, `logstash` or `gelf`.

`gmaudit.log` gets one line per Game Master action when `GMAudit = True` in `config/General.ini`:
`[21 Dec 20:15:04] Name [object id]>command>target>parameters`, without the last field when the action has no
parameters. Punishments given from the punishment menu, instance zone commands and items a Game Master drops are logged
whatever the setting says. In every channel, line breaks inside an entry are written as `\r` and `\n`. Older versions wrote a file per Game Master to
`log/GMAudit/`; those files are left as they are.

`gmvalues.log` records the commands of a Game Master that give or take values: items, adena, experience, levels,
points, skills, a rank, an access level, a clan or a residence. It does not depend on `GMAudit`. The fields are separated by a tab:

- who: `Name [object id]`;
- whom it changes: `Name [object id]`, or `-` when the line is not about one player;
- the command as it was typed;
- what changed: `item 57 #268435622: 10 -> 110; karma: 0 -> 11`, or `nothing changed`, `failed: ...`, `refused: ...`.

A command has a line for each player it changes and further lines for what no single player holds, such as a gift to
everybody or the former owner of a castle. An action that is only a question to the server, such as `//pledge info`,
leaves `nothing changed`. Some commands are answered later (premium, a new clan, a fort): they leave `asked` at once and
the answer in a line of its own. No second line means that it was not done.
A line that says `compared a pass later` (a fort) may also hold what the player did by themselves in that moment.
`-` as a value means that the player has none of it, or no longer has it.

What this log does not see:

- what is bought in a shop that a command has opened;
- what comes after the command by the rules of the game: the experience and the items of a killed monster, the effect of
  an item with a cast, the rewards of a siege or an event;
- `//kill` with a radius: what each player loses;
- castles and halls: how much each member of the former clan and each bidder of an auctioned hall loses or gets back;
- `//pledge dismiss`: which items lie in the warehouse beside the adena, only how many stacks.

Punishments are in `gmaudit.log` whatever `GMAudit` says: those of the menu with their kind, and the chat bans of a
moderator.

Each log file and the console have a queue of their own, written out in the background: 16,384 lines, for `item.log`
262,144. An ordinary stop writes the queues out first; a killed or crashed process loses what is still in them, audit channels
included. The game never waits for the log: when a disk stands still or nobody reads the console, the lines that find
their queue full are lost. The server then warns with their number, and the metric `l2nx.log.lost` counts them by
`destination`; `l2nx.log.waiting` shows a queue that grows. Keep `./log` on a disk that is not saturated.

## Processors

The world of the game server runs on one thread, and everybody in the game waits when that thread waits. It needs a
processor of its own at any moment:

- **Do not share the machine with programs that take all processors:** builds, backups that compress, a second game
  server, a database under load. In a test with 500 players beside a program that kept every processor busy, the world
  stood still for 60 to 85 ms at a time; on the quiet machine it did not. No setting of the server cures that. Give the
  others fewer processors (`cpuset` in Compose, `taskset` on Linux) or another machine. On Windows the thread of the world
  goes before the others by itself. On Linux it does not, the JVM ignores such a wish there, so the server needs processors
  of its own.
- **Give the game server at least three processors of its own, not four shared with the login server and the database.**
  The first seconds after a start are the hardest: everybody logs in at once, and both servers still compile their code.
  With a dozen players who came in the second the port opened, on four shared processors, the world stood still for up to
  381 ms at a time, and waited for a processor for most of it: the checks of the passwords alone took nearly one. With
  three processors of its own two starts of three had no step over 50 ms, the longest of the third was 100 ms. With twelve,
  on a desktop machine, 1,000 players came within five seconds, and the longest was 33 ms.
- **With four processors for everything** the login server checks two passwords at once, half of the processors. In the
  same rush the longest step was 109 to 206 ms then, with all four taken by passwords 149 to 381 ms. With one at a time,
  `l2nx.password.max-concurrent-hashes: 1`, it was about 100 ms, but the last of 500 players waits 17 seconds then
  instead of 12.
- **Network threads:** `l2nx.network.worker-threads` takes half of the processors, at most 8. Leave it there: more threads do
  not make the game faster, they cost the world work and compete with it.
- **A pass of the world that took too long** is in the log, `Loop world pass … took … ms`, with the time it was `on the CPU`.
  If that is much less than the pass took, the thread did not work but waited: look at what else runs on the machine.
  `began … ms late` is the delay before the pass, because the pass before it was long or because the thread waited then.

## Memory

The start scripts set the heap (`-Xmx`) and the limit of direct memory (`-XX:MaxDirectMemorySize`). Netty uses direct
memory for network buffers, the game server also keeps the geodata there: a full set of 207 tiles takes about 750 MB. If
it does not fit, the server does not start and says how much it needs. The limit counts twice on the game server, once
for the geodata and once for the network buffers, so neither can take the room of the other; when you raise it, raise
the container limit by twice as much. The rest of the process has no fixed limit, so a container needs room above all of
them. The numbers below the first three rows are estimates to plan with, not measurements:

| Part                                   | Login server | Game server |
| -------------------------------------- | ------------ | ----------- |
| heap, `-Xmx`                           | 512 MB       | 3072 MB     |
| network buffers, `MaxDirectMemorySize` | 128 MB       | 1024 MB     |
| geodata, `MaxDirectMemorySize`         | none         | 1024 MB     |
| metaspace (classes)                    | 100 MB       | 250 MB      |
| code cache (at most 240 MB)            | 80 MB        | 240 MB      |
| thread stacks (1 MB per thread)        | 50 MB        | 100 MB      |
| garbage collector                      | 20 MB        | 130 MB      |
| **sum**                                | **890 MB**   | **5840 MB** |
| `mem_limit` in `compose.yaml`          | 1024 MB      | 6144 MB     |

`compose.yaml` is the only Compose file that sets limits; its overrides `docker/compose.client.yaml` and
`docker/compose.profiling.yaml` keep them. Raise the container limit together with the heap: `-Xmx768m` on the login
server needs 1.25 GB. `LOGIN_SERVER_OPTS` and `GAME_SERVER_OPTS` are added after the built-in flags, so a flag there
wins. The use is in `jvm_memory_used_bytes` (heap, metaspace and code cache), `netty_allocator_memory_used_bytes`
(network buffers) and `l2nx_geodata_memory_used_bytes`.

The game server takes its whole heap when it starts (`-Xms` equals `-Xmx`, `-XX:+AlwaysPreTouch`), so that nothing has to be
fetched from the system while people play. Change both values together: `GAME_SERVER_OPTS="-Xms2g -Xmx2g"`. With a smaller
`-Xmx` alone the server does not start. The code cache is taken at once too, all 240 MB of it.

### Heap by players online

The players in the game and the items they hold fill the heap. Characters that are not in the game cost next to nothing: 3
million items of theirs in the database took 95 MB. The table is for 300 items per player, bag and warehouse together:

| Players online | In use after a collection | `-Xmx`       | `mem_limit` | Known by                                               |
| -------------- | ------------------------- | ------------ | ----------- | ------------------------------------------------------ |
| 500            | 1.2 GB                    | 3g (default) | 6 GB        | measured                                               |
| 1,000          | 1.4 GB                    | 3g (default) | 6 GB        | measured; a siege of all 1,000 in one place ran at 5g  |
| 2,500          | 1.9 GB                    | 6g           | 9 GB        | calculated, all of them in one place                   |
| 5,000          | 2.7 GB                    | 7g           | 10 GB       | calculated, 2,500 of them in one place                 |
| 10,000         | 4.4 GB                    | 8g           | 11 GB       | calculated, 2,500 of them in one place                 |

With **1,000 items** per player each 1,000 players online need 0.4 GB more: 1.7 GB in use for 1,000 players (measured), so
`-Xmx4g`, and 8.7 GB for 10,000 (calculated), so `-Xmx14g`.

- **How the use is calculated:** the empty server holds 1.0 GB, a player 0.15 MB, a loaded item
  0.65 KB (measured: 619 bytes with 100 items per player, up to 677 with 1,000).
- **How much room it needs above that:** ZGC collects while the game goes on, so the heap has to take what is allocated
  meanwhile, and a crowd in one place allocates the most. 1,000 players in one place allocated up to 0.9 GB a second and
  ran without a stall with 1.4 GB of room, 1.6 seconds of it. The same time for 2,500 in one place is 3.5 GB, if the rate
  grows with the number of players; this is not measured yet. `-Xmx` is the use plus this room, and the use stays at or
  below 65% of it.
- **`MaxDirectMemorySize` stays at 1024m** for every row (calculated above 1,000 players): the geodata takes 750 MB of its
  own limit, the network buffers took up to 43 MB with 1,000 players in one siege.
- **`mem_limit` is `-Xmx` plus 3 GB:** both limits of direct memory and 1 GB for the rest. Without geodata the process took
  0.7 to 1.4 GB above its heap. PostgreSQL needs its own memory on top.
- **When to raise it:** `jvm_gc_live_data_size_bytes` above 65% of `-Xmx`, or any `Allocation Stall` in
  `log/gc.log`: the game waits for memory then.

The numbers come from a machine with 4 cores and the 267 client.

Keep swap away from the game server. When the system moves a part of its memory to the disk, the world waits for the disk
to get it back. `compose.yaml` allows no swap (`memswap_limit` equals `mem_limit`); without Docker turn it off (`swapoff -a`)
or set `vm.swappiness=1`, and leave some memory of the machine free.

Let no monitoring read `/proc/<pid>/smaps` or `smaps_rollup` of the game server. The kernel locks the memory of the process
meanwhile (with a heap of 9 GB 34 ms as a rule, sometimes 0.4 s), and whatever the server asks of the system then waits: the world
was seen to stand still for 0.15 s. The metrics of the server itself do not read them. Of the usual tools:

| Tool | By default | What to do |
| --- | --- | --- |
| process-exporter | reads them | `-gather-smaps=false` |
| Grafana Alloy, `prometheus.exporter.process` | reads them | `gather_smaps = false` |
| cAdvisor | does not | leave `referenced_memory` among the disabled metrics |
| Netdata, `apps.plugin` | does not | do not set `--pss` |
| htop | does not | do not show the columns PSS, SWAP, PSSWP and EPSS |
| node_exporter, kubelet | do not | nothing |

When the heap runs out, the JVM writes a heap dump to `log/heap.hprof` and exits with code 3. The dump is as
large as the used heap, so leave that much free disk space; the server answers nobody while it is written. It holds
everything the server had in memory, passwords and keys included: do not share it or attach it to a public issue. An
existing dump is never overwritten, so delete the old one to get the next. In Docker the dump lives in the container's own file system: copy it out with `docker cp` before you remove the
container, or mount a volume at `log`.

## Docker

The image is built from the installed distribution, one per server:

```sh
./gradlew :chronicles:high-five:boot:installDist
docker build -t l2nx/game-server chronicles/high-five/boot

./gradlew :login:boot:installDist
docker build -t l2nx/login-server login/boot
```

- The server runs as a non-root user from the distribution root, so `./config`, `./data` and `./log` resolve as in a
  plain distribution.
- The management port listens on all interfaces inside the container. Nothing is published by default; publish it only
  to an address you trust.
- `HEALTHCHECK` polls `/actuator/health/readiness`. The game server needs a start period of minutes while the datapack
  loads. The game server's `/actuator/health` also carries `gsLink`: down, with the last refusal, while the server is
  not registered on the login server (a wrong secret or hex id shows there and as an error in the log). Readiness
  leaves it out, so a login server restart does not take a running game server out of service.
- Geodata is a volume: mount your files at `/opt/game-server/data/geodata`.
- Stopping saves every online player: about 10 seconds with 10,000 players online, up to 30 when all of them have just changed
  a lot (measured with the database on the same machine, one run each). It waits for the database as long as saves
  still succeed, and gives up after `l2nx.persistence.last-saves-stall-timeout` (60 seconds) without a single one or after
  `l2nx.persistence.last-saves-timeout` (140 seconds) in all. Every 5 seconds the log says how many saves are left; do not
  kill the server meanwhile. What is not stored is named in the log, each holder with its tables, keys and the last
  error, and the [exit code](#restart) says so. Then each network step is bounded by
  `l2nx.network.shutdown-timeout` (15 seconds): the game server gives its clients one (farewells and session close),
  the GS-link one more, and the event loops up to `shutdown-quiet-period` plus `shutdown-timeout`. Give the container a
  stop timeout above `last-saves-timeout` plus 95 seconds: 240 seconds (`docker stop --time 240`, Compose
  `stop_grace_period`, systemd `TimeoutStopSec`, Kubernetes `terminationGracePeriodSeconds`). The defaults, 10 seconds in
  Docker and 30 in Kubernetes, are not enough. Whoever raises one of these raises the other too. The login server waits up to 15 seconds for the GS-link streams to end,
  then one `shutdown-timeout` for its clients, writes to the database every ban and access level the game servers sent
  before the stop, then one `shutdown-timeout` for its blocking tasks and the event loops as above, so give it at
  least 90 seconds. A ban or access level the login server has not confirmed stays in the game database
  (`login_commands`) and goes out again when the game server next registers, also after a restart; a write still
  waiting to be retried when the game server stops is logged as an error.

A container has no loopback that another container can reach, so the login server's gRPC server listens on the
container's interface (`0.0.0.0`) and, as for any address other than loopback, requires TLS: without the SSL bundle
the server refuses to start. Create a self-signed certificate that names the host the game server connects to, once,
outside the containers:

```sh
openssl req -x509 -newkey rsa:3072 -nodes -days 825 \
  -keyout gslink.key -out gslink.crt \
  -subj "/CN=login-host" -addext "subjectAltName=DNS:login-host"
```

The `CN` and the subject alternative name must equal the host in `SPRING_GRPC_CLIENT_CHANNEL_LOGIN_TARGET`, since the
game server checks the host name. The image runs as a non-root user, so `gslink.key` must be readable for its uid
(`docker run --rm --entrypoint id l2nx/login-server -u` prints it). Mount `gslink.key` and `gslink.crt` read-only into
the login server container and `gslink.crt` alone into the game server container (a self-signed certificate is its
own trust anchor). Both containers take the same `L2NX_GSLINK_SECRET`, and the SSL bundle is set with the properties
of [the link section](#login-and-game-server-link) as environment variables:

```sh
docker run -d --name login-server --stop-timeout 90 --restart on-failure \
  -e SPRING_DATASOURCE_URL='jdbc:postgresql://db-host:5432/l2nx' \
  -e SPRING_DATASOURCE_USERNAME=l2nx_login -e SPRING_DATASOURCE_PASSWORD=change-me \
  -e L2NX_GSLINK_SECRET="$L2NX_GSLINK_SECRET" \
  -e SPRING_GRPC_SERVER_ADDRESS=0.0.0.0 \
  -e SPRING_GRPC_SERVER_SSL_BUNDLE=gslink \
  -e SPRING_SSL_BUNDLE_PEM_GSLINK_KEYSTORE_CERTIFICATE=file:/opt/login-server/tls/gslink.crt \
  -e SPRING_SSL_BUNDLE_PEM_GSLINK_KEYSTORE_PRIVATEKEY=file:/opt/login-server/tls/gslink.key \
  -v "$PWD/gslink.crt:/opt/login-server/tls/gslink.crt:ro" \
  -v "$PWD/gslink.key:/opt/login-server/tls/gslink.key:ro" \
  -p 2106:2106 -p 9014:9014 \
  l2nx/login-server

docker run -d --name game-server --stop-timeout 240 --restart on-failure \
  -e SPRING_DATASOURCE_URL='jdbc:postgresql://db-host:5432/l2nx' \
  -e SPRING_DATASOURCE_USERNAME=l2nx_game -e SPRING_DATASOURCE_PASSWORD=change-me \
  -e L2NX_GSLINK_SECRET="$L2NX_GSLINK_SECRET" \
  -e SPRING_GRPC_CLIENT_CHANNEL_LOGIN_TARGET=static://login-host:9014 \
  -e SPRING_GRPC_CLIENT_CHANNEL_LOGIN_SSL_BUNDLE=gslink \
  -e SPRING_SSL_BUNDLE_PEM_GSLINK_TRUSTSTORE_CERTIFICATE=file:/opt/game-server/tls/gslink.crt \
  -v "$PWD/gslink.crt:/opt/game-server/tls/gslink.crt:ro" \
  -v "$PWD/geodata:/opt/game-server/data/geodata" -p 7777:7777 \
  l2nx/game-server
```

The `load` profile of the repository's `compose.yaml` runs the login server, the game server, a dedicated PostgreSQL,
Prometheus and the load harness in containers (`docker compose --profile load up -d load-db login-server game-server prometheus`). It is a throwaway stack for load
runs: the login-to-game link is plaintext inside one container network and the credentials are fixed, so it is not a
production layout. For production, run the two servers with `docker run` as above or as distributions.

## Changes without a restart

A game master reads changed files again with `//reload`:

| Command                 | Files                                                                    |
| ----------------------- | ------------------------------------------------------------------------ |
| `//reload multisell`    | `data/multisell`                                                         |
| `//reload buylist`      | `data/buylists`; goods of limited stock keep what is left of them        |
| `//reload html`         | all pages; `//reload html <path>` one page or folder under `data/html`   |
| `//reload localisations`| `data/lang/*.properties`                                                 |
| `//reload access`       | `config/AccessLevels.xml`, `config/AdminCommands.xml`                    |
| `//reload config`       | `config/**/*.ini`, `config/chatfilter.txt`                               |

The files are read in the background and the game goes on meanwhile; the new data comes into use all at once. Several
reloads run one after another, in the order they were asked for.

**A mistake changes nothing.** A file that is missing or cannot be read, or a setting with a value that makes no sense,
cancels the whole reload: the old data stays, and the game master is told the file or the setting. The server log has
the details.

**A restart is needed** for everything else, above all items, skills, NPCs, spawns, zones, doors and scripts. Of the
settings, a restart is needed for `DatapackRoot`, `config/ipconfig.xml`, `config/hexid.txt` and whatever the server uses
only as it starts, such as its port.

**The start is more lenient than a reload**: most bad files and values it skips with a `WARN` in the log and goes on. A
yes/no setting takes `True` or `False`, in any case and with spaces around it; anything else, such as `yes` or `1`, gives
its default.

Some mistakes stop the start, with an error in the log: a word inside some lists of numbers, zero for a period that must
be positive, and access files that give no rights. When `config/AccessLevels.xml` or `config/AdminCommands.xml` is
missing, broken or empty, there would be no game master at all, so the server does not come up; the error names both
files.

Without `config/ipconfig.xml` the game server asks `checkip.amazonaws.com` for its external address as it starts. When no
answer comes within a few seconds it starts with `127.0.0.1`, so nobody from outside can enter, and the log has a `WARN`.
Then copy `config/default-ipconfig.xml` to `config/ipconfig.xml` and write the address into `<gameserver address="...">`.

## Restart

The process never restarts itself. It exits with a code, and the supervisor decides.

| Exit code | Meaning                                      | Supervisor       |
| --------- | -------------------------------------------- | ---------------- |
| 0         | stopped on purpose (shutdown)                | does not restart |
| 1         | startup failure or crash                     | restarts         |
| 2         | restart requested (command, schedule)        | restarts         |
| 3         | JVM out of memory ([memory](#memory))        | restarts         |
| 4         | stopped, but not everything is saved         | restarts, unless it stopped the server itself |
| 143       | stopped by SIGTERM                           | does not restart |

What the stop could not save changes the code, except after a shutdown: whoever asks for one wants the server to stay down.

| Stopped by                                        | Everything saved       | Not everything saved            |
| ------------------------------------------------- | ---------------------- | ------------------------------- |
| SIGTERM (`docker stop`, `systemctl stop`)         | 143, stays down        | 4, stays down                   |
| restart by a game master or the schedule          | 2, starts again        | 4, starts again                 |
| shutdown by a game master                         | 0, stays down          | 0, stays down; read the log     |

In each case of the last column the log ends with an `ERROR` line that says how many are not saved; the list is above it.

Do not stop the server in the middle of a fort siege: that siege ends with the stop, and the fee the first clan paid for
it is not returned. A siege whose hour passes while the server is down is not lost: it begins an hour after the start,
or after a territory war it would run into.

After a crash the next start first waits until PostgreSQL has ended the transactions the crashed process left open, as a
commit still running could change data the server has already loaded. An abandoned one ends after 60 s at most. The log
shows a `WARN` with the pid of each, and the management port does not answer yet.

Exit code 3 covers the memory the JVM manages itself. When direct memory for network buffers runs out, the server stays
up and closes the connection that failed, so a flood of connections cannot restart it.

Docker: `--restart on-failure` (or `restart: on-failure` in Compose) restarts on 1, 2, 3 and 4 and leaves `docker stop`
alone.

systemd:

```ini
[Service]
WorkingDirectory=/opt/game-server
EnvironmentFile=/opt/game-server/gslink.env
Environment=GLIBC_TUNABLES=glibc.malloc.top_pad=67108864
ExecStart=/opt/game-server/bin/game-server
Restart=on-failure
RestartForceExitStatus=2
SuccessExitStatus=143
TimeoutStopSec=240
```

`SuccessExitStatus=143` makes `systemctl stop` a clean stop; `RestartForceExitStatus=2` restarts on a requested restart
whatever the other settings say. `GLIBC_TUNABLES` lets `malloc` ask the system for 64 MB at a time, about 1,000 requests
less in four minutes of play; the Docker image sets it itself. `gslink.env` holds `L2NX_GSLINK_SECRET=…` and can be readable by root only, since
systemd reads it before it starts the server; the login server's unit loads the same file.
