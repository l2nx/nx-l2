# 008 — Network

The transport for every connection (client↔game, client↔login, login↔game) and the multi-protocol design: how a
client protocol becomes an adapter in front of a game that knows no packets. Stage 4 of
[spec 001 §11](001-project-design.md#11-stages); the engine side (session queues, partitions, replication) is
[spec 003](003-engine-core/spec.md).

## 1. Principles

- **Netty for the client protocols, gRPC between our own servers.** The game client's protocol is the one fixed
  contract and runs on Netty with our framing and ciphers; the login↔game link is ours on both ends, so it uses the
  industry standard for service-to-service calls, gRPC over HTTP/2 through Spring Boot's gRPC support (§10). The
  Mobius NIO2 stack and the blocking GS-link sockets are removed when stage 4 ends.
- **The game knows no protocol.** Game code receives commands and emits view events through ports; a client
  protocol is an adapter that maps packets to commands and view events to packets (§8). Adding a protocol adds
  mappers, not game code.
- **IO threads never touch game state.** They frame, decrypt, decode into commands and hand them to the session
  queue; they encrypt and write what the game serialized.
- **Netty defaults and idioms first:** pooled buffers, `EmbeddedChannel` tests, leak detection, the 4.2 IO API.
  Custom code only for Lineage 2 framing, ciphers and packets.

## 2. Layout

| Module / package                                                      | Holds                                                                                                                                          |
| --------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| `l2-protocol-codec` (`app.l2nx.protocol.codec`)                       | artifact of `nx-gs-adapter` (§8): wire codec, frames, cipher primitives, `GameFrameCipher`                                                     |
| `libs/network` (`app.l2nx.network`)                                   | bootstraps, transport selection, frame decoder, cipher decoder, outbound buffer, limits, metrics                                                |
| `libs/logging` (`app.l2nx.logging`)                                   | the rate-limited log every server, the network library and the load bots share                                                                 |
| `l2-protocol-<login\|game>-<id>-packet`                               | artifact of `nx-gs-adapter` (§8): opcodes, wire records with their codecs, keys, the login frame cipher                                        |
| `libs/protocol-p557` (`app.l2nx.protocol.game.p557.wire`)             | records of protocol 557 its artifact lacks, shared by the server and the load bot until a release has them (§8)                                |
| `engine/core` `session`                                               | session queue, session states, command dispatch, `ClientPort` ([wiring-layout §4](003-engine-core/wiring-layout.md#4-layout))                  |
| `login/server` `protocol/<variant>/`                                  | the login server's side of one login protocol: handshake, decoder, a handler per client packet, accepted states                                |
| `libs/password` (`app.l2nx.password`)                                 | the Argon2id encoder of both servers and the bounded threads it runs on (§9)                                                                   |
| `libs/gslink` (`app.l2nx.gslink`)                                     | the GS-link contract: `.proto` (`l2nx.gslink.v1`), generated stubs, the shared-secret interceptors, `l2nx.gslink` settings                     |
| `login/server` `gslink`                                               | login side of the GS-link: the gRPC service and one stream adapter per game server (`GameServerLink`)                                          |
| `login/server` `gameserver`, `account`                                | the registration policy of game servers (`GameServerRegistry`) and the account rules of the login and the GS-link (`AccountService`)           |
| `chronicles/<c>/server` `login`                                       | the game server's side of the login server as a slice: online accounts, server listing, `LoginPort`, the login commands                        |
| `chronicles/<c>/server` `network`                                     | game pipeline, version handshake, protocol registry, `gslink/` (the gRPC client of the GS-link, adapter of `LoginPort`)                        |
| `chronicles/<c>/server` `network/protocol/<id>/`                      | one client protocol adapter: wire records to commands, view events to wire records                                                             |

The codec (`app.l2nx.protocol.codec`) and the protocols (`app.l2nx.protocol.{login,game}.<id>`) are artifacts of
`nx-gs-adapter`, not modules of this repository (§8 [Published protocol modules](#published-protocol-modules)). The
codec and `libs/network` know no game rules and no protocol; the keys, opcodes and layouts of a protocol, and the frame
cipher of the login protocol, come with its artifact, which the server and the load bots share
([spec 009](009-load-harness.md)).

The transport (bootstraps, the frame decoder, pipeline handlers, limits, metrics, Spring
configuration) is `libs/network` on top of it: the outbound buffer seals through `Frames.seal`
(§6), and the tail handler treats `PacketDecodeException` as malformed input like a Netty `DecoderException`.
`PacketWriter` stays in `libs/network`: only the High Five legacy packets use it.

## 3. Configuration

New settings are Spring Boot properties under `l2nx.network`, shared by both servers through
`@ConfigurationProperties` in `libs/network`; they replace `l2nx.login.network.*`. The game client port stays where
the server reads it today (login: `l2nx.login.*`; game: `.ini` until [#17](https://github.com/l2nx/nx-l2/issues/17)).
The GS-link is configured by Spring Boot's gRPC properties (`spring.grpc.server.*` on the login server,
`spring.grpc.client.channel.login.*` on the game server: address, TLS through an SSL bundle, keepalive) plus
`l2nx.gslink` (§10).

| Property                               | Default        | Meaning                                                                                                                                            |
| -------------------------------------- | -------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| `transport`                            | `auto`         | `auto`, `epoll`, `nio`, `io-uring` (§4)                                                                                                            |
| `worker-threads`                       | half of the processors, 1 to 8 | IO threads per process (§4)                                                                                                                             |
| `max-frame`                            | 16 KB (login 2 KB) | largest inbound frame; larger closes the connection                                                                                                |
| `ping-interval`                        | 30 s           | from `AUTHED`, read idle this long sends `NetPing`                                                                                                 |
| `ping-misses`                          | 3              | unanswered pings in a row that close an authenticated connection                                                                                   |
| `handshake-timeout`                    | 10 s           | time from accept to the protocol version (game) or `AuthGameGuard` (login)                                                                         |
| `auth-timeout`                         | 60 s           | time from accept to a completed login or game authentication                                                                                       |
| `inbound-queue-limit`                  | 256            | items that wait before the server stops reading from the client (§5)                                                                                                                        |
| `packets-per-drain`                    | 16             | items one session drain run executes before the session is `AUTHED` (§5)                                                                           |
| `max-concurrent-drains`                | 32             | session drains of sessions not yet `AUTHED` running at once (§5)                                                                                   |
| `rate-limit.packets.burst` / `.per-second` | 200 / 100 (login 16 / 8) | inbound frames per connection, at the pipeline edge (§5); over it the connection is throttled                                      |
| `rate-limit.bytes.burst` / `.per-second`   | 256 KB / 64 KB (login 16 KB / 8 KB) | inbound bytes per connection, the same way; the burst is at least `max-frame`                                         |
| `rate-limit.paused-before-close`       | 30 s           | how long a connection may stand paused for its rate within a minute; longer closes it as a flood                                                   |
| `decode-error-limit.count` / `.window` | 10 / 60 s      | decode errors after authentication, and failed commands or packets, tolerated per session before the connection is closed                          |
| `write-buffer-low` / `-high`           | 32 KB / 128 KB | Netty write watermarks                                                                                                                             |
| `outbound-limit`                       | 1 MB           | pending outbound bytes per connection (queue, open buffer and channel buffer)                                                                      |
| `flush-interval`                       | 25 ms          | average time between two flushes of one connection under load (§6)                                                                                 |
| `slow-client-timeout`                  | 10 s           | longest time a connection may stay unwritable                                                                                                      |
| `connections-per-ip`                   | 10             | concurrent connections from one source: an IPv4 address or an IPv6 /64 (one host holds a whole /64)                                                |
| `accept-per-ip-per-second`             | 5              | new connections from one source (as above)                                                                                                        |
| `max-connections`                      | 10000          | concurrent connections per server                                                                                                                  |
| `shutdown-quiet-period` / `-timeout`   | 2 s / 15 s     | the quiet period of the event loop groups / the bound of each shutdown wait: the client waits share one, every later step has one of its own (§12) |

## 4. Event loops and transports

- **Netty 4.2 IO API:** `MultiThreadIoEventLoopGroup` with an `IoHandlerFactory`; the version comes from the Spring
  Boot BOM, the native transports (epoll for x86_64 and aarch64, io_uring) from the version catalog.
- **Transport:** `auto` uses epoll when `Epoll.isAvailable()` and NIO otherwise, logging why it fell back. io_uring
  is opt-in because the default Docker seccomp profile blocks its system calls.
- **io_uring as the default was considered and rejected:** it saves entries into the kernel, not the TCP work of each
  send, and Docker's default profile [blocks it](https://docs.docker.com/engine/security/seccomp/) as a way out of a
  container.
- **Groups:** one boss thread and one worker group per process, shared by every bootstrap in it.
- **Worker threads:** half of the available processors, at least 1 and at most 8. The world loop is one thread, and it stands
  still when others take every processor. More workers also cost it work on an idle machine, as a broadcast is handed over
  once per event loop: with 500 players in a siege the loop spent half as much on who comes and goes with 8 workers as with
  64, and 4 did no better than 8 (sampled, [#536](https://github.com/l2nx/nx-l2/issues/536)). Rejected: Netty's default, twice
  the processors, made for servers that have nothing but event loops.
  Measured with 1,000 bots in one siege, two sieges with each number on a machine of 32 processors: with 8 threads instead
  of 64 a client in the crowd waits 10.0 ms instead of 12.7 for an answer (p99 29.9 instead of 34.4), the busiest of the 8
  takes 23 % of a processor, and in the second siege the world loop is busy 13.9 % of the time instead of 18.2 %.
- **Allocator:** Netty's default (adaptive, pooled). Buffers allocated on non-Netty threads (serialization, §6) use
  the same allocator; their thread caches are bounded by the allocator's defaults.

## 5. Inbound pipeline

Game connection, in order:

1. **Accept filter:** bans and `connections-per-ip`, `accept-per-ip-per-second`, `max-connections`, checked in
   `initChannel` before any byte is read.
2. **Frame decoder:** `LengthFieldBasedFrameDecoder`, little-endian, 2-byte length that counts itself
   (`lengthAdjustment = -2`, `initialBytesToStrip = 2`), `max-frame`.
   - **Rate limit** (`rate-limit`, right behind it, on both servers): every frame pays one packet and its length in
     bytes into two Bucket4j local buckets of the connection, before anything can drop it (an empty keep-alive, an
     unknown, ignored or unauthenticated packet), so garbage costs the same as a packet. A frame over a bucket is
     still passed on and leaves a debt: the connection stops reading (auto-read off, TCP pushes back on the client)
     until the debt is paid, so a legitimate burst only waits and nothing is lost. Pauses longer than
     `rate-limit.paused-before-close` within a minute (the allowance comes back evenly over the minute), or a debt longer than
     that minute (one read can carry thousands of small frames), close the connection as a `flood`. The number of pauses
     closes nothing: after one stall of the network an honest client is paused several times in a row, each time shorter
     ([#644](https://github.com/l2nx/nx-l2/issues/644)). While a
     connection is not reading, a read idle neither pings nor counts a miss, and the shutdown's stop of reading wins
     over a pending resume. The game protocol charges the expensive packets more after the opcode lookup (chat
     `Say2`, a followed `bypass` link, trade, private store and `MultiSellChoose` 10 in all, the lists and letters of the mail too, and what goes to everybody around, a step,
     a position, an order to a summon, 2), on
     the same bucket; gameplay intervals stay with the datapack's flood protectors. Industry baseline: L2J's packet
     queue (burst 13, peak 80, 40 a second on average), Paper's packet limiter (about 70 a second).
     The rate is twice what the fastest honest client needs: the 267 client sends a step every 47 ms while an arrow key is
     held, so 43 packets a second for the steps, and a position report, an attack or a skill besides. The burst covers the
     names and crests of the clans in a crowd that comes into view, asked for all at once (a real 557 client confirms).
3. **Cipher decoder:** decrypts the frame in place; the frame is a retained slice of the decoder's cumulation and is
   writable.
4. **Idle, outbound queue, deadlines:** the outbound queue frames and encrypts what leaves (§6). Steps 2 to 4 are one
   shared assembly, `L2Pipeline.install` in the `libs/network` bootstrap, which the login and game servers both call.
   The load harness client takes `installCodec` instead: the frame decoder, the cipher decoder and `FrameEncoder`,
   which seals each frame in place, since a bot sends few frames and shares none. Idle detection sits right behind the frame decoder, before the cipher decoder drops the client's empty
   keep-alive frames, so a keep-alive counts as a read; the other guards come after the cipher decoder:
   - **Idle:** `IdleStateHandler`: until `AUTHED` no read idle, since `auth-timeout` already bounds the connection
     (a read idle shorter than it would only close a silent client sooner); from `AUTHED` read idle for
     `ping-interval` sends `NetPing`, and `ping-misses` unanswered pings close it. The client sends nothing on the
     character selection screen, so the ping starts there, not in game.
   - **Deadlines:** `handshake-timeout` and `auth-timeout` are timers on the event loop, cancelled when the session
     reaches the state.
5. **Packet decoder:** one decoder per channel that delegates to the channel's current adapter (§8). It reads the
   opcode (one byte, and for extended packets of High Five `0xD0` plus a 2-byte sub-opcode) and looks it up in the
   adapter's immutable table, one route per opcode. The decoder wraps the decoded command or legacy packet in the
   session's queue item itself, and the session handler offers that item as is: one allocation per packet. What an
   item needs from the game (a selected character, a character in the world) is checked when it runs (§8 Session
   states), never here. It only parses: a decoder caps a string unless the handler answers any length (a login is capped; a character name, a chat text and a whisper target are bounded by the frame alone, so the handler can answer them), values it keeps are copied, and the
   frame is released before the command is enqueued; commands never hold a `ByteBuf`.
   - An unknown opcode is counted and dropped, logged rate-limited, never with a stack trace; more than five within a
     minute close the connection as `malformed` (both servers), so garbage cannot keep a connection alive.
   - A known opcode without a handler is counted as `ignored` and dropped.
   - The client's `NetPing` answer is consumed on the IO thread (it only proves the connection alive); it never
     reaches the session.
   - Before authentication (`CONNECTED`) only the routes marked pre-auth are read: the login packet. Any other
     packet is counted as `unauthenticated` and dropped undecoded, before the rate limit and the queue, so an
     unauthenticated client never reaches game code. The client sends nothing else before the server has answered
     its authentication, and the server moves the session on before it answers. This is the only filter the
     transport applies by route.
   - A decode error closes the connection before authentication; after it such errors are counted and more than
     `decode-error-limit` closes it. A decoder returning neither a command nor a legacy packet
     is a server bug: it reaches the tail handler, which logs its stack and closes with `error`.
6. **Session handler:** offers the command to the session queue
   ([execution.md §3](003-engine-core/execution.md#3-inbox-and-session-queues)). The rate of a client is bounded at the edge
   (step 2), so `inbound-queue-limit` items that wait mean that the **server** is behind, and an honest client is not closed for
   it ([#578](https://github.com/l2nx/nx-l2/issues/578)):
   - The server stops reading (auto-read off, TCP holds the client back) and reads on once half of the queue has run.
     Nothing is lost. The limit is not a hard one: what has been read already still comes in past it, and the rate limit
     bounds it: at worst about 6,200 items of one client, some 600 KB by estimate, so 6 GB for 10,000 clients at once. That
     needs a world that stands still, so there is no lower limit. `l2nx.session.backlogs` counts the pauses.
   - What the client has sent meanwhile comes all at once when the server reads on, over the burst of the rate limit. It waits as
     any debt, but for a minute after a backlog such a pause does not count towards `rate-limit.paused-before-close`: else
     a server that falls behind again and again would close an honest client after all. A debt over a minute still closes. A
     client that is over its rate when the queue fills has filled it itself, by one burst, and gets no such minute.
   - A pause has a reason (`ReadingPauses`): the rate limit, a backlog, the shutdown. The connection is read again when the last
     reason is over, whichever that is.
   - A client that goes away meanwhile is found out once the server reads on: a closed or reset connection by the read itself, one
     that is silent by the pings. The missed pings are not cleared by a pause, only by a packet, so repeated pauses do not
     keep a character in the world.

**Who drains the session queue.** One drain per session runs at a time, so a session's commands execute strictly in
order. Before the world partition exists (E6), the drain runs on the bounded virtual-thread executor of `libs/network`
(the one the login uses, §9), named `l2nx-game-packets` and bounded by `max-concurrent-drains`: a session with input is
scheduled once, executes up to `packets-per-drain` items and reschedules itself if more are queued. From E6 the session drain
keeps only the key exchange and the authentication (`CONNECTED`); once the session is `AUTHED` it is attached to the
world partition, which drains the queue in its inbox phase with the engine's `packets-per-pass`, character selection
included, since selecting, creating and entering load and create world objects
([execution.md §3](003-engine-core/execution.md#3-inbox-and-session-queues)).

## 6. Outbound path

- **The adapter serializes on the thread that emits the view event or legacy packet** (the owner of the game state
  it reads), into a pooled buffer with 2 bytes of headroom for the length and, for login, tailroom for padding and
  checksum. Nothing reads game state on an IO thread.
- **One open buffer per connection** ([#341](https://github.com/l2nx/nx-l2/issues/341)): `OutboundBuffer`, confined to
  the connection's event loop. `append(frame)` copies the frame to the end of the open buffer, encrypts it there and
  fills in the length (`Frames.seal`); the game cipher never covers the length bytes. It only reads the frame, by
  absolute index: the caller keeps its reference, so one frame serves any number of connections at once and no
  connection needs a buffer of its own per frame. A flush hands the channel this one buffer: one outbound entry and
  one `write` instead of a `writev` over a buffer per frame.
  - **The key packet switches the cipher on in `append`**, at the same moment as before: the drain never runs inside a
    send, so clear frames of the same read still pass in clear.
  - **A silent connection holds no buffer:** it is allocated by the first frame after a flush, belongs to the channel
    after the flush, and is released when the channel closes, an abort and the end of the event loop included. It opens
    as large as the last flush needed (256 bytes to 32 KB): a fixed size would let a client that stopped reading keep
    kilobytes for every small flush, which neither the watermarks nor `outbound-limit` count.
  - **Memory at 10,000 connections,** all with a buffer open at once: 8,000 with up to 512 bytes and 2,000 in a siege
    with 8 KB (5,000 packets/s of 47 bytes in 25 ms are 6 KB) take about 20 MB of direct memory. Every connection at the
    32 KB limit at the same moment would be 320 MB, within the 1 GB direct memory limit of the game server
    ([spec 002 §8](002-spring-boot-runtime.md)); the rest is for the frames in the queues and what the channels have not
    sent. The memory in use is the allocator's own meter, `netty.allocator.memory.used`.
  - **An unwritable channel still gets the buffer in its slot.** Writability, `slow-client-timeout` and the write
    watermarks count the channel's bytes only, so frames held back here would hide a slow client from them.
  - Rejected: Netty's `CoalescingBufferQueue`, which merges queued buffers into one but knows no frames, so each
    frame would still be copied and encrypted in a buffer of its own first.
- **A flush is a system call, so a connection has a flush rate.** Appended frames leave at once while the connection
  is under its rate: one flush per `flush-interval` (25 ms, so 40 a second) on average, up to four back to back. Over
  the rate the open buffer waits for the next free slot, on a timer of the event loop; a connection has at most one
  such timer. The longest wait is one `flush-interval`. A connection that sends less than the rate never waits,
  which covers a player hunting; only a crowd fills the buffer.
  - **Worst wait in a crowd,** on top of the pass and of the network: 25 ms for what is emitted at once (movement, a
    hit), 75 ms for state, which replication sends every 50 ms (HP, looks).
  - No wait at all: the last frame before a close (`sendAndClose`), any other close of the channel except an abort,
    and a buffer that reached 32 KB, where the bytes already pay for the call.
  - The state is one timestamp (the generic cell rate algorithm), not a bucket object per connection.
  - Rejected: Netty's `FlushConsolidationHandler`, which merges the flushes of one read or one task burst and knows no
    time; here the flushes of a connection come from separate passes of the world loop. Rejected: Nagle's algorithm
    (`TCP_NODELAY` off), which merges segments but not system calls. Rejected: a minimum distance between two flushes,
    which delays the second of two passes that happen to be close even for an idle connection. Rejected: one flush tick
    per event loop, which delays a lone frame and writes all its connections in one burst. Rejected: holding the drain
    back instead of the flush, which keeps every shared frame alive for the wait.
- **An event for many is serialized once per protocol.** `Audience.emit` is the one way to emit to more than one client: the first
  viewer of a protocol has the event mapped and serialized, the others queue a share of the same frames. Every connection copies the
  frame anyway ([#341](https://github.com/l2nx/nx-l2/issues/341)), so a private one would only add its serialization.
  - **The first word of a mapping's row says who shares** (§8 Adapters): `shared` for bytes that are the same for all, its
    function does not see the viewer; `perViewer` for a mapping called for each one (mail numbers), with `sharedByLanguage`
    where viewers differ by their language only (texts of the server).
  - **An event gives 0 to n frames,** sent in order: own state takes up to five packets in 557, and each frame is encrypted on
    its own, so they cannot be one buffer.
- **A legacy broadcast serializes once:** a packet sent to an audience serializes for its first recipient, every
  recipient queues a share of that frame (`Frames.share`), and the broadcaster releases it after the fan-out. A packet
  whose bytes depend on the recipient (`NpcInfo`, `ExShowScreenMessage` with multilang on) declares itself receiver-dependent and serializes per recipient ([#205](https://github.com/l2nx/nx-l2/issues/205)).
- **Buffer ownership:** the emitter holds one reference and releases it after the fan-out; each queued duplicate is
  released by the drain right after `append`, or unsent when the channel has closed, the close path drops it or the event
  loop rejects the task during shutdown.
- **A frame never outgrows its length field:** a frame longer than 65535 bytes after padding and checksum fails its
  write and closes the connection with `error`; the length is never truncated.
- **One ordered outbound queue per connection** (MPSC), drained on its event loop:
  - an atomic consumer role guards one outbound drain task; the drain hands the role back and re-checks the queue,
    so no wake-up is lost; a drain appends at most 64 frames (`DRAIN_BATCH`) to the open buffer and reschedules if
    frames remain, so one connection cannot hold its event loop from the others;
  - the outbound drain and the batches of the hand-off below are the only callers of `append`, and the open buffer the only
    writer of the channel: the key packet, pings, legacy packets and view events all go through it; a direct
    `channel.write` is forbidden, since the rolling XOR depends on write order;
  - `outbound-limit` counts the queue, the open buffer and the channel's pending bytes;
  - the send path holds its references in final fields: `GameConnection` keeps the `OutboundQueue` that
    `L2Pipeline.install` returns and the server's `NetworkMetrics`, `OutboundBuffer` gets the cipher and
    `NetworkMetrics` in its constructor; no channel attribute is looked up per packet
    ([#194](https://github.com/l2nx/nx-l2/issues/194));
  - view events and legacy packets are sent when they are emitted, in a pass through the hand-off below; the spawn of an object is emitted before any
    event about it ([replication.md §1](003-engine-core/replication.md#1-client-view)).
- **Network hand-off:** the world loop opens a hand-off before the phases of a pass and closes it in the flush phase
  ([#194](https://github.com/l2nx/nx-l2/issues/194), [#307](https://github.com/l2nx/nx-l2/issues/307)):
  - inside an open hand-off a send appends `(frame, connections)` to the batch of their event loop, a plain list only
    the loop writes. **A broadcast to the viewers of an object is one entry per event loop,** whatever their number: `Viewers` keeps
    them by event loop and protocol in arrays, and `GameClientGroup` is the one port of such an array. A batch keeps the array and how many
    of it are meant, and those never change, so a broadcast reaches who had the object at that moment. A group remembers its event loop and protocol, never a
    connection, and so does the view of a player, which finds the group again after its client has left. A viewer that comes or goes
    changes its own group only, in place, and the port of that group with it: a new one goes behind the others, and the last one takes the place of one that leaves (`Members`),
    in a copy of the array only if a batch may still read it. The one that leaves is found by its handle in an array of numbers beside the players: to
    compare the players would read a reference to each of them ([spec 003, execution §8](003-engine-core/execution.md)). To make the port anew at the next broadcast was half of the cost of a death among 2,500 (profiled). An object that leaves the world drops its
    viewers as a whole, with one despawn per event loop. In a crowd of 2,000 over 24 event loops one player who leaves is looked
    up in 2,000 groups of about 84 (computed). Rejected: all groups built at the next broadcast after a change, 24 times that. What differs per client (relation, NPC info) stays an entry
    per connection, and so do broadcasts to a party, a clan or everybody online;
  - closing puts every batch into the queue of its event loop and wakes **one thread, which wakes the event loops** (`<loop>-waker`, one per
    world loop). Waking an event loop is a system call of about 13 µs; 24 of them after each pass took 13% of the world loop's time
    with 1,000 players in one spot, now the loop pays for one. The event loop takes all batches it finds, in the order of the passes, so the way of a
    wake-up decides nothing about the order. One whose wake-up is still waiting is not woken again. Rejected: event loops that
    wake each other in a tree, since one that stands still would hold up those behind it;
  - the event loop walks the batch in the order of sending, copies and encrypts each frame into the buffer of its connection and
    then flushes the connections it touched. `sendAndClose` and `closeBehind` are entries marked as the last one, so a
    close from the world loop cannot overtake what the same pass has sent; a direct close of the channel would;
  - `outbound-limit` is checked after each full buffer and at the end of the batch; the rest of the entries of a connection
    over it is skipped;
  - **an event loop that falls behind** holds frames nobody counts per connection. Each may hold its part of a quarter of the direct
    memory (256 MB of 1 GB, about 10 MB at 24 event loops), with a WARN from half of it. A batch above that, handed to an event loop still
    busy with earlier ones, is released and
    its connections are closed with `outbound-limit`: they lost a frame, so their clients no longer see what the server
    believes. The others of that event loop lost nothing and stay. Gauge `l2nx.network.outbound.backlog`.
    A frame handed to many connections counts once per event loop, as it is in memory once;
  - the flush runs in a `finally` around the phases, so a failed phase never strands frames. An event loop that cannot be woken costs the
    others nothing and is tried again after the next pass;
  - outside an open hand-off (startup before the first pass, shutdown hooks, the stop drains) and on any other
    thread a send goes through the queue of the connection and wakes its event loop at once. Such
    a send keeps **no order against the batches**: a drain already queued, by a ping for example, takes it along ahead of a
    batch handed over before it. Nothing relies on that order: the key frame and refusals come before the world loop knows the
    connection, a ping means the same anywhere, and the server close of a shutdown may cost the frames of the last pass.
    **Invariant:** besides these a connection gets nothing through its queue once the world loop sends to it, so the queue never holds
    more than one drain takes (`DRAIN_BATCH`), and what was queued before a pass leaves before its batch. More frames
    than that from another thread would break the order: the rest of the queue waits for a second drain, behind the
    batch. Such a sender has to go through the loop;
  - the frames of an event loop that shuts down are released once it has terminated, whether it rejected the wake-up or dropped it. The waking
    thread stops after the last pass and before the shutdown of the loop, whose sends go past the hand-off and must not overtake that pass;
  - the type lives in `libs/network`, the loop owns it through `engine/core` (`session/outbound`); chronicles and
    the world partition do not take part.
- **Failures:** a tail handler counts, logs rate-limited and closes on exceptions, which with `voidPromise()` are
  the only failure signal. A send that must precede a close (server close, kick, leave world) uses a real promise
  that closes the channel when the write completes. A client that does not take it within `slow-client-timeout` is closed
  as slow, and from the decision to close on nothing it sends is decoded: a kicked player cannot play on by not reading.

## 7. Backpressure and protection

- **Slow readers:** watermarks signal; `outbound-limit` caps memory. Pending bytes over `outbound-limit` close the
  connection at once; a connection unwritable for longer than `slow-client-timeout` is closed too. Dropping
  coalescable and cosmetic events of a busy connection is the replication budget
  ([replication.md §5](003-engine-core/replication.md#5-priority-and-budgets)).
- **Floods:** the edge rate limit and the bounded queue (§5); from E6 the partition's `packets-per-pass` keeps a
  fast client from delaying others.
- **Connections:** the accept filter (§5) and the handshake and authentication timeouts. Both servers listen on IPv4
  by default (the game server on `GameserverHostname`, `0.0.0.0`; the login server on `l2nx.login.client.host`), since
  the High Five client speaks IPv4 only. Every per-source guard counts an IPv6 address as its fixed /64 (one host
  holds a whole /64, RFC 6177): the connection limits, the login bans, failed logins and backoff, and the game
  server's address punishments (ban, jail, chat ban).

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

- **Commands are intents of a player,** records in the `command/` package of their feature slice:
  `movement.command.MoveTo`, `item.command.UseItem`, `trade.command.ConfirmTrade`, `html.command.FollowLink`. They
  are not one to one with packets: several packets may map to one command, one packet to several or to none. A link
  in an HTML dialog, a bypass and a chat command are commands of the slice that owns them. What the login server
  sends is a command too (§10).
- **View events are facts a client must learn,** records in the `view/` package of their slices: `Spawned`,
  `Despawned`, `CreatureMoved`, `StatusChanged`, `MessageShown`, `HtmlDialogShown`. An event carries handles and
  domain values; a mapper reads what else it needs from the slice's read-only views, on the thread that emits the event.
- **No wire values in ports:** commands and events carry domain enums and value types. Object references are wire
  handles ([persistence.md §2](003-engine-core/persistence.md#2-wire-handles)), which are protocol-independent.
  Messages are domain message keys with typed parameters (player, NPC, item, skill, number, text); each adapter
  maps a key to its client's string id and decides what to show when its client has no such message.
- **Each command has exactly one handler, and the handler's type declares where it runs.** A Spring bean holds the
  registry `command type → handler`, built from the handler beans; it refuses a second handler for a type.
  - **Session** (`SessionCommandHandler<C>`, `handle(Session, C)`): runs in the drain of the session's queue, in
    order with that client's packets, wherever the queue is drained (§5): on the session drain before E6; from E6
    on the session drain until `AUTHED` and on the world partition after it. The handler does not change when the
    drain moves. A client's own commands land in its session. A command from another edge that targets a
    session carries its address (`SessionAddressed`): the account (`SessionAddress.Account`) for a push such as a
    kick, or the correlation id of the request it answers (`SessionAddress.Request`, a UUIDv7 the game generated
    when it sent the request, since an answer may concern a client that has no account yet). The dispatcher finds
    the session and offers the command to its queue on the connection's event loop, so the queue keeps its single
    producer and internal input skips the rate limit. With no session for the address the command is counted as
    dropped (`no-session`) and logged at debug.
    Then the handler's `handleWithoutSession` runs on the sender's lane, so a push such as a kick still frees the
    login-side state of an account that has no live session.
    A client command that needs a game context (a selected character, a character in the world) gets it the way
    Spring MVC gets a handler argument from an argument resolver: its handler is a `ContextCommandHandler` that
    names a `ContextResolver` and takes the resolved context as the first argument, and the dispatcher resolves it from
    the session just before the call (High Five: `GameContexts`, over `session/GameContext`). A missing context rejects the command as
    for a legacy packet (§8 Session states); finer conditions stay the handler's own checks.
  - **Global service** (`ServiceCommandHandler<C>`, `handle(C)`): runs on the serial lane of the service that owns
    the state (the GS-link stream for the `login` slice, §10; a service inbox from E9). No session is involved.
  - **Partition:** a world command not bound to a session, introduced with the world partition (E6).

  Routing by an address in the command is the pattern of Axon's target aggregate identifier and Pekko's sharded
  entity id; the registry stays ours because Spring has no command bus and its application events are neither
  typed per handler nor ordered per session.

- **Requests and dialogs** (trade, party invite, confirmation dialogs) are game state with a domain request id.
  The view event carries the id, the adapter maps it to its packet, the answering command carries it back, and the
  timeout is a deadline of the owner.
- **Game state is built by game code, never as a side effect of sending.** The actions an HTML dialog allows are
  recorded by the slice before it emits `HtmlDialogShown`; the mapper only serializes. Mappers have no side
  effects, with one exception: a mapper may record the session-local wire ids it issues (the `p267` mail numbers,
  [spec 010 D13](010-mail/spec.md#1-decisions)) in a table of the connection, which the decoders read back. Such a
  table holds only ids the client was shown, never game state, and ends with the connection.

### Session states

`CONNECTED → AUTHED → CLOSING → DISCONNECTED`: the lifecycle of the connection, in `engine/core`. The transport
uses it for one rule only: before authentication it reads nothing but the login (§5).

Whether a character is selected or in the world is game state, not a session state, and the transport never
filters by it. An item that needs it says so: it is a `ContextBound` and answers, just before it runs, whether its
context is present. The check runs in the session item's execution path, shared by the pre-E6 session drain and the
partition inbox, so it sees every change made by the items queued before it (a packet read right behind
`CharacterSelect` sees the selected character). The character's rows are read off the loop, so the session takes
no input from `CharacterSelect` until the player is built or the load fails; the items behind it wait in the queue
and run in order afterwards, which keeps that guarantee, and a repeated `CharacterSelect` runs after the first one
with its usual checks ([execution.md §3](003-engine-core/execution.md#3-inbox-and-session-queues),
[#204](https://github.com/l2nx/nx-l2/issues/204)). The character list is read off the loop too: after
authentication, and for the lobby, restart, delete, restore and create paths, the session is held until the list is
sent; a list that cannot be read closes the connection with `ServerClosed`.

A held session (`Session.hold()` until `release()`, drain thread only) hands out no input, and a close still runs.
While held, its queue fills as at any other time, and a full one pauses the reading. An item without its context is rejected, not run: counted as
`l2nx.session.rejected` (tags `type`, `context`) and logged rate-limited at debug; an item that races the session's
close is discarded uncounted like the rest of the queue. Commands the server addresses to a session itself carry no
context and always run.

Legacy packets declare their context in the High Five opcode enums (`session/GameContext`), read from the client's game
state: `LOGIN` (the login, read before authentication and run only until an account is authenticated), `ACCOUNT` (an authenticated account), `LOBBY` (the selection
screen: no character selected), `CHARACTER` (a selected character, while the world loads or in it) and `WORLD`
(after `EnterWorld`), the default. The list of packets that run before the world follows what the real client
sends, not Mobius: the High Five client asks for skill reuse times, the key mapping, the manor list and the fortress list while the
world loads. A condition finer than the context (a repeated `EnterWorld`, a character that cannot log out now) is the
handler's own check. A ported command resolves the context its handler needs itself (§8 Commands and view events)
and is rejected the same way when it is missing; the legacy list shrinks as packets are ported.

### Selection

- **The version handshake is protocol-independent.** The first packet of a game connection is the protocol
  version, read by the chronicle's handshake decoder on the IO thread before any adapter exists.
- **`GameProtocolRegistry`** maps the version to an adapter; the handshake sets the channel's adapter field, which
  the single packet decoder (§5) delegates to, and then removes itself from the pipeline. The packet decoder stays in
  place, so frames already buffered after the version reach it in order and are decoded by the new adapter. After a
  refused version the handshake stays and discards the frames that follow while the connection closes.
- **Key exchange:** the adapter's key packet is the first outbound packet and goes out in clear; appending it
  to the outbound buffer (§6) enables the rolling XOR in both directions. An unknown version is refused through the
  handshake's own refusal packet and the connection closes after the write; a ping version (`-2`) closes without a
  log line.

### Adapters

- **An adapter** (`network/protocol/<id>/`) is thin: an inbound decoder is the record's `decode` plus mapping the
  record to a command, an outbound mapper maps a view event to a record and writes it. Layouts are never written in
  the adapter. What its client cannot express is decided in its mapper.
- **Outbound, each slice has one table per protocol,** a bean `<Slice>Mappers` with a row per view event, also when the slice has
  only one: where to look never depends on the size. A row is a `ViewMapping`, `shared(event, packet)` or
  `perViewer(event, packet)`, the same type in every adapter; the adapter's registry is built from the rows and the start
  fails when two rows map one event.
  - **What a row needs more than an expression for** is a private method of the table. A mapper is a class of its own when it
    keeps data, needs a bean or is a subject by itself (the list of characters, the look of a character, items); its row
    names it. A table of over 300 lines gives its largest mapper away.
  - **Rejected: a class per event.** Two of three were twenty lines around one constructor call, and a mapper that need
    not serialize for each viewer did so unless its author chose the other interface. **Rejected: one table per protocol:** every slice would edit it.
  - TODO: the older mappers, beans of the type `OutboundMapper`, move into the tables slice by slice; the interface goes with the last.
- **A `p267` mapper may return an existing legacy packet class** instead of a wire record: `p267` only has to keep the
  features of ported slices until `p557` replaces it, and is not redesigned for that. `P267Mappers` writes all three
  forms; the contract of any other adapter takes records only.
- **A view event an adapter neither maps nor drops is counted** (`l2nx.network.unsupported`, §11) and sends nothing.
- **Completeness is tested:** every command a client can send has a handler, and every view event has a mapper or an
  explicit drop. For `p557` the test also names the events that still wait for their slice, a list that only shrinks.
- **The target client is `p557`** (below). `p267`, the High Five client (versions 267, 268, 271 and 273), was the first
  adapter and stays only until `p557` replaces it.
- **A further protocol** gets its packets in `nx-gs-adapter` (Published protocol modules below) and its server adapter
  here.

### Target client `p557`

The game is played with the client of protocol 557 over High Five content (owner, 2026-12-21,
[#28](https://github.com/l2nx/nx-l2/issues/28)); no other client protocol is offered at launch. Content does not change:
what the newer client can show and High Five does not have stays empty.

- **`p267` stays playable until a real 557 client plays against this server** (owner, 2026-12-21). Until then the High
  Five client is the only real client that can check a change.
- **A slice that moves gets a `p557` decoder and mapper, and keeps its feature in `p267` the cheapest way:** the `p267`
  mapper builds the packet class that already exists in `network/protocol/p267/serverpackets`. No new `p267` records
  and no redesign of its packets. What only the 557 client has is not added to `p267`.
- **Rejected: deleting the `p267` side of a slice with the slice,** or after a baseline with load bots: the bots read
  the server's own records, so nothing would show what a real client makes of a change.
- **Both adapters are registered while `p267` lives.** The start-up check that refused a second adapter, and its
  setting `l2nx.game.protocol.allow-legacy-with-multiple-adapters`, are removed: they protected a client from a half
  working game, and the unsupported packets are now counted instead.
- **What an adapter cannot serve is counted, never sent and never an error:** `l2nx.network.unsupported` (tags
  `protocol`, `direction`, `type`) and one log line per type and process. It covers a legacy server packet and a view
  event without a mapper going out, and a client packet without a command coming in. For `p557` the meter is the list of
  the work left. `type` comes only from closed lists, the opcode table and the packet and event classes, never from
  bytes the client sent. A view event without a `p267` mapper is one of them.
- **The `p557` inbound table routes every opcode its client can send,** the unsupported ones as `IGNORE`. An opcode
  missing from the table counts as garbage and more than five within a minute close the connection (§5), while the stock
  client sends more kinds than that just entering the world. An `IGNORE` packet is not free: it passes the same frame
  size and rate limits as any other. An opcode the library has no name for is counted by its
  number.
- **One login port.** The 557 client speaks the login revision `c621` with the one-block credentials, as the High Five
  client does, so there is no second login variant (§9). Open: which layout of the character counts at the end of
  `ServerList` it reads. Servers a 557 client logs in to send two different ones, neither of them ours, so a wrong one
  costs a wrong number in that column at most; the real client decides.
- **Game servers stay of the Live type:** the 557 client picks its data tables by the server type, and only the Live
  ones hold High Five content.
- **The client draws High Five content only with a data patch** (names, NPC models, items). The patch is a product of
  its own and never part of this repository.
- **Each adapter has its own table interface** (`P267Table`, `P557Table`), so Spring's
  collection injection hands each adapter its own tables. A mapping returns an `Object`, a record of the library or of `libs/protocol-p557`: the packet
  interface of the library is sealed, so the two share no type until the release. A 557 mapping may return a `List` of them.
- **The tables of one slice have the same simple name in both adapters;** beans are named by the full class name
  ([wiring-layout §1](003-engine-core/wiring-layout.md#1-beans-and-plain-objects)), so they do not clash.
- **Refusal of an unknown version** is the refusal of the target protocol, sent by the handshake.
- **Missing or incomplete records** are kept in the module `libs/protocol-p557`, in the form of the library and without
  Spring or game types, until a protocols release has them; then the module is deleted
  ([nx-gs-adapter#93](https://github.com/l2nx/nx-gs-adapter/issues/93)). A module, not a package of the server: the
  load bot plays the same records and cannot depend on the server. The published `SUserInfo` and
  `SExCharInfo` were made for reading and write no equipment, speeds or stats.
- **Trust boundary:** the same as for `p267`. The attacker is anyone who can open a connection and controls every byte
  after it. Decoding caps each string and count (§5), the rate limits and session contexts apply unchanged, and the
  hardware id and anti-cheat block of the client are never trusted for a decision.

**From the framework:** Netty pipeline, Spring collection injection and bean naming, Micrometer meters, the packet
records of `nx-gs-adapter`. **Ours:** the opcode table and the mapping of commands and events, since no library knows
Lineage 2.

**Deliveries:**

| #   | A 557 client can                                                 | Needs                                                |
| --- | ---------------------------------------------------------------- | ---------------------------------------------------- |
| 1   | log in, list, create, delete, restore and select characters      | the commands and events below; the `p557` load bot is the first test |
| 2a  | enter the world and chat | the commands and events below, no E8 |
| 2b  | stand in the world, walk, leave to the lobby and enter again | view events of own state, and of movement |
| 2c  | see others | E8 view events of spawn, changed state and relation |
| 2d  | see doors, map signs, thrones, fences and the effects of the map | the view events below, no E8 |
| 2e  | select a target, talk to an NPC and follow its links, leave from the menu | the commands and events below, no E8 |
| 3   | fight as `load-crowd-pvp` does                                   | view events of status, attack, cast, death           |
| 4   | use each further feature                                         | its slice (E10)                                      |

Delivery 1 adds what the High Five lobby does not have or still serves by a legacy packet:

| Client packet           | Command                  | View event                                                          |
| ----------------------- | ------------------------ | ------------------------------------------------------------------- |
| `C_LOGIN`               | `Authenticate` (exists)  | `Authenticated`, new: `S_LOGIN_RESULT` before the character list; an explicit drop in `p267` |
| `C_NEW_CHARACTER`       | `ListStartingClasses`  | `StartingClassesShown`; the `p267` packet stays legacy             |
| `C_EX_CHECK_CHAR_NAME`  | `CheckCharacterName`     | `CharacterNameChecked`; the name rules are the ones of creation     |

- **A refused selection** (the limits per address and of a faction) shows its page through the dialog event. The secondary
  password comes with its slice: until then a 557 client on a server that has it switched on can neither select nor
  delete a character, since the check sits in the command handlers and holds for every protocol.
- **Karma stays karma in the game;** the mapper shows it as negative reputation.
- **Character creation allows the looks the 557 client offers** (faces 0 to 4, hair styles 0 to 8 for men and 0 to 11 for
  women), more than High Five had: otherwise the client offers a look the server refuses. The High
  Five client is shown the nearest look it has.
- **What proves it:** golden bytes with made-up values, a `p557` completeness test, the load bot against a running
  server. The bot shares our records, so it proves that both sides agree, not that the stock client accepts the bytes.
  A layout no real client confirms is marked so in its test name until one does.

Delivery 2a:

| Client packet                      | Command                        | View event                                                      |
| ---------------------------------- | ------------------------------ | --------------------------------------------------------------- |
| `C_EX_REQ_MANOR_LIST`              | `ListManorCastles`, new        | `ManorCastlesListed`, new: castle ids in order                  |
| `C_EX_LOAD_UI_SETTING`             | `LoadKeyMapping`, new          | `KeyMappingLoaded`, new: the stored bytes or none               |
| `C_EX_SAVE_UI_SETTING`             | `SaveKeyMapping`, new          | none                                                            |
| `C_ENTER_WORLD`                    | `EnterWorld` (exists)          | `WorldEntered`, new: `S_EX_ENTER_WORLD` with the server's time  |
| `C_SAY2`, `C_SNOOP_QUIT`           | `SendChat`, `StopSnooping`     | `ChatMessage`, `NpcSpoke`, `LineSnooped`, `MessageShown` (exist) |
| `C_MOVE_TO_LOCATION`, `C_VALIDATE_POSITION`, `C_CAN_NOT_MOVE_ANYMORE` | `MoveTo`, `ReportPosition`, `MoveBlocked` | `PositionCorrected`, `Despawned` (exist) |

- **The key mapping is answered before the client enters the world**, with an empty mapping
  too: a real 557 client confirms this order. The manor list is not a condition: the client goes on without an answer. It is answered because the client asks for it and its manor windows read it: from memory, and only
  for a selected character, the state the client asks in.
- **A key mapping is opaque bytes of one client.** The commands carry the id of the format they are in and the game
  stores one mapping per format, so a player who changes clients loses neither. Rejected: one stored mapping for both,
  the layouts differ and the client would read garbage. A mapping is a client's bytes in our database, so it is
  bounded: at most 12 KiB, a longer one is refused, the upload and the request for it each cost ten of the rate limit,
  and the bytes go into `character_key_mappings`, one row per format, which write-behind saves with the character,
  never into a statement per packet. The table checks the same size. Rejected: a variable of the character, a store of
  named strings that is being taken apart. The limit is ours: the key mapping of a real client fits it, and a frame holds 16 KiB. The slice is
  `shortcut`. The High Five client keeps its legacy packets and its player variable until `p267` is removed: moving
  them would be work on code about to go.
- **A chat channel the client has and the game has not** (the world channel) is counted as unsupported and dropped.
  The handler closes the connection only for a channel no client of the protocol has, which is a forged packet.
- **A whisper shows the level of its speaker and marks a friend, a clan or alliance member and a game master.** The
  values travel in `ChatMessage`, filled for a whisper only, since they depend on the receiver. A game master is marked
  only while the game lists them to players (`GmListTable`, not hidden); a hidden one looks like anybody else.
- **System messages have a table of their own,** `MessageKey` to the id of the 557 client, each id checked against the
  client's text. Rejected: the High Five ids as they are; most are equal, some name another message.
  - **A key carries the name of the High Five message** and needs no line in the table of `p267`; only keys named otherwise have one. The table of `p557` lists every key,
    so a new key without an id there does not compile.
  - **21 messages have no text in that client:** under their ids it states a rule of a later chronicle (a clan war from level 5) or speaks of something else. They go as our own words
    (the bundle `p557` below).
  - **A few texts take other parameters there** (the item before its count, karma as a reputation below zero); the mapper arranges them, the event keeps the order of High Five.
  - **The event knows a number, not its width.** `p557` sends 64 bits always, `p267` 64 in the messages listed in `P267Messages` and 32 in the others, as it always has.
- **The load bot enters the world in 2a:** it asks for the manor list and the key mapping as a stock client does,
  waits for the key mapping, sends `EnterWorld` and takes `S_EX_ENTER_WORLD` for the answer. It counts as in the game
  from 2b on, when its own state arrives, and then plays `load-roam`; until then the scenarios stop at the selected
  character.
- **An NPC line keeps its string id** where the 557 client has the same line under it, so the player reads it in the
  language of the client. Under 309 of the 5,915 ids the client has another line or none; those go as the English text
  with the parameters filled in. The list of ids is renewed by a script ([runbook](../runbooks/client-tables.md)).

Delivery 2b, agreed with E8, for both protocols:

| View event        | Carries                                                                       | `p557`, and the same packets in `p267`     |
| ----------------- | ----------------------------------------------------------------------------- | ------------------------------------------ |
| `MovementStarted` | the place, and the destination: a point, or an object and the distance before it | `S_MOVE_TO_LOCATION` or `S_MOVE_TO_PAWN` |
| `MovementStopped` | the place                                                                     | `S_STOP_MOVE`                              |
| `Teleported`      | the coordinates of the arrival, which is not the place of the object yet      | `S_TELEPORT_TO_LOCATION`                   |
| `RunningChanged`  | runs or walks                                                                 | `S_CHANGE_MOVE_TYPE`, 13 bytes instead of the whole appearance |

`C_APPEARING` becomes the command `CompleteTeleport` for both: a teleported character is in nobody's view until its client answers, two minutes at most.
The place is read through `PlaceView`. No movement packet carries a speed: the client moves an object at the speed it was last
shown, so a viewer gets an object before its movement, and `RunningChanged` goes out at once. Any other change of speed waits for its turn in
the replication phase ([replication.md §3.1](003-engine-core/replication.md#31-changed-state)).

A component of the own state whose group has no view yet is sent as zeros, not left out: a real 557 client confirms the whole state, and whether
it takes less is not known.

Delivery 2d, for both protocols, in the slice `replication`:

| View event          | Carries                                                    | `p557`                                    |
| ------------------- | ---------------------------------------------------------- | ----------------------------------------- |
| `DoorShown`         | the whole door, at first sight and after every change      | `S_STATIC_OBJECT_INFO`; `p267` follows it with its `DoorStatusUpdate` |
| `StaticObjectShown` | a map sign or a throne                                     | `S_STATIC_OBJECT_INFO`                    |
| `FenceShown`        | a fence with the handles of its layers                     | `S_EX_COLOSSEUM_FENCE_INFO`, one per layer |
| `EmitterSwitched`   | an effect of the client's map, by its id: a door, a swamp  | `S_EVENT_TRIGGER`                         |

A door is a target for everybody when its data says so, else for game masters only. This is the one thing that depends on the viewer, so the viewers of such a door are two groups with a frame each; no
mapper sees the viewer. The same rule holds at first sight and for a change. The HP of a door goes to all who see it, as in High Five: it is no secret.

Delivery 2e, for both protocols: click, target, links of a dialog, leaving from the menu.

| Client packet                                | Command       | Slice       |
| -------------------------------------------- | ------------- | ----------- |
| `C_ACTION`                                   | `ClickObject` | `action`    |
| `C_EX_TARGET_ACTION_MENU` (557 only)         | `SelectTarget` | `action`   |
| `C_TARGET_UNSELECTED`                        | `ClearTarget` | `action`    |
| `C_PASS_CMD_TO_SERVER`, `C_LINK_HTML`        | `FollowLink` (exists) | `html` |
| `C_LOGOUT`                                   | `Logout`      | `character` |

| View event          | For                    | Carries                                          | `p557`                                    |
| ------------------- | ---------------------- | ------------------------------------------------ | ----------------------------------------- |
| `OwnTargetSelected` | the player             | the level difference that colours the name, the HP | `S_MY_TARGET_SELECTED`, `S_STATUS_UPDATE` |
| `TargetSelected`    | those who see the player | the target, the place of the player            | `S_TARGET_SELECTED`                       |
| `TargetCleared`     | the player and those who see it | the place of the player                 | `S_TARGET_UNSELECTED`                     |

- **The rules of a click do not change:** what a click does stays in the click handlers of each kind of object. The attack request
  (`C_ATTACK_REQUEST`) comes with the fight.
- **A selection is a command of its own:** the 557 client selects without a click, often within milliseconds of one, so the
  interval between two clicks would drop it. The packet limit bounds it, at the price of a move. It only selects a
  creature: an item would be picked up by the same handler.
- **Every click ends with an answer,** carried out or refused (`ActionCancelled`): the client waits for it.
- **The HP of a target is exact, of another player too,** as before in `p267`. Whether a stranger gets only the share of the bar is
  decided for both protocols in [#418](https://github.com/l2nx/nx-l2/issues/418).
- **Restart and logout share what a leaving character has to end** (boss zone, Olympiad registration, instance, offline trade) in
  `CharacterService`; what each of them refuses and answers stays its own.

Own state, for both protocols: `OwnStateShown` in the slice `character`, for the player alone.

- **It is always the whole state.** `OWN_STATE` is one change of the replication queue and does not tell which part changed. The client also takes
  single components, which a real 557 client confirms for HP and exp; parts come when their traffic is measured to matter. Entering the world sends the
  event at once, everything else waits for its turn in the queue ([replication.md §3.1](003-engine-core/replication.md#31-changed-state)).
- **The event carries the read-only views** of `world.view`, one per group of [entities.md §1.6](003-engine-core/entities.md#16-contact-with-the-other-parts), and no copy: it is mapped while it is sent, on the world loop.
- **`p557`:** `S_USER_INFO` with the 22 components a real 557 client confirms, `S_EX_USER_INFO_INVENWEIGHT`, `S_EX_USER_INFO_EQUIPSLOT`, `S_EX_USER_INFO_CUBIC` and
  `S_EX_USER_INFO_ABNORMALVISUALEFFECT`. The store and the party room are sent as zeros until the group activity has its view. `S_EX_USER_INFO_EQUIPSLOT` tells empty slots too, or the client would keep an item that was taken off.
- **`p267`:** its two packets as before, read from the character of the viewer and not from the views.
- **`OwnVitalsShown`** goes out for HP, MP and CP alone (`S_STATUS_UPDATE`), from the same queue as the change `STATUS`: before a death or a revival it is
  sent at once. **`StatusIconsShown`** is what hinders the player and no effect: weight, grade, death penalty, a chat ban, force and souls (`S_ETC_STATUS_UPDATE`).
- **A stranger never gets `VitalsView`,** which has HP, MP and CP as numbers, but `HealthView` with the shares and the pose: a feigned death looks like a real one.

Shortcuts and skills, for both protocols:

| Client packet    | Command          | View event       | Carries                                                              | `p557`             |
| ---------------- | ---------------- | ---------------- | -------------------------------------------------------------------- | ------------------ |
| `C_SHORTCUT_REG` | `PlaceShortcut`  | `ShortcutShown`  | one shortcut, new or changed                                         | `S_SHORTCUT_REG`   |
| `C_DEL_SHORTCUT` | `RemoveShortcut` | `ShortcutsShown` | every shortcut of the active class                                   | `S_INIT_SHORTCUT`  |
| `C_REQUEST_SKILL_LIST` | `ShowSkills` | `SkillsShown`    | every skill the player can use now, with those of its form           | `S_SKILL_LIST`     |
| `C_REQUEST_SKILL_COOL_TIME` | `ShowCooldowns` | `CooldownsShown` | the skills on cooldown, whole and remaining time in seconds | `S_SKILL_COOL_TIME` |
| `C_MAGIC_SKILL_USE`, `C_EX_MAGIC_SKILL_USE_GROUND` | `UseSkill` | `CastStarted`, `CastLaunched`, `CastCancelled` | the cast of a skill, at a target or at a point on the ground | `S_MAGIC_SKILL_USE`, `S_MAGIC_SKILL_LAUNCHED`, `S_MAGIC_SKILL_CANCELED` |

- **A shortcut has a position,** counted over all pages. The game keeps 11 pages of 12; what the client places beyond them is not kept, as before.
- **Macros** are saved and deleted by `SaveMacro` and `DeleteMacro` from either protocol. The 557 client is told `MacroDeleted` before the new list; that it keeps a macro missing in the list otherwise is
  how the reference server treats it, not seen with a real client.
- **Casts:** `CastStarted` and `SkillAnimationPlayed` are both `S_MAGIC_SKILL_USE`, `CastLaunched` is `S_MAGIC_SKILL_LAUNCHED`, `CastCancelled` is `S_MAGIC_SKILL_CANCELED`. The point on the ground goes with the cast of a
  ground skill only; High Five used to repeat the last one with every later cast. A real 557 client confirms the picture alone. The time, the cooldown, the point and the level of an enchanted skill (packed with its
  enchant in the launch, the last plain level in the start, as the reference server has it) are confirmed by none.
- **Cooldowns:** a real 557 client confirms the empty list; no real client confirms the layout of a row.
- **The level of an enchanted skill** is one number in High Five, 100 a route, and two in the 557 client: the last level of the skill and the enchant, 1,000 a route.
  `P557SkillLevel` turns one into the other, for messages too.

Scene and vitality, for `p557`: every event of the slices `message`, `vitality` and `sevensigns`, the closed tutorial and the line on the screen.

- **A real 557 client confirms** gestures, sounds, recommendations, the line on the screen. **By none,** so named in the test until a real client shows them:
  vitality points, the three packets of Nevit, music, the camera, an earthquake, the radar, the sky of the Seven Signs and the close of the tutorial window.
- **The bar in the middle of the screen** (`GaugeShown`: a cast, the reload of a bow, breath, the mount) has the layout and the colours of High Five; a real 557 client confirms the layout.
- **Recommendations** whose bonus time is over are told as state 0, which a real 557 client confirms, where High Five has a state of its own, 10.
- **A turn of the camera, a sound of an object and a voice** have the layout of High Five. No real client confirms them.
- **A line on the screen** follows the rule of an NPC's speech: the id of the client's string, or our English text where this client has another text under the id.

Summons, for `p557`: `SummonShown` is `S_EX_PET_INFO` (FE:161), whose layout behind the opcode is that of `S_NPC_INFO`, which a real 557 client confirms; `OwnSummonShown` is `S_PET_INFO`, the window of the owner; `OwnSummonLeft` is
`S_PET_DELETE`. A stranger is told the HP as a share of 100. No real client confirms any of the three.

Items on the ground, for `p557`: `GroundItemShown` is `S_SPAWN_ITEM`, `GroundItemFell` is `S_DROP_ITEM`, `GroundItemTaken` is `S_GET_ITEM`. The event carries the enchant and the
augmentation of the item too; the High Five client has no field for them. A real 557 client confirms all three.

The window of a quest (`S_EX_NPC_QUEST_HTML_MESSAGE`) and of the tutorial (`S_TUTORIAL_SHOW_HTML`), for `p557`: `HtmlDialogShown` as in High Five, the tutorial with the
kind of its window before the page. A click in the tutorial is `FollowTutorialLink` for both protocols: `C_TUTORIAL_LINK_HTML` (a number, then the link; also the button that closes
the window) and `C_TUTORIAL_PASS_CMD_TO_SERVER`. No real client confirms any of the four.

Actions of a character, for both protocols: the command `UseAction` of the slice `character`, by the number of the action.

- **The numbers belong to the content,** not to a protocol: transformations of the datapack allow actions by them, the penalty of a reported player forbids them, and both clients use the same ones. `CharacterAction` names those that
  are handled: sitting, walking, the three windows of a store, the report of a bot, 14 gestures and three that take two players. `SummonOrder` of the slice `pet` names the orders to a servitor and a pet, which go as the command `OrderSummon`
  (capability `summon-order`), `AirshipAction` of the slice `vehicle` the four buttons of an airship, which go as `UseAirshipAction`.
- **One rule for all of them stands before the action:** who is dead, out of control, feigns death or is transformed is refused in one place, and every refusal frees the client.
- **A gesture of two is a request between players** like an invitation to a party: one at a time, 15 seconds to answer, not from somebody on the block list.
- **Turning with the keys** is `StartTurn` and `EndTurn` of the slice `movement`, for both protocols; the others see `TurnStarted` and `TurnEnded`. The captain of an airship turns the ship. A skill that turns its victim
  round uses the same events. No 557 client has confirmed what the others are sent.
- `PostureChanged` (sits, stands, feigns death, gets up), `SeatTaken`, `Turned`, `ActionsListed` and `CoupleGestureAsked` are mapped in both protocols. A real 557 client confirms the list of actions, the turn, the posture and
  the two client packets, by none are confirmed the seat and the question to the partner.

Ships, for both protocols: the commands and view events of the slice `vehicle`. The client packets have the same body in both (`VehicleDecoders`), an order to the captain's ship is `D0:38` in `p267` and `D0:35` in
`p557`. The server packets have the fields of High Five; those of an airship are numbered one higher (`FE:61` to `FE:67`, `FE:6E`, `FE:9B`). What a harbour announces is a system message for `p557`: no way
is known to name the harbour as the speaker. No real client confirms any of them.

What still was a packet of High Five and is an event or a command for both protocols now (change `nx-l2-28-client-557`): the title and the mount of others, states of NPCs, the pet and its name, the tutorial,
crystallizing, trying on, dice, the calculator, the community board, petitions, films, clocks, the duel, the windows of a siege, the Olympiad with its heroes and viewers. `BothClientsTest` holds the bytes of each in both protocols. The client packets have one body in both, so
one decoder serves them (`BoardDecoders`, `DuelDecoders`, `MovieDecoders`, `OlympiadDecoders`, `PetitionDecoders`, `SecondaryPasswordDecoders`, `SiegeDecoders`, `TryOnDecoders`); only the end of a film, the surrender, the sieges of fortresses and the second password have another number (`D0:58`, `D0:42`, `D0:3C` and `D0:A9` to `D0:AB` in `p557`).
Level, SP and karma reach a player with its whole state only.
What is tried on goes out for the first 19 slots of the paperdoll, under garment to left bracelet, in both protocols: there the packet of High Five ends. The 557 client has more slots, for talismans, the belt and what High
Five does not know; no merchant lets a player try such a thing on, and how the client wants them is not known.
The server packets have the fields of High Five under the opcodes of the client. No real client confirms any of them.

**Layouts of `p557` that differ from High Five and that no real client confirms yet.** Each is an assumption until a client reads it, and is checked against recorded packets or a live client before the launch:

| What | Packets |
| --- | --- |
| Party: a change of a member, the pet of a member | `52`, `FE:18`, `FE:19`, `FE:6B` |
| Friends: a friend in the list, one removed, one who comes and goes, the request | `75`, `57`, `59`, `83` |
| Clan: the invitation, the window, its members, a change of the clan or of its state, the window for a game master | `2C`, `5A`, `5B`, `5C`, `8E`, `CD`, `96` |
| The invitation to an alliance | `BB` |
| Hennas: the preview and the list, to draw and to erase | `E4`, `E7`, `EE`, `E6` |
| Freight: the items that may be sent | `D2` |
| Skills: the enchants, their price, the skills of the clan | `FE:2A`, `FE:5F`, `FE:3A` |
| Augmentation: the stone, the gemstones and the item for the removal in their places | `FE:55`, `FE:56`, `FE:58` |

Mail and hennas, for `p557`. Every view event has a mapper, and `P557AdapterCompletenessTest` keeps it so.

- **Both boxes work both ways:** the eleven packets of mail the client sends are the commands High Five has. The numbers of the mails, the messages about them and the cut of long subjects
  are shared by the protocols (`network/protocol/mail`), only layouts are each protocol's own.
- **A real 557 client confirms** the notice of a new mail, the change of one, the items that may be sent, the dyes a player has drawn or erased and the offers of a symbol maker it asks for.
  By none: the two boxes, an opened mail, what a symbol maker answers. Nor the requests about mail.
- **A symbol maker** has the same six commands for both clients. The 557 list of offers names how many dyes the player has, that of High Five how many the henna takes. The windows only 557 has
  (joining hennas, strengthening them, a fourth slot) are not answered.

Enchanting and attributes, for `p557`: the commands and events of the slice `enchant`, the same as High Five.

- **High Five shows a bar** for two seconds after the item is in, and `EnchantItem` that comes sooner is refused. No such rule for 557 until a client has shown what it does.
- **The window of a 557 client stays open after an enchant.** It puts the next item in without a word about the scroll, so the scrolls stay in the window until they are used up or the client closes it. When it puts
  in a scroll itself (`PutEnchantScroll`) it waits for an answer. The window of High Five is over with the enchant.
  No scroll is used before the next enchant, so it asks for what the use of a scroll asks: a player who is alive, free and not riding. It comes half a second after the last one, or after the scroll was put in, at the
  soonest, which is quicker than any player. The window closes when the item breaks, as the client closes its own then.
- **An open window keeps nobody in the game,** since a client may never say it has closed one. An enchant is whole within one pass, so nothing is left half done.
- **A 557 player names how many attribute stones to use.** They are used one after another until one fails, the item has the most the stone can give, or the stones are out; the client gets one answer, with the power before and after.
- **A real 557 client confirms** the requests, the item and the support put in, both results. By none: that a scroll opens its window by `S_CHOOSE_INVENTORY_ITEM`, and that an attribute is taken off.
- **Enchanting a skill** has the same three commands for both clients. The skill in the window of the 557 client is its last plain level and the step beside it, 1,000 a route, not 100.
  A real 557 client confirms the requests and that kind 3 is a change of the route. By none: that kind 2 takes a step back, the windows and the result.

Augmentation, for `p557`: the commands and events of the slice `augmentation`, the same as High Five.

- **High Five's rules for both clients:** a roll is put on the item at once, and an augmented item has to be cleared before the next one. The 557 client can roll again and choose; its "apply" is answered with whether
  the options it names are on the item.
- **The 557 client names no gemstones in a roll.** The server takes them from the bag, those of the grade of the item and as many as High Five asks for.
- **A blacksmith has to stand near** for a roll and for a removal, one whose page offers it. It is not asked which page was open: the 557 client says when it opens and closes its own window, which is not answered.
- **A real 557 client confirms** the lengths of the requests, but for those that put a thing in for a roll, and the result of a roll. By none: the windows and the other answers.

Exchange and warehouse, for `p557`: the same commands as High Five. The lists come in two packets, the head and the items.

- **The client shows more of an exchange:** the level of the partner and whether it is a friend, a clan mate or an ally, and it is told that its own player has confirmed.
  The events carry it for every protocol, the High Five mapper leaves it out.
- **The number of a clan warehouse** is 4 for putting in and 2 for taking out.
- **Freight** is sent by the same two commands as in High Five. What may be sent comes in two packets too; no description of the head is known, it is a guess after the head of the warehouse.
- **A real 557 client confirms** all of the exchange but the question, the two confirmations and freight; an offered item is in both parts of its packet there too.

Private stores, for `p557`: the two lists a customer sees, the two windows of the owner and the sign.

- **A row of a buying store** names the enchant, the augmentation and the attributes the owner wants. A store does not keep them, so the adapter drops them, and the owner may be sold a plain item, as in High Five.
- **The owner opens the two windows** by an action of the character (below).
- **A real 557 client confirms** the four lists and what the client sends. By none: the signs.

Crafting and workshops, for both protocols: the commands and events of the slice `recipe`.

- **One piece is one deal:** the materials and the price of the customer, the product, one draw. What refuses it takes nothing, and the window is answered once for a piece.
- **A customer pays the price it has seen or nothing:** the owner may have changed the workshop since.
- **A recipe the player has lost, or a price above the adena limit, is refused and not punished:** an open window still shows both. The log keeps the price.
- **`p557` has an offering of items for a better chance.** High Five has not, so it is not read and is told as empty.
- **A real 557 client confirms** what it sends, but the title of a workshop and the forgetting of a recipe. By none: every answer. The window in which a workshop is set up has the owner and the kind of recipes in
  another order than High Five.

Reflections the player may not enter again yet, for `p557` alone: `ShowReentryLocks` (`C_EX_INZONE_WAITING_TIME`) and `ReentryLocksShown` (`S_EX_INZONE_WAITING_INFO`) of the slice `reflection`,
with the reflection the player belongs to and the seconds left for each lock. The answer hands back whether the client opens its window. High Five has the user command `/instancezone` only, which tells
the same in messages to either client. No real client confirms the layout.

Looking for a party, for both protocols: the commands and events of the slice `matching` (capability `party-matching`).

| Client packet | Command | View event | `p557` |
| --- | --- | --- | --- |
| `7F` | `ListPartyRooms` | `RoomsListed`, or the own room | `9C` |
| `80` | `OpenPartyRoom`, `ChangePartyRoom` | `RoomShown`, `RoomMembersShown` | `9D`, `FE:08` |
| `81` | `EnterPartyRoom`, `EnterAnyPartyRoom` | the same, `RoomMemberChanged` to the others | `FE:0A` |
| `D0:0A`, `D0:0B`, `D0:09` | `DismissPartyRoom`, `LeavePartyRoom`, `OustFromPartyRoom` | `RoomClosed` | `FE:09` |
| `D0:2F`, `D0:30` | `InviteToPartyRoom`, `AnswerPartyRoomInvitation` | `RoomInvited` | `FE:35` |
| `D0:31`, `D0:25` | `ListPartySeekers`, `StopSeekingParty` | `SeekersListed` | `FE:36` |
| `D0:5A`, `p557` alone | `ListChannelRooms` | `ChannelRoomsListed`, always empty | `FE:9D` |

- **No real client confirms the layouts of the answers of `p557`,** nor that `D0:31` names classes by their ids alone.
- **`D0:5E`** dissolves a room of a command channel. The client sends it without having one, so it is dropped without counting as unsupported.

The command channel, for both protocols: commands and events of the slice `party` (capability `command-channel`).

| Client packet | Command | View event | `p557` |
| --- | --- | --- | --- |
| `D0:06` | `InviteToCommandChannel` | `ChannelInvited` | `FE:1A` |
| `D0:07` | `AnswerCommandChannelInvitation` | `ChannelOpened`, `ChannelPartyChanged` | `FE:12`, `FE:5C` |
| `D0:08` | `DismissPartyFromChannel` | `ChannelClosed` | `FE:13` |
| `D0:2D` | `ShowPartyOfChannel` | `ChannelPartyShown` | `FE:4C` |
| `/channelinfo` | `RunUserCommand` | `ChannelShown` | `FE:31` |

- **No real client confirms the layouts of the answers of `p557`.** The answer to an invitation has a second number there, which is not read.

The bag, for both protocols: `ShowInventory`, `UseItem`, `TakeOffItem`, `DropItem`, `DestroyItem` and `SwitchAutoShots` of the slice `inventory`; `AutoShotsSwitched` tells which shots are used by themselves, `GroupReuseShown` how long items that share a reuse wait.

- **The number in `C_UNEQUIP_ITEM` is the mask of a part of the body,** in either protocol. The server takes off what it finds worn there.
- **Every refusal is answered,** by a message or by `ActionCancelled`; `RefusalsTest` has the list.
- **`S_EX_AUTO_SOULSHOT` of `p557`** names the kind of the shot too: soulshot 0, spiritshot 1, those of a summon 2 and 3. Not checked against a real client.

Fishing and bookmarks, for `p557`:

- **`BookmarksShown`** is `S_EX_USER_BOOKMARK`; a real 557 client confirms it for a player without bookmarks.
- **The four events of fishing** have the packets of High Five under their names, the group of the fish in one byte and without the button of the ranking. No real client confirms them: whether the window of the fight
  still exists in this client is not known. The rod in the player's own hands (`S_EX_USER_INFO_FISHING`) is own state and comes with the view of the group activity.

The inventory, for `p557` (the events are those of the slice `item`):

- **`InventoryChanged`** becomes `S_INVENTORY_UPDATE`, **`InventoryShown`** the two parts of `S_ITEMLIST` and the two of `S_EX_QUEST_ITEMLIST`. After either follow
  `S_EX_ADENA_INVEN_COUNT` (adena and used slots) and `S_EX_USER_INFO_INVENWEIGHT`: this client does not count them itself.
- **`PetBagShown`** becomes `S_PET_ITEMLIST` (0xB3) and **`PetBagChanged`** `S_PET_INVENTORY_UPDATE` (0xB4), items as in the inventory, counted in two bytes. No real client confirms them, nor the four client packets of the bag
  (capability `pet-bag`).
- **Not shown,** since the client's item has no place for it: the options an enchant adds, and the second custom type (lottery and race tickets).
- **The client sorts, the server remembers** (`ArrangeInventory`): the 557 client sends the place of every item after each change of its bag,
  so the packet costs ten of the rate limit and only a changed place is stored. A worn item keeps its slot. More places than the player has items, and a slot past 254, are left out.
- **An item linked in the chat** (`ShowLinkedItem`, `LinkedItemShown`) is shown to anybody, once its owner has linked it. No client has confirmed the answer of 557.
- **A block of quest items is not told:** no real client confirms one, so its layout is a guess. The game refuses the use of a blocked item anyway.

The load bot module is `tools/load/protocol-p557`. Its session does not assume that every frame is decoded: a light bot
that reads only frame headers is planned for the largest runs. It has to run by the thousand, so its memory per bot and
its threads are measured from delivery 1: 4.6 KB of heap per bot between 50 and 200 bots that hold a selected character
(heap after a full GC), 512 KB of direct memory and two event loop threads for either number. The `c621` login exchange moves into it, and `protocol-p267` depends on it
until that module is deleted, so nothing has to move back.

**Removal of `p267`,** in one piece, once a real 557 client plays and a baseline of `load-crowd-pvp` is taken with both
bots on one commit: `tools/load/protocol-p267`, `P267Adapter` and its package, `serializeLegacy`, `ClientPort.legacy`,
the legacy-route rules and their store, the `p267` artifact.

### Wire codecs

Each packet layout exists once, in the protocol artifacts below, and serves both sides: the servers and the load bots of
[spec 009](009-load-harness.md). Packet libraries shared by servers and bots are built the same way elsewhere
(MCProtocolLib, Velocity); a schema with generated codecs (Kaitai Struct, a DSL) does not fit Lineage 2's conditional
fields and nested loops and has no Java writer.

- **The record is its own codec:** a client packet has `decode` (server) and `encode` (load bot), a server packet
  `write` (server) and `read` (load bot). Decoding follows §5: a short frame is a `PacketDecodeException`.
- **Opcodes** are constants of the protocol; which packet a side accepts in which state is that side's decision, not the
  codec's.
- **Names follow the client protocol, not the chronicle.** A chronicle is content; a client protocol is the wire of one
  client family, and clients of other families (Essence, Grand Crusade) are to play the same chronicle through their own
  adapters. A login protocol is named by the revision the login server sends in `Init` (`c621`), a game protocol by the
  first protocol version its client sends (`p267` for 267 to 273; later `p140`, `p557`); its server adapter carries the
  same id (`network/protocol/p267`). Records carry the client's own packet names.
- **A server record the artifact lacks** is written in the server first, in `network/protocol/p267/wire`, in the form of
  the library (name, `write`, `read`, golden test), since a release there does not come with every slice. The package
  depends on the codec and the protocol artifact only (ArchUnit).
  - **Rejected: writing the bytes in the mapper.** Every layout would be written a second time for the library.

#### Published protocol modules

This repository owns no wire protocol, only records that wait for a release there (`network/protocol/p267/wire`,
`libs/protocol-p557`): `nx-gs-adapter` owns and publishes the codec and the protocols (group `app.l2nx`,
public repository `maven-oss`; its `wire-protocols` spec), and this build takes them at one version, `l2-protocol` in
the version catalog.

- **Why there:** a platform command, its packets and their mapping change together, so the layouts live next to the
  commands; a copy here would be a second one.
- **One source for the group:** `app.l2nx` resolves from `maven-oss` only and `maven-oss` serves nothing else, so an
  artifact of the same name elsewhere cannot take its place.
- **Netty:** the codec requires a newer Netty than the Spring Boot BOM manages. The build imports `netty-bom` at that
  version, since otherwise `netty-buffer` and `netty-common` alone would move and the Netty family would split. The pin
  goes when the Spring Boot BOM catches up.
- **An unpublished protocol** comes in from a sibling checkout: `./gradlew <tasks> --include-build ../nx-gs-adapter`.
  Gradle substitutes each artifact with the project of the same name there.
  - **Rejected: a conditional `includeBuild` in `settings.gradle.kts`:** the same command would build different code on
    different machines.

### Legacy routes during the migration

Packets not yet moved to ports pass through the `p267` adapter as they are:

- **Inbound:** a legacy packet runs its own `run()` from the same session queue, in order with commands.
  Coalescing (execution.md §3) is a property of command types and never applies to a legacy packet.
- **Outbound:** a legacy packet goes through `ClientPort.legacy(packet)` into the same ordered outbound queue (§6)
  and serializes itself. A broadcast about an object reaches only the sessions whose client view holds it.
- **Sending has no side effects.** What Mobius ran on the receiving player when a packet went out is done by the
  sender: `Player.showHtml` records the actions a dialog allows and then opens it. The inventory
  tells its client by view events (`PlayerInventory.tellClient`). Who hears the lines of a snooped player: [011](011-chat.md#2-snooping).
- **A message goes to a player as an event:** `player.tell(MessageKey…)`, with parameters `MessageShown.builder(key).text(…).item(…)…build()`. `WorldObject.tell`
  reaches the player behind the object: himself, or the owner of a summon. A party, a command channel, a zone and an arena have `tell` for everybody in it; `Replication.emit` is for those who
  see a creature. The answer that frees the client after a click is `ActionCancelled`, told the same way. Game code builds neither `SystemMessage` nor `ActionFailed`: both stay inside
  `network/protocol/p267`.
- **A text of the server's own has a key too,** a `TextKey`: `player.tell(ServerText.X)`, with parameters `ServerTextShown.builder(key).number(…)…build()`. `ServerText` is the enum of the server; another set of
  texts, such as that of the scripts, brings its own enum and its own files. The words are in `data/lang/<bundle>_<language>.properties`, one file for each of en, ru, uk and es, `$s1`, `$s2` for the parameters.
  `ServerTexts` puts them together for both protocols, `TextFiles` finds the language with Spring's `MessageSource` and reads every file when the world is loaded.
  - **Not `MessageFormat`:** it takes `{0}` and swallows a single apostrophe, which Ukrainian has in every few words, and it writes numbers with the separators of a language. The placeholders are those of the client's own strings.
  - **A name of an item, an NPC or a skill** comes from the datapack in English. A text without a translation is told in English; `LanguageFilesTest` keeps the files complete.
  - **The language is the player's choice:** a window asks for it once, at the first entry; `.lang` opens it again. Closed without an answer, the default of the server is stored and nobody is asked twice.
    `characters.language` holds the choice as it was made: which languages there are is a setting for each client protocol (`MultiLangAllowedP267`, `MultiLangAllowedP557`), so a language a server drops is read as the default and comes back with it. Both allow all four. An English client of `p267` was seen to draw Russian, Ukrainian and Spanish in a window, the chat and on the screen, on a Windows with Russian; a Windows without Cyrillic was not tried, nor the letters `ё э є ґ ¿ ¡`. Whoever hands out a client without the letters takes the language out. With one language nobody is asked.
  - **What the client says in its own words is never replaced:** system messages, lines of NPCs, names of NPCs. The client has them in its language. Rejected: the Mobius tables that replaced them on the server
    (`NpcNameLocalisation.xml` and the like). They had no data but a Greek sample, and one setting made every NPC and every message a frame per viewer. `SharedByLanguagesTest` holds this.
  - **A text for a player is a key:** `ServerTextArchitectureTest` counts the calls of `sendMessage` outside the GM commands and only lets their number fall.
  - **The texts of `p557` for messages its client lacks** are the bundle `p557`, under the name of their `MessageKey`.
- **Frames are shared by all who get the same bytes:** `frameVariant` of an adapter says what a viewer's frames depend on, nothing, the language, or the viewer alone. A text told to a crowd is written once for each language, not
  for each player.
- **Numbers of messages in the datapack** (`msgId`, `locId`, `sysMessageId`) are those of High Five; `DatapackMessages` turns them into keys. A test reads the whole datapack, so a number without a key
  does not get in.
- **Scripts** still send other packets directly; dialogs go through `showHtml` and NPC speech through
  `say`, the rest moves to domain calls on the facades (`message`) with its slice in E10, and `sendPacket` leaves the
  facades at the end of E10.
- **The gate:** legacy routes are inbound legacy opcodes in the `p267` table (a pinned count) and references to
  server packet classes outside `network/protocol/p267/`, scripts included (a `FreezingArchRule` whose store
  lists them, §13). Both may only fall; a migrated slice may not reference server packets.
- **Order of migration:** inbound packets and the outbound packets of a slice (inventory, warehouse, skills,
  dialogs, clan windows) move with the slice in E10; the replicated world state (spawn, despawn, movement, status,
  appearance, cosmetic events) moves with the replication phase in E8. Each packet moves once.

## 9. Login

- **One port per protocol variant** ([spec 001 §8](001-project-design.md#8-login-and-multi-protocol)): the login
  server speaks first, so the port names the variant. `l2nx.login.client.ports` lists `{port, variant}` and replaces
  `l2nx.login.client.port`; each port has its
  own bootstrap and initializer on the shared groups. One variant exists today.
- **Handshake handler:** sends `Init` with the RSA public key and the connection's own Blowfish key, drawn from
  `SecureRandom` when the connection opens, then removes itself; timeouts per §5.
- **Cipher:**
  - outbound: sealing (§6) pads the payload to 8 bytes, appends the XOR checksum, encrypts with Blowfish and fills
    in the length after padding; `Init` instead gets the XOR pass with a random key and the static Blowfish key;
  - inbound: Blowfish decrypt, then checksum verification; a bad checksum closes the connection as `malformed` and a
    rate-limited warning;
  - session key bytes are 1..255: the client reads the key from `Init` up to its first zero byte, so a zero inside
    the key would leave the two sides with different keys;
  - every cipher instance belongs to one connection and runs only on its event loop, so it is not thread-safe by
    design and takes no locks; the static-key cipher of `Init` is created for that one frame.
- **Blocking and heavy work** (RSA decrypt of the credentials, account lookup, password check) runs on a bounded
  executor of virtual threads, ordered per channel; results return through the channel's event loop. Never on an
  IO thread. A channel holds an executor slot for at most a batch of its tasks and then queues again behind the
  others (a fair semaphore), so a busy channel cannot starve logins; tasks the executor can no longer run after
  close go to the channel's rejection handler instead of running against a closing context.
  A login keeps its slot while it waits for its password hash. The login server therefore has `max-concurrent-tasks` slots
  plus one for every hash that runs or may wait, so the work of the game servers, which takes slots of the same executor, does not
  wait behind passwords ([#633](https://github.com/l2nx/nx-l2/issues/633)), and whoever finds the queue of the hashes full is told "system error, log in later". Rejected: a second
  executor for the link; players who only ask for the server list would still wait. A waiting login holds no database connection.
- **Passwords** are Argon2id hashes through Spring Security's `DelegatingPasswordEncoder` with Argon2id as its only
  encoding (19 MiB, 2 iterations, one lane: the minimum of the
  [OWASP Password Storage Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/Password_Storage_Cheat_Sheet.html);
  Spring Security's own preset has 16 MiB), stored with
  their `{argon2}` id; a hash with any other id fails the check like a wrong password: it is logged with a warning,
  spends one hash and counts as a failed login. `AccountService` checks the password on the executor above. A login
  of an unknown account spends one hash too, so the answer time does not tell which logins exist; the hash it is
  matched against is encoded once when the service starts. Permanent address bans are the setting `l2nx.login.ban.addresses` (a CIDR, or an address, an IPv6 one standing for
  its /64), checked at accept; temporary ones expire on their own (a Caffeine cache with the ban's end per entry). A
  database error while checking an account's address rules answers "system error, log in later", never a wrong
  password. `l2nx.login.ban.failed-logins` failed logins from one
  source (an IPv4 address, an IPv6 /64, which a ban of an IPv6 address covers too) ban it for `ban.duration`; the
  count lapses once `ban.failed-logins-window` passes without a failure (a Caffeine cache expiring after write), and a
  successful login does not reset it, so logging in to a throwaway account in between does not clear it. Failed
  passwords also back off per account and source (`l2nx.login.login-backoff.initial` 1 s, doubling, `.max` 15 min):
  an attempt inside the backoff is refused with "try again later" before the password is checked, so it spends no
  hash, and a success resets it; an attacker slows only their own source, and the owner logs in from theirs. Only a
  soft bound is per account: more than `.account-failures-per-minute` (20) failures from all sources hold every source
  for `.account-backoff` (5 s), except the source of the account's last successful login (`accounts.last_ip`), so a
  host rotating through the /64s of a larger IPv6 prefix cannot hold the owner out. The hold is checked after the
  account is read and before the hash. A database error is not a failed password: it counts toward no backoff and no
  ban. Backoff, not lockout, as OWASP and NIST 800-63B advise: a lockout would let anyone
  lock a player out. A stored hash with
  weaker parameters than the encoder's is re-encoded after a successful login. A password change from a game server
  (§10) refuses a new password the client cannot send back intact (more than 16 UTF-8 bytes, a zero character, an
  unpaired surrogate, whitespace at its edges, which the credentials block trims), compares the typed old password
  with the stored hash in Java and replaces the hash only if it is still the one it read.
  - Until an account logs in once, its older 16 MiB hash answers about 3 ms sooner than an unknown login.
  - Cost: about 20 ms and 19.8 MiB of heap per hash on one thread of a desktop CPU, 31 ms each with four at once.
  - Bounds: a hash is pure CPU, so unbounded a burst of logins would need heap in proportion to the core count.
    `libs/password` holds the one encoder of both servers and `PasswordHashing`, a plain `ThreadPoolExecutor` it runs on:
    `l2nx.password.max-concurrent-hashes` threads, a queue of `max-queued-hashes`, and a refusal past it. `encode` and
    `matches` run there, the anti-enumeration hash included, while the caller waits on its virtual thread;
    `upgradeEncoding` only parses the stored hash. A refused login is answered "system error, log in later" and counts as
    no failure. The queue is the limit of the wait: at most about 10 s, since a refused player types the password again. 1,000
    that come within 5 s make the last one wait 7.9 s (two storms, about 85 hashes a second beside a busy game server).
  - The login server runs 4 at once with `-Xmx512m`, 129 a second: a thousand logins within 5 s pass without a refusal, for
    which 67 a second are needed. With 256 MB it is 105, and 8 at once are no faster than 4, since the garbage of the hashes
    comes faster than ZGC takes it away; Serial and Parallel did about 80 a second there. The game server runs 2, since they take cores from its world loop; it hashes only the
    [secondary password](012-client-input.md#37-an-attempt-at-the-secondary-password-is-counted-before-it-is-checked).
- **Codecs and handlers:** the records, the frame cipher and the credentials block are
  `app.l2nx.protocol.login.c621` (§8 Wire codecs); `login/server` holds a handler per client record, which does what the packet means (RSA
  decrypt and account check for `RequestAuthLogin`), and sends server records. The login server has no ports or
  commands: it is one small process without slices, so the Netty idiom of a handler per message type suffices. The
  handlers and the server list mapper are beans, and `LoginRoutes`, the route table built from the handler beans, is
  handed to each channel initializer; nothing in the login server is reached through a static instance.
- **Login states:** the packet decoder decodes the record whatever the state and hands it with its handler to the
  channel's lane; the connection state is checked there, just before the handler runs, and is dropped as
  `l2nx.network.dropped{reason=wrong-state}` when the state does not accept it. A packet read right behind a
  state-changing one (`AuthGameGuard`, then `RequestAuthLogin` in the same read) is judged by the state the first
  one leaves. A packet that reaches the lane after the connection started closing (a pipelined second
  `RequestAuthLogin` behind a failed one) is discarded uncounted. Unknown and ignored opcodes are dropped on the IO
  thread in any state.
- **Idle:** until the account is authenticated `auth-timeout` bounds the connection. The client sends nothing on the
  licence and server list screens, so authentication arms the read-idle close with the login session lifetime (5 minutes):
  every login connection stays bounded on its own channel, including sessions the login server no longer tracks.
  That close sends `LoginFail` `REASON_ACCESS_FAILED` first and counts as `idle`, because the High Five client
  ignores a bare close on the server list screen and Confirm then does nothing. On top of that the purge closes an authenticated session that has not moved on to a game server within 5 minutes,
  checking every 5 minutes; a client that got `PlayOk` is kept for `handshake-timeout` plus `auth-timeout` after it (the game server's own
  bounds on its connect, which use the same `l2nx.network` values), so the game server's
  `Authenticate` still finds it however late the purge tick falls.
- **Server list:** the High Five client asks for the list once, so it is sent after every online game server
  reported the characters of the account or after 500 ms, whichever comes first; the wait is a timer on the channel's
  event loop, cancelled on close, and the list is built on the channel's executor lane.

## 10. GS-link

The login↔game link is gRPC: Spring Boot's gRPC server on the login server, a named client channel on the game
server, the contract in `libs/gslink`. The Mobius packet set, its RSA and Blowfish key exchange and its revision
number are not kept.

```proto
service GsLink {
  rpc Connect(stream GameServerMessage) returns (stream LoginServerMessage);
}
```

- **One bidirectional stream per game server.** A registration lives as long as its stream; messages keep their
  order in both directions (a logout is never overtaken by the status that takes the server down), and the login
  server pushes its requests (kick, character count) on the same stream. Each direction is a `oneof` envelope; the
  message names are the commands and port calls of the `login` slice. The proto package carries the version
  (`l2nx.gslink.v1`). Game and login servers of one release only work together, so until 1.0 the contract changes in
  place; from 1.0 a breaking change is a new package, never a revision field.
- **Registration:** the first message is `Register` with the hex id, the chronicle, the full listing and the accounts
  online on the game server; the login server applies the listing and the accounts before it answers
  `RegistrationResult`, so a registered server is never listed down and empty, nor an account of it free, for a round
  trip after a login restart. The authenticated login sessions of those accounts end then, so a login made while the
  link was down cannot take a second server for an account in game. The game server takes the snapshot under the
  monitor its sends take, so a state change or an `AccountLeft` published meanwhile follows `Register` on the new
  stream instead of being lost. A stream that sends anything
  else first, or nothing within `l2nx.login.game-server.registration-timeout` (10 s; its own setting, since the peer is
  a trusted game server, not a client), is cancelled. A registration with the hex id of a live stream is
  refused (`ALREADY_EXISTS`), so two processes started with the same hex id cannot evict each other in a loop; a dead
  stream is closed by keepalive or by its end, and the game server's next attempt then registers. Which server id a
  registration gets is `GameServerRegistry`'s decision: a known hex id gets its server back, whatever id it asks for
  (`game_servers.hex_id` is unique); an unknown one takes the
  desired id when it is free, or the lowest free id when the game server accepts another one (also when another
  registration takes the desired id at the same moment), and only while
  `l2nx.login.game-server.accept-new` is on (otherwise `PERMISSION_DENIED`; no free id is `RESOURCE_EXHAUSTED`); a new
  server is stored at once. `GameServerLink` keeps only the stream's state machine and the mapping between proto
  messages and the login server's calls.
- **Authentication:** the game server sends `l2nx.gslink.secret` (required on both servers, no default, at least
  32 characters) as a bearer token in the `authorization` metadata through Spring gRPC's
  `BearerTokenAuthenticationInterceptor`; a server interceptor compares it in constant time and rejects the call with
  `UNAUTHENTICATED`. It logs refused calls with a warning at most every ten seconds, so a scanner on the port does
  not flood the log, and each accepted call with the peer's address at
  info, one line per game server connect since a call is a long-lived stream: the service never sees the transport,
  so this line ties its later log lines (a refused registration) to an address. The secret travels in clear only on
  loopback: the login server refuses to start when the gRPC server listens on another address without TLS, and the
  game server refuses a non-loopback target without TLS. Loopback means a loopback IP literal or `localhost`, decided
  without a DNS lookup, since gRPC resolves the name again on connect. The login server turns Spring gRPC's servlet
  transport off (`spring.grpc.server.servlet.enabled: false`), so gRPC is served only by the Netty server the check
  covers, never on the web port. TLS comes from a Spring Boot SSL bundle; the game server verifies the login server's certificate, host name
  included. The server binds to `127.0.0.1` by default.
- **Liveness:** gRPC keepalive pings (`keepAliveTime` 15 s and its timeout on the game server's channel, a matching
  `permitKeepAliveTime` on the login server) detect a dead link. The channel reconnects by gRPC's own connection
  backoff; when the stream fails, the game server opens a new one after a delay from Spring's `ExponentialBackOff`
  (`l2nx.gslink.reconnect-delay.initial` 1 s doubling to `.max` 30 s) and registers again. It retries every status:
  a refusal that needs an operator (`UNAUTHENTICATED`, `PERMISSION_DENIED`, `INVALID_ARGUMENT`,
  `FAILED_PRECONDITION`, `RESOURCE_EXHAUSTED`, `UNIMPLEMENTED`) is fixed on the login server or in its configuration
  without a game server restart, so it is logged as an error instead of ending the retries. The health indicator
  `gsLink` of the game server is down, with the last end status, until a registration succeeds; it is part of
  `/actuator/health` but not of readiness, since players in game must not lose the server while the login server
  restarts.
- **Threading:** gRPC delivers the messages of one stream one at a time on its executor, never on a Netty IO
  thread, so each link is a serial lane; sends to a stream go through one serializing writer, since a
  `StreamObserver` is not thread-safe. The writer keeps gRPC's flow control without a queue of its own: it counts the
  messages written while the call is not ready, the next ready signal resets the count, and past a bound the stream
  ends (the login server closes it with `UNAVAILABLE`, a transient end; the game server cancels its call), so a
  stalled peer costs bounded memory and reconnects. The lane runs only work in memory: on the login server the messages that touch
  the database or hash a password (`ChangeAccessLevel`, `SetBannedUntil`, `ReportRoute`, `ChangePassword`) run on a
  second lane of the link, a `SerialExecutor` over the login's bounded blocking executor, in their order, and answer
  through the writer. What the lane accepted still runs after the link ends (a ban or access level the game server
  sent must not be lost with the stream), except a password change, whose answer could no longer reach the player;
  a login server that stops waits, without a deadline, until every task its database lanes accepted ran (the
  streams have ended with gRPC by then, so nothing new arrives), and only then closes the blocking executor; a
  full lane refuses with a rate-limited warning, a password change with the failure text; an `Authenticate` or `AccountsEntered` no longer waits behind a password change and its two
  hashes. On the game server `ReportCharacters` reads its counts on `BackgroundTasks` and answers from there, so a slow
  database does not hold a kick or an authentication result behind it.
- **Messages** carry the account by UUID ([persistence.md §1](003-engine-core/persistence.md#1-persistent-identity),
  [spec 006](006-database.md)). `Register` is bounded: a hex id of 1 to 64 bytes (stored as raw bytes, `bytea`) and
  at most 32 host and subnet pairs; anything else is refused with `INVALID_ARGUMENT`. A `Register` is checked whole
  before anything applies: an unknown listing status or an account id that is not a UUID refuses it the same way.
  After registration the login server treats a message it cannot read as the game server does (below): a request or
  account id that is not a UUID, or a time out of range, drops that message with a warning per message type at most
  every ten seconds (a `ChangePassword` is answered with the failure text first, since its player waits), and the
  stream stays open, so one bad message never lists the server down and frees its accounts;
  `AccountsEntered` is checked whole before any of its accounts is held. A message out of protocol order still ends the
  stream (`FAILED_PRECONDITION`).
- **Addresses:** each host and subnet pair of `Register` resolves to its IPv4 address when the server registers;
  a host with no IPv4 address, a subnet that does not parse or no pair at all refuses the registration
  (`INVALID_ARGUMENT`), a misconfiguration that would leave the server invisible, since the High Five list has room for
  IPv4 only. The server list then takes the address of the first pair whose subnet holds the client's address,
  without a lookup per list; a client that no pair covers does not see the server (before, it was sent to
  `127.0.0.1`). The pairs of a registration are replaced as one immutable list.
- **Chronicle:** the game server reports its chronicle when it registers, and the login server stores it with the
  server, on the link's database lane. A client sees and enters only servers of the chronicles its protocol variant serves; a server that never
  registered has no chronicle and is listed to nobody.
- **A player's entry:** `Authenticate` carries the login and the session key the client shows the game server. Both
  servers lower-case the login with `Locale.ROOT`, so the login server finds the client by plain equality whatever
  either machine's default locale is (a Turkish one would turn `I` into a dotless `ı`). The
  login server accepts it only on the stream of the game server the client got `PlayOk` for, when the PlayOk pair
  matches, and the LoginOk pair too when `l2nx.login.show-licence` is on (only then did the client receive it).
  Accepting removes the client from the authenticated clients and puts the account on the game server at once, so a
  key is redeemed once, a replay finds nothing, and a second login of the account in the round trip before
  `AccountsEntered` is refused as already in game; `AccountsEntered` is idempotent and never drops the entry of
  another client. A game server whose client is gone before the accepted answer arrives gives the account back with
  `AccountLeft`, unless another session of it holds the account. The login server finds the authenticated client by an index on the normalized login, which
  `libs/gslink` normalizes for both servers in one place.
  Another game server presenting the key is refused with a rate-limited warning, and the key stays valid for the
  selected server.
- **Listing:** `PublishListing` sets only the attributes it carries. The login server maps the proto `ListingStatus`
  to its own enum and refuses the whole listing when the status is a value it does not know (a rate-limited warning;
  the stream stays open). The game server sends the proto value of its own status's code and throws on a code the
  proto lacks, a programming error rather than input.
- **Account messages** apply the rules of `AccountService`; every refusal is logged with the game server's id, none
  is ignored silently:
  - `ChangeAccessLevel` and `SetBannedUntil` apply to any account, online or not, and are logged: the game server is
    trusted through the secret and resolves the account from its own characters. They are durable commands: each
    carries a `command_id`, its value is absolute (the level; the ban's end, unset to lift it), and `issued_at`, which
    the game server's world loop makes strictly increasing. The login server stores a value only when its `issued_at`
    is not older than the one stored with it (`access_level_issued_at`, `banned_until_issued_at`), so a stale command
    that arrives after a newer one (a resend after a failed store, the lane of an ended link, two commits out of
    order) changes nothing, and a repeat stores the same value again. The order holds within one game server; commands of two game servers for one account
    are ordered by their wall clocks, which NTP keeps milliseconds apart against admin actions seconds apart, and a
    game server's clock must not go back across a restart by more than its downtime. A repeat with the same
    `issued_at` stores the same value again and bans the address again, so an address ban the login server lost on a
    restart comes back. It answers `CommandApplied` with the id once the account row is stored, the command
    was stale, or the account is unknown (nothing to retry); a failed store answers nothing, so the game server sends
    it again. The address ban a `SetBannedUntil` carries is kept in memory until the same end, applies only while
    that end is ahead, and an address already banned keeps the later expiry; an address that is not an IP literal
    skips only the address ban;
  - **A stored ban ends the account's open sessions:** after either command, if the account is banned now, the login
    server closes its login session and sends `KickAccount` to every linked game server. The same check runs once a
    login opened its session and once a game server reports accounts (`AccountsEntered`, `Register`), so a ban stored
    in between, or while that game server's link was down, still ends them;
  - **The game server's outbox:** it writes each such command to `login_commands` in the transaction of the game record
    it belongs to (a punishment and its end; a second-password ban in a transaction of its own) and sends it after the
    commit; it sends every row it still holds right after `Register` on each new stream, in their order, and loads them
    at start, so a command outlives a link down, a lost stream, a login database error and a game server restart;
    `CommandApplied` deletes the row. A game record that fails to store is retried until it commits
    (`BackgroundQueries.runUntilCommitted`; the punishment's id is set before the first attempt, so a retry after a lost
    commit answer inserts nothing twice), and its command goes out only then; a write the database refuses for good (a
    CHECK, foreign key or unique violation) is not retried but logged as an error, as is every retry the shutdown leaves
    unrun. A temporary account ban travels as its end, so the login server lifts it itself, also while the game server
    is down; only an explicit lift (an admin unban) sends one;
  - `ReportRoute` and `ChangePassword` act for the player itself, so they apply only to an account on the game server
    that sent them; another one is refused with a warning (rate-limited for the route), and a refused password change
    answers with the failure text; a new password the client cannot send (§9) is refused with a warning and the
    invalid-data text.
- **A lost link fails what waits for it:** the game side marks every request that needs an answer (a player's
  authentication, a password change) as pending, and when the stream ends while the server runs, each one is failed
  at once (the client gets the login failure, the player the error text) instead of waiting forever. A request sent
  while no stream is open fails the same way.
- **The game side is a port and an adapter:** game code talks to the login server only through the `login` slice
  (`LoginService`), which sends through the `LoginPort` interface; `network/gslink/LoginServerLink` implements it and
  turns every inbound message into a command of the slice, dispatched through the registry (§8,
  [wiring-layout §4](003-engine-core/wiring-layout.md#ports)):
  - session commands: `AuthenticationResult` and `PasswordChangeResult`, addressed by the request id the game sent
    with the request and the login server echoes; `KickAccount`, addressed by account (the kick runs in order with
    the player's packets, never on the gRPC thread; for an account with no live session the stream's lane frees the
    account, and first saves and removes the player of a client that went offline (trade or play) whose connection
    has not closed yet). A session frees its account when its connection closes, an offline trader's or player's
    included, so the login server lets the owner log in again; the character stays in the world until the owner
    selects it, which saves and removes it first. A session frees only what it still holds: after a kick freed its
    account the login server hears no second AccountLeft, and a newer session of the account keeps it. Game and login servers of one
    release only work together, so a message whose request or account id is not a UUID is dropped and logged (a warn
    per message type at most every ten seconds), and the stream stays open;
  - service commands on the stream's lane: `RegistrationResult`, `ReportCharacters`, `LinkLost` (which fails each
    pending request by addressing a rejection to its request id).

## 11. Metrics

Micrometer, per server:

| Meter                            | Type    | Tags                                                                                                                                                                                               |
| -------------------------------- | ------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `l2nx.network.connections`       | gauge   |                                                                                                                                                                                                    |
| `l2nx.network.bytes`             | counter | `direction` (`in`, `out`)                                                                                                                                                                          |
| `l2nx.network.commands`          | counter | `type`                                                                                                                                                                                             |
| `l2nx.network.legacy.packets`    | counter | `type`, `direction`                                                                                                                                                                                |
| `l2nx.network.view.events`       | counter | `type`: how often a view event was mapped to frames, once for all clients that share them                                                                                                          |
| `l2nx.network.view.deliveries`   | counter | `type`: clients the event was handed to, one that is closing included; clients, not packets: an event may be several packets                                                                       |
| `l2nx.network.unsupported`       | counter | `protocol`, `direction`, `type`: what the client's adapter cannot serve yet; `type` is a class or opcode name, never bytes the client sent |
| `l2nx.network.decode.errors`     | counter | `state`                                                                                                                                                                                            |
| `l2nx.network.dropped`           | counter | `reason` (`banned`, `connections-per-ip`, `accept-rate`, `max-connections`, `unknown-opcode`, `unauthenticated`, `wrong-state`, `ignored`, `closed`, `unhandled`, `no-session`, `serialize-error`) |
| `l2nx.network.rate_limited`      | counter | `bucket` (`packets`, `bytes`), `outcome` (`throttled`, `closed`) |
| `l2nx.network.closed`            | counter | `reason` (`idle`, `timeout`, `flood`, `slow`, `outbound-limit`, `reset`, `refused`, `probe`, `malformed`, `error`)                                                                                 |
| `l2nx.network.unwritable`        | counter |                                                                                                                                                                                                    |
| `l2nx.network.outbound.handoffs` | counter | `group` (`io`), `name` (event-loop thread)                                                                                                                                                         |
| `l2nx.network.outbound.flushes`  | counter | `trigger` (`paced`, `immediate`, `full`)                                                                                                                                                              |
| `l2nx.network.outbound.backlog`  | gauge   | `group` (`io`), `name` (event-loop thread): bytes handed over and not yet spread                                                                                                                      |

`l2nx.network.outbound.flushes` over `l2nx.network.connections` is the flush rate of an average connection. A connection
is no tag, since its series would not scale. The trigger tells flushes within the rate (`paced`) from those that
bypass it: before a close (`immediate`), or of a full buffer (`full`).

`l2nx.network.outbound.handoffs` counts every outbound drain task handed to an event loop, deferred by the network
hand-off (§6) or submitted at once, woken or not (Netty decides); its tags match `netty.eventexecutor.tasks.pending` ([#194](https://github.com/l2nx/nx-l2/issues/194)).

A `type` tag is the fully qualified class name, so anonymous classes never yield a blank tag and two protocol
adapters never share a series. Event-loop and allocator meters come from Micrometer's Netty binders (`netty.eventexecutor.tasks.pending`,
`netty.allocator.*`).

The blocking executors of the login (§9) and of the session drain (§5) publish the standard `executor.*` meters with tag
`name=l2nx-login-tasks` and `name=l2nx-game-packets`: the timers `executor.execution` and `executor.idle` (run time and
wait for a slot) and the gauges `executor.active`, `executor.queued` and `executor.pool.max`. The gauges read the
semaphore, since Micrometer cannot read a `ThreadPerTaskExecutor` without `--add-opens`; closing the executor removes
all five.

The password hashing of both servers (§9) publishes the same `executor.*` meters with tag `name=l2nx-password`, through
Micrometer's `ExecutorServiceMetrics`.

The GS-link has the standard gRPC observations of Spring Boot (`grpc.server`, `grpc.client`) and the gRPC health
service.

Run time of commands is `l2nx.session.command`, of legacy packets `l2nx.legacy.packet` (tags `type`, `outcome`,
`exception`), timed by the session drain (`SessionMetrics`, [execution.md §8](003-engine-core/execution.md#8-budget-and-metrics)).
The input time of a session input, from its enqueue on the IO thread to the end of its run (queue wait plus run, on
the session pool before `AUTHED` and on the world loop after it), is `l2nx.session.input` with the same tags; an input
that never runs (discarded by the close, rejected, replaced by a newer coalescable input) is not recorded. The
profile `load` publishes its percentile histogram ([spec 009 §7](009-load-harness.md#7-measurement-and-report)).
Items rejected for a missing game context are `l2nx.session.rejected` (tags `type`, `context`). The depth of a session
queue after each enqueue is `l2nx.session.queue.depth`, a distribution summary without tags (one series per connection
would not scale) with a percentile histogram bounded by the queue limit, so p99 and max come from Prometheus. `unauthenticated` is
a game connection's packet read before authentication; `wrong-state` is the login protocol's packet out of its
handshake step (§9); `serialize-error` is a server packet whose serialization threw, counted per recipient and
logged once per packet type a minute. An ownership violation inside a serialization is one of them: the loop check has
already counted and logged it, and rethrowing it on the IO thread would only close the player's connection.

Close reasons split the peer from the server so `error` can drive an alert: `reset` is an `IOException` of the
socket, also when a decoder wraps it (a client quitting by a connection reset, routine on Windows), `refused` a
connection the protocol turned away (a wrong first byte, an unknown or short protocol version), `probe` the launcher's
server ping, `malformed` input the client got wrong (a frame over `max-frame` or with a corrupt length, a frame the
cipher rejects (decryption or checksum), a packet that fails to decode, the decode error limit), `error` any other
exception, a server fault.

## 12. Shutdown

The network steps of the stop order of [spec 002](002-spring-boot-runtime.md#stop) are bounded so that the stop
fits the grace period of a container (Docker kills after 10 s unless `stop_grace_period` says otherwise): before the
change, sequential waits each bounded by `shutdown-timeout` added up to about two minutes and lost the farewells and
logouts the order exists for. The waits that depend on clients (the farewell writes on every port of a server and the
close of the sessions) share one deadline, `shutdown-timeout` from the first of them after the world save (the save
itself has no bound); the steps after them (the last GS-link status and stream completion, the blocking executor)
each get `shutdown-timeout` of their own, because a client that stopped reading must not take the time the logouts
and the down status need. The farewells of a server's ports are sent first and awaited together. The event loop
groups shut down together, so the quiet period runs once. The Compose grace periods cover these bounds: the game
server's world save plus the client deadline, the GS-link and the event loops; the login server's gRPC grace plus
the client deadline, the executor and the event loops.

1. Close the server channels and stop reading on client channels (`autoRead = false`); a connection accepted
   just before and initialized after it starts with `autoRead = false` too.
2. After the engine has saved the players, send the server close packet to every client connection in every
   session state (character selection included, not only connections with a player) with a close-on-write promise
   and wait for the writes within the client deadline. The login server does the same with a login failure packet
   whose reason the client shows, so a client on the login or server list screen learns the server went down
   instead of seeing nothing.
3. The game server waits until every client session has closed and logged out (`SessionFactory.awaitClosed`, within what
   the client deadline left; an offline trader's session closed with its connection and freed its account then), logs
   out the accounts of the sessions that did not close in time, and only then sends its last status
   (down) and completes the GS-link stream, then shuts the channel down, bounded by a `shutdown-timeout` of its own; a failed step
   does not skip the next. The login server stops its gRPC server gracefully; Spring gRPC announces the stop before
   the server stops accepting, so the login server ends every open stream then and refuses a stream that connects
   after it with `UNAVAILABLE`, and no stream holds the grace period.
4. `shutdownGracefully` with `shutdown-quiet-period` and `shutdown-timeout`.

## 13. Tests

- **Pipeline tests on `EmbeddedChannel`:** fragmented and merged frames, oversize frames, bad checksum, the login
  and game handshakes, a frame buffered behind the protocol version, unknown opcodes, decode errors, queue
  overflow, rate limit, slow client and outbound limit, close with queued buffers.
- **GS-link tests on gRPC's in-process transport:** registration, a wrong or missing secret, the registration
  timeout, refusal of a live hex id, re-registration after a dropped stream, ordering on shutdown, a key accepted
  only on the stream of the server its PlayOk named; one test over TLS with a test certificate.
- **Leak detection** at `paranoid` in every test JVM, checked once after the JVM's last test: the check forces a
  full GC, which stops every test running beside it, so a check per test class stalls parallel tests for seconds.
- **Golden tests** of each adapter's decoders (bytes in, command out) and mappers (event in, bytes out); the
  ciphers and the packet codecs are tested in `nx-gs-adapter`.
- **Adapter completeness** (§8) and the legacy-route gate: references to server packet classes outside the
  adapter are an ArchUnit `FreezingArchRule` with its violation store in the repository (it only shrinks, like the
  slice layout store of [wiring-layout §4](003-engine-core/wiring-layout.md#verification)); inbound legacy opcodes
  of the `p267` table are a pinned count that may only fall.
- **JMH:** encode, broadcast fan-out, decode.
- **End to end:** a real client logs in and plays at the end of the stage.

## 14. Stage 4 scope

Stage 4 is done when:

- both client connections run on Netty, the GS-link runs on gRPC, and the Mobius transport is gone;
- the port framework exists (commands, handler registry, `ClientPort`, session states, `GameProtocolRegistry`)
  with the `p267` adapter and the legacy-route gate;
- the first slice runs through ports: character selection (`AuthLogin`, `CharacterSelect`, `CharacterCreate`,
  `CharacterDelete`, `CharacterRestore`, `RequestRestart`), entering the world (`EnterWorld`), movement
  (`MoveToLocation`, `ValidatePosition`, `CannotMoveAnymore`) and chat (`Say2`), inbound and outbound; their
  view events reach the viewers of the object ([replication.md §1](003-engine-core/replication.md#1-client-view));
- every other packet is a legacy route;
- a client logs in and plays.

## 15. Deferred

- Client protocol 140 over High Five content: [#27](https://github.com/l2nx/nx-l2/issues/27).
- Edge gateway: [#4](https://github.com/l2nx/nx-l2/issues/4).
- Client packets byte-identical to the stock client of each protocol:
  [#223](https://github.com/l2nx/nx-l2/issues/223).
