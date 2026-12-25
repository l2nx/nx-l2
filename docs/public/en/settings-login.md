---
title: Settings of the login server
description: Every setting of the nx-l2 login server under l2nx, its default and what it does.
---

All settings of the login server that stand in `config/application.yaml`; where else one can be set, and what a mistake
does, is told in [operations](/core/operations/#configuration). Whoever sets nothing gets the defaults.

Each group has the beginning of the names as its title. A time has its unit, such as `500ms`, `30s`, `5m`, `6h` or `7d`.
A list is written with commas or as a list of YAML.

## l2nx.gslink

Read at the start.

GS-link settings both servers share; address, TLS and keepalive are Spring Boot's `spring.grpc.*`.

| Setting  | Default | Meaning                                                                                                                  |
| -------- | ------- | ------------------------------------------------------------------------------------------------------------------------ |
| `secret` | none    | shared by both servers, 32 characters or more, without which they do not start; sent as `authorization: Bearer <secret>` |

### reconnect-delay

Delay before the game server opens a new stream after one ended: `initial`, doubling up to `max`.

| Setting                   | Default | Meaning              |
| ------------------------- | ------- | -------------------- |
| `reconnect-delay.initial` | `1s`    | before the first try |
| `reconnect-delay.max`     | `30s`   | before any later one |

## l2nx.login

Read at the start.

The login server.

| Setting                | Default | Meaning                                                          |
| ---------------------- | ------- | ---------------------------------------------------------------- |
| `show-licence`         | `true`  | whether the client shows the licence before the server list      |
| `auto-create-accounts` | `true`  | whether the first login with an unknown name creates the account |
| `datapack-root`        | `.`     | where its data files lie                                         |

### client

Where players log in.

| Setting                       | Default                   | Meaning                                                                                                                            |
| ----------------------------- | ------------------------- | ---------------------------------------------------------------------------------------------------------------------------------- |
| `client.host`                 | `0.0.0.0`                 | the address of all ports                                                                                                           |
| `client.ports`                | `port 2106, variant c621` | one port for each kind of client: its number and its `variant`                                                                     |
| `client.max-concurrent-tasks` | `32`                      | blocking packet tasks (RSA, database) running at once across all connections, besides the logins that wait for their password hash |

### game-server

The game servers behind it.

| Setting                            | Default | Meaning                                                          |
| ---------------------------------- | ------- | ---------------------------------------------------------------- |
| `game-server.accept-new`           | `true`  | whether one that is not known yet may register                   |
| `game-server.registration-timeout` | `10s`   | a GS-link stream that sends no `Register` this long is cancelled |

### ban

Addresses that may not log in.

| Setting                    | Default | Meaning                                                                                  |
| -------------------------- | ------- | ---------------------------------------------------------------------------------------- |
| `ban.failed-logins`        | `5`     | so many failed logins ban the address                                                    |
| `ban.failed-logins-window` | `15m`   | a source's failed-login count is forgotten once this long passes without another failure |
| `ban.duration`             | `15m`   | zero bans the address permanently                                                        |
| `ban.addresses`            | none    | banned for good: CIDR prefixes or IP literals, a plain IPv6 address standing for its /64 |

### login-backoff

A source backs off after failed attempts on an account: `initial`, doubling up to `max`. More than `account-failures-per-minute` failures hold the account `account-backoff` for all but its last-login source.

| Setting                                     | Default | Meaning                                            |
| ------------------------------------------- | ------- | -------------------------------------------------- |
| `login-backoff.initial`                     | `1s`    | after the first failure                            |
| `login-backoff.max`                         | `15m`   | the longest wait                                   |
| `login-backoff.account-failures-per-minute` | `20`    | from all addresses together, more hold the account |
| `login-backoff.account-backoff`             | `5s`    | how long the account is held then                  |

### scheduled-restart

A restart of the login server by itself.

| Setting                     | Default | Meaning              |
| --------------------------- | ------- | -------------------- |
| `scheduled-restart.enabled` | `false` | whether there is one |
| `scheduled-restart.delay`   | `24h`   | after the start      |

## l2nx.network

Read at the start.

The connections of the clients of a server.

| Setting                    | Default | Meaning                                                                                                                                                           |
| -------------------------- | ------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `transport`                | `auto`  | how the server talks to the system; `auto` is epoll on Linux and NIO elsewhere (`auto`, `epoll`, `nio`, `io-uring`)                                               |
| `worker-threads`           | `0`     | 0 takes half of the available processors, at most 8                                                                                                               |
| `max-frame`                | `2KB`   | the largest packet a client may send                                                                                                                              |
| `ping-interval`            | `30s`   | game server, once the account is accepted: a client that is silent so long gets a ping                                                                            |
| `ping-misses`              | `3`     | game server: so many pings in a row without an answer close the connection                                                                                        |
| `handshake-timeout`        | `10s`   | from the connection to the protocol version, on the login server to `AuthGameGuard`                                                                               |
| `auth-timeout`             | `60s`   | from the connection to an account that is accepted                                                                                                                |
| `inbound-queue-limit`      | `256`   | game server: packets of one client that may wait; with more the server reads no further until half have run                                                       |
| `packets-per-drain`        | `16`    | game server: packets of one client that run before it is the turn of the next                                                                                     |
| `max-concurrent-drains`    | `32`    | game server: clients whose packets run at the same time                                                                                                           |
| `write-buffer-low`         | `32KB`  | a slow client counts as recovered when less than this waits for it                                                                                                |
| `write-buffer-high`        | `128KB` | a client counts as slow when more than this waits for it                                                                                                          |
| `outbound-limit`           | `1MB`   | unsent bytes that close the connection                                                                                                                            |
| `flush-interval`           | `25ms`  | average time between two sends to one client in a crowd; longer saves processor time, shorter shows events sooner, and a client that gets few packets never waits |
| `slow-client-timeout`      | `10s`   | a client that stays slow so long is disconnected                                                                                                                  |
| `connections-per-ip`       | `10`    | open at once from one IPv4 address or one IPv6 /64                                                                                                                |
| `accept-per-ip-per-second` | `5`     | new ones in a second from one IPv4 address or one IPv6 /64                                                                                                        |
| `max-connections`          | `10000` | open at once in all                                                                                                                                               |
| `shutdown-quiet-period`    | `2s`    | at a stop: silence before the network threads end                                                                                                                 |
| `shutdown-timeout`         | `15s`   | at a stop: the most that each step of the network may take                                                                                                        |

### decode-error-limit

Game server: packets that cannot be read or that fail, more of which close the connection.

| Setting                     | Default | Meaning              |
| --------------------------- | ------- | -------------------- |
| `decode-error-limit.count`  | `10`    | so many are forgiven |
| `decode-error-limit.window` | `60s`   | within this time     |

### rate-limit

What one client may send. The server stops reading from who sends more, until it has caught up.

| Setting                          | Default | Meaning                                                                                          |
| -------------------------------- | ------- | ------------------------------------------------------------------------------------------------ |
| `rate-limit.paused-before-close` | `30s`   | how long a connection may stand paused for its rate within a minute; longer closes it as a flood |

### rate-limit.packets

A frame costs one packet. `per-second` is at most one per nanosecond, the fastest refill Bucket4j accepts.

| Setting                         | Default | Meaning                |
| ------------------------------- | ------- | ---------------------- |
| `rate-limit.packets.burst`      | `16`    | at once                |
| `rate-limit.packets.per-second` | `8`     | in a second, over time |

### rate-limit.bytes

A frame costs its length, the length header included.

| Setting                       | Default | Meaning                       |
| ----------------------------- | ------- | ----------------------------- |
| `rate-limit.bytes.burst`      | `16KB`  | at once, at least `max-frame` |
| `rate-limit.bytes.per-second` | `8KB`   | in a second, over time        |

## l2nx.password

Read at the start.

The hashing of passwords, which takes a processor core for its time.

| Setting                 | Default | Meaning                                                                |
| ----------------------- | ------- | ---------------------------------------------------------------------- |
| `max-concurrent-hashes` | `0`     | hashes made at once, 0 for half of the available processors, at most 4 |
| `max-queued-hashes`     | `1000`  | hashes that may wait for a thread; one more is refused at once         |

## Others

Read at the start.

| Setting                | Default | Meaning                                    |
| ---------------------- | ------- | ------------------------------------------ |
| `l2nx.database.schema` | `login` | The schema the server keeps its tables in. |
