---
topic: Products
checked: no
---

# How to run a load test and gate a build

**When you need it:** a build of the servers or of the load harness has to be measured under load, gated against a baseline or profiled.

**Result:** reports in `build/load/<run>/` and, for a gate, an exit code: 0 is a pass.

**Who can do it:** anyone with a clone of this repository, geodata and Docker with 13.75 GB for its VM.

**Downtime:** not measured. **Time:** a capacity run takes about 16 minutes; the rest is not measured.

| What you want | Sections, in this order |
| --- | --- |
| A first baseline, or a gate against one | [Build](#build), [Prepare](#prepare), [One run](#one-run) five times, [Gate](#gate) |
| How many load bots one spot holds | [Build](#build), [Prepare](#prepare), [Capacity](#capacity) |
| The siege of a castle | [Build](#build), [Siege](#siege) (with a seed of its own) |
| To know whether a new baseline can be trusted | [Trust checks](#trust-checks) |
| Where the time of a pass goes | [Profiling](#profiling), after the gate runs |
| To try something on servers started with `bootRun` | [Development on the host](#development-on-the-host) |

Method and criteria: [spec 009 §7 to §9](../specs/009-load-harness.md#7-measurement-and-report). Recorded runs and the current gate size:
[load-baseline-log.md](load-baseline-log.md#results).

## Before you start

- **Always name the services.** The compose project also holds the development database `db`: a bare `docker compose --profile load up` may
  recreate `l2nx-db`, and `docker compose down` removes it. Stop the load services with `rm -sf <services>` as below, never with `down`.
- Keep the host quiet during a run: no build, no other container under load.
- Everything runs in the compose profile `load`. A run on the host with `bootRun` is for development only.
- Check how the cores are numbered with `cat /sys/devices/system/cpu/cpu0/topology/thread_siblings_list` inside any container (`0-1` means
  adjacent). The split of the cores is made for 12 logical cores with SMT siblings numbered next to each other. On another machine set the
  [variables](#variables).
- Geodata lies in the repository root `geodata/`; a worktree without it sets `L2NX_GEODATA_DIR`.
- Every Compose command needs the password of the database roles from `.env`: `cp .env.example .env`, once in each worktree. A server
  started on the host takes it from the environment: `set -a; . ./.env; set +a`.
- On native Linux run `mkdir -p build/load/profiling && chmod -R a+w build/load` before the first run: bind mounts keep the host's ownership
  there, and the containers write as the images' non-root user.

In the commands `<N>` is the gate size ([Capacity](#capacity)), `<run>` the folder of a run in `build/load/`, `<time>` the time in the name
of a recording.

## Steps

### Build

After every change of the servers or the harness build again: `up` does not rebuild, and an old image runs old code without a word.

```sh
./gradlew :login:boot:installDist :chronicles:high-five:boot:installDist :tools:load:app:installDist
docker compose --profile load build
```

### Prepare

Once, and again when a server's Liquibase baseline changes: the template then holds the old schema.

1. If you prepare again, start from an empty database. **This deletes the load database with its template:**
   `docker compose --profile load rm -sf load-db` and `docker volume rm l2nx-load-db-data`.
2. Start the database, seed it and take the snapshot:

   ```sh
   docker compose --profile load up -d --wait load-db prometheus
   docker compose --profile load run --rm harness db-create

   L2NX_LOAD_SPRING_PROFILES=load,load-seed docker compose --profile load up -d --wait login-server game-server
   docker compose --profile load run --rm harness seed --l2nx.load.protocol=p267 --l2nx.load.bots=2001 \
     --l2nx.load.ramp=720s --l2nx.load.intent-timeout=30s

   docker compose --profile load rm -sf game-server login-server
   docker compose --profile load run --rm harness db-snapshot
   ```

   Seed one account more than the top level of the capacity run and no fewer than the 1,000 of `load-login-storm`: a load bot without an
   account fails its login. The last account is the real client's ([trust check 1](#1-a-real-client-in-the-spot)).

### One run

Every run starts from the template with fresh server processes.

1. Reset the database and start the servers:

   ```sh
   docker compose --profile load rm -sf game-server login-server
   docker compose --profile load run --rm harness db-reset
   docker compose --profile load up -d --wait login-server game-server
   ```

2. Look at `http://127.0.0.1:9090/targets`: a run with `up` below 1 loses its server values (spec 009 §7).
3. Run one of the two scenarios:

   ```sh
   # load-crowd-pvp at the gate size N (see load-baseline-log.md)
   docker compose --profile load run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-crowd-pvp \
     --l2nx.load.bots=<N> --l2nx.load.ramp=120s --l2nx.load.seed=42 --l2nx.load.server-commit="$(git rev-parse HEAD)"
   # load-login-storm: 1,000 logins over 60 s, measured over the ramp up to IN_GAME
   docker compose --profile load run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-login-storm \
     --l2nx.load.bots=1000 --l2nx.load.ramp=60s --l2nx.load.seed=42 --l2nx.load.server-commit="$(git rev-parse HEAD)"
   ```

4. Read the report in `build/load/<run>/`.
5. Read the logs of a server with `docker compose --profile load logs game-server` before the next `rm`: they go with its container.

### Gate

1. Make five [runs](#one-run) of one scenario.
2. If these are the first five runs of a build, they become the baseline: run the gate without `--baseline`, so criterion 3 is reported as
   not applicable. Otherwise pass the baseline too:

   ```sh
   docker compose --profile load run --rm harness gate \
     --reports=build/load/<run 1>,…,build/load/<run 5> \
     --baseline=build/load/<baseline run 1>,…,build/load/<baseline run 5>
   ```

   The exit code is 0 for a pass.

3. Copy baseline reports out of `build/` before a `clean`.

A baseline is valid for the setup it was taken on. The gate refuses:

- a report with another environment, CPU affinity, injection, protocol, intent timeout, lifecycle timeout or measured phase;
- a report of another `reportVersion`: retake the baseline after the harness changes what it measures;
- a capacity run.

### Capacity

One run with levels (spec 009 §5) finds how many load bots one spot holds within the budget and where the harness itself gives out. It is
never gated.

1. Start from a fresh `db-reset` and fresh servers, as in [One run](#one-run).
2. Run the levels 500, 750, …, 2,000, each measured for 60 s after its 30 s warm-up, about 16 minutes:

   ```sh
   docker compose --profile load run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-crowd-pvp \
     --l2nx.load.bots=500 --l2nx.load.ramp=120s --l2nx.load.warm-up=30s --l2nx.load.levels.increment=250 \
     --l2nx.load.levels.count=7 --l2nx.load.levels.duration=90s --l2nx.load.levels.ramp=30s --l2nx.load.seed=42
   ```

3. Read `summary.json`: `levels[]` (server window, pass p99 and share over budget per loop, busy share per loop, input p99 per class,
   generator lag p99, valid) and `capacity` (`bots`, `limitedBy`, `reason`).

   A level with generator lag over `l2nx.load.max-generator-lag-p99` is invalid: the capacity is then "at least that, limited by the
   harness".

4. Take as the gate size N the level whose `world` loop is 50 to 70% busy (`levels[].busyShare`, also on the console).

### Siege

`load-siege` needs a snapshot of its own: the clans, their sides and the castle are in it, for exactly as many load bots as the run has.
What happens in it: [spec 009 §5.4](../specs/009-load-harness.md#54-load-siege-the-siege-of-a-castle).

1. Seed as under [Prepare](#prepare), with the castle:

   ```sh
   docker compose --profile load run --rm harness seed --l2nx.load.protocol=p267 --l2nx.load.bots=400 \
     --l2nx.load.ramp=150s --l2nx.load.intent-timeout=30s --l2nx.load.siege.castle=giran
   ```

   The clans are made at the end of the seed, by invitations, a clan of 40 in about half a minute.

2. Do each [run](#one-run) with the same castle and number:

   ```sh
   docker compose --profile load run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-siege \
     --l2nx.load.siege.castle=giran --l2nx.load.bots=400 --l2nx.load.ramp=60s --l2nx.load.warm-up=90s --l2nx.load.seed=42
   ```

   The attackers need the warm-up to walk up, then they strike the gate until it falls or `l2nx.load.siege.gates-stand` (3 min after the
   beginning) is over, and go inside. `0s` leaves the gate out.

3. If you want to measure only the fight inside, set `l2nx.load.siege.measured-inside-within`, the longest wait for its first blow.
4. If the siege is to be fought under buffs, songs and dances ([spec 009 §5.4](../specs/009-load-harness.md#54-load-siege-the-siege-of-a-castle)),
   add `--l2nx.load.siege.buffed=true` to the seed and to the run, and put `L2NX_LOAD_SPRING_PROFILES=load,long-buffs` (`load,load-seed,long-buffs`
   while seeding) into the environment of both starts of the game server. This tells how many effects a load bot has, after the seed and, once the servers are stopped, after the run:

   ```sql
   SELECT effects, count(*) FROM (
       SELECT count(save.skill_id) AS effects FROM game.characters soldier
       LEFT JOIN game.character_skill_saves save ON save.character_id = soldier.id AND save.restore_type = 'EFFECT'
       WHERE soldier.clan_id IS NOT NULL GROUP BY soldier.id) soldiers
   GROUP BY effects ORDER BY effects;
   ```

### Trust checks

With every new baseline, at the gate size N (spec 009 §9). Record the results in [load-baseline-log.md](load-baseline-log.md#results).

#### 1. A real client in the spot

The published ports must be free of servers started on the host.

1. Seed one load bot more than a run uses.
2. Start the servers with the client ports published:

   ```sh
   docker compose -f compose.yaml -f docker/compose.client.yaml --profile load up -d --wait login-server game-server
   ```

3. Point the client at `127.0.0.1:2106` and log in with the last seeded account, the password being `l2nx.load.accounts.password`.
4. Walk to the `load-crowd-pvp` spot and start the run: load bots must be visible, walk, hit and cast.

#### 2. Sensitivity

1. Start the game server under a CPU quota of half its cores on its usual cpuset. The quota is set on the `up` line only:

   ```sh
   L2NX_LOAD_GAME_CPUS=2 docker compose --profile load up -d --wait login-server game-server
   ```

2. Make five runs of each gated scenario. They must fail criteria 1 and 3 against the baseline on measured values.
3. Keep these reports out of any baseline: the quota is not part of the environment the gate compares.

The world loop is one thread, so fewer cores alone do not slow it; the quota throttles the whole process. A quota of half a core drowns the
server at the gate size and loses its meters.

#### 3. Repeatability

1. Make five more runs of the same build and gate them against the baseline (an A/A gate). They must pass.
2. If the gate fails falsely, widen the failing threshold and record it with the reason in the log.

### Profiling

A separate run after the gate runs, so a profiler never touches their numbers (spec 009 §7).

1. Get the profiler once:

   ```sh
   mkdir -p build/load/profiling build/async-profiler
   curl -fsSL -o build/async-profiler.tar.gz \
     https://github.com/async-profiler/async-profiler/releases/download/v4.6/async-profiler-4.6-linux-x64.tar.gz
   echo "1e79ed54d8952889a2e74f993d22ee925e3322460d4f37a2ed95bfb88585da36  build/async-profiler.tar.gz" | sha256sum -c
   tar -xzf build/async-profiler.tar.gz -C build/async-profiler --strip-components=1
   ```

2. Start the servers through `docker/compose.profiling.yaml`, start the run, and take the wall-clock samples during the steady phase from a
   second terminal. In Git Bash on Windows, prefix the `exec` line with `MSYS_NO_PATHCONV=1`, or the container paths get rewritten.

   **Always through this file, never with an own JFR option:** without `-XX:+DebugNonSafepoints` a sample lands on the nearest safepoint,
   and the same build gave one method 5.5% in one run and 0.0% in the next.

   ```sh
   docker compose --profile load rm -sf game-server login-server
   docker compose --profile load run --rm harness db-reset
   docker compose -f compose.yaml -f docker/compose.profiling.yaml --profile load up -d --wait login-server game-server
   docker compose --profile load run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-crowd-pvp \
     --l2nx.load.bots=<N> --l2nx.load.ramp=120s --l2nx.load.seed=42

   docker compose --profile load exec --user l2nx game-server \
     /opt/async-profiler/bin/asprof -d 120 -e wall -i 5ms -t -f /opt/game-server/profiling/wall-%t.jfr 1
   ```

3. Stop the server inside its grace period, since JFR writes `game-server.jfr` when the server stops, and keep the recordings with the run:

   ```sh
   docker compose --profile load rm -sf game-server login-server
   mv build/load/profiling/* build/load/<run>/
   ```

4. Make the flame graph. It has one root per thread with `-t`, the loop being `l2nx-loop-world`:

   ```sh
   docker run --rm -v "$PWD/build:/b" --entrypoint /b/async-profiler/bin/jfrconv l2nx/load \
     --threads -o html /b/load/<run>/wall-<time>.jfr /b/load/<run>/wall.html
   ```

5. Read the share of a method from async-profiler, confirmed by a second run of the same build. Read phases, pauses, allocation and the sum
   of a whole call from either.

### Development on the host

Servers started with `bootRun` or from the distribution use the published `load-db` port (Spring profile `load`), and Prometheus scrapes
them through `host.docker.internal`:

```sh
L2NX_PROMETHEUS_CONFIG=prometheus-host.yml docker compose --profile load up -d load-db prometheus
```

## Verification

- The gate ends with exit code 0.
- With a new baseline: all three [trust checks](#trust-checks) gave the expected result, and the log names their reports.

## Rollback

None. A deleted load database comes back only through [Prepare](#prepare). Stop the load services with
`docker compose --profile load rm -sf <services>`, never with `down`.

## If something goes wrong

| What you see | Why | What to do |
| --- | --- | --- |
| The servers run old code | `up` does not rebuild an image | [Build](#build) |
| `l2nx-db` was recreated or is gone | a compose command without service names, or `down` | always name the services |
| The start fails on geodata | the directory is missing | set `L2NX_GEODATA_DIR` |
| Docker says "Pool overlaps with other one on this address space" | another Docker network (`docker network ls`), a VPN or the local network holds `10.89.7.0/24` | take another free /24 and put it into `compose.yaml` (`subnet`, `ip_range`, `gateway` and the fixed address of `login-server`) and into `docker/game-server/ipconfig.xml`, which names the same addresses; the fixed address stays below `ip_range`, or Docker may give it to another container |
| A load bot fails its login | it has no account | seed more accounts: [Prepare](#prepare), step 2 |
| Every load bot fails on the server list | the volume `l2nx-load-game-state` was removed alone, and the server registered under a new id | [prepare](#prepare) again |
| The client stops after the server list | `login-server` hands it `127.0.0.1` by matching the network gateway in `docker/game-server/ipconfig.xml` | compare that address with the source address in the log of `login-server` |
| Server values are missing in a report | `up` was below 1 during the run | look at `http://127.0.0.1:9090/targets` |
| The gate refuses a report | another setup, another `reportVersion` or a capacity run | [Gate](#gate); which versions do not compare: [log](load-baseline-log.md#results) |
| A level of a capacity run is invalid | generator lag over `l2nx.load.max-generator-lag-p99` | the capacity is "at least that, limited by the harness" |
| A profile shows a method at 5.5% once and at 0.0% next | started without `-XX:+DebugNonSafepoints` | start through `docker/compose.profiling.yaml` |

## How it works

### Services

| Service        | `cpuset` | `cpus` | Memory | Role                                                                                 |
| -------------- | -------- | ------ | ------ | ------------------------------------------------------------------------------------ |
| `game-server`  | 0-3      | 4      | 6 GB   | server under load; shares the network namespace of `login-server`                    |
| `harness`      | 4-9      | 6      | 3 GB   | load bots and database commands, started on demand, reports in `build/load/`         |
| `load-db`      | 10-11    | 2      | 2 GB   | PostgreSQL on `127.0.0.1:5433`, volume `l2nx-load-db-data`                           |
| `login-server` | 10-11    | 1.5    | 1 GB   | idle in the steady phase                                                             |
| `prometheus`   | 10-11    | 1      | 2 GB   | scrapes both servers every second, UI on `127.0.0.1:9090`, light in the steady phase |

The harness gets more cores than the server: every load bot decodes the broadcasts of all it sees, so the generator work grows with the
square of a spot, while the server's world loop is one thread. With 4 harness cores the generator gave out at 1,250 load bots before the
server did (generator lag p99 13.8 ms, world loop 57% busy). No two groups share a physical core. All limits together take 13.75 GB of the
Docker VM.

The game server's registration lives in two places that belong together: its row in the template and `hexid.txt` on the volume
`l2nx-load-game-state`, which outlives the containers.

### Variables

| Variable                    | Default          | Meaning                                                                                                                            |
| --------------------------- | ---------------- | ---------------------------------------------------------------------------------------------------------------------------------- |
| `L2NX_LOAD_GAME_CPUSET`     | `0-3`            | cores of `game-server`                                                                                                             |
| `L2NX_LOAD_GAME_CPUS`       | `4`              | CPU limit of `game-server`, equal to its core count; `2` throttles the whole process, the loop included, for the sensitivity check |
| `L2NX_LOAD_HARNESS_CPUSET`  | `4-9`            | cores of `harness`                                                                                                                 |
| `L2NX_LOAD_HARNESS_CPUS`    | `6`              | CPU limit of `harness`, equal to its core count                                                                                    |
| `L2NX_LOAD_SHARED_CPUSET`   | `10-11`          | cores of `load-db`, `login-server` and `prometheus`                                                                                |
| `L2NX_LOAD_SPRING_PROFILES` | `load`           | Spring profiles of both servers; `load,load-seed` while seeding, `long-buffs` for a siege under buffs                              |
| `L2NX_GEODATA_DIR`          | `./geodata`      | geodata, mounted read-only; a missing directory fails the start                                                                    |
| `L2NX_PROMETHEUS_CONFIG`    | `prometheus.yml` | file in `docker/prometheus/`; `prometheus-host.yml` for host servers                                                               |

### The profiler

- `docker/compose.profiling.yaml` starts the same image with JFR on and mounts async-profiler from `build/async-profiler/`.
- **Capabilities:** none. Wall-clock mode samples with signals, not with `perf_event_open`, so it runs under Docker's default seccomp
  profile as the non-root user of the image, on Docker Desktop too. `asprof` brings its own attach, so the JRE needs no `jcmd`, and
  `-XX:+EnableDynamicAgentLoading` only silences the JVM's warning about the attach.
- **Kernel frames** do not appear; time in a socket read shows on the native frame of the read, which is enough to see JDBC on the loop.
- **JFR settings:** `L2NX_LOAD_JFR_SETTINGS` takes another configuration than `profile`.
