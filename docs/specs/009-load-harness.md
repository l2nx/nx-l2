# 009 — Load harness

A load harness that plays the client protocols from a separate process: load bots log in through the login server,
enter the world and play load scenarios, hundreds per process, while the harness records client-side action latency
and reads the engine meters. It is step E0 of [spec 003](003-engine-core/spec.md#6-migration) and the acceptance gate of
E6 (world partition as single writer). Issue: [#68](https://github.com/l2nx/nx-l2/issues/68).

## 1. Principles

- **Own harness on our own client stack.** No load tool speaks a stateful, encrypted, server-push binary protocol:
  Gatling has no TCP support and a custom protocol goes through its Scala internals; Locust and k6 would need the
  codecs and ciphers again in Python or JavaScript; JMeter and Tsung model request and response. Studios with such
  protocols write their own bot harness (CCP thin clients, Riot's mock clients, MY.GAMES). The harness reuses the
  Netty client and cipher primitives of `libs/network` and the packet codecs, keys and framing of the protocol artifacts
  (§3).
- **Protocol-agnostic core.** Load scenarios speak in load bot intents and observations, never in packets; a client
  adapter per protocol maps them, the client-side mirror of the server's ports and adapters
  ([spec 008 §8](008-network.md#8-ports-and-protocol-adapters)). A new protocol or chronicle adds a client adapter
  and, when its content differs, scenarios; the core, the report and the gate stay.
- **Each packet layout exists once.** Server and load bot share the wire codecs of the protocol artifacts; no
  layout is written twice and cross-checked.
- **Standard methodology:** latency from the intended send time (coordinated omission, HdrHistogram), a fixed
  population acting at a fixed rate, warm-up excluded, server meters queried from Prometheus over the measured phase
  with the PromQL a dashboard uses, repeated runs, a run invalid when the generator itself is saturated.
- **Load bots do not replace players.** They give a repeatable regression gate; real dynamics come from recorded
  sessions (§10) and play tests.

## 2. Layout

| Module                     | Holds                                                                                                                                                                                                             |
| -------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `l2-protocol-login-c621-packet` | login protocol revision c621: wire records and codecs, frame cipher, credentials block (artifact)                                                                                                                 |
| `l2-protocol-game-p267-packet` | game protocol of the High Five client (267–273): wire records and codecs (artifact)                                                                                                                               |
| `tools/load/core`          | load bot model, the `ClientProtocol` and `ServerMeterWindow` ports, action scheduler, injection profiles, latency recording, report, gate                                                                         |
| `tools/load/protocol-<id>` | client adapter of one client: wire records to intents and observations; `protocol-p557` holds the `c621` login exchange and the 557 client, `protocol-p267` adds the High Five client                                                                                    |
| `tools/load/app`           | Spring Boot command-line application: settings, load scenarios, seeding, the Prometheus client and the PromQL of the server values, the commands `run`, `gate`, `seed`, `db-create`, `db-snapshot` and `db-reset` |

`tools/load/core` depends on neither Spring nor a chronicle nor a protocol artifact; the report and the gate are pure code
there; Prometheus, `RestClient` and the commands belong to the application. Server, login server, load bots and
PostgreSQL run as separate processes.

## 3. Wire codecs

The rule is [spec 008 §8 Wire codecs](008-network.md#wire-codecs); what the load harness relies on:

- **The record is its own codec:** a client packet's `encode` and a server packet's `read` are what a load bot
  uses, next to the `decode` and `write` the server uses. A legacy packet still used by legacy code calls them too.
- **Keys and framing come with the protocol:** the `c621` artifact gives the load bot the client side of the login
  frame cipher and the credentials block encrypted with the scrambled RSA modulus from `Init`.
- **Golden tests per codec** (bytes ↔ record) serve both sides.
- **Who writes them:** `nx-gs-adapter`, which owns the protocols ([spec 008
  §8](008-network.md#published-protocol-modules)); a layout missing there waits for its release in
  `libs/protocol-p557`, shared by the server and the load bot. Combat packets stay
  legacy routes here, so their layouts are `p267` records that the legacy packets call, without migrating a slice (§10,
  P3).
- **`CharInfo`, `UserInfo` and `NpcInfo` are read by their head only.** A load bot needs the object id, the position, the dead
  flag and, for a character, the name; the rest of these layouts stays in the legacy packets until their slices migrate, because
  moving them now would add allocations to the broadcast path this harness measures. The `p267` artifact holds a
  read-only head record of each, a deliberate exception to "each layout exists once": a golden test in the server
  module feeds the bytes of the real legacy packet to the head record, so a drift fails the build. `StatusUpdate` is the
  second exception, for the same reason: `broadcastStatusUpdate` serializes per listener, so the legacy packet keeps its
  own writing and a golden test proves its bytes equal the record's.

## 4. Load bot

- **Threads:** a Netty `EventLoopGroup` sized to the cores given to the harness, on the transport `libs/network`
  resolves (native epoll on Linux, NIO elsewhere). A load bot lives on the event loop of its connection and all its
  logic runs there, so it holds no locks. Timers are the event loop's `schedule`.
- **Lifecycle:** `LOGIN_CONNECT → LOGIN_AUTH → SERVER_LIST → GAME_CONNECT → CHARACTER_SELECT → ENTERING → IN_GAME →
CLOSING → STOPPED`, the same for every protocol; `STOPPED` without a logout is a dropped connection, unless the load
  bot closed itself on reaching the final state of its load scenario (§5).
- **Lifecycle steps** are timed like intents: each state records the time spent in it, from entering it to entering
  the next. `LOGIN_CONNECT` is entered at the load bot's intended start, so a slow connect is not hidden by a late
  start (coordinated omission); the final state has no row.
- **Intents** (sent): `Login`, `SelectServer`, `CreateCharacter`, `SelectCharacter`, `EnterWorld`, `Logout` (lifecycle, P1–P2);
  `MoveTo`, `Say` (`load-roam`, P2); `Attack`, `UseSkill`, `ReviveAtRestartPoint`, `ResurrectInPlace` (P3); `AdminCommand`, `AdminTeleport` (`seed`).
- **Observations** (kept): its own object id and position (`Entered`, the echo of its own `ObjectMoved`; P2); the
  visible objects as `object id → kind, position, team, dead` (`ObjectSeen`, `ObjectGone`, `ObjectMoved` of others)
  and its own HP and MP (`StatusChanged`), alive or dead (`Died`, `Revived`), its own cast (`CastStarted`), in the model for `load-pve` and
  `load-crowd-pvp` (P3). Only what scenarios need.
- **Client duties:** what the game requires of a client and no scenario asks for stays in the adapter: `Appearing` after
  every `TeleportToLocation` (without it the server keeps the character teleporting) and a `ValidatePosition` once a
  second. The position it sends is dead-reckoned from the last move at the run speed its own `UserInfo` carries, since the server takes a client position further
  than one tick of running as the truth.
- **Decoding:** every frame is decrypted, since the XOR key rolls, but only the opcodes a scenario needs are decoded;
  with N load bots in one spot the generator receives about N² broadcasts. The harness times a frame from
  `channelRead` to its handling, so a generator slowed by inbound traffic shows in the report, not as server latency.
- **Acknowledgement:** the client adapter names the observation that confirms each intent (`MoveTo` the echo of its
  own movement, `Say` the chat echo; from P3 `Attack` the attack packet, `UseSkill` the start of the cast). It is matched
  by content (destination, target, skill id), so a late answer is not credited to the next intent of the kind; FIFO per
  kind remains for intents with no content to match, and for a `MoveTo` whose echo matches no destination, since on a
  route around an obstacle the server echoes the first node. A timed-out intent enters the latency histogram at the intent
  timeout, so a hanging tail raises p99 instead of leaving it. An intent
  without it within its timeout is recorded as a timeout. `ActionFailed` confirms nothing and rejects nothing: the
  server sends it after every click, so a refused action also ends as a timeout. A death drops the pending actions of a
  load bot, the death of a target those aimed at it.
- **Behaviour without actions:** a scenario's behaviour may have no action schedule; its load bots stay in the game
  until the ramp-down (`load-login-storm` with the final state `IN_GAME`).
- **A capability set per adapter:** the intents it expresses and the furthest lifecycle state it reaches. A run whose
  scenario needs more fails before any load bot starts; an intent a protocol cannot express is reported by the
  adapter, and a scenario skips the step or fails with that reason.
- **Identity check:** the adapter refuses, before the run, an account or password its wire format cannot carry.
- **Determinism:** one seed per run, each load bot draws from `SplittableRandom(seed, botIndex)`. Load bot inputs are
  reproducible; the order and timing of server answers are not.
- **Lifecycle deadline:** a load bot that stays in a state before its final state longer than `lifecycle-timeout` records
  a step timeout and stops on an error, so a server that never answers cannot leave it unnoticed.
- **Errors:** a packet that does not decode stops the load bot and logs the frame in hex; a dropped connection is not
  reconnected. Stopped load bots count in gate criterion 4 (§8), never in run validity.

## 5. Load scenarios

Load scenarios are Java code on a small DSL, the model of Gatling split by owner: a scenario defines the behaviour of
a load bot and the intents it needs, the injection profile comes from the run settings and the assertions from the
gate settings, so one scenario runs at any size and against any baseline. Ids carry the `load-` prefix, classes are
`<Name>LoadScenario`.

- **Injection profile:** ramp (N load bots over T), warm-up (not reported), steady (the measurement window),
  ramp-down.
- **Levels** (capacity runs): the closed model of Gatling, `incrementConcurrentUsers(increment)`, `times(count)`,
  `eachLevelLasting(duration)`, `separatedByRampsLasting(ramp)`, `startingFrom(bots)`, set by
  `l2nx.load.levels.increment`, `.count`, `.duration` and `.ramp` (default `0s`). `count` is the number of levels, the
  first included, as Gatling's `times`: level k (from 0) holds `l2nx.load.bots` + k × `increment` load bots, the first
  entering over `l2nx.load.ramp`. The levels take the place of the steady window, so `l2nx.load.steady` is not used and
  the measured phase is `STEADY`. Each level is measured like a steady window: its duration minus `l2nx.load.warm-up`,
  with its own server window and generator self-check. The report gives one row per level, and the **capacity**: the
  highest level, counting up from the first, at which the engine pass p99 of every loop is within `pass-budget` and its
  share over budget within `max-over-budget-share`, and at which the shares of timed-out intents, rejected intents
  and stopped load bots are within `max-timeout-and-error-share` and the share of load bots not at the final state
  within `max-not-at-final-state-share` (the gate settings, §8, handed to the run; intents count in the level of their
  intended time), so a server that drops load bots cannot pass a level on the fewer that remain. The capacity names
  what ended it, checked in this order: `GENERATOR` (the next level's generator lag p99 exceeded
  `max-generator-lag-p99`, or the level has no lag samples, so it is invalid), `LOAD_BOTS_FAILED` (the next level's
  intent or load bot shares are over their limits), `SERVER_METERS` (the next level has no server values),
  `PASS_BUDGET` (the next level's pass failed) or `LAST_LEVEL` (every level passed, the capacity is at least the top
  level). When the first level does not pass, the capacity has
  no load bot count, only that reason. The run itself reports no server values or server window, since one window
  would span the ramps and warm-ups between the levels; each level carries its own. A run with levels is never gated
  (§8).
- **Measured phase:** a load scenario measures either the steady window (actions of load bots already in the game)
  or the ramp (load bots arriving: every lifecycle step and arrival intent, `Login` to `EnterWorld`, of a load bot whose
  intended start lies in the ramp, however late it completes, so a ramp arrival stalled into the steady window is not
  counted there). The server meter window and the generator self-check follow the same
  phase; for the ramp they run until every load bot reached its final state or stopped.
- **Final state:** the lifecycle state at which a load bot is done and closes without an error; `IN_GAME` by default,
  where it plays until the ramp-down. A protocol must express only the lifecycle intents up to the final state.
- **Rate:** a load bot acts on a schedule (interval plus jitter from its random generator) and does not wait for the
  answer to its previous action: a fixed population, an open arrival rate inside it.

| Id                  | What it does                                                                                                                                                                                                                                                                                                                                                                                                                                                                            |
| ------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `load-login-storm`  | N logins over T seconds (the ramp, its measured phase) through login and game; time of every lifecycle step up to its final state, `IN_GAME` by default; `GAME_CONNECT` measures the login server alone; with `l2nx.load.login-storm.enters-within` the load bots log in over the ramp, wait on the server list and enter the game server within that time once the ramp is over, so the password check of the login server does not slow the rush down (the warm-up has to be long enough for all to get in)                                                                                                                                                                                                                                                                                 |
| `load-roam`         | walking routes around points, chat at a set rate                                                                                                                                                                                                                                                                                                                                                                                                                                        |
| `load-pve`          | fighting monsters in a hunting spot, target = nearest alive; without one in sight a load bot wanders to a point drawn around its own position inside the spot, and turns the other way after a move the server refused (a wall in the way gets only `ActionFailed`); a dead load bot gets up in place, as in `load-roam`: the way back from a restart point leads over slopes where the server refuses every step                                                                                                                                                       |
| `load-crowd-pvp`    | the E6 gate: N characters placed in a circle in the arena zone `colosseum_battle1` (no karma), two teams by index parity, read from the character name; each attacks the nearest enemy and casts a skill every K seconds; a dead load bot gets up in place with a Feather of Blessing, since a wall divides the arena from the restart points of the colosseum, which also keeps the crowd dense. N comes from `l2nx.load.bots` (default 100); the gate size is recorded in the runbook |
| `load-battle`       | the siege target: the crowd of `load-crowd-pvp` that also walks, changes gear, drinks potions and buffs itself (§5.1)                                                                                                                                                                                                                                                                                                                                                                   |
| `load-battle-heavy` | the same crowd at higher rates, with area skills, slows and load bots that leave and come back; its capacity is recorded, not a target (§5.1)                                                                                                                                                                                                                                                                                                                                           |
| `load-boss`         | the crowd of `load-battle` around one epic boss: a single target for everybody (§5.2)                                                                                                                                                                                                                                                                                                                                                                                                   |
| `load-gathering`    | the crowd before the fight: everybody walks every 4 s and nobody hits, the most movement a crowd makes (§5.2)                                                                                                                                                                                                                                                                                                                                                                           |
| `load-town`         | a crowd that lives in a town: most stand, `l2nx.load.town.walk-percent` of them walk and `buff-percent` cast on themselves (§5.2) |

`Attack` is sent only when a load bot has no live target: the server repeats the attack by itself, so a second click
would be acknowledged by a hit already on its way and record a false latency. `UseSkill` is the steady combat intent.
No combat intent is sent during a cast, which the load bot times by the hit time of its own `MagicSkillUse`: the server
answers an attack then with `ActionFailed` alone, so it would end as a timeout.
A load bot walks up to a target before it attacks, and measures the way with the height: a target far above or below looks
near on the map, while the server counts the height into the walk until it is within 100 units. It casts only once its attack has landed, since a cast stops the
walk up to the target.

### 5.1 `load-battle` and `load-battle-heavy`: a crowd that moves

In `load-crowd-pvp` everybody stands and fights, so most of what a siege sends is missing from it: movement, a changed
look, a changed speed, used items, skills that hit an area, players who leave and come back. Place, teams and kits are those
of `load-crowd-pvp`; the difference is what a load bot does and how often. The target of 2,500 players in one spot
is proven by two runs: `load-boss` first, then a siege in which not everybody fights at once (`load-siege`, not written yet). `load-battle` and `load-battle-heavy` only record where the limit is.

**The rates are an assumption, not measured:** no public source gives them. A capture of a real siege replaces this table.

| Action of one load bot                 | `load-battle` | `load-battle-heavy`                         | What every viewer gets                                |
| -------------------------------------- | ------------- | ------------------------------------------- | ----------------------------------------------------- |
| walks 150 to 400 units inside the ring | every 4 s     | every 2 s                                   | movement, then the walk up to the next target         |
| takes the next target                  | when it dies  | every 5 s                                   | attacks, repeated by the server                       |
| uses an offensive skill                | every 4 s     | every 2 s                                   | cast, launch, hit, HP                                 |
| of these, on an area                   | none          | every fifth                                 | the same with every target hit in one cast            |
| buffs itself                           | every 60 s    | every 60 s                                  | cast and launch                                       |
| slows an enemy                         | none          | every 10 s                                  | cast, launch, the changed speed of the target         |
| drinks a haste potion                  | every 60 s    | every 60 s                                  | item use; the new speed only the first time, the effect lasts 20 min |
| takes its boots off or puts them on    | every 60 s    | every 60 s                                  | the whole look (`CharInfo`)                           |
| leaves the world dead and comes back   | none          | every 20 min (5% of the load bots a minute) | it disappears and appears again                       |

- **Rates are intentions:** a cast, its reuse or a lack of MP delays an action. The report counts what was sent, and a
  reading of a run starts from those counts. A Sorcerer spends its MP within a minute at the heavy rates, so a load bot
  below 300 MP drinks a mana potion, at most one every 2 s: its dearest skill, the self-buff, takes 250.
- **The walk comes first** when a walk and a skill are due together: a cast of the Sorcerer takes 4 s, as long as both periods, and after it the skill would always win.
- **What a load bot gives up is no timeout:** a walk ends the pending attack and skill, a skill or another target the
  pending attack, since the server drops them too. An attack or a skill takes the place of a walk the server has refused in the middle of a hit or a cast: at an epic boss that is every sixth walk,
  as it is for a player who clicks on. The report counts them as **given up**: a server that answers late has few timeouts here and many of these, so latencies of a fight are read with this column. What a client
  waits for is measured by a probe of its own.
- **The rates are constants of the scenario,** not settings, so two reports of one id always compare.
- **Load bots do not act in step:** each draws the first moment of every periodic action from its own random generator,
  or 2,500 load bots would change boots in one pass.
- **Area and slow are the Sorcerer's** (Aura Flash, Slow): the Gladiator's area skills need charges or a polearm. A Sorcerer
  uses them twice as often, so the rates hold for the crowd as a whole.
- **Leaving and coming back:** a wall divides the arena from its restart points, so a load bot cannot walk back from there. At its
  first death after the drawn moment it waits until the server lets it leave a fight, goes to the character selection, enters
  the world again on the same spot and gets up with a Feather of Blessing. Other deaths end with the feather at once.
  It costs the server more than getting up in a town, which only moves the character: entering the world also loads it
  from the database.
- **New intents:** `UseItem(itemTemplateId)`, for which the adapter keeps the inventory (`ItemList`, `InventoryUpdate`), since the
  server takes an object id; and `LeaveWorld`, back to `CHARACTER_SELECT` on the same connection.
- **Kit:** plus boots, haste and mana potions and the Spirit Ore of Aura Flash; War Cry or Seed of Fire is the self-buff. The supplies
  last ten minutes and stay below half of what a Sorcerer can carry, since more brings a weight penalty; the weight limit of the server is the normal one. A new kit needs a new snapshot (§6), so reports of
  `load-crowd-pvp` before and after it do not compare.

### 5.2 `load-boss`: everybody hits one target

An epic boss gathers as many players as a siege (the target is 2,500 in one place), but in another shape: one creature is the target of all, has
all of them on its hate list and sends its HP to all of them, and the fighters stand around it instead of in pairs.

- **Place, kits and rates** are those of `load-battle`, without its enemies: a load bot fights monsters only, both teams together.
- **The boss has the P. Def. of Antharas (29068), 3,974, and ten times its HP,** 400 million. With the HP of Antharas it might have died within the ten minutes of a run, by two estimates that
  differ, and then nobody has a target.
- **Its area skills are the dearest moment,** not its hits: one cast works through the whole crowd in one pass, with damage, an effect and a
  broadcast for each. It has two, Curse of Antharas on everybody and Breath Attack on everybody in front, cast by the plain AI about every 20 s. No stun
  or fear: a crowd that stands still is no load. What to read: pass p99, the longest pass, and what the log of passes over the budget names.
- **Mass death is a run of its own:** with the magic attack of Antharas, 3,315 instead of 100, the breath kills hundreds in one pass, as happens on a raid. The
  template of that run is given by `L2NX_LOAD_BOSS_NPC`.
- **Also to read:** the hate list with 2,500 attackers and the HP sent to all who have the boss selected.
- **Template and spawn are files of their own** that `docker/compose.boss.yaml` mounts into the game server, so neither the datapack nor the server
  knows about them. Rejected: the script of the lair, which needs its door, waiting time and players let in; a load bot with admin rights that
  orders the casts, since a load run grants none; a boss that refills its HP, a mode of the server no player ever meets.

**`load-gathering`, the same place without a fight.** During a hit or a cast the server refuses a walk, and the next attack takes its place, so a fighting crowd walks less than its rates say.
The traffic of movement is therefore measured in a crowd that only walks, as before a siege: every load bot once in 4 s, 150 to 400 units.

**`load-town`, a crowd that lives in a town, most of it standing.** `walk-percent` of it walk and `buff-percent` cast on themselves; the defaults are an example, a run sets its own.
A walker sets a goal once in `walk-every`, 4 s by default, 150 to 400 units away; with 70 ms it is a player who walks with the keys (the client sends a goal every 45 to 95 ms), with 30 ms a client close to the packet limit of the server; a caster casts once in 4 s a skill on itself that costs little mana, so that it needs no potion. Who sits sends one packet
and then costs what a standing one does, so sitting is no role. Three runs tell the price of each: nobody moves, only the walkers, only the casters. The difference to the first,
divided by the walks or casts and by the viewers they reach, is the price of one for one viewer. With more than `near-viewers` in one place the far ones see the walks and not the casts.

### 5.3 `load-roam` and `load-pve` play in the fields

Both put every load bot into one circle (28 monsters for all of them in `load-pve`), so they measure one more crowd.
They move to the **field placement**: slot 1 of each account stands at a hunting place of the open world.

- **Places** are a resource of the harness, one line per place: its centre and the points around it a load bot walks to. The
  Gradle task `huntingPlaces` makes the file from the spawn territories of the datapack and the geodata: open world only, at
  least 4,100 units apart, so no group sees another; every point is one the server lets a character stand on and
  walk to from the centre. A run reads neither the datapack nor geodata.
- **Walks go to those points only.** A point drawn at the height of the load bot is refused on a slope, and such refusals
  hid the real timeouts.
- **Groups:** 40% of the load bots alone, 24% in pairs, 36% in parties of 5 to 9, drawn from a fixed seed. There are 632 places, enough for about 1,100 load bots; with more the later groups share a place,
  so the shares no longer hold for what a load bot sees. The shares are an
  assumption, not measured. They matter: the flush rate of a connection and the awake monsters per player follow from them.
- **What it answers:** the cost of a player outside a crowd (flushes, awake monsters and regions, `ai-think`, movement and path
  finding of monsters). It scales by groups and awake monsters, never by the number of load bots alone.

## 6. Accounts and characters

The servers under load run on their own database `l2nx_load` in the `load-db` service of the compose profile `load`,
which has its own volume and cpuset, so a run neither touches nor shares the development `l2nx-db` (Spring profile `load` of
each server: that database, connection limits raised for one address, no address ban after failed logins since every load bot shares
that address, accounts not created on login). A seeded
snapshot is kept as the template database `l2nx_load_template`, and every run starts from
`CREATE DATABASE … TEMPLATE`, so runs start from the same state and never touch other databases. The database name differs from the template's and
from the two temporary names `db-snapshot` derives from it (`<template>_new`, `<template>_old`).

| Command       | Does                                                                                                                              | Servers |
| ------------- | --------------------------------------------------------------------------------------------------------------------------------- | ------- |
| `db-create`   | an empty `l2nx_load` with the server schemas and their owners                                                                     | down    |
| `seed`        | one pass per character plan; the first makes the accounts; each sets up a character with level, class, skills, items and position | up      |
| `db-snapshot` | `l2nx_load` copied to `l2nx_load_template` through a temporary copy, so the template is never lost                                | down    |
| `db-reset`    | `l2nx_load` again from the template                                                                                               | down    |

Seeding goes through the protocol like a run: accounts are created by the login server itself on the first login
(profile `load-seed` turns that on), characters by `CharacterCreate`, and level, class, skills, items and position by
admin commands (`SendBypassBuildCmd`, the packet a client sends for `//`: `target`, `set_level`, `setclass`,
`give_all_skills`, `create_item`, `move_to`) under admin rights that only `load-seed` grants; the echo of `move_to`,
the last command, proves the others ran. The harness writes no server table and knows neither the schema nor password
hashing, and the game code itself stores the result.

Each account holds two characters, so one template serves every scenario: slot 0 stands in the circle of
`load-crowd-pvp` and both `load-battle` scenarios, slot 1 at a hunting place of `load-pve` and `load-roam` (§5.3). The kit is level 75, a Gladiator with Fatal Strike or a
Sorcerer with Prominence, alternating by pairs of indexes so that both teams get both. A run
whose load bots lack an account fails on `LoginFail` instead of creating it unmeasured. The template also holds the game
server's registration on the login server, so `l2nx.load.c621.server-id` names the server registered while seeding
(until [#84](https://github.com/l2nx/nx-l2/issues/84), a rebuilt game server registers under a new id).

## 7. Measurement and report

**Server meters:** the compose profile `load` runs Prometheus (`l2nx-prometheus` on `127.0.0.1:9090`, config
`docker/prometheus/prometheus.yml`, 30 days of retention) scraping the management ports of the game and login servers
every second as the jobs `game` and `login`. The harness finds it through `l2nx.load.prometheus.url` and
`l2nx.load.prometheus.targets[]` (`job`, as in the Prometheus config, and `metrics-url`, the server's
`/actuator/prometheus` as the harness reaches it). A `run` needs it: before any load bot starts, Prometheus must
answer `/-/ready`, its clock (`vector(time())`) must lie within `l2nx.load.prometheus.max-clock-skew` (default 1 s, one
scrape) of the harness's clock read around the query, since the harness takes the window on its own clock and
Prometheus evaluates it on the Docker VM's, every configured target's job must have an active target in
`/api/v1/targets` (its `scrapeInterval`, the longest of the job's targets, is kept for the run) and `up{job="<job>"}`
must be 1, or the run fails at once with the reason (both clock readings for a skew). A protocol states whether a
server stands behind it (`ClientProtocol.hasServer`): the `in-memory` protocol has none and reads no server meters;
`seed` reads none either. After the measured phase the harness waits up to 10 s until Prometheus has ingested a scrape
of every target at or after the window's end, then evaluates each value below through `/api/v1/query` with
`time=<window end>` and the range `R` = the window in milliseconds, the precision of `time`, so every range and
`offset` is exactly `[Rms]`. Prometheus takes each end of the window from the latest sample at or before it, so the
counted interval may begin and end up to one scrape interval before the window. These are the expressions a dashboard
over the same window uses, so the report and the dashboard agree; the window (start, end, `R`, the interval actually
queried) is in `summary.json`, so any value can be re-evaluated while Prometheus keeps the data. An answer without the
Prometheus JSON envelope (a proxy, a wrong URL) fails the query with its status and URL.

**Counters** (every `_count`, `_sum`, `_total` and `_bucket` below) are read as the exact difference between the
sample at the window's end and the sample at its start, written `Δ(c)` = `(c - ((c offset Rms) or (c * 0)))`. The
subtraction and the `or` match on the full label set, so every series is paired with its own start sample before the
`sum by`; a series registered inside the window (a loop's first failure, a new GC cause, a new legacy packet type) has no start sample and counts from 0, where `increase` would drop it. Counter resets
are not handled: the servers do not restart within a run.

**Maxima** (pass, session queue depth, GC pause) come from Micrometer's decaying `_max` gauge, which may still hold an
observation from up to two minutes before the window. The harness caps the gauge's maximum over the range at the upper
bound of the highest bucket that gained observations in the window (the smallest `le` whose `Δ` reaches that of
`+Inf`, from the bucket query in the table) and reports no maximum when the window has no observation (`Δ` of `+Inf`
is 0) or the meter has no buckets. All three meters are percentile histograms: the pass timer and the session queue
depth by their builders, `jvm.gc.pause` through `management.metrics.distribution.percentiles-histogram` in
`l2nx-defaults.yaml`.

| Meter                                                         | Report value                                                                       | PromQL (`R` ms, at the window end)                                                                                                                                                                                                                                                                                                                                                                                          |
| ------------------------------------------------------------- | ---------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `l2nx.engine.pass` (percentile histogram)                     | passes, p50, p99, max and busy share per `loop`                                    | `sum by (loop) Δ(l2nx_engine_pass_seconds_count)`; `histogram_quantile(0.5, sum by (loop, le) Δ(l2nx_engine_pass_seconds_bucket))` and the same with `0.99`; max: `max by (loop) (max_over_time(l2nx_engine_pass_seconds_max[Rms]))` capped by `sum by (loop, le) Δ(l2nx_engine_pass_seconds_bucket)`; busy share: `sum by (loop) Δ(l2nx_engine_pass_seconds_sum)` divided by the window in seconds                         |
| `l2nx.engine.pass.phase`                                      | mean per `loop` and phase                                                          | `sum by (loop, phase) Δ(l2nx_engine_pass_phase_seconds_sum) / sum by (loop, phase) Δ(l2nx_engine_pass_phase_seconds_count)`                                                                                                                                                                                                                                                                                                 |
| `l2nx.engine.pass.over.budget`, `failures`, `timers.overdue`  | count per `loop`                                                                   | `sum by (loop) Δ(l2nx_engine_pass_over_budget_total)`, the same for `l2nx_engine_failures_total` and `l2nx_engine_timers_overdue_total`                                                                                                                                                                                                                                                                                     |
| `l2nx.engine.ownership.violations`                            | count per `loop`                                                                   | `sum by (loop) Δ(l2nx_engine_ownership_violations_total)`                                                                                                                                                                                                                                                                                                                                                                   |
| `l2nx.engine.inbox.depth`                                     | max and p99 of the per-second samples                                              | `max by (loop) (max_over_time(l2nx_engine_inbox_depth[Rms]))`; `max by (loop) (quantile_over_time(0.99, l2nx_engine_inbox_depth[Rms]))`                                                                                                                                                                                                                                                                                     |
| `l2nx.session.queue.depth` (percentile histogram)             | p99, max                                                                           | `histogram_quantile(0.99, sum by (le) Δ(l2nx_session_queue_depth_bucket))`; max: `max(max_over_time(l2nx_session_queue_depth_max[Rms]))` capped by `sum by (le) Δ(l2nx_session_queue_depth_bucket)`                                                                                                                                                                                                                         |
| `l2nx.session.input` (percentile histogram in profile `load`) | count, p50, p99, max per input class (`type`), all outcomes                        | `sum by (type) Δ(l2nx_session_input_seconds_count)`; `histogram_quantile(0.5, sum by (type, le) Δ(l2nx_session_input_seconds_bucket))` and the same with `0.99`; max: `max by (type) (max_over_time(l2nx_session_input_seconds_max[Rms]))` capped by `sum by (type, le) Δ(l2nx_session_input_seconds_bucket)`                                                                                                               |
| `l2nx.legacy.packet`                                          | mean per packet class (`type`)                                                     | `sum by (type) Δ(l2nx_legacy_packet_seconds_sum) / sum by (type) Δ(l2nx_legacy_packet_seconds_count)`                                                                                                                                                                                                                                                                                                                       |
| `jvm.gc.pause`, `process.cpu.usage`, `jvm.threads.live`       | per job: GC p99, mean, max; CPU mean; live threads max                             | `histogram_quantile(0.99, sum by (job, le) Δ(jvm_gc_pause_seconds_bucket))`; `sum by (job) Δ(jvm_gc_pause_seconds_sum) / sum by (job) Δ(jvm_gc_pause_seconds_count)`; max: `max by (job) (max_over_time(jvm_gc_pause_seconds_max[Rms]))` capped by `sum by (job, le) Δ(jvm_gc_pause_seconds_bucket)`; `avg by (job) (avg_over_time(process_cpu_usage[Rms]))`; `max by (job) (max_over_time(jvm_threads_live_threads[Rms]))` |

Engine rows come from the game server only, which alone runs the loops; JVM and process rows are reported per job.

**Input time** (`l2nx.session.input`, tags `type`, `outcome`, `exception`, as on `l2nx.session.command` and
`l2nx.legacy.packet`): the time of one session input, a command or a legacy packet, server-addressed ones included,
from its enqueue on the IO thread to the end of its run, read once at the end of the run by the same `RunTimers` that
time the run. It covers the wait in the session queue and the run, on the session pool before `AUTHED` and on the
world loop after it, so a saturated loop shows as input time even when every handler is fast. An input that never
runs (discarded by the close, rejected for a missing context, or replaced by a newer coalescable input of its type)
is not recorded; a coalescable input that replaced older ones counts from the enqueue of the oldest it replaced, so
coalescing cannot hide a queue that backs up. The game server's `application-load.yaml` turns on
its percentile histogram and the service level objectives below through `management.metrics.distribution.*`, so
production keeps the plain timer:

| Meter                | Bucket bounds (`slo`)                                                              |
| -------------------- | ---------------------------------------------------------------------------------- |
| `l2nx.session.input` | 25, 50, 100, 250 and 500 µs, then every 0.25 ms up to 5 ms, every 1 ms up to 50 ms |
| `l2nx.engine.pass`   | every 0.25 ms up to 5 ms, every 1 ms up to 50 ms                                   |

Without them the default Micrometer buckets near p99 lie 0.35 ms apart at 1 to 4 ms, so two neighbouring buckets
already spread the p99 of like runs by 40%. The property matches by name prefix, so the profile `load` sets an
empty `slo` for `l2nx.engine.pass.phase`: the report reads only the mean of the phases, and their buckets would load
the machine under test.
A loop line is built from the union of the pass and failure series, so the session drain, which has no pass timer,
reports its failures with zero passes. The report also records `process_start_time_seconds` of each server.

**Grafana is not in the profile `load`:** a value of `summary.json` is checked by evaluating the same expression in
the Prometheus UI (`http://127.0.0.1:9090/query`, evaluation time = the window end).

**Native Linux Docker** (servers started on the host only, with `L2NX_PROMETHEUS_CONFIG` selecting `prometheus-host.yml`): the servers bind `127.0.0.1` (`server.address` in `l2nx-defaults.yaml`), and on native Linux
`host.docker.internal` resolves through `host-gateway` to the Docker bridge address, so Prometheus cannot reach them.
The profile works as is on Docker Desktop. On native Linux both servers run with `--server.address=0.0.0.0` (the
management ports then need the host firewall) or with the bridge address, the same address set in each target's
`metrics-url`.

**Generator self-check:** the harness measures its own event loop lag with a probe, the method of jHiccup: every
event loop runs a 1 ms fixed-rate tick through the measured phase, and the lag of a tick is its actual run time against
its schedule. A stalled loop owes every tick it missed, each with its own lag, and a tick still due when the run
closes is recorded with the lag it has so far. The probe does not depend on what load bots do, so the lag is
measured however few of them act: a server that lets no load bot in leaves the run valid and fails criterion 4. For
the same reason a run lasts through its measured phase even when every load bot stopped before it; a measured ramp
still ends once every arrival is over.
A run whose probes recorded no sample is a harness defect and fails instead of producing a report. A p99
lag above 10 ms (the default limit) marks the run invalid: the generator, not the server, was saturated. The check is
on the measured lag, not on the operating system, so a host whose timers cannot fire on time produces invalid runs by
itself: on Windows the 15.6 ms timer tick puts the generator lag p99 over the default limit, so even `in-memory` runs
come out `INVALID` there. The server's own loop is not affected on JDK 25: `LockSupport.parkNanos` of 10 to 50 ms wakes
0.3 to 0.7 ms late on Windows, while JDK 21 and 23 still round it up to the tick (measured 2026-12-21).

**A load bot that cannot act:** a run is invalid too when an intent the scenario consists of was sent, but the server let no load bot do it even once
(`INTENT_NEVER_ACKNOWLEDGED`). A scenario names what it cannot do without, the attack for a fight, and that also counts when no load bot even tried, as around a boss that is not there. A run with generator lag is not judged by this. The setup is wrong then, not the server slow: load bots carrying too much stood still for a whole run, and its numbers looked good.

**A crowd that stands more than its scenario says** makes a run invalid as well: the server let fewer than 80% of the walks begin (`WALKS_REFUSED`), or it showed a load bot a weight penalty (`OVERWEIGHT`). A fight asks for 70%, since a hit or a cast on its way refuses a walk.
Steps sent faster than one a second have no limit: the server may join them and answers the joined one only.

**Profiling:** a separate run after the gate runs, so a profiler never touches their numbers. The server
image is a JRE without `jcmd`, so the server starts with `-XX:StartFlightRecording`; async-profiler in wall-clock mode
samples every thread with the `world` thread as its own root, because JFR's execution samples miss a thread waiting on a socket, which is where JDBC on
the loop spends its time. The recordings are kept with the run.

**Report** in `build/load/<run>/`: `summary.json` (`reportVersion`, now 4, scenario, its measured phase and final state, the number of load bots that reached it, seed, N, windows, server commit, environment, client
p50, p99, p99.9 and max per intent and per lifecycle step, the server lists (`serverLists`: RequestServerList to
ServerList p50, p99 and max, and how many lists lacked the character count of the load bot's server, counted only for a load bot whose account already has a character (the login server lists no count for none); the login server
asks the game servers for the counts when the login succeeds and waits up to 500 ms from then, so the latency is shorter
than that wait and a missing count is what shows a GS-link answering late; recorded only with
`l2nx.login.show-licence` on, the default, since without `LoginOk` no RequestServerList goes out),
timeout, rejection and stopped shares, the server window
`serverWindow`, the server values above with the input time per `type`, and for a run with levels one row per level
and the capacity), an `.hgrm` per intent and per lifecycle step,
`server-metrics-<job>-start.prom` and `server-metrics-<job>-end.prom`, the text exposition of each server fetched at
the window's start and end and kept raw for a later look (the numbers come from Prometheus; a failed fetch only loses
its file), and a table on the console. When Prometheus has no scrape at or after the window's end in time, or a query
fails, the server values are left out and the window stays in `summary.json`; the gate then fails criteria 1 and 2
for missing meters instead of the run losing its client results.
The server values are also left out when any target's `up` fell below 1 or has no series from one scrape before the
window's start to its end (`min_over_time(up{job="<job>"}[(R+S)ms])`, `S` the job's scrape interval), because a
failed scrape at the start leaves a stale marker where `offset` looks for the start sample, and `Δ` would then count
the whole accumulated counter.
The wait for the window's end retries a poll only on an I/O error or a 5xx answer; a refused query ends it at once and
leaves the server values out with the cause in the log. A measured ramp that has not ended by the drain (a load bot
still arriving) leaves them out too, with a warning, since its window would run on over the drain; the client results
stay, as they count every arrival by its intended start.

**Start:** the compose profile `load` runs everything; the commands are in
[load-baseline.md](../runbooks/load-baseline.md). Prepare once: `db-create`, the servers with the profiles `load,load-seed`,
`seed`, the servers stopped, `db-snapshot`. Before every run: `db-reset` with the servers down, fresh servers with the
profile `load`, then
`docker compose --profile load run --rm harness run --l2nx.load.protocol=p267 --l2nx.load.scenario=load-crowd-pvp --l2nx.load.bots=500 --l2nx.load.seed=42`.
Always name the services: a bare `up` or `down` on the profile also recreates or removes the development `l2nx-db`. The
injection profile leaves the last load bot the ramp-down and drain time to reach its final state; a run ends as soon as
every load bot is done. `seed` writes no report.

### Two commits of the server against each other

`./gradlew :chronicles:high-five:boot:measureFights` tells what a blow and a cast cost the world loop: real characters on the booted server, time and bytes for each scene. Alone the numbers say little, since two runners differ by more
than most changes. So a change is measured in pairs: both commits by turns on one runner, the first pair thrown away, and what is compared is the difference within a pair.

- A scene for a measurement is staged by `RecordedFight.stageForMeasuring`: the budgets of the passes are those of the server. `stage`, for the recorded fights, has none that ends, so that a slow machine records the same; there a pass does
  all the work there is, and its length says nothing about a server.
- Six jobs beside one another with six pairs each, 30 pairs in all, take about 25 minutes; one job with all of them takes three hours and says the same.
- Before anything is measured, targets of every kind are struck by turns: a monster, a player, a servitor, a door. Otherwise the compiler has met one class of target in each place, and a call that costs
  something on a server costs nothing here.
- With 30 pairs the sum of all blows is known to about 2 %, a single scene to 2 to 4 %. "No difference" therefore means none above that.
- A change that is slower by more than its margin is not delivered as it is. So `isAlikeDead` of a player reads a field: looking a component up made the blow of a monster on a player 4.2 % ± 1.9 slower (2026-12-23).

## 8. Gate

The `gate` command compares the reports of a scenario with its baseline. Gated scenarios: `load-crowd-pvp` at the
gate size N, chosen so that the world loop is about 50 to 70% busy, and `load-login-storm` (its ramp measures the
login loads on the loop). The client latency of intents is reported, not gated: the p99 of `Attack` and `UseSkill`
is set by attack speed and cast time, and the server does not show in it. Lifecycle steps carry no game timing, and
the login server runs no engine session, so criterion 3b gates their client p99: its limit is the larger of
baseline × `max-step-p99-ratio` (1.10) and baseline plus `step-p99-floor` (10 ms).

| #   | Criterion                                                                   | Threshold         |
| --- | --------------------------------------------------------------------------- | ----------------- |
| 1   | `l2nx.engine.pass` p99 over the measured phase, every loop                  | ≤ `pass-budget`   |
| 2   | Share of passes over budget                                                 | ≤ 0.1%            |
| 3   | Input time p99 (`l2nx.session.input`), every `type`                         | ≤ baseline × 1.10 |
| 3b  | Client p99 of every lifecycle step                                          | ≤ baseline × 1.10 |
| 4   | Timed-out intents; intents the server rejected; load bots stopped on errors | ≤ 0.5% each       |
| 5   | Load bots that did not reach the final state                                | ≤ 0.5%            |
| 6   | `l2nx.engine.ownership.violations`                                          | 0                 |

- Criteria 1 and 2 apply to runs whose final state is `IN_GAME`: before it the engine has nothing of the load bots to
  run, so they are reported as not applicable.
- A scenario runs five times, each run its own `run` from `db-reset` with fresh server processes (server state left
  by one run, such as accounts still marked on the login server, must not leak into the next), and the gate takes the median of each criterion's per-run values, except criterion 6: one violation in any run is a defect. An invalid run does
  not count; with fewer than five valid runs the gate fails with that reason. Five, so the median survives one outlier on each
  side.
- Thresholds live in the gate settings. The baseline numbers and the method behind them are kept in
  `docs/runbooks/load-baseline.md`.
- **Baseline:** five runs of the current build, under the same validity rules, of which the gate takes the median.
  There is no legacy baseline: the single writer is not going back, so its cost against the old pools decides nothing.
  The first runs on a build become the baseline and criterion 3 is reported as not applicable for them; from then on
  criterion 3 guards against regressions. Its limit is the larger of baseline × `max-input-p99-ratio` (1.10) and
  baseline plus `input-p99-floor` (1 ms): the floor is added to the baseline, not an absolute bound, so a p99 of a
  fraction of a millisecond cannot fail on noise. All outcomes count, since a failed handler costs loop time too. A
  `type` is gated when the larger of its median input count over the baseline and over the runs reaches 100 (a run
  without it counts 0), since below that its p99 would be its maximum; a smaller one is reported, not gated. A gated
  `type` absent from every baseline run fails as a new input class, which asks for a new baseline; one absent from the
  runs fails with that reason. No input series on either side fails criterion 3 as a missing meter, unless the load bots
  stop before `IN_GAME`, where a scenario may never reach the game server and the criterion is not applicable.
- **Report version:** the gate compares `reportVersion` with the baseline's and refuses another version with the
  reason, so a baseline is retaken after a change of what the report measures. Missing server values in a report of
  the current version stay missing meters (criteria 1 to 3 fail), not an old format.
- **Levels:** a run with levels (§5) changes N inside the run and is refused with that reason.
- **Validity is about the generator only:** stopped load bots always count in criterion 4, so a server that drops them
  fails the gate instead of invalidating the run.
- **Where it runs:** one machine, Linux, the way load generators and game servers run in production. The server,
  the load harness and `load-db` are services of the compose profile `load`, each pinned to its own cores with
  `cpuset` and limited with `cpus`; the harness uses Netty's native epoll transport, whose timers fire with
  sub-millisecond precision. On a Windows or macOS workstation the same compose runs in Docker's Linux VM (WSL2 on
  Windows); there the cpusets pin VM vCPUs that the host may still move, which a baseline taken in the same setup
  absorbs. A native Windows run (`bootRun`) is for development: its timer granularity shows as generator lag and the
  self-check marks the run invalid. Raising the process timer resolution (`timeBeginPeriod`) is not used: it is
  Windows-only and measures a platform the server does not run on.
- **Same scenario only:** the gate compares reports of one scenario and final state with a baseline of the same;
  otherwise it fails with that reason and compares nothing.
- **Comparable runs only:** the report records the environment (operating system and kernel, CPU model, logical
  cores, the cpuset of each service, JVM version), and the gate fails when a report's environment, injection, protocol, intent timeout, lifecycle timeout or
  measured phase differs from the baseline's, or when a server process started before the previous run. The gate is relative to a baseline taken on the same machine; criteria 1 and 2 are absolute because the
  engine measures them itself.
- E6 is accepted when `load-crowd-pvp` passes the gate; its cutover landed on main before the gate, on the owner's
  decision. The first gate passed at 500 load bots but failed both trust checks (§9): the loop was 5.5% busy and its
  criterion 3 measured game timing, hence input time at the gate size N
  ([#68](https://github.com/l2nx/nx-l2/issues/68)).
- Thresholds (`l2nx.load.gate.*`): `runs` 5, `pass-budget`, `max-over-budget-share` 0.1%, `max-input-p99-ratio` 1.10,
  `input-p99-floor` 1 ms, `max-step-p99-ratio` 1.10, `step-p99-floor` 10 ms, `max-timeout-and-error-share` and `max-not-at-final-state-share` 0.5%.

## 9. Tests and trust

- **Codecs:** golden tests in `nx-gs-adapter`; the server module checks the legacy packets against the records (§3).
- **Client adapter:** intent → expected frame bytes; golden server frames → expected observations; every intent has
  an acknowledgement.
- **Core** on a fake `ClientProtocol` with fault injection (`FakeProtocol`, test code of `tools/load/core`: stalls,
  slow answers, rejections, decode failures, drops, refused identities) and Netty `EmbeddedEventLoop`: latency taken
  from the intended time, including a stalled fake server (a 2 s stall must show in the latency); injection profile
  phases; the invalid mark on generator lag. Whole runs (`LoadRun`) play in virtual time too: their event loops and the
  clock the run waits on are swappable, and the test runs them on one `EmbeddedEventLoop` over a Netty `MockTicker`,
  so a busy machine cannot move a sample across a phase; a stalled loop is a task that advances the ticker. The runnable `in-memory` protocol of the application
  (`InMemoryProtocol`) measures the generator's own overhead and drives the application's tests; core cannot depend
  on it, and it injects no faults.
- **Server meters:** the PromQL text of every value, the mapping of recorded `/api/v1/query` and `/api/v1/targets` answers, and one
  Testcontainers test where a real Prometheus scrapes a stub endpoint and the harness reads known quantiles back.
- **Gate:** report fixtures for pass, fail, invalid and too few runs.
- **Two tests against the real servers,** `ScenarioRunTest` here and `CrashRunTest` (§9.1): the login and game servers started
  as separate processes from their own copies of the distributions (`LocalServers`; never the servers' `test-distribution`, where their own tests run
  in parallel and would read the patched game config), PostgreSQL and Prometheus in Testcontainers. `ScenarioRunTest` seeds the characters
  itself and plays `load-roam`, `load-crowd-pvp` and `load-pve`.

**Before the gate is trusted** (with every new baseline, results in `load-baseline.md`):

1. A real client stands in the `load-crowd-pvp` spot: load bots are visible, walk, hit and cast.
2. Sensitivity: the same runs with the game server under a CPU quota of half its cores (`cpus` 2 on the same cpuset)
   must fail criteria 1 and 3 on measured values. The world loop is one thread, so fewer cores alone do not slow it; a
   quota throttles the whole process, the loop included. A quota far below one core drowns the server so that its
   meters are lost and the gate fails on missing values, which proves nothing about its thresholds. The quota is not
   part of the environment the gate compares.
3. Repeatability, an A/A gate: five more runs of the same build gated against the baseline must pass. The spread of
   single runs on a workstation is the host's speed (all phases of a slow run slow down together on fresh servers and
   data), and the gate compares medians, so the A/A gate checks exactly what matters: no failure on unchanged code. A
   false failure widens the failing threshold, recorded with the reason in `load-baseline.md`; the floor of
   criterion 3 is 1 ms because a 0.5 ms floor failed an A/A run on a 2 ms input class.

### 9.1 Crash test of items and currency

`CrashRunTest` ([#335](https://github.com/l2nx/nx-l2/issues/335)) kills the game server while bots hand items to each other,
and checks that no crash loses or doubles one ([spec 003, persistence §4.3](003-engine-core/persistence.md#43-schedule-and-ordering)).

- **Every commit is checked, not only the kill.** A crash leaves a prefix of the commit order behind, and PostgreSQL hands
  that order out by logical decoding (`test_decoding`, part of the server; `wal_level = logical` in the test container only).
  `CommitStream` stores it, `ItemLaws` checks the state after each commit. A split between two commits is open for a moment, so
  a random kill would nearly always miss it. Rejected: kills alone; reading totals again and again, which samples states;
  an audit trigger, which changes the timing of what is tested.
- **The laws:** items that do not stack are the seeded ones, each once, with their enchant level, attributes and pet;
  of each stackable template there is as much as was seeded, but for what the crafts of the commit turned into something else. Adena only falls, in each commit by the fee of what the commit adds: 1,000
  for a freight line and 100 plus 1,000 an item for a mail, exactly; at least 30 for a warehouse line and always a multiple of it, since a line put in and taken out between two
  saves leaves only its fee. Such fees without a line may add up to five lines in a run. A mail holds items
  exactly until it is settled, and payment on delivery is in the commit that hands them over. In the first two rounds two goods change hands in stores only, for a fixed price, and adena only as a payment:
  then what a character holds in adena and goods is worth the same after each commit, a warehouse fee and a craft aside. This is what sees a sale that commits
  apart from its payment; the totals would not. No item
  has a place on the ground while somebody holds it. What a start removes from the ground on purpose leaves the seed as well.
- **About one in four background tasks of the game server begins 40 ms late** (`LateTasks`), drawn from the seed: the writer builds
  the rows of a save while the game goes on, and on an idle machine it is done before anything changes. A writer that
  reads the live character instead of the snapshot shows only this way. It is a `TaskDecorator` that the test puts on the
  class path of the server; the server has no code for it.
- **In three rounds a linked save takes one member at a time** (`l2nx.persistence.linked-share=0ms`), 20 ms apart: `ground-not-saved`, `late-commits` and `ground-saved`. That is how a group of
  thousands is taken, and the groups of twelve bots are far too small for it. A member that is not taken again after it has moved something shows only this way.
- **The kills** (`destroyForcibly`) show what the stream cannot: the server starts on the state left behind, everybody logs
  in, and the bag of every character and the ground on the wire equal the rows. A client is told of a move before its save, so the
  `Journal` of what the clients saw allows a lost move only if it is younger than the save window plus 5 s. A freight and a mail are told after their
  commit, so none that was told may be missing, however recent, and every mail a bot sends is answered: sent or refused. After the last start the
  warehouses, the freight and the mailboxes on the wire equal their rows too.
- **The bots** (`CrashBot`) exchange, drop, pick up, use a pet, put into and take out of their own and their clan's warehouse,
  send freight to the second character of their account, and mail each other, with and without payment on delivery: a mail is received, returned or
  cancelled. They keep private stores that sell, sell as a package or buy, and trade in those of others. In each round three log out with an open store
  and their characters go on selling: one owner comes back before the kill, and the start puts the others back into the world, where they sell until
  their owners come. Warehouses open through the dialogs, as the server accepts no link it has not shown. Every item that does not stack has a template of its own, pet collars aside, so
  the wire, the journal and the database know it by one number. Chance decides when a way is taken, not
  whether: a round keeps the list of what has not happened yet (`Duties`), a bot with nothing to do takes one of these every other time, and the kill waits until
  the list is empty. The rounds `come-backs-*` have no list. Nor has the round with late answers; it waits for a drop and a value transaction that commit late. It starts with one mail that
  commits so late that the receiver takes its item while the server still does not know that it was sent. Every trader left in the database must be back after a start.
- **A dwarf keeps a workshop** instead of a store, with one recipe: iron ore and stems for arrows, which never fails. Nothing else uses the ore up, so what is
  missing of it tells the number of crafts, and the same commit must have the other materials gone, the arrows there and, while goods are only sold, the price
  with the crafter. It leaves and is restored like the traders, and the round with late answers waits for an order in the restored workshop. Not covered: arrows that go to
  somebody else than the customer, a craft that may fail and a masterwork.
- **The crafter also crafts for itself,** which costs no price, **and the others exchange with an NPC:** a piece of a cube and 9,000 adena for one scroll, in one commit. Nobody
  hands the piece or the scroll on, so a missing piece tells the number of exchanges, as the ore does for crafts.
- **Who leaves in the moment an item has moved** is back at once and must have exactly the bag its client saw last, in each round without late answers: after it gave
  an item and after it got one, on whatever way; both partners of an exchange; after it bought part of a stack in a store and after it put part of one into the warehouse of its clan; a character that a second client takes over right after an exchange; and one whose last save is held at its commit while
  it logs in again: it may not be in the game before that save is through. The same for
  one that sent a mail and left while the mail was at its commit: the item is out of its bag then and the receiver can take it. An owner goes with a pet that has just got two things: the pet carries them when it is
  called again. A mail is sent to one who is leaving and
  to one whose character is being loaded, and its item can be taken. Who sent freight goes over to the other character of the account and finds it there.
- **Who leaves takes an invitation to a party along,** in the round with a saved ground: the one who made it, then the one who got it. The other one is free at once, not after the
  15 seconds an invitation lasts. Then two in a party share adena that somebody dropped who has left the game, and the one who picks up the next pile logs out in that moment.
- **One character only enchants and has hennas drawn and erased** (`EnchantClient`), in each round without late answers: necklaces of +3 and more, with scrolls that break the item and with blessed ones that take its level. After each commit the
  scrolls that are gone, the levels and the crystals have to explain each other (`EnchantLaws`): no level without a scroll, no scroll that did nothing, a broken necklace gone for exactly the crystals of its level, once.
  The hennas and the dyes tell how often one was drawn and erased, and the adena that is gone has to be the fees of exactly that (`HennaLaws`).
  After a kill it has what it was told, but for the last seconds. Not covered: safe scrolls, support items, attributes and the hennas a change of the class erases.
- **One character with karma dies again and again** (`DeathScenes`), killed by a game master in each round without late answers, and always
  loses one thing. Another one takes it, or it lies there, or the dead one leaves the game first; then the game master brings the dead one
  back with all its experience. After each commit (`DeathLaws`) experience, karma and the thing have gone together, no thing is there twice or
  missing, and a resurrection gives back once what the death took. Once in each round a save of the victim is held at its commit while the
  thing is taken: whoever took it may not be stored before the death. The next server finds the victim as the kill left it, dead or alive.
- **One character augments weapons and enchants a skill** (`SmithClient`): a roll, a removal, the first step of a skill and back, one after
  another beside a blacksmith. After every commit the stones and books that are gone explain the gemstones, the adena, the SP, the augmented
  weapons and the level of the skill, whole or not at all (`SmithLaws`).
- **Two characters hunt** (`LootScenes`), alone or in a party with each way to share, monsters of the test that always leave the same: loot by
  hand and by itself, with a full bag, from a swept body, and handed on over the ground. Of what monsters left there is never less than
  before between two starts (`LootLaws`); after each turn both bags are stored as they are, and never more than all monsters together left. With
  a saved ground the first save of what lies there is held once in each round while it is taken. Not covered: raids, command channels, herbs,
  events and a second sweep of the same body.
- **One character only changes its classes** (`SubclassClient`), at a village master in each round without late answers: it adds a subclass, changes to another one and
  replaces one, every 2.5 to 6 seconds, by the links a page offers. In each class it puts down a shortcut that names the class. The laws (`SubclassLaws`) hold after every commit:
  the class in play is one it has; skills and shortcuts stored at a class index are of the class at that index; a new class has skills; level, experience and SP of the base class never change;
  the item a cardinal is given is there exactly as long as the cardinal. After a kill the classes are those it was told of, but for changes younger than the save window plus 5 s. Not covered:
  cooldowns, dyes and recipes of a class, and a class transfer.
- **A quest rewards a full bag:** a client of its own hands in 25 teeth for one of five pieces of armour, again and again in each round. An NPC does not talk to somebody
  with more than 72 slots used, so it puts things down, asks for the page, picks them up until all 80 slots are used, and takes the reward as the 81st. In every
  commit the teeth and what was given for the others are worth the same.
- **One who learns skills:** a character of its own learns for SP and books at a trainer, and at a clan master for the reputation of its clan and its own items. After every
  commit what is left and what all learned levels cost make what there was at the beginning (`LearningLaws`): for SP, for the reputation and for each kind of item. The prices are read from the
  skill trees of the datapack, not from what the server says. No stored level is ever lost. The first lesson of its class in each round is for a book while one is on offer. A lesson told longer than the save window plus 5 s before the kill is stored. After each start the client is told every stored level,
  of its own skills and of the clan's, and is refused one skill of each kind that it asks for although it has paid for it. It also has one of the four orders of knights of its clan reinforced, pressed twice after each lesson
  for the clan: the 5,000 reputation of an order are in the same sum, so they are taken once and together with the reinforcement, and none is ever lost. Not covered: squad skills and the certificates of a subclass.
- **Two deal with a merchant:** they buy, sell and take back all the time, in the rounds with a ground that is saved and with one that is not. Their clan owns the castle of the town, so a purchase changes the adena, the goods, the stock of the merchant and the
  treasury together. The merchant has a list of the test (`data/buylists/custom`), with prices that are never rounded. Then one sum stays the same after every commit (`ShopLaws`): what the two and their clan are worth, with the
  goods at half their price, and the tax the castle got, each with its factor. Only the fee of a warehouse takes something away. For goods with a limited stock, the pieces held and the stock make what there was at the beginning.
  In each of these rounds both ask for the last piece of something at once, and one gets it; one buys, and the other one sells the thing before the purchase is committed, after an exchange and after the warehouse of the clan; and a sold
  thing is taken back when its row is gone. After the kill a last piece is where the client was told, and what the two hold in the database is a bag they had at most the save window plus 5 s before. After the start the merchant shows the stored stock. Not covered: the restocking, mercenary tickets, the shop of a pet.
- **Who plays is in the game in the database, and who has left is not** once the last save has committed: after a chain of failed saves (read
  from the commit stream, for the character is back at once), while the other character of the account plays, and for all bots at the end.
- **Who has no store any more stands up,** in the rounds without late commits: a store closed one second after it opened, while its owner still
  sits down, and one that has sold out when its owner sits. The owner then takes a weapon into the hand with the first click. A bot never asks to stand up, in no round: one that sits for ten
  seconds without a store fails the run.
- **A value the database refuses** goes from hand to hand twice, in the last round: a game master enchants a weapon to a level that a constraint of the test database
  forbids, and it is traded. The row keeps the old level and has its new owner; the two traders and a third one have in the database what they have in the bag, adena too, and
  the owner of the weapon can leave and come back, then with the old level. The second time the constraint is dropped, and the next save must write the level.
  The server may log errors only about this value.
- **Two pets die with items** before the bots of the first round begin: a game master, a client of its own, kills them, and their owners log out at once. One
  owner is back while the body lies there, empties the pet, has it raised and calls it again; the other one comes when the body is gone, and the collar with it. Both must have
  exactly what they had before, on the client and in the database, the second one all of it in the bag and without the collar. A body lies for a minute instead of a day. Not covered: a body that goes while its owner is there.
- **Once with the ground not saved, once saved** (`SaveDroppedItem`). On a saved ground every dropped item must have its place in the same
  commit: the next start deletes a dropped item without one. Before the place became a part of the item
  ([#381](https://github.com/l2nx/nx-l2/issues/381)) one kill cost seven items this way.
- **One round with answers that do not come** ([#350](https://github.com/l2nx/nx-l2/issues/350)): again and again the commit of a dropped part of a stack takes 6 s, or one of a value transaction, while the
  server waits 3 s for an answer (`socketTimeout`). It takes the save for failed and goes on, and the database commits it later; the outcome of a mail is unknown
  until its key is looked up. A mail to a mailbox that a late one still locks fails and is refused.
  In the same round one sale of a restored trader commits late, and its owner logs in at that moment: the load has to wait for the last save. Once the commit of an exchange lasts so long that two more saves of both fail as well, and one of the two leaves and is back meanwhile. While that save fails, two others of its group each exchange with somebody else: all of it has to commit together. No owner who comes back in this round may wait longer than
  32 s, room for four tries of a save at the longest pause. A deferred
  constraint trigger in the test database holds the commit (`LateCommits`). Rejected: a proxy that cuts the connection, which loses the answer
  but cannot make the commit last, and lasting is what brings used-up items back. The bots of this round stand still, drop a part of
  a stack and take it back: their character is as it was, so the save tried again has nothing to write and only the fix makes it wait.
  Before this kill they stop, and once all is saved every bag must equal its rows.
  A craft, of the crafter for itself or to order, an exchange with an NPC and a lesson are late too. The first of each kind is late at once. After that at most one commit in 12 s is, whatever it stores, and each kind at most once in a minute. The first late lesson is one for a book, and it lasts so long that two more saves fail: a lesson
  for the clan joins them, and the player and the clan have to be tried again together. The learner leaves meanwhile and is back at once with every lesson it was told.
- **The server is killed while the database works on a commit** (round `open-commit`). A mail with an item stays at its commit for 40 s, the server is killed as soon as it does, and the next one starts at once, while the test touches no row.
  It has to wait for that commit (`EarlierWrites`): the sender comes back without the item, and the receiver takes it. A mail, because it changes no row of a character. For those a start waits anyway, when it marks everybody as offline.
- **A seed repeats what the bots try, not how the threads meet** (`-Pcrash.seed`), so a failure may not come back. `-Pcrash.round=late-commits` plays only the round of that name, on a database of its own. A failed run
  keeps the commits, the server logs and the journal as the artifact `crash-run-<round>` or `crash-run-seed-<n>`.
- **No round may update a row that is gone** ("has no row" in the log of the server, [#632](https://github.com/l2nx/nx-l2/issues/632)), those with late commits and a refused
  value included. The next save repairs it, but no failure explains it: somebody has deleted a row and the memory of its holder does not know.
- **It can fail:** without the fix of [#328](https://github.com/l2nx/nx-l2/issues/328) the laws break one commit before the dropped stack
  leaves `items`, and without the fix
  of [#40](https://github.com/l2nx/nx-l2/issues/40), in the days of a separate ground row, items lay on the ground and in a bag after the start. Without the
  fix of [#350](https://github.com/l2nx/nx-l2/issues/350) six seeds of six fail: what a player dropped and took back comes back by the late
  commit, or is missing from the stored bag. Without
  the move that links a character with its clan's warehouse the laws break at the first deposit. Without the save before a value transaction
  ([#434](https://github.com/l2nx/nx-l2/issues/434)) a mail takes adena that is not its fee, and with an unknown outcome taken for a failure the
  sender's bag still shows what the mail has. When the owner of a trader does not wait for its last save, or a restored trader is not registered as loaded
  ([#437](https://github.com/l2nx/nx-l2/issues/437)), the owner gets back what was sold; and a sale that is not paid, or is paid a second later, breaks
  the laws at the first commit.
- **No item leaves a bag unasked:** when the client of a bot loses an item that no bot asked for in the last minute, the run fails at its next check, in
  every round and not only at rest. The failure holds what the bots saw and asked for, and what the item log of the server says of that item. A request
  that was refused or called off within that minute hides a loss from this rule; the item laws see an item that is gone with the next commit, the journal one with a wrong holder after the kill. A failed run keeps the
  journal and the item log of its round.
- **The game server runs with its assertions on** (`-ea:app.l2nx...`), which a real one does not: they tell when the state of a loop is touched from
  another thread. One that breaks and is logged before the kill fails the run with its place, whatever else the server makes of it.
  `-Pcrash.assertions=false` leaves them off.
- **Where it runs:** the job `crash` on `main`, `gate/train*` and by hand, each round in a job of its own with a database and
  servers of its own; `CrashRoundsTest` fails when a round has no job. The job `crash-all` is started by hand before a train
  goes to `main`: all rounds one after another on one database, which has outlived every kill before the last by then, with six seeds.
  In the parts of `crash` the bots that leave in the middle of something and come back play in rounds of their own (`come-backs-*`), with a saved
  and with an unsaved ground, as these scenes follow one another and took half of a round. The characters of their own that are described above do not
  play there, only in `ground-saved` and `ground-not-saved`; `crash-all` plays all together. **Where a new scene goes:** a character of its own
  that plays beside the bots costs a round nearly nothing and goes into the `ground-*` rounds; a scene the bots have to come to rest for goes into
  `come-backs-*`. Two of those stay where they are, as they belong to one kind of ground round: the value the database refuses and the pets that
  die. A part that takes longer than ten minutes is split: the character of the round `smith` plays beside the bots as well, and has a part of its own
  because those of the `ground-*` rounds were full.
  A round that looks at restored traders and is the first one gets them by a short round before it (`traders-leave`).
  `check` leaves both out.
- **The packets of the bots are numbers in the test,** an exception from §1: the wire library has no records for items, trade and pets of
  High Five, and the protocol is not developed further.
- **A green run says nothing about a way no bot takes.** Not covered: items with
  an augmentation, pets with saved effects; whatever uses up, creates or changes an item (enchanting, fees, quests, drops of
  monsters, manor, bids), loss on death, GM commands, purges and the deletion of a character; a crash of PostgreSQL.
  Open steps: [#335](https://github.com/l2nx/nx-l2/issues/335), then [#416](https://github.com/l2nx/nx-l2/issues/416).

## 10. Stages

| #    | Delivers                                                                                                                                                                                                                                                                                                                      | Needs                    |
| ---- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------ |
| P0   | `tools/load/core`, gate, `app` on an in-memory protocol                                                                                                                                                                                                                                                                       | —                        |
| P1   | login part of `protocol-p267` (the whole `c621` exchange up to `PlayOk`); lifecycle steps, measured phase and final state in the core; the `load` profiles of the login server and the database commands; `load-login-storm` up to `GAME_CONNECT`; server meters from Prometheus (the compose profile `load` with Prometheus) | `protocols/login/c621`   |
| P2   | game part: entering the world, `load-roam`, the integration test                                                                                                                                                                                                                                                              | first `game/p267` codecs |
| P3   | combat codecs (§3), `load-pve`, `load-crowd-pvp`, the compose profile `load` gains the servers, the harness and `load-db` with cpusets, and the environment check; the trust checks, the baseline                                                                                                                             | P2                       |
| P3.1 | gate v2: input time (`l2nx.session.input`) with criterion 3 on it, five runs, histograms of the profile `load`, levels and capacity, `reportVersion`, the gate on `load-login-storm`, trust checks at the gate size, a new baseline                                                                                           | P3                       |
| P4   | dev portal page (§11)                                                                                                                                                                                                                                                                                                         | P3.1 numbers             |

## 11. Dev portal page

The load harness gets its own page **Load testing** (`docs/public/{en,ru}/load-testing.md`), plain and technical,
without a brand name: what the harness does and how to run it, the load scenarios, the method (coordinated omission,
open rate, windows, repeats, invalid runs), the gate criteria and the measured baseline and E6 numbers with the
machine and settings they came from; the Zero-Tick Engine page links to it for its numbers. The page lands with P4
and states only measured numbers.

## 12. Later

- [#71](https://github.com/l2nx/nx-l2/issues/71) Load from recorded sessions: replaying E6 input recordings
  ([execution.md §9](003-engine-core/execution.md#9-replay)) with object ids remapped on the fly.
- [#72](https://github.com/l2nx/nx-l2/issues/72) A real castle siege as a load scenario (registration, siege time,
  residence capture).
