# Load baseline: recorded runs

The numbers of the runs made by [load-baseline.md](load-baseline.md).

## Results

Every row names the reports it comes from; the values are those of `summary.json`. Reports are kept outside the
repository, under their names.

**Reports of version 3 and older do not compare with version 4** where load bots fight (`load-pve`, `load-crowd-pvp`):
from version 4 on a load bot measures the way to its target with the height, walks up to one far above or below before it
attacks, and casts only after its first hit has landed. The gate refuses the mix. The runs of 2026-12-21 are version 3. An
overloaded server also gets less load, since late hits hold the casts back, so the capacity table needs a new run too.

**Reports of version 4 do not compare with version 5** where load bots fight. From version 5 on a hunter gets up where it fell, a skill
sent again no longer takes the answer of the one before, and the report has a column for what a load bot gave up.

### A broadcast as one entry per event loop (2026-12-22, report version 4)

`load-crowd-pvp`, 1,000 load bots, game server on 12 logical cores with 24 event loops, base `a7da38dd0`, compose file for profiling
([#307](https://github.com/l2nx/nx-l2/issues/307)). In this order: before, all of it, before again, first half. Two processes of
another kind and the antivirus took about 3 cores of the host all the time, so the CPU does not compare with other days.

| Version                                         | World loop busy | Pass p50, p99       | Process CPU     | Wake-ups, share of the wall time of the loop |
| ----------------------------------------------- | --------------- | ------------------- | --------------- | -------------------------------------------- |
| before, twice                                   | 50.7%, 53.9%    | 0.7 ms, 4.1, 4.7 ms | 4.1, 4.3 cores  | 11.1%, 11.7%                                 |
| one batch per event loop and pass               | 41.3%           | 0.5 ms, 2.8 ms      | 4.0 cores       | 12.2%                                        |
| and one entry per broadcast and event loop      | **26.1%**       | 0.3 ms, **1.5 ms**  | **3.0 cores**   | 13.0%                                        |

The clients got the same in all of them: about 900,000 packets and 42 MB a second, 40 flushes a second for each connection. More than half
of what is left of the loop is waking the event loops.

### Gate v2 (report version 2)

Reports are kept outside the repository, under their names (`gate-v2` set of 2026-11-09).

**Environment**

| Operating system, kernel             | CPU model, logical cores        | cpusets                                                      | JVM                  | Commit      |
| ------------------------------------ | ------------------------------- | ------------------------------------------------------------ | -------------------- | ----------- |
| Docker Desktop, WSL2 6.6.87.2, Linux | AMD Ryzen 5 5600X, 12 (6 + SMT) | game-server 0-3, harness 4-9, load-db login prometheus 10-11 | OpenJDK 25.0.4.1 LTS | `f69f2d318` |

**Capacity** (`load-crowd-pvp`, levels of 250 from 500, 30 s warm-up and 60 s measured per level; report
`load-crowd-pvp-20261109-231250-42`)

| Load bots | World loop busy | Pass p99 | Over budget | Timeouts | Generator lag p99 |
| --------- | --------------- | -------- | ----------- | -------- | ----------------- |
| 500       | 11%             | 1.2 ms   | 0           | 0.04%    | 0.12 ms           |
| 750       | 17%             | 2.3 ms   | 0           | 0.08%    | 0.14 ms           |
| 1,000     | 31%             | 9.1 ms   | 0           | 0.03%    | 0.16 ms           |
| 1,250     | 72%             | 46.0 ms  | 0.68%       | 0.03%    | 0.24 ms           |
| 1,500     | 94%             | 268 ms   | 22.9%       | 12.2%    | 0.30 ms           |
| 1,750     | 101%            | 2,337 ms | 100%        | 24.6%    | 0.38 ms           |
| 2,000     | 100%            | 3,844 ms | 100%        | 59.1%    | 0.42 ms           |

Capacity **1,000** load bots in one spot, limited by the pass budget (level 1,250: pass p99 46 ms, 0.68% of passes
over budget). The gate size **N = 1,000**: the highest level within the budget; 1,250 would fail criterion 2 by itself.
With the earlier split (game-server 0-5, harness 6-9) the generator gave out first, at 1,250 (lag p99 13.8 ms).

The generator lag of every report up to 2026-11-16 was taken from load bot tasks (how late an action, connect or leave
ran against its intended time); later reports take it from the 1 ms probe of every event loop (spec 009, generator
self-check). The probe also counts the idle stretches between actions, so its p99 is not comparable with these
numbers; a new baseline measures it afresh.

**Baseline `load-crowd-pvp`** (N = 1,000, ramp 120 s, steady 120 s, seed 42; gate without `--baseline`: PASS)

| Run | Pass p99 | Over budget | World loop busy | Input p99: `ReportPosition`, `Action`, `RequestMagicSkillUse` | Timeouts | Report                              |
| --- | -------- | ----------- | --------------- | ------------------------------------------------------------- | -------- | ----------------------------------- |
| 1   | 7.95 ms  | 0           | 27.5%           | 9.5, 9.7, 10.0 ms                                             | 0.052%   | `load-crowd-pvp-20261109-233023-42` |
| 2   | 9.54 ms  | 0           | 30.0%           | 10.1, 11.4, 11.7 ms                                           | 0.031%   | `load-crowd-pvp-20261109-233608-42` |
| 3   | 10.59 ms | 1           | 32.1%           | 12.5, 13.0, 13.8 ms                                           | 0.032%   | `load-crowd-pvp-20261109-234151-42` |
| 4   | 11.87 ms | 3           | 35.4%           | 16.9, 17.4, 19.0 ms                                           | 0.037%   | `load-crowd-pvp-20261109-234735-42` |
| 5   | 8.74 ms  | 0           | 28.8%           | 10.6, 11.3, 11.7 ms                                           | 0.015%   | `load-crowd-pvp-20261109-235319-42` |

**Baseline `load-login-storm`** (1,000 logins over 60 s up to `IN_GAME`, seed 42; gate without `--baseline`: PASS)

| Run | Pass p99 | Over budget | World loop busy | JDBC share of the loop | Timeouts | Report                                |
| --- | -------- | ----------- | --------------- | ---------------------- | -------- | ------------------------------------- |
| 1   | 20.85 ms | 2           | 44.2%           | 42.6%                  | 0        | `load-login-storm-20261109-235908-42` |
| 2   | 20.43 ms | 3           | 43.4%           | 42.1%                  | 0        | `load-login-storm-20261110-000347-42` |
| 3   | 19.94 ms | 6           | 43.0%           | 43.2%                  | 0        | `load-login-storm-20261110-000825-42` |
| 4   | 20.29 ms | 9           | 43.3%           | 42.4%                  | 0        | `load-login-storm-20261110-001304-42` |
| 5   | 61.52 ms | 138         | 44.2%           | 45.6%                  | 0.2%     | `load-login-storm-20261110-001743-42` |

JDBC is 42 to 46% of the world loop's busy time in the login ramp ([#204](https://github.com/l2nx/nx-l2/issues/204)).

**Trust checks**

| Check                   | Date       | Result                                                                                                                                                                                                                                                                                                                                                                                 | Reports                    |
| ----------------------- | ---------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------- |
| Real client             | -          | not run yet at N = 1,000                                                                                                                                                                                                                                                                                                                                                               | -                          |
| Sensitivity, `cpus` 0.5 | 2026-11-10 | **failed as expected, but on missing meters**: at N = 1,000 the server drowns (97.6% timeouts) and Prometheus gets no scrape; `load-login-storm` fails on measured values (pass p99 20 s, `EnterWorld` input p99 26.7 s)                                                                                                                                                               | `crowd-slow`, `storm-slow` |
| Sensitivity, `cpus` 2   | 2026-11-10 | **failed on measured values**: `load-crowd-pvp` pass p99 83.5 ms against the 50 ms budget, over budget 4.2%, input p99 180 to 192 ms against limits of 11.7 to 13.7 ms, timeouts 22.9%                                                                                                                                                                                                 | `crowd-cpu2`               |
| Repeatability, spread   | 2026-11-10 | **failed**: (max − min) / median of the five baseline runs is 41% for the pass p99 and 68 to 77% for input p99 of `load-crowd-pvp`; `load-login-storm` 4 runs within 3% on the pass p99 and one outlier (61.5 ms). All phases of a slow run slow down together (mean `deadlines` 0.51 to 0.78 ms) on fresh servers and data, so the spread is the host's speed, not the server's state | the baselines              |
| Repeatability, A/A gate | 2026-11-10 | five more runs of the same build against the baseline: `load-crowd-pvp` **PASS** (pass p99 9.27 against 9.54 ms; input p99 within 15% of their limits); `load-login-storm` **FAIL on one line**: `AuthenticationResult` input p99 2.54 ms against the limit 2.43 ms (baseline 1.93 ms + 0.5 ms floor), the other 12 lines pass; the floor is 1 ms since                                | `crowd-aa`, `storm-aa`     |

**Network hand-off** ([#194](https://github.com/l2nx/nx-l2/issues/194): one event loop wakeup per pass, connection
references held by the connection; same setup as the gate v2 baseline; reports `load-crowd-pvp-20261110-033826-42`
(capacity) and `load-crowd-pvp-20261110-035520-42` (wall-clock profile of the steady phase at N = 1,000))

| Load bots | World loop busy, before → after | Pass p99, before → after | Over budget, before → after |
| --------- | ------------------------------- | ------------------------ | --------------------------- |
| 1,000     | 31% → 26%                       | 9.1 → 5.5 ms             | 0 → 0                       |
| 1,250     | 72% → 59%                       | 46.0 → 24.4 ms           | 0.68% → 0.07%               |
| 1,500     | 94% → 94%                       | 268 → 304 ms             | 22.9% → 21.3%               |

Capacity 1,000 → **1,250** load bots. In the steady profile the hand-off to the event loops (`execute`) falls from about
54% of the loop's busy time (gate v1 profile, 500 load bots) to 2.4% (plus 0.2% `lazyExecute`), attribute lookups from
about 8% to 0, `serializeLegacy` from about 20% to 5.2%.

**#194 and #204 against the baseline** (five runs each on the uncommitted change of 2026-11-10 after the review fixes,
gate against the gate v2 baseline above; reports listed in `crowd-after.ids` and `storm-after.ids` of the `gate-v2` set)

| Scenario           | Gate | Pass p99 median, before → after | World loop busy | Input p99, before → after                                                                | Loop JDBC per run      |
| ------------------ | ---- | ------------------------------- | --------------- | ---------------------------------------------------------------------------------------- | ---------------------- |
| `load-crowd-pvp`   | PASS | 9.54 → 5.55 ms                  | 30% → 25%       | `Action` 11.4 → 8.3 ms, `ReportPosition` 10.6 → 8.1 ms                                   | 0                      |
| `load-login-storm` | PASS | 20.43 → 11.64 ms                | 44% → 20%       | `SelectCharacter` 51.9 → 5.4 ms, `ListCharacters` 27.1 → 5.6 ms, `EnterWorld` 47 → 22 ms | 0 reads, ~4,950 writes |

With the 0.5 ms floor `load-login-storm` failed on one line of the unchanged login path, `AuthenticationResult` input
p99 2.81 ms against 2.43 ms, the same noise as the A/A run; with the 1 ms floor the gate passes, and so does the A/A
run. The background executor stays idle in that ramp: at most 1 queued task and 7 active threads of
`applicationTaskExecutor`, no value transaction in the window, so `spring.task.execution.pool.*` stays at the Boot
default. The loop reads nothing from the database
during the login ramp; the writes left are the listed exceptions until E4 (about five per login, 21% of the loop's
busy time).

### Gate v1 (superseded by report version 2)

**Environment**

| Operating system, kernel             | CPU model, logical cores        | cpusets                                                      | JVM                  | Commit                                                                   |
| ------------------------------------ | ------------------------------- | ------------------------------------------------------------ | -------------------- | ------------------------------------------------------------------------ |
| Docker Desktop, WSL2 6.6.87.2, Linux | AMD Ryzen 5 5600X, 12 (6 + SMT) | game-server 0-5, harness 6-9, load-db login prometheus 10-11 | OpenJDK 25.0.4.1 LTS | `49143aad6` (reports carry `f3fa05794`, the same tree before the rebase) |

**Baseline** (`load-crowd-pvp`, 500 load bots, ramp 120 s, steady 120 s, seed 42; gate without `--baseline`: PASS)

| Run | Valid | World pass p99 | Over budget | `Attack` p99 | `UseSkill` p99 | `MoveTo` p99 | Timeouts | Stopped | Report                              |
| --- | ----- | -------------- | ----------- | ------------ | -------------- | ------------ | -------- | ------- | ----------------------------------- |
| 1   | yes   | 1.58 ms        | 0           | 954 ms       | 1,260 ms       | none sent    | 0.021%   | 0       | `load-crowd-pvp-20261104-185239-42` |
| 2   | yes   | 2.19 ms        | 0           | 944 ms       | 1,258 ms       | none sent    | 0.052%   | 0       | `load-crowd-pvp-20261104-185834-42` |
| 3   | yes   | 1.52 ms        | 0           | 1,060 ms     | 1,258 ms       | none sent    | 0.052%   | 0       | `load-crowd-pvp-20261107-195037-42` |

`Attack` and `UseSkill` p99 are set by game timing, not by the server: an attack waits for the attack speed and the
second click 150 ms later, a skill for its cast time (`UseSkill` p99 equals the 1.26 s hit time in every run).
JDBC on the loop is 0 in all three steady phases.

**Trust checks**

| Check         | Date       | Result                                                                                                                                                                                                                                                                                                 | Reports                                                                                                   |
| ------------- | ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------- |
| Real client   | 2026-11-07 | passed: account `load500` in the arena; load bots visible, run up, hit and cast; the client was killed and offered `To Village` and `Use Feather`                                                                                                                                                      | `load-crowd-pvp-20261107-205017-42` (with `client-*.png`)                                                 |
| Sensitivity   | 2026-11-07 | **failed**: on two physical cores (`0-3`) the gate passes, world pass p99 1.11 ms; only on one physical core (`0-1`) it fails, on `ResurrectInPlace` p99 24.9 ms against 17.3 ms                                                                                                                       | `0-3`: `…20261107-195659-42`, `…200246-42`, `…200834-42`; `0-1`: `…201448-42`, `…202040-42`, `…202633-42` |
| Repeatability | 2026-11-07 | **failed**: p99 spread over the baseline runs is `Attack` 12.1%, `UseSkill` 0.2%, `ResurrectInPlace` 176% (6.3 to 19.1 ms, a spread of 12.8 ms; it passed only because the 10 ms floor is added to the baseline, the limit being the larger of baseline × 1.10 and baseline + 10 ms), world pass 42.6% | the baseline runs                                                                                         |

**Where the world pass goes** (wall-clock profile of `l2nx-loop-world`, 5 ms interval, 500 load bots; shares of the
loop's busy time)

| Phase                   | Loop busy | Biggest parts                                                                                                                                       | Report                              |
| ----------------------- | --------- | --------------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------- |
| `load-crowd-pvp` ramp   | 12.3%     | JDBC 31% (`SelectCharacterHandler` 25%, `EnterWorldHandler` 34% inclusive), packet sends 26%                                                        | `load-crowd-pvp-20261107-203242-42` |
| `load-crowd-pvp` steady | 5.5%      | packet sends 46% (broadcast over visible players), per-receiver serialization 20%, Netty attribute lookups per packet 7%, `WorldPartition.bound` 7% | `load-crowd-pvp-20261107-203242-42` |
| `load-pve` ramp         | 12.3%     | JDBC 37%                                                                                                                                            | `load-pve-20261107-203830-42`       |
| `load-pve` steady       | 5.9%      | movement 44% (region switch and reveal 33%), packet sends 44%, per-receiver serialization 31%                                                       | `load-pve-20261107-203830-42`       |
