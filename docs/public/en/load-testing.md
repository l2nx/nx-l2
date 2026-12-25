---
title: Load testing
description: How nx-l2 is loaded with bots that play the real client protocol, how many of them one spot holds within the pass budget, and how to run the same tests yourself.
---

nx-l2 is load tested the way players load it. Load bots log in through the login server, pick a character, enter
the world and fight, over the real High Five client protocol, from a process of their own. One process drives
hundreds of them through scripted scenarios, and the server's own meters are read for exactly the same window. A gate
compares a build with a baseline, so a slowdown shows up as a failed gate.

![A load run: the load harness, a separate process on its own cores, drives hundreds of load bots over the real client protocol; the world loop of the game server runs its passes under the budget; Prometheus scrapes the server meters every second; the harness turns them into a report, and the gate compares it with a baseline](./load-testing-flow.svg)

## The numbers

- **1,250 load bots fighting in one spot stay within the 50 ms pass budget.** The world loop's pass p99 is 24.4 ms
  at 1,250, and 0.07% of passes run over the budget. At 1,500 the loop is full (94% busy, p99 304 ms).
- **1,000 load bots in crowd PvP: world pass p99 5.55 ms**, with the world loop 25% busy.
- **1,000 logins in 60 seconds: world pass p99 11.6 ms**, with the world loop 20% busy and no database read on it.

All three were measured on 2026-11-10 on an AMD Ryzen 5 5600X, with the game server on four cores; the PvP and login
values are medians of five runs. The method, every run and the checks that failed are
[under the hood](#under-the-hood).

![Pass p99 of the world loop per number of load bots in one spot, on a logarithmic scale against the 50 ms pass budget: the 2026-11-09 baseline holds 1,000 load bots, the 2026-11-10 run after the network hand-off change holds 1,250 at a p99 of 24.4 ms](./load-testing-capacity.svg)

## What it gives

### The real protocol, end to end

A load bot is a client: it does the login key exchange, encrypts its game channel with the rolling key and takes
object ids from what the server sends it. Each of its packets travels the path of a player's packet: the network,
decoding, the session queue, the world loop and the broadcast back to everyone who sees it.

### A number for one spot

A capacity run adds 250 load bots per level until the pass budget breaks and names what ended it: the pass budget,
load bots failing, missing server meters or the harness itself. It answers the question an operator asks: how many
players can stand in one place and fight.

### Server time, not only client time

The harness reads the server's meters from Prometheus for exactly the measured window, with the PromQL a dashboard
uses: pass time per loop, input time per packet class, queue depths, collector pauses. The client side gives latency
per action and per login step on top.

### A gate that catches regressions

Five runs, the median of each value, and a baseline from the same machine. The gate fails when the server is slowed
on purpose and passes on unchanged code; both checks are run with every new baseline.

### Repeatable runs

One seed per run, every run from the same database template on fresh server processes, and every service on its own
CPU cores.

## Load testing in other builds

| Feature                                                        | nx-l2 | L2J Mobius | aCis | L2J Server | Non-Java rewrites |
| -------------------------------------------------------------- | :---: | :--------: | :--: | :--------: | :---------------: |
| Load bots that play the client protocol from their own process |   ✓   |     ✗      |  ✗   |     ✗      |         ✗         |
| Measured capacity of one spot, with its method                 |   ✓   |     ✗      |  ✗   |     ✗      |         ✗         |
| Regression gate against a baseline                             |   ✓   |     ✗      |  ✗   |     ✗      |         ✗         |

By the public source code of each family; ✓ yes, ✗ no. The facts behind every cell are in the
[detailed comparison](#detailed-comparison) under the hood.

---

## Under the hood

### The harness

The harness is a Spring Boot command-line application in `tools/load`, a process separate from the servers. It is our
own: no load tool speaks a stateful, encrypted, server-push binary protocol. Gatling has no TCP support and a custom
protocol goes through its Scala internals, Locust and k6 would need the codecs and ciphers again in Python or
JavaScript, and JMeter and Tsung model request and response.

- **One codec per packet.** Server and load bots use the same wire records of the artifacts
  `l2-protocol-login-c621-packet`, `l2-protocol-game-p267-packet` and `l2-protocol-game-p557-packet`; no packet layout is written twice. The login frame
  cipher, the credentials block and the game channel's key come with the protocol artifact.
- **Protocol-agnostic core.** Load scenarios speak in intents (`Login`, `EnterWorld`, `MoveTo`, `Attack`, `UseSkill`,
  `ResurrectInPlace`, ...) and observations (objects seen, moved, dead; own HP and casts), never in packets. A client
  adapter per protocol maps them: `protocol-p267` for the High Five client, `protocol-p557` for the 557 client (up to
  the entry into the world).
- **Threads.** Load bots live on Netty event loops sized to the harness cores, native epoll on Linux. A load bot runs
  all its logic on the event loop of its connection, so it holds no locks.
- **Lifecycle.** `LOGIN_CONNECT → LOGIN_AUTH → SERVER_LIST → GAME_CONNECT → CHARACTER_SELECT → ENTERING → IN_GAME →
CLOSING → STOPPED`, each step timed. A load bot stuck in a step longer than the lifecycle timeout stops on an error.
- **Acknowledgement.** Each intent has the observation that confirms it (the echo of a move, the attack packet, the
  start of a cast), matched by content, so a late answer is not credited to the next intent. An intent without its
  answer within the timeout counts as a timeout and enters the latency histogram at the timeout value. One the server
  refused counts as rejected instead.
- **Decoding.** Every frame is decrypted, since the key rolls, but only the opcodes a scenario needs are decoded: with N
  load bots in one spot the harness receives about N² broadcasts.
- **Determinism.** One seed per run; each load bot draws from its own generator split off that seed, so its inputs
  repeat. The order and timing of the server's answers do not.

### Load scenarios

| Scenario           | What the load bots do                                                                                                                                                             |
| ------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `load-login-storm` | N logins over T seconds through the login and game servers up to `IN_GAME`; the ramp is the measured phase, every login step is timed                                             |
| `load-roam`        | walk routes around points and chat at a set rate                                                                                                                                  |
| `load-pve`         | fight monsters in a hunting spot, the nearest alive one first; without one in sight wander inside the spot; a dead load bot restarts at its restart point and walks back          |
| `load-crowd-pvp`   | N level 75 characters in a circle in a colosseum arena, two teams; each attacks the nearest enemy and casts a skill every few seconds, a dead one gets up in place with a feather |

Accounts and characters are seeded through the protocol, like a run: the login server creates the accounts on their
first login, characters are created by the client packet, and level, class, skills, items and position are set by
admin commands under rights that only the seeding profile grants. The harness writes no server table. The seeded
database is kept as a template, and every run starts from a fresh copy of it.

### Measurement

- **Injection.** Ramp (N load bots over T), warm-up (not reported), steady (the measured window), ramp-down. A load
  bot acts on a schedule and does not wait for the answer to its previous action: a fixed population at an open rate.
- **Client latency** is taken from the intended send time into HdrHistogram, so a stalled server shows in the latency
  instead of hiding behind fewer sends (coordinated omission).
- **Server meters** come from Prometheus, which scrapes both servers every second. Counters are read as the exact
  difference between the samples at the window's start and end, maxima are capped by the highest histogram bucket
  that gained observations in the window. The report stores the window, so any value can be re-evaluated in the
  Prometheus UI.

| Meter                                                    | Reported                                                                                       |
| -------------------------------------------------------- | ---------------------------------------------------------------------------------------------- |
| `l2nx.engine.pass`                                       | passes, p50, p99, max and busy share per loop                                                  |
| `l2nx.engine.pass.phase`                                 | mean time per loop and phase                                                                   |
| `l2nx.engine.pass.over.budget`, failures, overdue timers | count per loop                                                                                 |
| `l2nx.engine.ownership.violations`                       | count per loop                                                                                 |
| `l2nx.session.input`                                     | count, p50, p99, max per input class, from its arrival in the queue to the end of its handling |
| `l2nx.session.queue.depth`, `l2nx.engine.inbox.depth`    | p99 and max                                                                                    |
| `jvm.gc.pause`, `process.cpu.usage`, `jvm.threads.live`  | per server                                                                                     |

- **Input time** is the server-side value the gate guards: it covers the wait in the session queue and the run on the
  world loop, so a saturated loop shows even when every handler is fast. Client latency of `Attack` and `UseSkill` is
  reported, not gated: attack speed and cast time set it, not the server.
- **Generator self-check.** Every harness event loop runs a 1 ms probe through the measured window; a probe p99 lag
  above 10 ms marks the run invalid, since then the harness, not the server, was the limit. On Windows the 15.6 ms
  timer tick fails this check by itself, so measured runs are Linux only.
- **Report.** `build/load/<run>/summary.json` with every value above, an `.hgrm` per intent and login step, the raw
  meter exposition of each server at the window's start and end, and a table on the console.

### CPU pinning

Everything runs in the compose profile `load`; each service is pinned to its own cores. The split is made for 12
logical cores with SMT siblings numbered next to each other, so no two groups share a physical core.

| Service        | Cores | CPU limit | Memory | Role                                               |
| -------------- | ----- | --------- | ------ | -------------------------------------------------- |
| `game-server`  | 0-3   | 4         | 6 GB   | the server under load                              |
| `harness`      | 4-9   | 6         | 3 GB   | load bots and database commands, started on demand |
| `load-db`      | 10-11 | 2         | 2 GB   | PostgreSQL of the load runs, its own volume        |
| `login-server` | 10-11 | 1.5       | 1 GB   | idle in the steady phase                           |
| `prometheus`   | 10-11 | 1         | 2 GB   | scrapes both servers every second                  |

The harness gets more cores than the server: every load bot decodes the broadcasts of all it sees, so the
generator's work grows with the square of a spot, while the world loop is one thread. With four harness cores the
generator gave out at 1,250 load bots before the server did (lag p99 13.8 ms); with six it stays at 0.42 ms at 2,000.

### Gate

Gated scenarios are `load-crowd-pvp` at the gate size N and `load-login-storm`, whose ramp measures the login loads
on the loop. N is meant to keep the world loop 50 to 70% busy; on the machine below it is 1,000, the highest level
within the budget, since 1,250 fails criterion 2 by itself.

| #   | Criterion                                                                   | Threshold                                            |
| --- | --------------------------------------------------------------------------- | ---------------------------------------------------- |
| 1   | world loop pass p99 over the measured phase, every loop                     | ≤ `pass-budget` (50 ms)                              |
| 2   | share of passes over the budget                                             | ≤ 0.1%                                               |
| 3   | input time p99 of every input class                                         | ≤ the larger of baseline × 1.10 and baseline + 1 ms  |
| 3b  | client p99 of every login step                                              | ≤ the larger of baseline × 1.10 and baseline + 10 ms |
| 4   | timed-out intents; intents the server rejected; load bots stopped on errors | ≤ 0.5% each                                          |
| 5   | load bots that did not reach the final state                                | ≤ 0.5%                                               |
| 6   | calls from a thread that does not own the loop                              | 0                                                    |

- **Five runs, medians.** A scenario runs five times, each from a fresh database copy and fresh server processes, and
  the gate takes the median of each criterion; one ownership violation in any run fails it. An invalid run does not
  count, and fewer than five valid runs fail the gate.
- **Baseline.** The first five runs of a build; from then on criterion 3 guards against regressions. An input class
  is gated once it has at least 100 inputs, since below that its p99 is its maximum.
- **Comparable runs only.** The report records the operating system, kernel, CPU model, logical cores, the cores of
  each service and the JVM; the gate refuses a baseline of another environment, injection, protocol, timeouts,
  measured phase, report version or scenario.
- **Capacity runs are never gated:** their levels change N inside the run.

### Results

Environment of every run below: Docker Desktop on WSL2 (kernel 6.6.87.2, Linux), AMD Ryzen 5 5600X with 12 logical
cores (6 + SMT), OpenJDK 25, cores as in the table above.

**Capacity, 2026-11-09** (`load-crowd-pvp`, levels of 250 from 500, 30 s warm-up and 60 s measured per level):

| Load bots | World loop busy | Pass p99 | Over budget | Timeouts | Generator lag p99 |
| --------- | --------------- | -------- | ----------- | -------- | ----------------- |
| 500       | 11%             | 1.2 ms   | 0           | 0.04%    | 0.12 ms           |
| 750       | 17%             | 2.3 ms   | 0           | 0.08%    | 0.14 ms           |
| 1,000     | 31%             | 9.1 ms   | 0           | 0.03%    | 0.16 ms           |
| 1,250     | 72%             | 46.0 ms  | 0.68%       | 0.03%    | 0.24 ms           |
| 1,500     | 94%             | 268 ms   | 22.9%       | 12.2%    | 0.30 ms           |
| 1,750     | 101%            | 2,337 ms | 100%        | 24.6%    | 0.38 ms           |
| 2,000     | 100%            | 3,844 ms | 100%        | 59.1%    | 0.42 ms           |

Capacity 1,000: at 1,250 the pass p99 is still under 50 ms, but 0.68% of passes run over the budget, more than the
0.1% allowed. The gate size N became 1,000.

**Capacity after the network hand-off change, 2026-11-10** (same setup). The world loop now wakes each event loop
once per pass instead of once per packet, and a connection holds its references instead of looking them up per
packet ([#194](https://github.com/l2nx/nx-l2/issues/194)):

| Load bots | World loop busy, before → after | Pass p99, before → after | Over budget, before → after |
| --------- | ------------------------------- | ------------------------ | --------------------------- |
| 1,000     | 31% → 26%                       | 9.1 → 5.5 ms             | 0 → 0                       |
| 1,250     | 72% → 59%                       | 46.0 → 24.4 ms           | 0.68% → 0.07%               |
| 1,500     | 94% → 94%                       | 268 → 304 ms             | 22.9% → 21.3%               |

Capacity 1,000 → 1,250. Wall-clock profiles of the steady phase show why: against an earlier profile at 500 load
bots, the hand-off to the event loops fell from about 54% of the loop's busy time to 2.4% at 1,000 load bots,
per-packet attribute lookups from about 8% to 0 and legacy packet serialization from about 20% to 5.2%. At 1,500 the
loop is full either way.

**Gate baselines, 2026-11-09** (five runs each, seed 42; the gate without a baseline passes):

| Scenario                                              | Pass p99 per run                     | Median   | World loop busy | Timeouts        |
| ----------------------------------------------------- | ------------------------------------ | -------- | --------------- | --------------- |
| `load-crowd-pvp`, N = 1,000, ramp 120 s, steady 120 s | 7.95, 9.54, 10.59, 11.87, 8.74 ms    | 9.54 ms  | 27.5 to 35.4%   | 0.015 to 0.052% |
| `load-login-storm`, 1,000 logins over 60 s            | 20.85, 20.43, 19.94, 20.29, 61.52 ms | 20.43 ms | 43.0 to 44.2%   | 0 to 0.2%       |

In the login ramp, database calls took 42 to 46% of the world loop's busy time.

**The network hand-off and the login loads against these baselines, 2026-11-10** (five runs each; both gates pass).
The login loads moved off the world loop: character selection and entering the world read nothing from the database
on the loop any more ([#204](https://github.com/l2nx/nx-l2/issues/204)).

| Scenario           | Pass p99 median, before → after | World loop busy | Input p99, before → after                                                                |
| ------------------ | ------------------------------- | --------------- | ---------------------------------------------------------------------------------------- |
| `load-crowd-pvp`   | 9.54 → 5.55 ms                  | 30% → 25%       | `Action` 11.4 → 8.3 ms, `ReportPosition` 10.6 → 8.1 ms                                   |
| `load-login-storm` | 20.43 → 11.64 ms                | 44% → 20%       | `SelectCharacter` 51.9 → 5.4 ms, `ListCharacters` 27.1 → 5.6 ms, `EnterWorld` 47 → 22 ms |

The writes left on the loop in that ramp were about five per login, 21% of its busy time.

### Trust checks

A gate is trusted only when it is shown to see the server, to fail when the server is slow and to pass when nothing
changed. The checks run with every new baseline, at the gate size N:

| Check                         | Date       | Result                                                                                                                                                                                                                                                                                                                  |
| ----------------------------- | ---------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Real client in the spot       | -          | **not run yet at N = 1,000.** At 500 load bots (2026-11-07) it passed: the load bots were visible, ran up, hit and cast, and killed the client's character                                                                                                                                                              |
| Sensitivity, CPU limit 0.5    | 2026-11-10 | failed as expected, but on missing meters for `load-crowd-pvp`: the server drowns (97.6% timeouts) and Prometheus gets no scrape. `load-login-storm` failed on measured values (pass p99 20 s)                                                                                                                          |
| Sensitivity, CPU limit 2      | 2026-11-10 | **failed on measured values**, as it should: `load-crowd-pvp` pass p99 83.5 ms against the 50 ms budget, 4.2% over budget, input p99 180 to 192 ms against limits of 11.7 to 13.7 ms, 22.9% timeouts                                                                                                                    |
| Repeatability, spread of runs | 2026-11-10 | **failed**: single runs of `load-crowd-pvp` spread by 41% on the pass p99 and 68 to 77% on input p99. All phases of a slow run slow down together on fresh servers and data, so the spread is the host's speed, which is why the gate compares medians of five                                                          |
| Repeatability, A/A gate       | 2026-11-10 | five more runs of the same build against the baseline: `load-crowd-pvp` **passed** (pass p99 9.27 against 9.54 ms). `load-login-storm` **failed on one line**: `AuthenticationResult` input p99 2.54 ms against a limit of 2.43 ms (baseline 1.93 ms + 0.5 ms). The floor is 1 ms since, and the A/A run passes with it |

The CPU limit slows the whole server process on its usual cores: the world loop is one thread, so fewer cores alone
do not slow it.

The first gate ran at 500 load bots (2026-11-07) and passed with a world pass p99 of 1.52 to 2.19 ms, but it failed
both checks: two physical cores still passed it, and its client latency measured attack speed and cast time rather
than the server. With the world loop only 5.5% busy it could not see a slowdown. The gate was rebuilt on server input
time at N = 1,000 with five runs, and the numbers above come from that version.

### Run it yourself

Needs Docker with a Linux VM or Linux itself (Docker Desktop on Windows and macOS works), 12 logical cores for the
default pinning and 13.75 GB of memory for all limits together. Geodata is not shipped: point `L2NX_GEODATA_DIR` at
your own (see the [quick start](/core/quick-start/#geodata)); a missing directory fails the start. Compose takes the
password of the database roles from `.env`: `cp .env.example .env`. On another CPU
layout set `L2NX_LOAD_GAME_CPUSET`, `L2NX_LOAD_HARNESS_CPUSET` and `L2NX_LOAD_SHARED_CPUSET`, with `L2NX_LOAD_GAME_CPUS`
and `L2NX_LOAD_HARNESS_CPUS` equal to their core counts.

**Always name the services.** The compose project also holds the development database `db`: a bare
`docker compose --profile load up` may recreate it, and `down` removes it. Stop load services with `rm -sf`.

Build, after every change of the servers or the harness:

```sh
./gradlew :login:boot:installDist :chronicles:high-five:boot:installDist :tools:load:app:installDist
docker compose --profile load build
```

Prepare once, and again when a server's database baseline changes:

```sh
docker compose --profile load up -d --wait load-db prometheus
docker compose --profile load run --rm harness db-create

L2NX_LOAD_SPRING_PROFILES=load,load-seed docker compose --profile load up -d --wait login-server game-server
docker compose --profile load run --rm harness seed --l2nx.load.protocol=p267 --l2nx.load.bots=2001 \
  --l2nx.load.ramp=720s --l2nx.load.intent-timeout=30s

docker compose --profile load rm -sf game-server login-server
docker compose --profile load run --rm harness db-snapshot
```

Seed one account more than the largest run needs, and no fewer than the 1,000 of `load-login-storm`. Each run starts
from the template with fresh servers:

```sh
docker compose --profile load rm -sf game-server login-server
docker compose --profile load run --rm harness db-reset
docker compose --profile load up -d --wait login-server game-server
docker compose --profile load run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-crowd-pvp \
  --l2nx.load.bots=1000 --l2nx.load.ramp=120s --l2nx.load.seed=42 --l2nx.load.server-commit="$(git rev-parse HEAD)"
```

For the login storm use `--l2nx.load.scenario=load-login-storm --l2nx.load.bots=1000 --l2nx.load.ramp=60s`. The
report lands in `build/load/<run>/`. Five runs, then the gate (exit code 0 for a pass; the first five runs of a build,
gated without `--baseline`, become the baseline):

```sh
docker compose --profile load run --rm harness gate \
  --reports=build/load/<run 1>,…,build/load/<run 5> \
  --baseline=build/load/<baseline run 1>,…,build/load/<baseline run 5>
```

A capacity run, about 16 minutes, from a fresh `db-reset` and fresh servers:

```sh
docker compose --profile load run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-crowd-pvp \
  --l2nx.load.bots=500 --l2nx.load.ramp=120s --l2nx.load.warm-up=30s --l2nx.load.levels.increment=250 \
  --l2nx.load.levels.count=7 --l2nx.load.levels.duration=90s --l2nx.load.levels.ramp=30s --l2nx.load.seed=42
```

`summary.json` then holds a row per level and the capacity with what limited it. Keep the host quiet during a run: no
build, no other container under load. The sensitivity check is the same runs with `L2NX_LOAD_GAME_CPUS=2` on the `up`
line; the real-client check uses `docker/compose.client.yaml` to publish the client ports; a profiling run with JFR and
async-profiler uses `docker/compose.profiling.yaml`. The full runbook, with these and the setup details, is
[load-baseline.md](https://github.com/l2nx/nx-l2/blob/main/docs/runbooks/load-baseline.md).

### Honest limits

- **The real-client check at 1,000 load bots has not been run yet.** It passed at 500.
- **The numbers predate the current harness and server.** Since they were taken, the harness measures its own lag
  with the probe described above and counts every arrival by its intended start (report version 3, the numbers above
  are version 2), and the game server saves state write-behind off the world loop, so the login writes counted above
  are gone. The gate refuses to compare across report versions; the next baseline is measured afresh.
- **One workstation in a virtual machine.** On Docker Desktop the cores are VM vCPUs the host may still move; a
  baseline taken in the same setup absorbs that, but absolute numbers on bare-metal Linux differ. The gate is relative
  to a baseline from the same machine; only the pass budget is absolute.
- **A capacity run is one run,** not a median of five, and it is never gated.
- **Load bots do not replace players.** They give a repeatable regression gate; real dynamics come from play tests.
  Replaying recorded sessions ([#71](https://github.com/l2nx/nx-l2/issues/71)) is planned. The siege of a castle,
  `load-siege` ([#72](https://github.com/l2nx/nx-l2/issues/72)), is new: the attackers strike the gate, then
  two sides meet between the walls. There are no numbers of it yet.
- **One protocol.** The load bots speak the High Five client protocol only.

### Detailed comparison

| Family            | What the public code has                                                                                                                                                                                                                                                        |
| ----------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| nx-l2             | a load harness that plays the login and game protocol from its own process, four scenarios, server meters per run, a gate with trust checks and the measured numbers above                                                                                                      |
| L2J Mobius        | fake players: NPCs spawned from the datapack that look like players. They run inside the server, so no network, session or login path is loaded. A public add-on reports an informal run of about 1,000 players without a client at 53 to 73% CPU, with no latency or pass time |
| aCis              | no load tool; a public fork adds autobots: players with a stub client inside the server process, without sockets or encryption                                                                                                                                                  |
| L2J Server        | unit tests, no load tool                                                                                                                                                                                                                                                        |
| Non-Java rewrites | L2E (Elixir) has a probe that logs one account in over the login protocol, and its README gives capacity figures that it calls architectural projections, not measurements                                                                                                      |

No public tree of these families has load bots that play the game protocol from outside the server, a capacity
number with its method or a regression gate.

## Read more

- [Zero-Tick Engine](/core/zero-tick-engine/): the world loop these runs measure.
- [Operations](/core/operations/#health-and-metrics): the meters the harness reads.
