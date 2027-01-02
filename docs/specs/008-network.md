# 008 — Network

The transport for every connection (client↔game, client↔login, login↔game) and the multi-protocol design: how a client
protocol becomes an adapter in front of a game that knows no packets. Stage 4 of
[spec 001 §11](001-project-design.md#11-stages); the engine side (session queues, partitions, replication) is
[spec 003](003-engine-core/spec.md).

## 1. Principles

- **Netty for the client protocols, gRPC between our own servers.** The client's protocol is the one fixed contract; the
  login↔game link is ours on both ends, so it uses the standard for calls between services (§10).
- **The game knows no protocol.** It receives commands and emits view events through ports; a client protocol is an
  adapter (§8). Adding a protocol adds mappers, not game code.
- **IO threads never touch game state.** They frame, decrypt, decode and hand over; they write what the game serialized.
- **Netty defaults and idioms first.** Custom code only for Lineage 2 framing, ciphers and packets.

## 2. Layout

| Module / package | Holds |
| --- | --- |
| `l2-protocol-codec` (`app.l2nx.protocol.codec`) | artifact of `nx-gs-adapter` (§8): wire codec, frames, cipher primitives, `GameFrameCipher` |
| `libs/network` (`app.l2nx.network`) | bootstraps, transport selection, frame decoder, cipher decoder, outbound buffer, limits, metrics |
| `libs/logging` (`app.l2nx.logging`) | the rate-limited log every server, the network library and the load bots share |
| `l2-protocol-<login\ | game>-<id>-packet` | artifact of `nx-gs-adapter` (§8): opcodes, wire records with their codecs, keys, the login frame cipher |
| `libs/protocol-p557` (`app.l2nx.protocol.game.p557.wire`) | records of protocol 557 its artifact lacks, shared by the server and the load bot until a release has them (§8) |
| `engine/core` `session` | session queue, session states, command dispatch, `ClientPort` ([wiring-layout §4](003-engine-core/wiring-layout.md#4-layout)) |
| `login/server` `protocol/<variant>/` | the login server's side of one login protocol: handshake, decoder, a handler per client packet, accepted states |
| `libs/password` (`app.l2nx.password`) | the Argon2id encoder of both servers and the bounded threads it runs on (§9) |
| `libs/gslink` (`app.l2nx.gslink`) | the GS-link contract: `.proto` (`l2nx.gslink.v1`), generated stubs, the shared-secret interceptors, `l2nx.gslink` settings |
| `login/server` `gslink` | login side of the GS-link: the gRPC service and one stream adapter per game server (`GameServerLink`) |
| `login/server` `gameserver`, `account` | the registration policy of game servers (`GameServerRegistry`) and the account rules of the login and the GS-link (`AccountService`) |
| `chronicles/<c>/server` `login` | the game server's side of the login server as a slice: online accounts, server listing, `LoginPort`, the login commands |
| `chronicles/<c>/server` `network` | game pipeline, version handshake, protocol registry, `gslink/` (the gRPC client of the GS-link, adapter of `LoginPort`) |
| `chronicles/<c>/server` `network/protocol/<id>/` | one client protocol adapter: wire records to commands, view events to wire records |

- **The codec and the protocols are artifacts of `nx-gs-adapter`** (§8
  [Published protocol modules](#published-protocol-modules)); server and load bots share them
  ([spec 009](009-load-harness.md)).
- **The codec and `libs/network` know no game rules and no protocol.** `PacketWriter` stays there, since only the High
  Five legacy packets use it.

## 3. Configuration

Settings of both servers are under `l2nx.network`. The client port stays where each server reads it today
([#17](https://github.com/l2nx/nx-l2/issues/17)). The GS-link uses Spring Boot's gRPC properties and `l2nx.gslink`
(§10).

| Property | Default | Meaning |
| --- | --- | --- |
| `transport` | `auto` | `auto`, `epoll`, `nio`, `io-uring` (§4) |
| `worker-threads` | half of the processors, 1 to 8 | IO threads per process (§4) |
| `max-frame` | 16 KB (login 2 KB) | largest inbound frame; larger closes the connection |
| `ping-interval` | 30 s | from `AUTHED`, read idle this long sends `NetPing` |
| `ping-misses` | 3 | unanswered pings in a row that close an authenticated connection |
| `handshake-timeout` | 10 s | time from accept to the protocol version (game) or `AuthGameGuard` (login) |
| `auth-timeout` | 60 s | time from accept to a completed login or game authentication |
| `inbound-queue-limit` | 256 | items that wait before the server stops reading from the client (§5) |
| `packets-per-drain` | 16 | items one session drain run executes before the session is `AUTHED` (§5) |
| `max-concurrent-drains` | 32 | session drains of sessions not yet `AUTHED` running at once (§5) |
| `rate-limit.packets.burst` / `.per-second` | 200 / 100 (login 16 / 8) | inbound frames per connection, at the pipeline edge (§5); over it the connection is throttled |
| `rate-limit.bytes.burst` / `.per-second` | 256 KB / 64 KB (login 16 KB / 8 KB) | inbound bytes per connection, the same way; the burst is at least `max-frame` |
| `rate-limit.paused-before-close` | 30 s | how long a connection may stand paused for its rate within a minute; longer closes it as a flood |
| `decode-error-limit.count` / `.window` | 10 / 60 s | decode errors after authentication, and failed commands or packets, tolerated per session before the connection is closed |
| `write-buffer-low` / `-high` | 32 KB / 128 KB | Netty write watermarks |
| `outbound-limit` | 1 MB | pending outbound bytes per connection (queue, open buffer and channel buffer) |
| `flush-interval` | 25 ms | average time between two flushes of one connection under load (§6) |
| `slow-client-timeout` | 10 s | longest time a connection may stay unwritable |
| `connections-per-ip` | 10 | concurrent connections from one source: an IPv4 address or an IPv6 /64 (one host holds a whole /64) |
| `accept-per-ip-per-second` | 5 | new connections from one source (as above) |
| `max-connections` | 10000 | concurrent connections per server |
| `shutdown-quiet-period` / `-timeout` | 2 s / 15 s | the quiet period of the event loop groups / the bound of each shutdown wait: the client waits share one, every later step has one of its own (§12) |

## 4. Event loops and transports

- **`auto` takes epoll when it is there and NIO otherwise,** and logs why. **io_uring is opt-in:** it saves entries into
  the kernel, not the TCP work of each send, and Docker's default profile
  [blocks it](https://docs.docker.com/engine/security/seccomp/) as a way out of a container.
- **One boss thread and one worker group per process.**
- **Workers: half of the processors, 1 to 8** ([#536](https://github.com/l2nx/nx-l2/issues/536)). The world loop is one
  thread and stands still when others take every processor, and a broadcast is handed over once per event loop. In a
  siege of 1,000 bots on 32 processors, 8 threads instead of 64 cut the wait for an answer from 12.7 to 10.0 ms (p99
  34.4 to 29.9) and the busy time of the world loop from 18.2 to 13.9 %; 4 did no better. Rejected: Netty's default,
  twice the processors, made for servers that have nothing but event loops.
- **Netty's default allocator,** also for buffers made on other threads.

## 5. Inbound pipeline

Game connection, in order:

1. **Accept filter:** bans and the limits per address, before any byte is read.
2. **Frame decoder,** little-endian, a 2-byte length that counts itself, `max-frame`.
3. **Rate limit,** right behind it, before anything can drop a frame, so garbage costs the same as a packet.
   - Two Bucket4j buckets per connection, packets and bytes. **A frame over them is passed on and leaves a debt:** the
     connection is not read until it is paid, so an honest burst only waits and nothing is lost.
   - Pauses longer than `rate-limit.paused-before-close` within a minute, or a debt longer than that minute, close it as
     a `flood`. The number of pauses closes nothing: after one stall of the network an honest client is paused several
     times in a row ([#644](https://github.com/l2nx/nx-l2/issues/644)).
   - Packets that cost more are charged more on the same bucket: chat, a followed link, trade, stores, multisell and the
     mail's lists 10 in all, what goes to everybody around 2. Intervals of the gameplay stay with the datapack's flood
     protectors ([spec 012](012-client-input.md)).
   - The rate is twice what the fastest honest client needs: 43 packets a second, a step every 47 ms with an arrow key
     held, and an attack or a skill besides. The burst covers the crests of a crowd that comes into view. Baseline: L2J
     40 a second on average, Paper about 70.
4. **Cipher decoder,** in place. The idle detection sits before it, since it drops the client's empty keep-alive frames,
   which count as a read.
5. **Idle and deadlines:** `handshake-timeout` and `auth-timeout` bound a connection until `AUTHED`; from then on an
   idle one is pinged, and `ping-misses` unanswered pings close it. That starts on the character selection, where the
   client sends nothing.
6. **Packet decoder,** which delegates to the adapter of the channel (§8). It only parses: what a packet needs from the
   game is checked when it runs. It copies what it keeps, and a command never holds a `ByteBuf`.
   - A string is capped unless its handler answers any length (a character name, a chat text), so that the player gets
     the answer.
   - An unknown opcode is counted and dropped, more than five in a minute close the connection as `malformed`.
   - **Before authentication only the login packet is read;** anything else is dropped undecoded, before the queue, so
     an unauthenticated client never reaches game code. The server moves the session to `AUTHED` before it answers, or
     it would drop the client's next packet.
   - A decode error closes the connection before authentication, more than `decode-error-limit` after it. A decoder that
     returns nothing is a bug of the server and closes with `error`.
7. **Session handler:** offers the command to the session queue
   ([execution.md §3](003-engine-core/execution.md#3-inbox-and-session-queues)). The client's rate is bounded above, so
   a full queue means that the **server** is behind, and an honest client is not closed for it
   ([#578](https://github.com/l2nx/nx-l2/issues/578)):
   - The server stops reading and goes on once half of the queue has run. What was read already still comes in, at worst
     about 6,200 items or 600 KB of one client (estimate). For 10,000 clients at once that is 6 GB, accepted without a
     harder limit, since it needs a world that stands still. `l2nx.session.backlogs` counts the pauses.
   - What the client sent meanwhile comes at once, over its burst. For a minute after a backlog such a pause does not
     count towards `rate-limit.paused-before-close`; a client that was over its rate when the queue filled gets no such
     minute.
   - A pause has a reason (`ReadingPauses`: rate, backlog, shutdown), and the connection is read again when the last one
     is over. A missed ping is cleared by a packet only, never by a pause, so pauses do not keep a silent character in
     the world.

**Who drains the queue.** The world partition from `AUTHED` on, since selecting, creating and entering touch world
objects. Key exchange and authentication run outside of it on a bounded executor of virtual threads
(`max-concurrent-drains`), one drain per session, so a session's commands always run in order.

## 6. Outbound path

- **The adapter serializes on the thread that emits,** the owner of the state it reads. Nothing reads game state on an
  IO thread.
- **One open buffer per connection** ([#341](https://github.com/l2nx/nx-l2/issues/341)), confined to its event loop.
  `append` copies a frame to its end, encrypts it there and fills in the length, so one frame serves any number of
  connections, and a flush is one `write`.
  - A silent connection holds none: it is made by the first frame after a flush, as large as the last flush needed. A
    fixed size would let a client that stopped reading keep kilobytes nobody counts. 10,000 connections with a buffer
    open take about 20 MB (computed), at worst 320 MB of the 1 GB of direct memory
    ([spec 002 §8](002-spring-boot-runtime.md)).
  - An unwritable channel still gets the buffer: writability and the watermarks count the channel's bytes only, so
    frames held back here would hide a slow client.
  - The key packet switches the cipher on in `append`, so clear frames of the same read still pass in clear.
  - Rejected: `CoalescingBufferQueue`, which knows no frames, so each would be copied and encrypted in a buffer of its
    own first.
- **A flush is a system call, so a connection has a flush rate:** one per `flush-interval` (25 ms) on average, up to
  four back to back. Under it frames leave at once, so a player hunting never waits; over it the buffer waits for the
  next slot. In a crowd that is at worst 25 ms for what is emitted at once and 75 ms for state. The last frame before a
  close and a buffer of 32 KB do not wait.
  - Rejected: `FlushConsolidationHandler`, which knows no time, while these flushes come from separate passes; Nagle's
    algorithm, which merges segments but not system calls; a minimum distance between flushes, which delays an idle
    connection; one tick per event loop, a burst of all connections; holding the drain back, which keeps every shared
    frame alive.
- **An event for many is serialized once per protocol.** `Audience.emit` is the one way to more than one client: the
  first viewer has it mapped, the others queue a share. The first word of a mapping's row says who shares (§8 Adapters).
  An event gives 0 to n frames, sent in order and never as one buffer, since each is encrypted on its own.
- **Buffer ownership:** the emitter holds one reference and releases it after the fan-out; each queued share is released
  after `append` or by whatever drops it.
- **A frame never outgrows its length field:** over 65,535 bytes it closes the connection with `error`; the length is
  never truncated.
- **Everything goes through the one ordered queue and the open buffer.** A direct `channel.write` is forbidden, since
  the rolling XOR depends on the order. A drain appends at most 64 frames (`DRAIN_BATCH`), so one connection cannot hold
  its event loop. `outbound-limit` counts queue, open buffer and channel.
- **Network hand-off** ([#194](https://github.com/l2nx/nx-l2/issues/194),
  [#307](https://github.com/l2nx/nx-l2/issues/307)). What the world loop sends in a pass is gathered per event loop and
  handed over in the flush phase.
  - **A broadcast to the viewers of an object is one entry per event loop,** whatever their number: `Viewers` keeps them
    in arrays by event loop and protocol. A batch keeps the array and how many of it are meant, and those never change,
    so a broadcast reaches who had the object at that moment. A viewer that comes or goes changes its own group only, in
    place, or in a copy if a batch may still read it. Whoever leaves is found by its handle in an array of numbers,
    since comparing the players would read a reference to each
    ([spec 003, execution §8](003-engine-core/execution.md#8-budget-and-metrics)). Rejected: building the groups at the
    next broadcast, half of the cost of a death among 2,500 (profiled).
  - What differs per client, and what goes to a party, a clan or everybody, is an entry per connection.
  - **The loop wakes one thread, which wakes the event loops.** A wake-up is a system call of about 13 µs, and 24 of
    them after each pass took 13 % of the world loop with 1,000 players in one spot. Event loops take the batches in the
    order of the passes. Rejected: event loops that wake each other in a tree, since one that stands still would hold up
    those behind it.
  - `sendAndClose` and `closeBehind` are entries too, so a close cannot overtake what the same pass has sent; a direct
    close of the channel would.
  - **An event loop that falls behind** may hold its part of a quarter of the direct memory. A batch above that is
    released and its connections are closed with `outbound-limit`: they lost a frame, so their clients no longer see
    what the server believes. Gauge `l2nx.network.outbound.backlog`, a WARN from half of it.
  - The flush runs in a `finally`, so a failed phase strands no frames.
  - **A send outside the hand-off keeps no order against the batches.** Nothing relies on it: the key frame and refusals
    come before the loop knows the connection, a ping means the same anywhere, and the close of a shutdown may cost the
    frames of the last pass. **Invariant:** besides these a connection gets nothing through its queue once the world
    loop sends to it. More than `DRAIN_BATCH` frames from another thread would end up behind the batch, so such a sender
    has to go through the loop.
- **A close behind a send waits for its write** at most `slow-client-timeout`, and from the decision to close on nothing
  the client sends is decoded: a kicked player cannot play on by not reading.

## 7. Backpressure and protection

- **Slow readers:** pending bytes over `outbound-limit` close the connection at once, being unwritable for
  `slow-client-timeout` too. Sending it less instead would be a byte budget, which is not
  built ([replication.md §5](003-engine-core/replication.md#5-priority-and-budgets)).
- **Floods:** the edge rate limit and the bounded queue (§5), and `packets-per-pass`, which keeps a fast client from
  delaying others.
- **Every guard by source counts an IPv6 address as its /64,** since one host holds a whole one (RFC 6177): connection
  limits, bans, failed logins and backoff. Both servers listen on IPv4 by default (the login server on
  `l2nx.login.client.host`), the High Five client speaks nothing else.

## 8. Ports and protocol adapters

The game exposes ports; a protocol adapter implements them for one client protocol.

```mermaid
flowchart LR
  subgraph Adapter[protocol adapter]
    D[decoders: packet to command]
    M[mappers: view event to packet]
  end
  NET[Netty pipeline] --> D --> Q[session queue] --> H[command handlers in slices]
  H --> S[game state] --> E[view events] --> CP[ClientPort] --> M --> NET
```

### Commands and view events

- **Commands are intents of a player,** records of their slice, not one to one with packets: several packets may map to
  one command, one packet to several or none. What the login server sends is a command too (§10).
- **View events are facts a client must learn.** They carry handles and domain values; a mapper reads what else it needs
  from read-only views, on the thread that emits.
- **No wire values in ports.** Objects are wire handles
  ([persistence.md §2](003-engine-core/persistence.md#2-wire-handles)), messages are domain keys with typed parameters,
  and the adapter decides what to show when its client has no such message.
- **Each command has exactly one handler, and the handler's type says where it runs:**
  - **Session** (`SessionCommandHandler`): in the drain of the session's queue, in order with that client's packets. A
    command from another edge carries the address of a session, the account or the id of the request it answers, since
    an answer may concern a client that has no account yet. Without such a session it is counted (`no-session`), and
    `handleWithoutSession` still frees what the login side holds.
  - **With a game context** (`ContextCommandHandler`): the dispatcher resolves the selected character or the character
    in the world just before the call, as Spring MVC does with an argument, and rejects the command without it.
  - **Global service** (`ServiceCommandHandler`): on the serial lane of the service that owns the state.
  - The registry is ours, since Spring has no command bus and its application events are neither typed per handler nor
    ordered per session.
- **Requests and dialogs** are game state with an id of the domain. The event carries it, the answer brings it back, and
  the timeout is a deadline of the owner.
- **Game state is never a side effect of sending.** What a dialog allows is recorded before it is shown. The one
  exception: a mapper may keep the wire ids it has shown to a connection, in a table that ends with it (the mail numbers
  of `p267`, [spec 010 D13](010-mail/spec.md#1-decisions)).

### Session states

`CONNECTED → AUTHED → CLOSING → DISCONNECTED` is the lifecycle of the connection. The transport uses it for one rule:
before authentication it reads nothing but the login (§5).

- **Whether a character is selected or in the world is game state,** checked just before an item runs, so it sees every
  change made by the items before it: a packet right behind `CharacterSelect` sees the selected character. An item
  without its context is rejected and counted (`l2nx.session.rejected`).
- **A held session** (`Session.hold()`) hands out no input while a character or the list of characters is read
  ([#204](https://github.com/l2nx/nx-l2/issues/204)); what waits runs in order afterwards, and a close still runs. A
  list that cannot be read closes the connection.
- **Legacy packets declare their context in the opcode enums:** `LOGIN`, `ACCOUNT`, `LOBBY`, `CHARACTER`, `WORLD` (the
  default). What may run before the world follows what the real client sends and not Mobius: skill reuse times, the key
  mapping, the manor and the fortress list while the world loads.

### Selection

- **The version handshake knows no protocol.** The first packet names the version, `GameProtocolRegistry` the adapter,
  and frames already buffered behind it are decoded by that adapter. An unknown version is refused and closed; a ping
  version (`-2`) closes without a line in the log.
- **The adapter's key packet goes out first and in clear;** appending it switches the rolling XOR on in both directions.

### Adapters

- **An adapter is thin:** a decoder maps a wire record to a command, a mapper a view event to a record. Layouts are
  never written here. What its client cannot express is decided in its mapper.
- **Outbound, each slice has one table per protocol,** a bean `<Slice>Mappers` with a row per view event, `shared` (the
  bytes are the same for all, the function does not see the viewer), `perViewer`, or `sharedByLanguage`. The start fails
  when two rows map one event.
  - A mapper is a class of its own when it keeps data, needs a bean or is a subject by itself; a table of over 300 lines
    gives its largest away.
  - Rejected: a class per event, twenty lines around one constructor call. Rejected: one table per protocol, which every
    slice would edit.
  - TODO: the older mappers (`OutboundMapper`) move into the tables slice by slice; the interface goes with the last.
- **A `p267` mapper may return a packet class of the server:** they are there and proven, and `p267` stays (see below). Any
  other adapter takes records only.
- **Completeness is tested:** every command a client can send has a handler, every view event a mapper or an explicit
  drop. For `p557` the test names the events that still wait, a list that only shrinks. An event neither mapped nor
  dropped is counted (`l2nx.network.unsupported`).
- **A further protocol** gets its packets in `nx-gs-adapter` and its server adapter here. `p267` serves the High Five
  client (versions 267, 268, 271 and 273).

### Two clients: `p557` and `p267`

The game is played with two clients in one world, by the same rules: that of protocol 557
(owner, 2026-12-21, [#28](https://github.com/l2nx/nx-l2/issues/28)) and that of High Five, `p267`. Content does not change:
what the newer client can show and High Five does not have stays empty.

- **`p267` stays for good** (owner, 2026-12-24; before, it was to go once a real 557 client plays). So every command and every
  view event has a decoder and a mapper for both, and a change is complete only when both clients play it.
- **`p267` keeps its packets where they are:** a mapper may build a packet class of the server, no records of our own are
  written for it. A redesign of a side that works would bring its players nothing.
- **What an adapter cannot serve is counted, never sent and never an error** (`l2nx.network.unsupported`). For `p557`
  the meter is the list of the work left. Its `type` comes from closed lists only, never from bytes the client sent.
- **The inbound table routes every opcode the client can send,** the unsupported ones as `IGNORE`: a missing one counts
  as garbage and closes the connection (§5), and the stock client sends more kinds than that just entering the world.
- **One login port:** the 557 client speaks the login revision `c621` as High Five does (§9). Open: which layout of the
  character counts at the end of `ServerList` it reads; a wrong one costs a wrong number in that column.
- **Game servers stay of the Live type,** as only its data tables hold High Five content. The client draws that only
  with a data patch, a product of its own and never part of this repository.
- **Records its artifact lacks** live in `libs/protocol-p557`, in the form of the library, until a release has them
  ([nx-gs-adapter#93](https://github.com/l2nx/nx-gs-adapter/issues/93)). A module and not a package of the server, since
  the load bot plays the same records.
- **Trust boundary:** as for `p267`. The attacker is anyone who can open a connection and controls every byte after it.
  The hardware id and the anti-cheat block of the client are never trusted for a decision.
- **What proves a layout:** golden bytes, the completeness test, the load bot, which shares our records and so proves
  only that both sides agree. A layout no real client confirms is named so in its test until one does.

What has been decided for its features; where nothing is said, the commands and events are those of High Five:

- **Character.** Creation allows the looks the 557 client offers (faces 0 to 4, hair 0 to 8 for men and 0 to 11 for
  women), or it would offer one the server refuses; the High Five client is shown the nearest it has. Karma stays karma,
  shown as negative reputation. Until the secondary password has its slice there, a 557 client can neither select nor
  delete a character on a server that has it on.
- **Entering the world.** The key mapping is answered before, an empty one too: a real client confirms the order. The
  manor list is no condition.
- **A key mapping is opaque bytes of one client,** so the game stores one per format: with one for both, a client would
  read garbage. It is bounded at 12 KiB, a limit of ours that the table checks too, costs ten of the rate limit and is
  saved by write-behind in `character_key_mappings`. Rejected: a variable of the character, a store of named strings
  that is being taken apart. An empty one is
  not stored: whether a client sends it on its own is not known, and the player would lose every key.
- **Chat.** A channel the client has and the game has not is dropped; the connection closes only for one no client of
  the protocol has. A whisper shows the level of its speaker and marks friends, clan mates and game masters, a hidden
  one never.
- **System messages have a table of their own,** each id checked against the client's text: some High Five ids name
  another message there. 21 messages have no text in that client and go as our own words (bundle `p557`). An NPC line
  keeps its string id where the client has the same line under it; under 309 of 5,915 it has not, and those go as
  English text. The list is renewed by a script ([runbook](../runbooks/client-tables.md)). An event knows a number, not
  its width: 64 bits always here, 32 or 64 by message in `p267`.
- **Movement.** No movement packet carries a speed: the client moves an object at the speed it was last shown, so a
  viewer gets an object before its movement, and a change between running and walking goes at once. `CompleteTeleport`
  is the answer to a teleport.
- **Own state is always sent whole.** The client takes single components too (confirmed for HP and exp); parts come when
  their traffic is measured to matter. A component without a view is sent as zeros. Empty slots are told, or the client
  would keep an item that was taken off. A stranger never gets HP as a number, but the share and the pose, so a feigned
  death looks real.
- **Doors.** One is a target for everybody when its data says so, else for game masters only: the viewers are two groups
  with a frame each. Its HP is no secret.
- **Targets.** A selection is a command of its own (`SelectTarget`): this client selects without a click, often within
  milliseconds of one, and the interval between two clicks would drop it. It selects creatures only, or an item would be
  picked up. Every click ends with an answer. **Who learns the HP of another player as a number** (`KnownHealth`,
  [#418](https://github.com/l2nx/nx-l2/issues/418)): a member of its party, its opponent in a duel or an Olympiad match, a game
  master. The numbers of everybody else are hidden, on both clients alike: they get the share, which is the bar the client draws. Who selects a player that feigns death sees an empty bar.
- **Skills.** The level of an enchanted skill is one number in High Five, 100 a route, and two here, 1,000 a route
  (`P557SkillLevel`). The point on the ground goes with the cast of a ground skill only.
- **Shortcuts:** the game keeps 11 pages of 12. A deleted macro is told before the new list; that the client keeps it
  otherwise was not seen on a real one.
- **Actions** are numbers of the content, not of a protocol (`CharacterAction`, `SummonOrder`, `AirshipAction`). One
  rule stands before all of them: who is dead, out of control, feigns death or is transformed is refused, and every
  refusal frees the client. A gesture of two is a request between players, 15 seconds to answer.
- **Inventory.** After a change follow adena, used slots and weight, as this client does not count them itself. It sends
  the place of every item after each change (`ArrangeInventory`), so the packet costs ten of the rate limit and only
  changed places are stored; more places than items and a slot past 254 are left out. Not shown, for want of a place:
  the options of an enchant, lottery and race tickets. `C_UNEQUIP_ITEM` carries the mask of a part of the body, and the
  server takes off what it finds worn there.
- **Enchanting.** The window stays open after an enchant and the client puts the next item in without a word about the
  scroll, so no scroll is used before the next enchant. That one asks for what using a scroll asks (alive, free, not
  riding), half a second after the last at the soonest. The window closes when the item breaks; an open one keeps nobody
  in the game, since a client may never say that it has closed it, and an enchant is whole within one pass. The bar of
  two seconds is a rule of High Five only. A player names how many attribute stones to use: one after another until one
  fails, and one answer.
- **Augmentation** follows High Five for both: a roll is put on at once, an augmented item has to be cleared first. The
  client names no gemstones, so the server takes them from the bag. A blacksmith whose page offers it has to stand near;
  which page was open is not asked.
- **Private stores.** A buying store names the enchant and attributes wanted; a store does not keep them, so a plain
  item may be sold to it, as in High Five.
- **Crafting.** One piece is one deal. A customer pays the price it has seen or nothing; a recipe the player has lost or
  a price above the limit is refused and not punished, since an open window still shows both. The offering of items for
  a better chance is told as empty.
- **Level, SP and karma reach a player with its whole state only.**
- **Not answered,** since High Five has nothing for them: joining and strengthening hennas, a fourth slot, the window of
  an augmentation that opens and closes, rooms of a command channel (`D0:5E` is dropped).

What a real 557 client has confirmed and what not:

| Subject | Confirmed | By none |
| --- | --- | --- |
| own state | the 22 components of `S_USER_INFO` | whether it takes less than the whole |
| skills | the picture of a cast, an empty list of cooldowns | time, cooldown, point, level of an enchanted skill, a row of the list |
| scene | gestures, sounds, recommendations with state 0 once their time is over, the line on the screen, the bar | vitality, Nevit, music, camera, earthquake, radar, the sky of the Seven Signs, a voice, the sound of an object |
| actions | the list of actions, turn, posture and both client packets | the seat, the question to the partner, what others see of a turn |
| items on the ground | all three events | |
| exchange | all but the question and the two confirmations | freight; its head is a guess after the warehouse |
| private stores | the four lists, what the client sends | the signs |
| mail, hennas | a new or changed mail, the items that may be sent, dyes drawn or erased, offers of a symbol maker | both boxes, an opened mail, the requests about mail, what a symbol maker answers |
| enchanting | the requests, item and support put in, both results; kind 3 changes the route of a skill | that a scroll opens its window by `S_CHOOSE_INVENTORY_ITEM`, taking an attribute off, kind 2, the windows of a skill and its result |
| augmentation | the lengths of the requests but those that put a thing in, the result of a roll | the windows, the other answers |
| crafting | what the client sends but a title and forgetting a recipe | every answer |
| bookmarks | the answer for a player without any | a saved place, the six requests |
| nothing at all | | titles and mounts of others, states of NPCs, the name of a pet, crystallizing, trying on, dice, the calculator, the community board, petitions, films, clocks, the duel, the windows of a siege and of a war of territories, the second password, the Olympiad with its heroes and viewers, the windows of the manor and of the Seven Signs, the points for raids, the ranking of the fishers, the address book of the mail, the colour of a title, premium items, points of the PC cafe, the item mall, the auction of items, the tables of the games (Block Checker, Kratei's Cube, the Underground Coliseum, the monster race), what a game master sees of another player (all but the window of its state) and the lines drawn for it, a red sky, day and night; quest and tutorial windows, summons, ships, fishing, the bag of a pet, party matching, the command channel, reentry locks, `S_EX_AUTO_SOULSHOT`, an item linked in the chat |

What is tried on goes out for the first 19 slots of the paperdoll, up to the left bracelet: there the packet of High Five
ends. How the 557 client wants the others (talismans, the belt) is not known, and no merchant lets a player try them on.

**Layouts of `p557` that differ from High Five and are not wholly confirmed.** Each is an assumption until a client reads it, and is checked against a live client before the launch. Where the length is confirmed, the size of the place in question is right; what it means, and the order of fields of one size, is not known from it.

| What | The length is confirmed by a real client | Nothing is confirmed |
| --- | --- | --- |
| Party: a change of a member, the pet of a member | `52`, `FE:18`, `FE:19`, `FE:6B` | |
| Friends: a friend in the list, one removed, one who comes and goes, the request | `75`, `57`, `59`, `83` | |
| Clan: the invitation, the window, its members, a change of the clan or of its state, the window for a game master | `5B`, `5C`, `8E`, `CD` | `2C`, `5A`, `96` |
| The invitation to an alliance | | `BB` |
| Hennas: the preview and the list, to draw and to erase | `E4`, `E7`, `EE`, `E6` | |
| Freight: the items that may be sent | | `D2` |
| Skills: the enchants, their price, the skills of the clan | `FE:5F` | `FE:2A`, `FE:3A` |
| Augmentation: the item for the removal in its place, the gemstones in theirs | `FE:58` | `FE:56` |

The 557 client puts nothing into the window of augmentation one by one: it sends the item and the life stone together (`D0:3E`), and the server checks all of it there and finds the gemstones itself. The requests `D0:26` to `D0:28`
and their answers `FE:54` to `FE:56` stay for a client that sends them. The window itself (`FE:52`) has three fields the client reads: no event, and the whole of the gemstones and of the fee.

A block of quest items is not told, since its layout would be a guess; the game refuses their use anyway.

The load bot is `tools/load/protocol-p557`. It has to run by the thousand: 4.6 KB of heap per bot, 512 KB of direct
memory and two threads for 50 as for 200. Its session does not assume that every frame is decoded, so that a light bot
stays possible.

### Wire codecs

Each layout exists once, in the protocol artifacts, and serves servers and load bots, as in MCProtocolLib or Velocity.
Rejected: a schema with generated codecs (Kaitai Struct), which does not fit conditional fields and nested loops and has
no Java writer.

- **The record is its own codec,** both ways. Opcodes are constants of the protocol; which packet a side accepts in
  which state is that side's decision.
- **Names follow the client protocol, not the chronicle:** clients of other families are to play the same chronicle. A
  login protocol is named by the revision in `Init` (`c621`), a game protocol by the first version its client sends
  (`p267` for 267 to 273). Records carry the client's own packet names.
- **A record the artifact lacks is written in the server first** (`network/protocol/p267/wire`), in the form of the
  library. Rejected: bytes in the mapper, since every layout would be written twice.

#### Published protocol modules

`nx-gs-adapter` owns and publishes the codec and the protocols, taken here at one version (`l2-protocol` in the version
catalog): a platform command, its packets and their mapping change together.

- **One source for the group:** `app.l2nx` resolves from `maven-oss` only, and `maven-oss` serves nothing else, so an
  artifact of the same name elsewhere cannot take its place.
- **The build imports `netty-bom`** at the version the codec needs, or the Netty family would split. It goes when the
  Spring Boot BOM catches up.
- **An unpublished protocol** comes in by `--include-build ../nx-gs-adapter`. Rejected: a conditional `includeBuild` in
  the settings, where one command builds different code on different machines.

### Legacy routes during the migration

A request not yet moved is read by a packet class of the `p267` adapter, in the same queue and in order with commands.
Nothing is sent this way any more: every answer is a view event.

- **Sending has no side effects.** What Mobius ran on the receiver when a packet went out is done by the sender. Who
  hears the lines of a snooped player: [011](011-chat.md#2-snooping).
- **A message goes to a player as an event** (`tell(MessageKey…)`), and game code builds neither `SystemMessage` nor
  `ActionFailed`.
- **A text of the server's own is a key too** (`ServerText`), its words in `data/lang/<bundle>_<language>.properties`
  for en, ru, uk and es (`LanguageFilesTest`). Scripts have an enum and files of their own (`ScriptText`), both behind `TextKey`: the server
  knows no text of a quest, and who writes a script does not change the server. The calls of `sendMessage` only go down (`ServerTextArchitectureTest`).
  - Not `MessageFormat`: it swallows a single apostrophe, which Ukrainian has in every few words, and writes numbers
    with separators. The placeholders are the client's own, `$s1`.
  - Names from the datapack are English, and a text without a translation is told in English.
  - **The language is the player's choice,** asked once at the first entry, again by `.lang`; closed without an answer,
    the default is stored. The choice is kept as it was made, so a language a server drops comes back with it. Which
    there are is set for each client protocol. An English `p267` client was seen to draw all four on a Windows with
    Russian; one without Cyrillic was not tried, nor the letters `ё э є ґ ¿ ¡`.
  - **What the client says in its own words is never replaced** (`SharedByLanguagesTest`). The Mobius tables for that
    had no data but a sample and made every NPC a frame per viewer.
- **So is a line of the server in the chat and on the screen** ([#495](https://github.com/l2nx/nx-l2/issues/495)):
  `ServerLineShown` for a channel of the chat, with a name before it or none, `ScreenTextShown` for the screen. Names of
  NPCs and items are parameters, and where the client has the phrase itself (`NpcStringId`, a message), that one is
  sent. Plain words are left to what the owner of the server or a game master writes and to the datapack; a test lists
  every place with its reason. Pages and lines of quests are English only
  ([#715](https://github.com/l2nx/nx-l2/issues/715)).
- **Frames are shared by all who get the same bytes:** a text told to a crowd is written once for each language.
- **Numbers of messages in the datapack are those of High Five;** a test reads all of it, so a number without a key does
  not get in.
- **The gate:** the count of legacy opcodes only falls. What the server sends is put together by the mappers alone, never
  by the game nor by another class of `network/`: a packet from there would reach the clients of one protocol only, as the
  speed of blows and casts did until 557 was told of it too.
- **Each packet moves once:** with its slice (E10), the replicated world state with the replication phase (E8).
- **Two requests of High Five stay legacy on purpose:**
  - `GAME_GUARD_REPLY` (`CB`): the answer of the protection of that client; nothing in the game reads it.
  - `REQUEST_HARDWARE_INFO` (`D0:96`): bans by hardware need its fields; client 557 sends a packet of its own, whose
    fields are not known.

## 9. Login

- **One port per protocol variant** ([spec 001 §8](001-project-design.md#8-login-and-multi-protocol)): the login server
  speaks first, so the port names the variant (`l2nx.login.client.ports`). One exists today.
- **Every connection has a Blowfish key of its own.** Its bytes are 1 to 255: the client reads the key up to its first
  zero byte, so a zero inside would leave the two sides with different keys. A bad checksum closes the connection as
  `malformed`.
- **Blocking and heavy work** runs on a bounded executor of virtual threads, ordered per channel, never on an IO thread.
  A channel gives its slot back after a batch, so a busy one cannot starve logins. There is one slot more for every hash
  that runs or waits, so the work of the game servers does not wait behind passwords
  ([#633](https://github.com/l2nx/nx-l2/issues/633)). A login that waits for its hash holds no connection to the
  database, of which there are 5. Rejected: a second executor for the link, as players who only ask for the server list
  would still wait.
- **Passwords** are Argon2id by Spring Security's `DelegatingPasswordEncoder`, 19 MiB, 2 iterations, one lane, the
  minimum of the
  [OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html);
  its own preset has 16 MiB. A stored hash with weaker parameters is made anew after a successful login. A hash of any
  other kind fails like a wrong password.
  - **The time of an answer does not tell which logins exist:** an unknown account costs one hash too. Until an account
    logs in once, its older 16 MiB hash answers about 3 ms sooner.
  - **A hash is about 20 ms and 19.8 MiB of heap** on one thread of a desktop CPU, 31 ms with four at once, so an
    unbounded burst would need heap by the number of cores. `libs/password` runs `l2nx.password.max-concurrent-hashes`
    at once with a queue of `max-queued-hashes`; past it a login is told "system error, log in later" and counts as no
    failure. **The queue is the limit of the wait,** at most about 10 s, since a refused player types the password
    again: 1,000 who come within 5 s make the last one wait 7.9 s (two storms, about 85 hashes a second beside a busy
    game server). The login server runs half of the processors at once, at most 4: with `-Xmx512m` 4 do 129 a second, where such
    a thousand needs 67. With all four processors of a machine the game server on it waited for one, and its world stood
    for up to 381 ms when a dozen players came at once; with two of them for up to 206. That costs the last of 500 players
    2 s: 11.5 instead of 9.6, on 4 cores with two busy. **On such a machine the wait is longer than 10 s:** about 43 a
    second, so the last of 1,000 waits about 23 s ([#529](https://github.com/l2nx/nx-l2/issues/529)). With
    256 MB it is 105, and 8 at once are no faster than 4, since the garbage of the hashes comes faster than ZGC takes it
    away; Serial and Parallel did about 80 there. The game server runs 2, which take cores from its world loop, for the
    [secondary password](012-client-input.md#37-an-attempt-at-the-secondary-password-is-counted-before-it-is-checked)
    only.
- **Failed logins.** A source is an IPv4 address or an IPv6 /64.
  - `l2nx.login.ban.failed-logins` from one source ban it for `ban.duration`. A success does not reset the count, so
    logging in to a throwaway account in between does not clear it.
  - **Backoff, not lockout,** as OWASP and NIST 800-63B advise, since a lockout would let anyone lock a player out: per
    account and source from 1 s, doubled up to 15 min, refused before a hash is spent.
  - More than 20 failures of an account in a minute from all sources hold every source for 5 s, except the one of its
    last successful login, so a host rotating through many /64s cannot hold the owner out.
  - A database error is no failed password and counts towards nothing.
- **A new password the client cannot send back intact is refused** (over 16 UTF-8 bytes, a zero character, an unpaired
  surrogate, whitespace at its edges). The old one is compared in Java, and the hash is replaced only if it is still the
  one that was read.
- **No ports and commands here:** the login server is one small process without slices, so a handler per client record
  suffices.
- **A packet is judged by the state the one before it leaves,** on the channel's lane just before its handler runs; out
  of its state it is dropped (`wrong-state`).
- **Every login connection stays bounded.** `auth-timeout` until the account is authenticated, then the lifetime of a
  login session, 5 minutes, since the client sends nothing on the licence and server list screens. That close says
  `REASON_ACCESS_FAILED` first: the High Five client ignores a bare close there, and its button would do nothing. A
  client that got `PlayOk` is kept for `handshake-timeout` plus `auth-timeout` of the login server itself, which have to
  be those of the game server.
- **The server list is sent once every online game server has counted the characters of the account, or after 500 ms,**
  since the client asks once.

## 10. GS-link

gRPC, one bidirectional stream per game server (`GsLink.Connect`, contract in `libs/gslink`). Nothing of the Mobius link
is kept.

- **A registration lives as long as its stream,** and messages keep their order both ways, so a logout is never
  overtaken by the status that takes the server down. The proto package carries the version; game and login servers of
  one release only work together, and until 1.0 the contract changes in place.
- **`Register` comes first and whole:** the hex id, the chronicle, the listing and the accounts online, applied before
  the answer, so after a restart of the login server a game server is never listed empty nor an account of it free.
  Login sessions of those accounts end. The game server takes the snapshot on the thread that writes all its sends, so a
  change meanwhile follows it.
  - `Register` has no routes: the last `ReportRoute` of each account that entered meanwhile follows
    `RegistrationResult` ([#665](https://github.com/l2nx/nx-l2/issues/665)), since a stream also opens towards a login
    server that is not there.
  - Anything else first, or nothing within 10 s (`l2nx.login.game-server.registration-timeout`), cancels the stream.
  - **The hex id of a live stream is refused,** so two processes with one hex id cannot evict each other in a loop.
  - A known hex id gets its server back whatever id it asks for; an unknown one only while
    `l2nx.login.game-server.accept-new` is on.
  - It is bounded and checked whole before anything applies. A host without an IPv4 address or a subnet that does not
    parse refuses it: that server would be invisible, since the High Five list holds IPv4 only.
- **Authentication.** A shared secret (`l2nx.gslink.secret`, no default, at least 32 characters) as a bearer token,
  compared in constant time.
  - **It travels in clear on loopback only:** without TLS the login server refuses to listen elsewhere and the game
    server refuses such a target. Loopback is an IP literal or `localhost`, decided without DNS, since gRPC resolves the
    name again. The default bind is `127.0.0.1`. With TLS the game server verifies certificate and host name.
  - gRPC is never served on the web port (`spring.grpc.server.servlet.enabled: false`), where the check would not cover
    it.
  - Refused calls are logged at most every ten seconds, each accepted one with its address.
- **Liveness:** keepalive every 15 s. A lost stream is opened again after 1 s, doubled up to 30 s, on every status: a
  refusal that needs an operator is fixed without a restart of the game server, so it is logged as an error. The health
  indicator `gsLink` is not part of readiness: players in the game must not lose the server while the login server
  restarts.
- **Threading.** Each link is a serial lane, and sends go through one writer, bounded: a stalled peer costs bounded
  memory, then the stream ends and is opened again.
  - On the game server the world loop and the threads of the logins only hand a message over, without a lock, and one
    thread (`l2nx-gs-link`) writes: under a monitor a storm of logins held the loop for up to 9 ms
    ([#663](https://github.com/l2nx/nx-l2/issues/663)).
  - What touches the database or hashes a password runs on a second lane in its order, so an authentication does not
    wait behind a password change.
  - **What a lane accepted still runs after the link ends,** or a ban would be lost with the stream; a password change
    is the exception, since its answer reaches nobody. A login server that stops waits for these tasks without a
    deadline, on purpose.
- **A message that cannot be read is dropped with a warning and the stream stays,** so one bad message never lists the
  server down and frees its accounts. One out of protocol order ends it.
- **The server list takes the address of the first pair whose subnet holds the client's address.** A client no pair
  covers does not see the server. A client sees and enters only servers of the chronicles its variant serves.
- **A player's entry is redeemed once.** `Authenticate` is accepted only on the stream of the game server the client got
  `PlayOk` for, with that key pair, and the LoginOk pair too when the licence is shown.
  - Accepting puts the account on the game server at once, so a replay finds nothing and a second login meanwhile is
    refused as in game. If the client is gone by then, the game server gives the account back (`AccountLeft`).
  - Another game server presenting the key is refused, and the key stays valid.
  - Both servers lower-case the login with `Locale.ROOT`, or a Turkish machine would turn `I` into another letter.
- **Bans and access levels are durable commands** (`SetBannedUntil`, `ChangeAccessLevel`). The game server is trusted
  through the secret, so they apply to any account and are logged.
  - Values are absolute and carry `issued_at`, which one game server only lets grow. The login server stores a value
    only when it is not older than the one it has, so a stale command changes nothing and a repeat is harmless. Two game
    servers are ordered by their wall clocks, which NTP keeps milliseconds apart against actions seconds apart; a clock
    must not go back over a restart by more than the downtime.
  - **The game server's outbox** (`login_commands`) is written in the transaction of the game record it belongs to and
    sent after the commit, and all it still holds right after each `Register`; `CommandApplied` deletes a row. So a
    command outlives a lost link, an error of the database and a restart.
  - A temporary ban travels as its end, so the login server lifts it itself. The ban of an address that comes with it is
    kept in memory only; a repeat of the command brings it back after a restart.
  - **A stored ban ends open sessions:** checked after the command, after a login and after every report of accounts, so
    one stored in between still ends them.
- **`ReportRoute` and `ChangePassword` act for the player,** so they apply only to an account on the server that sent
  them.
- **A lost link fails what waits for it at once,** a login or a password change, instead of leaving it waiting.
- **Game code talks to the login server only through the slice `login`** and its `LoginPort`; what comes in is a command
  (§8, [wiring-layout §4](003-engine-core/wiring-layout.md#ports)).
  - `KickAccount` runs in order with the player's packets. Without a live session the lane frees the account and first
    saves and removes an offline player whose connection has not closed yet.
  - A session frees its account when its connection closes, an offline trader's too, so the owner can log in; the
    character stays until the owner selects it. It frees only what it still holds, so a newer session keeps the account.

## 11. Metrics

| Meter | Type | Tags |
| --- | --- | --- |
| `l2nx.network.connections` | gauge |  |
| `l2nx.network.bytes` | counter | `direction` (`in`, `out`) |
| `l2nx.network.commands` | counter | `type` |
| `l2nx.network.legacy.packets` | counter | `type` |
| `l2nx.network.view.events` | counter | `type`: how often a view event was mapped to frames, once for all clients that share them |
| `l2nx.network.view.deliveries` | counter | `type`: clients the event was handed to, one that is closing included; clients, not packets: an event may be several packets |
| `l2nx.network.unsupported` | counter | `protocol`, `direction`, `type`: what the client's adapter cannot serve yet; `type` is a class or opcode name, never bytes the client sent |
| `l2nx.network.decode.errors` | counter | `state` |
| `l2nx.network.dropped` | counter | `reason` (`banned`, `connections-per-ip`, `accept-rate`, `max-connections`, `unknown-opcode`, `unauthenticated`, `wrong-state`, `ignored`, `closed`, `unhandled`, `no-session`, `serialize-error`) |
| `l2nx.network.rate_limited` | counter | `bucket` (`packets`, `bytes`), `outcome` (`throttled`, `closed`) |
| `l2nx.network.closed` | counter | `reason` (`idle`, `timeout`, `flood`, `slow`, `outbound-limit`, `reset`, `refused`, `probe`, `malformed`, `error`) |
| `l2nx.network.unwritable` | counter |  |
| `l2nx.network.outbound.handoffs` | counter | `group` (`io`), `name` (event-loop thread) |
| `l2nx.network.outbound.flushes` | counter | `trigger` (`paced`, `immediate`, `full`) |
| `l2nx.network.outbound.backlog` | gauge | `group` (`io`), `name` (event-loop thread): bytes handed over and not yet spread |

- **`type` is a class name, never bytes a client sent,** and a connection is no tag: neither would scale otherwise.
  `l2nx.network.outbound.flushes` over the connections is the flush rate of an average one; `paced` is within the rate,
  `immediate` before a close, `full` a full buffer.
- **Close reasons split the peer from the server, so `error` can drive an alert:** `reset` is the socket (routine on
  Windows), `refused` a connection the protocol turned away, `probe` the launcher's ping, `malformed` input the client
  got wrong, `error` any other exception.
- `l2nx.session.command` and `l2nx.legacy.packet` time the runs, `l2nx.session.input` from the enqueue on the IO thread
  to the end of the run; what never runs is not recorded. `l2nx.session.rejected` counts items without their context,
  `l2nx.session.queue.depth` is the queue after each enqueue. The profile `load` publishes histograms
  ([spec 009 §7](009-load-harness.md#7-measurement-and-report)).
- `serialize-error` is a server packet whose serialization threw, logged once per type a minute and not thrown on, which
  would only close the player's connection.
- The executors publish the standard `executor.*` meters (`l2nx-login-tasks`, `l2nx-game-packets`, `l2nx-password`),
  Netty's event loops and allocator and the GS-link the meters of Micrometer and Spring.

## 12. Shutdown

The network steps of the stop order of [spec 002](002-spring-boot-runtime.md#stop) are bounded, so that the stop fits
the grace period of a container: waits one after another once added up to two minutes and lost the farewells they exist
for. What depends on clients shares one deadline, `shutdown-timeout` after the world save; each later step has one of
its own, because a client that stopped reading must not take the time the logouts need.

1. The server channels close and nothing more is read.
2. After the save every connection gets a farewell, on the character selection and the login screens too, so that a
   player learns that the server went down.
3. The game server waits until the sessions have closed, logs out the accounts of the rest, and only then reports itself
   down and ends the stream. The login server ends every open stream when its stop begins and refuses new ones, so none
   holds the grace period.
4. The event loop groups shut down together, so the quiet period runs once.

## 13. Tests

- **Leak detection is `paranoid` in every test JVM** (but for the scenes that measure a pass, `PassWatch`), checked once after its last test: the check forces a full GC,
  which stalls every test beside it.
- **The gate of the legacy routes** and the completeness of adapters (§8) only shrink
  ([wiring-layout §4](003-engine-core/wiring-layout.md#verification)).
- The GS-link is tested on gRPC's in-process transport, and once over TLS.

## 14. Stage 4 scope

Done when both client connections run on Netty and the GS-link on gRPC, the port framework exists with the `p267`
adapter, the first slices run through ports (character selection, entering the world, movement, chat), every other
packet is a legacy route, and a client logs in and plays.

## 15. Deferred

- Client protocol 140 over High Five content: [#27](https://github.com/l2nx/nx-l2/issues/27).
- Edge gateway: [#4](https://github.com/l2nx/nx-l2/issues/4).
- Client packets byte-identical to the stock client of each protocol: [#223](https://github.com/l2nx/nx-l2/issues/223).
