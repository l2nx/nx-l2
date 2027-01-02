# 009 — Load harness

Load bots log in through the login server, enter the world and play load scenarios from a separate process, while the
harness records client-side latency and reads the engine meters. Step E0 of
[spec 003](003-engine-core/spec.md#6-migration) and the acceptance gate of E6. Issue:
[#68](https://github.com/l2nx/nx-l2/issues/68). How to run it: [load-baseline.md](../runbooks/load-baseline.md).

## 1. Principles

- **Own harness on our own client stack.** No load tool speaks a stateful, encrypted, server-push binary protocol:
  Gatling has no TCP, Locust and k6 would need codecs and ciphers again, JMeter and Tsung model request and response.
  Studios with such protocols write their own (CCP, Riot, MY.GAMES).
- **The core knows no protocol.** Scenarios speak in intents and observations; an adapter per protocol maps them, the
  mirror of the server's ports ([spec 008 §8](008-network.md#8-ports-and-protocol-adapters)).
- **Each packet layout exists once,** shared with the server.
- **Standard methodology:** latency from the intended send time (coordinated omission, HdrHistogram), a fixed population
  at a fixed rate, warm-up left out, server meters over the measured phase only.
- **It measures the server, not the feel of the game:** what a player sees is checked by real-client runs and play
  tests.

## 2. Layout

| Module | Holds |
| --- | --- |
| `l2-protocol-login-c621-packet` | login protocol revision c621: wire records and codecs, frame cipher, credentials block (artifact) |
| `l2-protocol-game-p267-packet` | game protocol of the High Five client (267–273): wire records and codecs (artifact) |
| `tools/load/core` | load bot model, the `ClientProtocol` and `ServerMeterWindow` ports, action scheduler, injection profiles, latency recording, report, gate |
| `tools/load/protocol-<id>` | client adapter of one client: wire records to intents and observations; `protocol-p557` holds the `c621` login exchange and the 557 client, `protocol-p267` adds the High Five client |
| `tools/load/app` | Spring Boot command-line application: settings, load scenarios, seeding, the Prometheus client and the PromQL of the server values, the commands `run`, `gate`, `seed`, `db-create`, `db-snapshot` and `db-reset` |

The core depends on neither Spring nor a chronicle nor a protocol; report and gate are pure code there. Servers, bots
and PostgreSQL run as separate processes.

## 3. Wire codecs

The rule is [spec 008 §8 Wire codecs](008-network.md#wire-codecs). Combat packets are `p267` records.

**One exception to "each layout exists once":** `CharInfo`, `UserInfo` and `NpcInfo` are read by their head only (id,
position, dead, name). Moving them would add allocations to the broadcast path this harness measures. A golden test on
the real bytes fails when they drift.

## 4. Load bot

- **A bot lives on the event loop of its connection,** so it holds no locks. Its lifecycle is the same for every
  protocol:
  `LOGIN_CONNECT → LOGIN_AUTH → SERVER_LIST → GAME_CONNECT → CHARACTER_SELECT → ENTERING → IN_GAME → CLOSING → STOPPED`,
  each step timed like an intent. The first begins at the intended start, so a slow connect is not hidden by a late one.
- **It keeps only what scenarios need:** itself, the visible objects, its own cast.
- **What the game requires of a client and no scenario asks for stays in the adapter:** `Appearing` after a teleport, a
  position once a second, dead-reckoned at its own speed, since the server takes one further away as the truth.
- **Every frame is decrypted, only what a scenario needs is decoded:** N bots in one spot get about N² broadcasts. A
  frame is timed from `channelRead`, so a generator slowed by its inbound shows in the report and not as latency of the
  server.
- **An intent is confirmed by an observation, matched by content** (destination, target, skill), so a late answer is not
  credited to the next one. One without it is a timeout and enters the histogram at the timeout, so a hanging tail
  raises the p99.
- **A refusal is no silence** ([#812](https://github.com/l2nx/nx-l2/issues/812)): an order the server refuses and does not
  begin in time counts as rejected, so a timeout means that no word came. Its `ActionFailed` names no order and follows
  every click too, so it is taken for the refusal of the last order: a walk, a skill or an item. An attack begins with
  a click, and a refused one stays a timeout. The end of an earlier hit may pass for the refusal of a walk that got no
  answer. Who may not get up where it asked to is shown its death again, which is a refusal as well.
- **A run fails before any bot starts** when the adapter cannot express an intent of the scenario or carry its accounts.
- **One seed per run:** what bots try is reproducible, order and timing of the answers are not.
- **A bot that stays in a state longer than `lifecycle-timeout` stops on an error,** and so does one that cannot decode
  a packet; a dropped connection is not opened again. Stopped bots count in criterion 4 (§8), never in the validity of a
  run.

## 5. Load scenarios

Java code on a small DSL after Gatling, split by owner: the scenario says what a bot does, the run settings how many
arrive when, the gate settings what passes. So one scenario runs at any size and against any baseline.

- **Injection:** `l2nx.load.bots` enter over `l2nx.load.ramp`, then `.warm-up` (not reported), the `.steady` window and
  the ramp-down.
- **Levels** find the capacity (`l2nx.load.levels.increment`, `.count`, `.duration`, `.ramp`, after Gatling's
  `incrementConcurrentUsers`): each is measured like a steady window of its own. **The capacity** is the highest level,
  counted up from the first, whose passes stay within budget and whose shares of failed intents and bots stay within the
  gate's limits, so a server that drops bots cannot pass on the fewer that remain. It names what ended it: `GENERATOR`,
  `LOAD_BOTS_FAILED`, `SERVER_METERS`, `PASS_BUDGET` or `LAST_LEVEL`. Such a run is never gated.
- **Measured phase:** the steady window, or the ramp for arrivals; then every step of a bot whose intended start lies in
  the ramp counts, however late it ends.
- **Rate:** a bot acts on its schedule with jitter and does not wait for the last answer: a fixed population, an open
  rate inside it.

| Id | What it does |
| --- | --- |
| `load-login-storm` | N logins over the ramp; the time of every step up to `IN_GAME`. With `l2nx.load.login-storm.enters-within` the bots wait on the server list and enter together after the ramp, so the password check does not slow the rush |
| `load-roam` | walking around points, chat |
| `load-pve` | fighting the nearest monster in a hunting spot; the dead get up in place |
| `load-crowd-pvp` | the E6 gate: N characters in a circle of the arena zone `colosseum_battle1` (no karma), two teams; each attacks the nearest enemy and casts every K seconds. The dead get up in place, since a wall divides the arena from its restart points, which also keeps the crowd dense |
| `load-battle` | the same crowd that also walks, changes gear, drinks and buffs itself (§5.1) |
| `load-battle-heavy` | at higher rates, with area skills, slows and bots that leave and come back; its capacity is recorded, no target (§5.1) |
| `load-boss` | the crowd of `load-battle` around one epic boss (§5.2) |
| `load-gathering` | everybody walks every 4 s and nobody hits (§5.2) |
| `load-siege` | the siege of a castle: attackers walk up from their camp, strike the gate and go inside, where the defenders are (§5.4) |
| `load-town` | most stand, `l2nx.load.town.walk-percent` walk, `buff-percent` cast on themselves (§5.2) |

- **`Attack` is sent only without a live target:** the server repeats it by itself, and a second click would be
  confirmed by a hit already on its way. `UseSkill` is the steady intent of a fight. Nothing is sent during the own
  cast, where the server answers `ActionFailed` alone.
- **A bot walks up before it attacks and counts the height,** as the server does, and casts only once its attack has
  landed.

### 5.1 `load-battle` and `load-battle-heavy`: a crowd that moves

Most of what a siege sends is missing from `load-crowd-pvp`. The target of 2,600 players in one spot is proven by
`load-boss` and then by a siege where not everybody fights at once (`load-siege`); these two only
record where the limit is.

**The rates are an assumption, not measured:** no public source gives them. A capture of a real siege replaces this
table.

| Action of one load bot | `load-battle` | `load-battle-heavy` | What every viewer gets |
| --- | --- | --- | --- |
| walks 150 to 400 units inside the ring | every 4 s | every 2 s | movement, then the walk up to the next target |
| takes the next target | when it dies | every 5 s | attacks, repeated by the server |
| uses an offensive skill | every 4 s | every 2 s | cast, launch, hit, HP |
| of these, on an area | none | every fifth | the same with every target hit in one cast |
| buffs itself | every 60 s | every 60 s | cast and launch |
| slows an enemy | none | every 10 s | cast, launch, the changed speed of the target |
| drinks a haste potion | every 60 s | every 60 s | item use; the new speed only the first time, the effect lasts 20 min |
| takes its boots off or puts them on | every 60 s | every 60 s | the whole look (`CharInfo`) |
| leaves the world dead and comes back | none | every 20 min (5% of the load bots a minute) | it disappears and appears again |

- **The rates are constants,** so two reports of one id compare. They are intentions: a cast or a lack of MP delays an
  action, so a reading starts from the counts of what was sent. The walk comes first when a walk and a skill are due
  together, or a cast of 4 s would always win.
- **What a bot gives up is no timeout** but a column of its own: a server that answers late has few timeouts here and
  many of these.
- **Bots draw the first moment of every action,** or 2,500 would change boots in one pass.
- **Area and slow are the Sorcerer's,** at twice the rate, since the Gladiator's need charges or a polearm. Below 300 MP
  a bot drinks a mana potion, at most one every 2 s; the supplies last sixteen minutes, ramp and
  warm-up included.
- **Who leaves goes to the character selection and enters again on the same spot,** which also loads the character from
  the database.
- **The supplies stay below half of what a Sorcerer can carry,** since more brings a weight penalty. A new kit needs a
  new snapshot (§6), and reports before and after it do not compare.

### 5.2 `load-boss`, `load-gathering`, `load-town`

- **The boss** has the P. Def. of Antharas and ten times its HP: with its own it might have died within a run. Its area
  skills are the dearest moment, one cast through the whole crowd in one pass, about every 20 s; no stun or fear, since
  a crowd that stands still is no load. Read the longest pass, the hate list and the HP sent to all.
  - Mass death is a run of its own, with the magic attack of Antharas (`L2NX_LOAD_BOSS_NPC`).
  - Template and spawn are files `docker/compose.boss.yaml` mounts, so neither datapack nor server knows about them.
    Rejected: the script of the lair, which needs its door and players let in; a bot with admin rights, since a load run
    grants none; a boss that refills its HP, a mode no player ever meets.
- **`load-gathering`:** a fighting crowd walks less than its rates say, since a hit refuses a walk, so movement is
  measured in a crowd that only walks.
- **`load-town`** tells the price of one walk and one cast for one viewer: three runs, nobody moves, only the walkers,
  only the casters, and the difference divided by the walks and the viewers they reach. A goal every 4 s (`walk-every`);
  70 ms is a player who walks with the keys. With more than `near-viewers` in one place the far ones see the walks and
  not the casts.

### 5.3 `load-roam` and `load-pve` play in the fields

- **What it answers:** the cost of a player outside a crowd (flushes, awake monsters, `ai-think`, path finding). It
  scales by groups and awake monsters, never by the number of bots alone.
- **Places** come from the spawn territories and the geodata (`huntingPlaces`), at least 4,100 units apart, so no group
  sees another; every point can be stood on and walked to. Walks go to those points only: refusals on slopes hid the
  real timeouts.
- **Groups:** 40 % alone, 24 % in pairs, 36 % in parties of 5 to 9, an assumption. 632 places are enough for about 1,100
  bots; with more, later groups share one and the shares no longer hold.

### 5.4 `load-siege`: the siege of a castle

A real siege of a real castle, with walls, two sides and people who do not all fight. Needs a snapshot with
`l2nx.load.siege.castle` (§6), and the run the same settings of the siege and as many load bots.

- **The marshal begins the siege as soon as he is in the game,** since the start sends everybody but the owners away.
- **Attackers walk from their camp to the wall, and those who fight strike the outer gate,** half of them each wing: the
  whole crowd sees every blow at it and its HP. The others wait at the wall.
- **The marshal opens the gates that still stand** once the outer one has fallen, or `gates-stand` (3 min) after the
  beginning: a small army without weapons never breaks it. `0s` gives a run of the fight inside alone, a time longer than
  the run one of the gate alone.
- **The window begins with the end of the warm-up, so both fights are measured,** or with the first blow at an enemy when
  `measured-inside-within` is set, the longest wait for it. The time until then depends on the machine: with a window by the
  clock one run in CI ended before anybody had met an enemy. A run in which the blow never comes is invalid
  (`WINDOW_EVENT_NEVER_CAME`).
- **Nobody strikes a wall:** only a siege weapon hurts one, and its blow costs the server what any other does.
- **Then the attackers go inside,** in legs the path search of the server can span, past the stairs behind the gate.
- **Both sides meet inside because attackers cannot fight each other:** until the castle falls for the first time they are
  allies.
- **The dead lie there for 10 to 40 s.** A healer may raise them on the spot; otherwise attackers get up at the
  headquarters their leader has put up before the wall, and walk in again, as in a real siege: the nearest town is almost
  three minutes away. A leader whom the server refuses the place walks on and asks again. Defenders get up where they
  lie, since only a gatekeeper leads out of the hall of the castle.
- **Everybody is in a party of nine of its clan,** the last one of a clan smaller. The leader invites whoever is missing, by
  name, one every 2 s. So every change of HP also goes to the party, as in a real siege.
- **`heal-percent` (10) are healers,** in the snapshot too, since a healer is a class. They raise the nearest of their
  side who lies dead, and otherwise heal whoever of their party is hurt most, below 80% of the HP. They see the health of
  nobody else, as a player does.
- **Of 100 load bots `fight-percent` (50) fight at the rates of `load-battle`, `walk-percent` (20) walk every 4 s, the others
  stand.** The shares are settings and an assumption, not measured.
- **Walks lead to places known to be good** (`siegePlaces`), since a random point may lie in a wall.
- **Invalid without blows that land:** no blow lands when the siege did not begin.
- **With `buffed` everybody fights under buffs** (off by default; in the snapshot too, §6). Real sides come to a siege
  with every place for a buff taken, and each effect makes a question for a stat dearer, so numbers without them are
  better than those of a real siege.
  - Each kit has 20 buffs, 12 songs and dances and the Noblesse Blessing: as many as the server lets a character of level
    75 have, less one place for the skill the kit casts on itself.
  - A death takes all effects but those under the blessing, and ends the blessing. So whoever gets up blesses itself
    again before it goes on, as players do; one hit out of that cast loses its buffs with the next death.
  - **Nobody renews a song:** the servers let all buffs last an hour (profile `long-buffs`), while real songs are sung
    anew every two minutes. That work is missing from the numbers.

  > 🤖 Machine decision, 2026-12-25: the buffs are given by the seed and only the blessing is cast in the run, instead of
  > singers in every party. Not validated by a human.

## 6. Accounts and characters

The servers under load have a database of their own, `l2nx_load` in the service `load-db`, and every run starts from a
copy of its template, so runs start from the same state and never touch the development database.

| Command | Does | Servers |
| --- | --- | --- |
| `db-create` | an empty `l2nx_load` with the server schemas and their owners | down |
| `seed` | one pass per character plan; the first makes the accounts; each sets up a character with level, class, skills, items and position | up |
| `db-snapshot` | `l2nx_load` copied to `l2nx_load_template` through a temporary copy, so the template is never lost | down |
| `db-reset` | `l2nx_load` again from the template | down |

- **Seeding goes through the protocol:** accounts by the first login (profile `load-seed`), level, class, items and
  position by admin commands. The harness writes no server table and knows neither the schema nor password hashing.
- **Each account has two characters,** one for the crowds, one for the fields: level 75, a Gladiator or a Sorcerer. A
  run whose bots lack an account fails instead of creating it unmeasured.
- **With `l2nx.load.siege.castle` each account gets a third one, for the siege of that castle:** clans of 40, the most
  the main part of a clan holds, three clans in an alliance, and whole alliances on one side: the first and then one of
  `defending-every` (5) defend, the others attack, and the first clan owns the castle. With fewer than 240 load bots the
  clans are smaller, so that there is an alliance for each side. A clan is made as players make one, by invitations, so
  its load bots are in the game together; a game master's commands found it, its alliance and its registration.
  - **Defenders stand inside, attackers in a camp off the ground of the siege,** since whoever enters the game on that
    ground is sent to a town, but for a defender. The places come from the geodata (`siegePlaces`), each one reached
    from the others of its side, and the ground before the wall from the camp. Only Giran has them so far.
  - Clans have no royal guards and knights: the relation of two players is the same, the lists of members at
    an entry are shorter than in a real siege.
  - With `buffed` everybody is a noble under the buffs of its kit, and every clan is of level 8 with the skills of its
    level. The server saves effects with a character, but songs and dances only with the profile `long-buffs`.
  - **The first load bot is the marshal,** the only game master who outlives the seed: he begins the siege of a run (§5.4).
  - Seed as many load bots as the run will have: the clans go by index, and the first are defenders.
- The template holds the registration of the game server, so `l2nx.load.c621.server-id` names that one
  ([#84](https://github.com/l2nx/nx-l2/issues/84)).

## 7. Measurement and report

- **The server values come from Prometheus** (`l2nx.load.prometheus.url`, `.targets[]`), evaluated at the end of the
  window over its length (`R` ms). A run needs it and fails at once with the reason when it is not ready, a target is
  not up, or its clock is more than `max-clock-skew` (1 s) off. Without values at the end the client results are kept,
  and the gate fails criteria 1 and 2 for missing meters.
- **Counters are the exact difference** of two samples, `Δ(c)` = `(c - ((c offset Rms) or (c * 0)))`: a series that
  begins inside the window counts from 0, where `increase` would drop it. Not after a failed scrape at the start (`up`
  below 1), since `Δ` would then count the whole counter; the values are left out.
- **Maxima are capped** at the highest bucket that gained observations, since Micrometer's `_max` may hold one from up
  to two minutes before.

| Meter | Report value | PromQL (`R` ms, at the window end) |
| --- | --- | --- |
| `l2nx.engine.pass` (percentile histogram) | passes, p50, p99, max and busy share per `loop` | `sum by (loop) Δ(l2nx_engine_pass_seconds_count)`; `histogram_quantile(0.5, sum by (loop, le) Δ(l2nx_engine_pass_seconds_bucket))` and the same with `0.99`; max: `max by (loop) (max_over_time(l2nx_engine_pass_seconds_max[Rms]))` capped by `sum by (loop, le) Δ(l2nx_engine_pass_seconds_bucket)`; busy share: `sum by (loop) Δ(l2nx_engine_pass_seconds_sum)` divided by the window in seconds |
| `l2nx.engine.pass.phase` | mean per `loop` and phase | `sum by (loop, phase) Δ(l2nx_engine_pass_phase_seconds_sum) / sum by (loop, phase) Δ(l2nx_engine_pass_phase_seconds_count)` |
| `l2nx.engine.pass.over.budget`, `failures`, `timers.overdue` | count per `loop` | `sum by (loop) Δ(l2nx_engine_pass_over_budget_total)`, the same for `l2nx_engine_failures_total` and `l2nx_engine_timers_overdue_total` |
| `l2nx.engine.ownership.violations` | count per `loop` | `sum by (loop) Δ(l2nx_engine_ownership_violations_total)` |
| `l2nx.engine.inbox.depth` | max and p99 of the per-second samples | `max by (loop) (max_over_time(l2nx_engine_inbox_depth[Rms]))`; `max by (loop) (quantile_over_time(0.99, l2nx_engine_inbox_depth[Rms]))` |
| `l2nx.session.queue.depth` (percentile histogram) | p99, max | `histogram_quantile(0.99, sum by (le) Δ(l2nx_session_queue_depth_bucket))`; max: `max(max_over_time(l2nx_session_queue_depth_max[Rms]))` capped by `sum by (le) Δ(l2nx_session_queue_depth_bucket)` |
| `l2nx.session.input` (percentile histogram in profile `load`) | count, p50, p99, max per input class (`type`), all outcomes | `sum by (type) Δ(l2nx_session_input_seconds_count)`; `histogram_quantile(0.5, sum by (type, le) Δ(l2nx_session_input_seconds_bucket))` and the same with `0.99`; max: `max by (type) (max_over_time(l2nx_session_input_seconds_max[Rms]))` capped by `sum by (type, le) Δ(l2nx_session_input_seconds_bucket)` |
| `l2nx.legacy.packet` | mean per packet class (`type`) | `sum by (type) Δ(l2nx_legacy_packet_seconds_sum) / sum by (type) Δ(l2nx_legacy_packet_seconds_count)` |
| `jvm.gc.pause`, `process.cpu.usage`, `jvm.threads.live` | per job: GC p99, mean, max; CPU mean; live threads max | `histogram_quantile(0.99, sum by (job, le) Δ(jvm_gc_pause_seconds_bucket))`; `sum by (job) Δ(jvm_gc_pause_seconds_sum) / sum by (job) Δ(jvm_gc_pause_seconds_count)`; max: `max by (job) (max_over_time(jvm_gc_pause_seconds_max[Rms]))` capped by `sum by (job, le) Δ(jvm_gc_pause_seconds_bucket)`; `avg by (job) (avg_over_time(process_cpu_usage[Rms]))`; `max by (job) (max_over_time(jvm_threads_live_threads[Rms]))` |

- **Input time** (`l2nx.session.input`) runs from the enqueue on the IO thread to the end of the run, so a saturated
  loop shows even when every handler is fast. An input that replaced older ones counts from the oldest, so merging
  cannot hide a queue that backs up.
- **The profile `load` sets buckets of its own** (every 0.25 ms up to 5 ms, every 1 ms up to 50 ms): with Micrometer's,
  two neighbours near the p99 already spread like runs by 40 %. None for the phases, whose buckets would load the
  machine under test.
- **Native Linux Docker:** Prometheus cannot reach servers bound to `127.0.0.1`; they run with
  `--server.address=0.0.0.0` behind the host firewall.

**Whether a client knows those around it** (`l2nx.load.known-nearest`, off by default,
[#456](https://github.com/l2nx/nx-l2/issues/456)): once a second each load bot asks whether it has been shown the 100
and the 400 that stand nearest to it, by the places all load bots have just reported. One in a hundred may be missing.
The report holds the share of questions with yes and how long the gaps lasted, to a second. Rejected: the time until a
number of characters has been shown, since it does not say whether they are the near ones.

**A run is invalid when it does not measure the server:**

- **the generator was late:** every event loop runs a 1 ms tick (the method of jHiccup), and a p99 lag above 10 ms means
  that the generator was saturated. On Windows its 15.6 ms timers alone do that. The server's loop is not affected on
  JDK 25;
- **no bot could do what the scenario consists of** (`INTENT_NEVER_ACKNOWLEDGED`): the setup is wrong then. Bots that
  carried too much once stood still for a whole run, and its numbers looked good;
- **the crowd stood:** the server let fewer than 80 % of the walks begin (`WALKS_REFUSED`; 70 % in a fight, no limit for
  steps faster than one a second, which the server may join) or showed a weight penalty (`OVERWEIGHT`).

**Profiling is a run of its own.** Wall-clock sampling by async-profiler, since JFR's execution samples miss a thread
that waits on a socket.

**The report** (`build/load/<run>/summary.json`, `reportVersion`) holds the environment, the windows, the client and
server values and per level the same. Server lists are recorded with how many lacked the character count, which is what
shows a GS-link answering late, as the login server waits at most 500 ms.

### Two commits of the server against each other

`./gradlew :chronicles:high-five:boot:measureFights` tells what a blow and a cast cost the world loop. Two runners
differ by more than most changes, so both commits run by turns on one, the first pair is thrown away, and what is
compared is the difference within a pair.

- Six jobs with six pairs each take about 25 minutes. With 30 pairs the sum of all blows is known to about 2 %, a scene
  to 2 to 4 %; "no difference" means none above that.
- **A scene for a measurement is staged by `RecordedFight.stageForMeasuring`,** with the budgets of the server. `stage`,
  for the recorded fights, has none that ends, so that a slow machine records the same; the length of a pass there says
  nothing about a server.
- **A scene that holds its passes under the limit (`PassWatch`) leaves out the pauses of the collector.** The tests run on
  G1, whose pauses on a machine as small as that of CI are longer than a pass may take. Those of the server are of ZGC: see
  its `gc.log` and the runs of this harness.
- Targets of every kind are struck first, or the compiler has met one class of target in each place, and a call that
  costs something on a server costs nothing here.
- A change that is slower by more than its margin is not delivered as it is. So `isAlikeDead` of a player reads a field:
  looking a component up made the blow of a monster 4.2 % ± 1.9 slower.

## 8. Gate

Gated are `load-crowd-pvp` at the size N where the world loop is 50 to 70 % busy, and `load-login-storm`. The client
latency of intents is reported, not gated: the p99 of an attack is set by attack speed and does not show the server.
Steps of the lifecycle carry no timing of the game, so they are.

| # | Criterion | Threshold |
| --- | --- | --- |
| 1 | `l2nx.engine.pass` p99 over the measured phase, every loop | ≤ `pass-budget` |
| 2 | Share of passes over budget | ≤ 0.1% |
| 3 | Input time p99 (`l2nx.session.input`), every `type` | ≤ baseline × 1.10 |
| 3b | Client p99 of every lifecycle step | ≤ baseline × 1.10 |
| 4 | Timed-out intents; intents the server rejected; load bots stopped on errors | ≤ 0.5% each |
| 5 | Load bots that did not reach the final state | ≤ 0.5% |
| 6 | `l2nx.engine.ownership.violations` | 0 |

- **Five runs, the median of each criterion,** so one outlier on each side is survived; one ownership violation in any
  run is a defect. Each run has a fresh database and fresh servers. Invalid runs do not count, and with fewer than five
  valid ones the gate fails.
- **The baseline is five runs of the current build.** There is none of the legacy execution: the single writer is not
  going back. The limits of 3 and 3b are the larger of baseline × 1.10 and baseline plus a floor (1 ms, 10 ms), so a p99
  of a fraction of a millisecond cannot fail on noise. A `type` is gated from 100 inputs on, since below that its p99 is
  its maximum; one the baseline has not asks for a new baseline.
- **Criteria 1 and 2 apply to runs that end `IN_GAME`.** Stopped bots always count in 4, so a server that drops them
  fails instead of making the run invalid.
- **Only what compares is compared:** the same report version, scenario, final state, injection, protocol, timeouts and
  environment (kernel, CPU, cpusets, JVM). Otherwise the gate fails with that reason.
- **Where it runs:** one machine, Linux, servers, harness and database pinned to cores of their own. On a workstation
  the same compose runs in Docker's VM, whose vCPUs the host may move, which a baseline of the same setup absorbs. Not
  used: raising the timer resolution of Windows, which measures a platform the server does not run on.
- **E6 is accepted when `load-crowd-pvp` passes.** The first gate passed at 500 bots and failed both trust checks (§9):
  the loop was 5.5 % busy, and criterion 3 measured the timing of the game; hence input time at the size N.
- Thresholds: `l2nx.load.gate.*`. Method: [load-baseline.md](../runbooks/load-baseline.md), numbers:
  [load-baseline-log.md](../runbooks/load-baseline-log.md).

## 9. Tests and trust

- **The core is tested in virtual time** on a fake protocol with faults, so a busy machine cannot move a sample across a
  phase. A stall of 2 s of the fake server must show in the latency.
- **One test reads known quantiles back** from a real Prometheus.
- **Some tests run against the real servers** as processes of their own, from copies of their own: `CrashRunTest` (§9.1)
  and those of the task `serverTest`, which `check` runs too. The latter wait for minutes, one after another, so CI
  leaves them out of the build and plays them beside it, a lane (`-PserverTest.lane`) on a machine of its own.
  `ServerLanesTest` fails when a test with servers has no lane or a lane no job.

**Before the gate is trusted,** with every new baseline, results in `load-baseline-log.md`:

1. A real client stands in the crowd: bots are visible, walk, hit and cast.
2. Sensitivity: with a CPU quota of half its cores (`cpus` 2) the server must fail criteria 1 and 3 on measured values.
   Fewer cores alone do not slow the one world loop; a quota far below one core loses the meters, which proves nothing.
3. Repeatability: five more runs of the same build must pass. A false failure widens that threshold, with the reason
   recorded; the floor of criterion 3 is 1 ms because 0.5 ms failed such a run.

### 9.1 Crash test of items and currency

`CrashRunTest` ([#335](https://github.com/l2nx/nx-l2/issues/335)) kills the game server while bots hand items to each
other and checks that no crash loses or doubles one
([spec 003, persistence §4.3](003-engine-core/persistence.md#43-schedule-and-ordering)).

**How it sees a fault**

- **Every commit is checked, not only the kill.** A crash leaves a prefix of the commit order behind, and PostgreSQL
  hands that order out by logical decoding. A split between two commits is open for a moment, so a random kill would
  nearly always miss it. Rejected: kills alone; reading totals again and again; an audit trigger, which changes the
  timing of what is tested.
- **The laws** (`ItemLaws`): each item that does not stack is there once, with enchant, attributes and pet; of each
  stackable there is as much as was seeded. Adena only falls, by the fees of what the commit adds: exactly for freight
  and mail, by a multiple of 30 for a warehouse, where a line put in and taken out between two saves leaves only its
  fee. No item has a place on the ground while somebody holds it. In the first two rounds goods change hands in stores
  only, so what a character holds in adena and goods is worth the same after each commit: this sees a sale that commits
  apart from its payment, which totals would not.
- **The kill shows what the stream cannot:** the server starts on what is left, and the bag of every character, the
  ground, the warehouses and the mailboxes on the wire equal the rows. A client is told of a move before its save, so a
  lost move is allowed only if it is younger than the save window plus 5 s (`Journal`). A freight and a mail are told
  after their commit, so none may be missing.
- **No item leaves a bag unasked:** a bot that loses one it did not ask about within a minute fails the run. A request
  refused within that minute hides a loss from this rule.
- **The game server runs with its assertions on;** one that breaks fails the run. No round may update a row that is gone
  ([#632](https://github.com/l2nx/nx-l2/issues/632)): the next save repairs it, but somebody deleted a row its holder
  does not know of.

**What makes a fault likely**

- **In the rounds of the sieges every odd seed takes one piece of the mass work at a time** (`OnePieceAtATime`, on the class
  path as well), as with thousands around. With a handful of characters the end of a siege is one pass, and a save it
  forgets to link still comes with the rest.
- **One in four background tasks begins 40 ms late** (`LateTasks`), a decorator the test puts on the class path. On an
  idle machine a save is written before anything changes, and a writer that reads the live character instead of the
  snapshot shows only this way.
- **In three rounds a linked save takes one member at a time** (`l2nx.persistence.linked-share=0ms`), as a group of
  thousands is taken: a member not taken again after it moved something shows only so.
- **Answers that do not come** ([#350](https://github.com/l2nx/nx-l2/issues/350), round `late-commits`): a commit takes
  6 s while the server waits 3 s, so it takes the save for failed and the database commits it later. A deferred
  constraint trigger holds it. Rejected: a proxy that cuts the connection, which cannot make the commit last, and
  lasting is what brings used-up items back. The bots drop a part of a stack and take it back: the save tried again has
  nothing to write, and only the fix makes it wait. No owner who comes back may wait over 32 s.
- **A kill while the database works on a commit** (round `open-commit`): the next start has to wait for it
  (`EarlierWrites`). A mail, because it changes no row of a character; for those a start waits anyway.
- **A value the database refuses** goes from hand to hand: the row keeps the old value and has its new owner, and once
  the constraint is dropped the next save writes it.
- **Every second seed of the siege rounds runs with slow portions** (`BusyMassWork`): each piece of `MassWork` takes the whole
  share, so a kill falls into the middle of a crowd that is done piece by piece. It found a break that the plain round passed.
- **Chance decides when a way is taken, not whether:** a round keeps the list of what has not happened yet (`Duties`),
  and the kill waits until it is empty.

**What is played**

| Who | Plays | Its law |
| --- | --- | --- |
| the bots (`CrashBot`) | exchange, drop, pick up, pets, own and clan warehouse, freight, mail with payment on delivery, private stores, also offline; an exchange with an NPC | `ItemLaws` |
| | leaving in the moment an item has moved and coming back at once, on every way; an invitation to a party that ends with who leaves | the bag is the one its client saw last |
| a dwarf | a workshop, also restored, and crafts for itself; the ore nothing else uses tells the number of crafts | materials, product and price in one commit |
| `EnchantClient` | scrolls that break and blessed ones, hennas | `EnchantLaws`, `HennaLaws` |
| `DeathScenes` | one with karma dies again and again and loses one thing, which another takes | `DeathLaws`: experience, karma and the thing go together; a resurrection gives back once |
| `SmithClient` | augments weapons, enchants a skill | `SmithLaws` |
| `LootScenes` | two hunt: loot by hand and by itself, a full bag, a sweep, each way to share | `LootLaws` |
| `SubclassClient` | adds, changes and replaces subclasses | `SubclassLaws`: skills and shortcuts belong to the class at their index; the base class never changes |
| a quest | rewards a full bag | teeth and rewards are worth the same |
| a learner | skills for SP, books, the reputation of the clan; orders of knights | `LearningLaws`: what is left and what the levels cost make the beginning; prices from the datapack, not from the server |
| two at a merchant | buy, sell, take back, the last piece at once | `ShopLaws`: goods, stock, adena and the treasury make one sum |
| `AuctionScenes` | bids at the auctions of items, bids taken back, ends with a winner at home and away | `AuctionLaws`: adena and bids go together, the item goes once, to the highest bid |
| `HallScenes` | clans bid for halls of the server and of a clan, move a bid to another hall, sell their own, cancel a sale | `HallLaws`: the warehouses change by the bids, the tenth kept, the deposit and the first lease |
| the lord of a castle | the treasury, stronger gates, functions, Blood Alliances of the clan | `LordLaws`: the lord, the clan, the grower and the treasury lose what was bought and nothing else; a Blood Alliance is with the clan, in the bag or exchanged |
| a grower | buys seeds of the manor and sells crops to it; a new period begins with a start | `ManorLaws`: seeds, crops, rewards and the harvest go with the stock |
| `ClanClient` | has a clan grow ten levels, and brings it reputation for oaths, alliances, epaulettes and fame | `ClanLaws`: each level is there with all it costs, and whatever goes comes back as reputation |
| `CurseScenes` | a game master gives a cursed weapon; it falls in a death, is picked up, and ends with its holder in the game and out of it | `CurseLaws`: the weapon, its row and the curse go together, and karma and PK count are those of before |
| `MallClient` | spends the points of its account in the item mall, or coins after the last start, and adena on premium at the community board | `MallLaws`: points, pieces and the recorded purchases go together, and premium grows by the days paid for |
| `CertificateClient` | has two subclasses certified, gives the certificates for skills of its main class, and pays to have all of them cancelled | `CertificateLaws`: a certificate on record is a book or the skill the book was given for, never both or neither, and only the paid cancellation ends them, all at once |
| `DeletionScenes` | two characters are deleted with things in the bag, the warehouse and the freight and with mail both ways; one of them over a kill between the two steps of the server | `DeletionLaws`: all it owns goes in the commit of the character, what it was sent is on its way back by then, what it has sent stays |
| `LeaseScenes` | a clan hall and a fortress have a function whose fee falls due every five seconds and one the clan cannot pay, in every round | `LeaseLaws`: the fee leaves the clan warehouse in the commit with the new end of the period, once a period at most; what nobody pays goes away for nothing |
| `ErrandScenes` | a dwarf teleports for a fare, is transferred to its next class and gives coupons for weapons | `ErrandLaws`: the place with the fare, the class with the proof and the coupons, a coupon with its weapon, each in one commit |
| `RegistrationScenes` | a leader registers its clan for the siege of a fortress, another one for a war of the flags | `RegistrationLaws`: the clan is registered in the commit with its price, with the date of the siege or its flag, and stays registered |
| `NoviceScenes` | a novice gets the weapon coupons of a newbie guide, once | `NoviceLaws`: it has the coupons in the commit that says it got them |
| `SupplyScenes` | a character uses up stones, weapons, boxes and potions | `SupplyLaws`: each goes in the commit with the attribute, the crystals, the contents or the effect that came of it |
| `GiftScenes` | a character takes dimensional items that wait for it, in parts and to the last piece | `GiftLaws`: a piece is with the merchant or in the bag, in each commit |
| `AirshipScenes` | a leader summons the airship of its clan and sails off; the server goes down with it, and the next one is put away in the air | `AirshipLaws`: the stones go in the commit that says the airship is paid for, once until it is put away, and the captain is stored ashore |
| `BadgeClient` | takes the badges for a territory war, at any moment around the kill | `BadgeLaws`: either the points or what is given for them |
| `SiegeScenes` | one castle siege over four servers: a gate falls and a headquarters stands, the castle changes hands, the siege ends; a kill after each, the last one during the commit of the end | `SiegeLaws`: one end with one reward and one new date, and what has fallen stays down until then |
| `WarScenes` | one territory war over four servers: its begin, a gate, a catapult and an outpost, its end; a kill after each, the last one during the commit of the end | `TerritoryLaws`: one begin and one end, what has fallen stays down and the counters stay until then, and nothing of the war is left after it |
| `FortScenes` | one siege of a fortress and one war of the flags in a clan hall over four servers: a gate falls, a headquarters stands and a clan is out; the fortress is won, then the war runs out of time; a kill after each, two of them during the commit of an end | `FortSiegeLaws`, `FlagWarLaws`: one begin and one end, the owner changes only with it, what has fallen stays down, what stands stays until then, and who is out stays out |
| two pets | die with items; one owner is back in time, the other is not | exactly what they had before |

- Whether a character is in the game is checked in the database too, and who has no store any more stands up.
- **Both kinds of ground** (`l2nx.loot.ground.monster-loot-saved` for the drops of monsters): on either an item of a player has its place in
  the same commit, since the next start deletes one without ([#381](https://github.com/l2nx/nx-l2/issues/381)).

**It can fail,** seen without the fix or the rule in question: [#328](https://github.com/l2nx/nx-l2/issues/328),
[#40](https://github.com/l2nx/nx-l2/issues/40), [#350](https://github.com/l2nx/nx-l2/issues/350) (six seeds of six),
[#434](https://github.com/l2nx/nx-l2/issues/434), [#437](https://github.com/l2nx/nx-l2/issues/437), the move that links
a clan's warehouse, a sale paid a second later.

**Where it runs**

- The job `crash` on `main`, `gate/train*` and by hand, each round in a job of its own; `CrashRoundsTest` fails when a
  round has no job. `crash-all` by hand before a train goes to `main`: all rounds one after another on one database,
  which has then outlived every kill before, with six seeds. The rounds of the castles are not in it, as it would take
  longer than every other job: `crash-castle` plays them by hand with five more seeds. `check` leaves all of them out.
- **Every night two seeds nobody has played** (`crash-night.yml`), each round on a machine of its own. The seed is in the name of the
  job's artifact and in its log; `-Pcrash.round=<round> -Pcrash.seed=<seed>` plays it again.
- **One job builds for all of them:** `crash-classes` hands the compiled classes and every jar on as an artifact of its
  run, and the rounds play offline. Forty jobs that each downloaded for themselves were refused by Maven Central. Not
  the cache of the repository: any branch could write to it, and a job that never runs on `main` has no entry in it. A
  round that finds no artifact says so and builds everything itself. The artifact names the directories it holds
  instead of taking all of the Gradle home: anybody can download it, and Gradle keeps the key of its configuration
  cache there.
- **The end of an auction or of a period is due when a server starts:** the scene moves its time in the database while
  no server runs. The last ends are held at their commits, and the kill comes then.
- **Where a new scene goes:** a character of its own that plays beside the bots costs a round nearly nothing and goes
  into the `ground-*` rounds; a scene the bots have to come to rest for goes into `come-backs-*`. A part that takes over
  ten minutes is split.
- **A seed repeats what the bots try, not how the threads meet** (`-Pcrash.seed`), so a failure may not come back.
  `-Pcrash.round=<name>` plays one round, `-Pcrash.assertions=false` leaves the assertions off. A failed run keeps its
  commits, logs and journal as an artifact.
- The packets of the bots are numbers in the test, an exception from §1: the wire library has no records for items,
  trade and pets of High Five.

**A green run says nothing about a way no bot takes.** Not covered: safe scrolls and support items; an attribute stone
that fails, and the removal of an attribute; a scroll whose cast takes time; items with an augmentation that move; saved
effects of a pet; a craft that may fail; raids, command channels, herbs and events; cooldowns, dyes and recipes of a
class; squad skills; restocking, mercenary tickets and the shop of a pet; the body of a pet that goes while its owner is
there; the settings of a manor, mercenaries; GM commands and purges; a crash of PostgreSQL. Open steps:
[#335](https://github.com/l2nx/nx-l2/issues/335), then [#416](https://github.com/l2nx/nx-l2/issues/416).

## 10. Stages

P0 to P3.1 are delivered: the core and the gate, `load-login-storm`, `load-roam`, the fights, and gate v2 with input
time, five runs, levels and a new baseline. P4 is the page of §11.

## 11. Dev portal page

A page **Load testing** (`docs/public/{en,ru}/load-testing.md`), plain and technical, without a brand name: what the
harness does, the method, the criteria, the measured numbers with the machine they came from. Only measured numbers.

## 12. Later

- [#71](https://github.com/l2nx/nx-l2/issues/71) Load from recorded sessions
  ([execution.md §9](003-engine-core/execution.md#9-replay)), with object ids remapped on the fly.

## 10. Benchmarks

A benchmark stays only while it guards a number of a spec; one that answered a single question is deleted with the answer in the spec.
The build compiles them, and `benchmarks.yml` starts each once a night to show that it runs, without looking at a number.
