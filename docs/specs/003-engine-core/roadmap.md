# 003 — Engine core: roadmap

Where the migration of [spec 003 §6](spec.md#6-migration) stands. Part of [spec 003](spec.md). The steps are defined
there; this file holds only their status. Updated, together with the diagrams of the
[README](../../../README.md#roadmap), when a step changes state.

## Track to the public test server

Owner decision of 2026-12-20 ([#262](https://github.com/l2nx/nx-l2/issues/262)): the engine work in front of the public
test server (stage 6) is what guards data and stability, and the rest waits until players are on it.

- **Before the test server:** E6 part 2, E4, E3 as far as the test server needs it, E0, the hardening of login and
  network.
- **After launch, one slice at a time:** E10 moves a slice, E8 turns its packets into view events and E7 puts its timers
  on deadlines, in one pass per slice. The ports carry the target client protocol 557
  ([008 §8](../008-network.md#target-client-p557)).
- **Frozen until measured:** E9, E11, the replication budgets, time dilation
  ([#20](https://github.com/l2nx/nx-l2/issues/20)).

## Status

| Step | Goal | Status | Open |
| --- | --- | --- | --- |
| Stage 3 | PostgreSQL baseline, Liquibase | done | |
| Stage 4 | Netty transport, protocol ports, first slice | in progress | real-client checks that need a second client ([TODO.md](../../TODO.md)) |
| E0 | load harness in a separate process, E6 acceptance gate | in progress | [#68](https://github.com/l2nx/nx-l2/issues/68): real-client check at N = 1,000, the load-testing page |
| E1 | metrics: legacy baseline, then pass time per partition and phase | done | |
| E2 | UUIDv7 keys, wire-handle allocator | done | [#107](https://github.com/l2nx/nx-l2/issues/107) handle contract |
| E3 | value transactions, ledger, `idempotency_key`, outbox | in progress | outbox (stage 5) |
| E4 | database access off game threads, write-behind with a 30 s window | done | |
| E5 | `GameClock` and RNG instead of the system clock and global random | done | [#102](https://github.com/l2nx/nx-l2/issues/102) gates for randomness and scheduled work |
| E6 part 1 | cutover: world partition drains the sessions, `ThreadPool` replaced by the loop API | done | |
| E6 part 2 | locks and concurrent collections removed under the ownership check | done | the punishment manager, [#241](https://github.com/l2nx/nx-l2/issues/241) |
| E6 gate | `load-crowd-pvp` keeps the world pass within budget | done | results: [load-baseline.md](../../runbooks/load-baseline.md#results) |
| E7 | subsystems on deadlines and periodic systems: effects, combat, casting, AI, regeneration | in progress | [#31](https://github.com/l2nx/nx-l2/issues/31) |
| E8 | replication phase, replicated world state as view events | in progress | the view events, [#307](https://github.com/l2nx/nx-l2/issues/307) |
| E9 | global services, reflections and olympiad matches as their own partitions | frozen | trigger: a load run shows the world pass over budget |
| E10 | feature slices take over their packets, beans instead of static bridges | in progress | [#41](https://github.com/l2nx/nx-l2/issues/41), [#49](https://github.com/l2nx/nx-l2/issues/49) |
| E11 | data-oriented hot paths where the profile shows them | later | [#151](https://github.com/l2nx/nx-l2/issues/151) |
| Stages 5–10 | L2NX built in, public test server, Geo SPI, HF multi-protocol, Essence, Interlude | in progress | [#331](https://github.com/l2nx/nx-l2/issues/331), [#13](https://github.com/l2nx/nx-l2/issues/13), [#19](https://github.com/l2nx/nx-l2/issues/19), [#27](https://github.com/l2nx/nx-l2/issues/27), [#28](https://github.com/l2nx/nx-l2/issues/28), [#2](https://github.com/l2nx/nx-l2/issues/2), [#3](https://github.com/l2nx/nx-l2/issues/3) |
| Scale-out | edge gateway, parallel open world, time dilation | later | [#4](https://github.com/l2nx/nx-l2/issues/4), [#21](https://github.com/l2nx/nx-l2/issues/21), [#20](https://github.com/l2nx/nx-l2/issues/20) |
