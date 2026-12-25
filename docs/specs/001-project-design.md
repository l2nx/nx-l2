# 001 — nx-l2: project design

**Date:** 2026-10-17
**Related repos:** `nx-physics/docs/specs/001-spatial-engine.md` (spatial engine, opened by this project),
`nx-gs-adapter` (L2NX adapter, built in)

## 1. Goal

An open-source Lineage 2 server built on L2J Mobius, with the L2NX adapter built in. One repository holds every
chronicle (High Five, Essence, Interlude), the login server, the network stack and the shared libraries.

It serves three purposes:

1. **Adapter test bed.** Every adapter release is verified end to end against a live server.
2. **Ready-made build.** Anyone who wants to run a server gets one with L2NX integration out of the box.
3. **Community development.** The engine is maintained in the open, not by a single person.

**Size** (owner, 2026-12-23): 10,000 connected players, 2,600 of them fighting in one place. Characters without a client, such
as offline stores, do not count towards it, since they cost next to nothing; a capacity run has 2,500 offline stores beside the
10,000. Measurements and calculations of older date were made with 2,500 in one place. The world never stands still for any of it: no pass of the loop over 50 ms
([execution](003-engine-core/execution.md)).

Positioning follows Mobius: a reference implementation for education and research. The public test server is the
project's demo and is non-commercial.

The project home is `l2nx.dev`; it hosts the documentation only: the section `/l2/`, published from
`docs/public/{en,ru}/` of this repository whenever those pages change on `main`. The
test server site lives on a separate domain, chosen at stage 6; it is not hosted on `l2nx.dev` or `l2nx.top`.

## 2. Legal and licensing

### Licenses

The goal: a build anyone may distribute and modify in any way, closed forks included. Licenses are assigned per
file, as Mobius does it: its own files are MIT, the files inherited from L2J are GPLv3.

| Component                     | License                            | Why                                                                 |
| ----------------------------- | ---------------------------------- | ------------------------------------------------------------------- |
| New and rewritten files       | Apache 2.0                         | one license with the adapter and `nx-physics`; patent grant         |
| Mobius MIT files              | MIT                                | kept; MIT and Apache 2.0 combine freely                             |
| Mobius GPLv3 files            | GPLv3                              | cannot be relicensed; they go away only by a rewrite                |
| `nx-l2` build as a whole      | GPLv3 while any GPLv3 file remains | one GPLv3 file binds the combined work                              |
| `nx-physics`, `nx-gs-adapter` | Apache 2.0                         | any emulator can adopt them, closed ones included; GPLv3-compatible |

The Mobius HF tree imported at stage 1 (upstream commit in [`docs/provenance.md`](../provenance.md)) holds 898 GPLv3
and 1005 MIT Java files in the core, plus 924 GPLv3 and 367 MIT scripts.

**GPLv3 is pushed out, not kept** ([#1](https://github.com/l2nx/nx-l2/issues/1)):

- **`libs/*` and `engine/*` hold no GPLv3 file.** They are Apache 2.0 / MIT from the first commit and can be published
  as permissive artifacts for any emulator; the wire protocols already are, by `nx-gs-adapter`
  ([spec 008 §8](008-network.md#published-protocol-modules)). A Mobius GPLv3 file needed there is rewritten first; until
  then it stays in its chronicle. CI fails on a GPLv3 file in any of them.
- **A chronicle module turns permissive when its last GPLv3 file is rewritten.** CI prints the GPLv3 file count
  per module from the SPDX headers (§2, REUSE).
- **A conversion to the new script API is no rewrite.** The file of a script keeps the license and the copyright of its
  source. What several scripts share takes them from the scripts its logic or numbers come from, of different ones the
  stricter: one GPLv3 source makes it GPLv3. Apache 2.0 is only for what is derived from no upstream file.
- **How moved code was found, 2026-12-24:** the tree as it was imported is compared with today's Apache files, and every
  commit is followed: what is gone from a file with a Mobius header and new in an Apache file in the same commit has
  moved. Two rare traces (a statement with logic, a run of calls, a number, a message) make a file derived, one makes it
  doubtful, and a doubtful one takes the header of the source too. To be repeated before each release.
- **While GPLv3 files remain, the build is distributed under GPLv3:** anyone may distribute and modify it, with
  the source. Running a server without handing the build to anyone is not distribution and carries no obligation.
- **Inbound = outbound:** a contribution comes under the license of the file it touches, so no relicensing right
  is needed for the GPLv3 exit. Whether a CLA or a DCO enforces this is decided in [#7](https://github.com/l2nx/nx-l2/issues/7).

Mobius' "for education" wording is a fair-use argument and a project policy, not a license term. Neither GPLv3 nor
MIT restricts use, and GPLv3 §7/§10 forbid adding restrictions.

### Third-party licenses

Dependencies are permissive (Apache 2.0, MIT, BSD) with two exceptions:

- **Liquibase 5** (schema migrations, [spec 006](006-database.md)) is licensed under FSL-1.1-ALv2. Its only
  restriction, "competing use", covers products that compete with Liquibase, which a game server does not; each
  release becomes Apache 2.0 two years after it ships. FSL is not GPLv3-compatible, so the combination is unclean only
  while GPLv3 files remain in the build. The owner accepted this: the goal is replacing all Mobius code
  ([#1](https://github.com/l2nx/nx-l2/issues/1)), after which the build is permissive. Liquibase 4.x (Apache 2.0) is
  frozen; Flyway would be a second migration tool beside the L2NX platform services.
- `NOTICE` names Liquibase and its license.
- **`jakarta.annotation-api`** comes with Spring under EPL 2.0 or GPLv2 with the classpath exception, as we choose. The
  exception lets a program of any license use the library, so nothing of ours changes; whoever changes the library
  itself publishes the change.

  > 🤖 Machine decision, 2026-12-25: this exception is accepted. Not validated by a human.
- **The build checks it** (`licensee`, part of `check` of both servers): a library with another license, or with none it
  can read, fails the build. `jaxb-api`, which is not permissive either, is left out: Liquibase asks for it and uses no
  class of it. The tools of the build and the tests are not checked, nobody ships them.

### Authorship and headers

Every file carries an SPDX license identifier (`Apache-2.0`, `MIT`, `GPL-3.0-or-later` as the upstream
header states), following the [REUSE](https://reuse.software) specification. CI runs `reuse lint`: a file without
a license fails the build. The GPLv3 count per module comes from the same data.

- **Files taken from Mobius keep their Mobius header and license.** This holds even after heavy changes: both MIT
  and GPLv3 require the copyright notice to be preserved. The import inserts the SPDX identifier into the existing
  header and leaves the upstream text as is.
- **Mobius files without a header** (datapack XML/HTML, SQL, configs) are labelled `MIT`, "L2J Mobius
  contributors", in `REUSE.toml`. Basis: upstream states it is moving to MIT and that the header governs each
  file; it makes no statement for headerless files. The owner chose MIT over the conservative GPLv3 reading.
- **A substantively modified Mobius file adds an SPDX block** with `2026 L2NX contributors` and the upstream
  license identifier (CONTRIBUTING.md). Its license does not change. Mechanical changes (package rename, SPDX
  insertion, the code reformat of spec 005, the canon conversion of spec 007) add no block.
- **A file written from scratch carries only the project header, Apache 2.0.** Renaming packages or variables is
  not a rewrite. A rewrite of a GPLv3 file is done from the behaviour, not by editing the GPLv3 text.
- **`NOTICE` names the upstream:** "based on L2J Mobius", with the upstream commit the import started from.
- **Package rename is allowed:** `org.l2jmobius` becomes the package of the module the file lands in (§4), and
  the headers stay.

### Legal protection

[`LEGAL.md`](../../LEGAL.md) is the public legal notice. A disclaimer alone does not stop a takedown: a platform acts on a
formal notice. What protects the project is that the repository holds no protected third-party material, that this
can be shown quickly in a counter-notice, and that nothing about the project looks commercial.

- **Interoperability basis:** EU Directive 2009/24/EC Art. 5(3) and 6, _SAS Institute v World Programming_ (C-406/10);
  US 17 U.S.C. § 102(b), § 1201(f), _Sega v. Accolade_, _Sony v. Connectix_.
- **Non-commercial project:** the project sells nothing, takes no donations, carries no advertising. The licenses still
  allow commercial use; the project only does not encourage or support it. Educational purpose is a policy, not a
  license term.
- **Genre-neutral naming of rights holders:** the game is named only where the project cannot be described without it;
  no publisher is named, the trademark notice is generic. Same precaution as the L2NX platform legal texts.
- **Own takedown channel:** `support@l2nx.app`, subject "Notice" / "Counter-notice", the same notice elements as the
  platform's notice-and-takedown policy. Answering a rights holder directly removes only the affected material instead
  of the whole repository.
- **Provable provenance:** REUSE headers on every file, `NOTICE`, `docs/provenance.md`, the originality policy.
- **Datapack texts** are the main remaining risk: numbers, formulas and identifiers are functional data, texts may be
  protected expression ([#9](https://github.com/l2nx/nx-l2/issues/9)).
- **A mirror outside GitHub** keeps the project alive during a takedown ([#10](https://github.com/l2nx/nx-l2/issues/10)).

### Originality policy

The code base is public L2J Mobius, refactored in place. Game mechanics are checked against private reference
servers to find the best behaviour.

- No decompiled, leaked or proprietary code.
- **Reference servers are consulted for behaviour only.** What a mechanic does is re-implemented from scratch on
  top of Mobius; no code, data or structure is copied from them.
- **Own code with a single author and no L2J-derived parts may be brought in.** The first case is the Netty
  transport that becomes `libs/network` (stage 4).
- **The L2NX adapter host is written from scratch** against the `nx-gs-adapter` API (stage 5).

### Assets

The repository holds none of the following:

- the game client;
- geodata;
- baked navmesh (`.nav`, `.los`).

Tools are shipped instead, and every operator prepares data from their own client.

### Project files

| File                 | Content                                              |
| -------------------- | ---------------------------------------------------- |
| `LICENSE`            | Apache 2.0 text, verbatim; the project license       |
| `LICENSES/`          | every license text in use, REUSE layout              |
| `REUSE.toml`         | license and copyright for files without a header     |
| `NOTICE`             | upstream attribution                                 |
| `CONTRIBUTING.md`    | originality policy, inbound = outbound, header rules |
| `README.md`          | positioning, short disclaimer, contacts              |
| `LEGAL.md`           | legal notice: purpose, interoperability, takedown    |
| `SECURITY.md`        | how to report a vulnerability privately              |
| `docs/provenance.md` | upstream commit, import mapping, labelling rules     |

The MIT and GPLv3 texts land in `LICENSES/` together with the stage 1 import (`reuse download MIT
GPL-3.0-or-later`): `reuse lint` rejects a license text no file uses. `NOTICE` lands with the same import, since it
names the upstream commit.

Contributions come under the license of the file they touch (inbound = outbound). A CLA or DCO, enforced by a PR
bot, records this. The bot is not needed while only the owner and contracted developers commit; it is enabled
before the repository goes public or accepts its first external PR, whichever comes first ([#7](https://github.com/l2nx/nx-l2/issues/7)).

## 3. Repositories

| Repo            | Content                                                 | Visibility |
| --------------- | ------------------------------------------------------- | ---------- |
| `nx-l2`         | monorepo: libs, engine, login, chronicles with datapack | public     |
| `nx-physics`    | spatial engine + `navtools` / `unrtools`                | public     |
| `nx-gs-adapter` | L2NX adapter                                            | public     |

All three live in the `l2nx` GitHub organisation.

### Monorepo now, split later

`nx-l2` starts as a monorepo. Without geodata, one chronicle is roughly 0.1–0.5 GB of data, so three chronicles
make about 1 GB of working tree; contributors who need one chronicle use `git clone --filter=blob:none` plus
sparse checkout.

The reason is the shared game core: it is extracted by diffing HF and Essence (§4, stage 9), a long refactoring
that moves code across the shared ↔ chronicle boundary. Across repositories every such move would cost a release
and a bump per consumer.

A chronicle moves to its own repository `nx-l2-<chronicle>` when either holds:

- `engine/core` has gone through releases without breaking API changes after stage 9;
- the chronicle has its own maintainer.

The move is mechanical because a chronicle is one self-contained directory (§4):
`git filter-repo --subdirectory-filter chronicles/<chronicle>` keeps its history, and project dependencies on
`libs/*` and `engine/*` become dependencies on published artifacts. [#6](https://github.com/l2nx/nx-l2/issues/6).

## 4. Module layout

```
libs/                 knows no game rules; reusable by any server
  boot                app.l2nx.boot        Spring Boot auto-configuration shared by the servers
  database            app.l2nx.database    schema check, Instant/timestamptz bridge, PostgreSQL test fixtures (spec 006)
  logging             app.l2nx.logging     rate-limited log shared by servers, the network library and load bots
  network             app.l2nx.network     Netty transport (framing, pipeline, limits, server/client) over the wire codec
  password            app.l2nx.password    the Argon2id encoder of both servers and the bounded pool it runs on (spec 008 §9)
  protocol-p557       app.l2nx.protocol.game.p557.wire  records of protocol 557 its artifact lacks, until a release has them
  gslink              app.l2nx.gslink      GS-link gRPC contract (proto, stubs, secret interceptors)
  telemetry           app.l2nx.telemetry   Micrometer
engine/               Lineage 2 mechanics shared by every chronicle
  geo                 app.l2nx.engine.geo      geo query SPI (height, line of sight, move check, path) + classic geodata
  adapter             app.l2nx.engine.adapter  L2NX adapter host
  mail                app.l2nx.engine.mail     the postbox shared by the chronicles (spec 010)
  core                app.l2nx.engine.core     partition runtime (spec 003); later what HF and Essence share
login/
  server              app.l2nx.login       login logic, protocol variants, GS-link; Liquibase changelog
  boot                app.l2nx.login.boot  launcher; runtime files (config, data) in src/dist
chronicles/
  high-five/
    server            app.l2nx.highfive          the chronicle's game server
    scripts           app.l2nx.highfive.scripts  quests, NPC AI, events, handlers; Java only
    datapack                                     data/ (incl. data/scripts html/xml), config/
    boot              app.l2nx.highfive.boot     launcher; runtime files in src/dist
  essence/            app.l2nx.essence     stage 9, same four modules
  interlude/          app.l2nx.interlude   stage 10, same four modules
tools/                data preparation from the operator's own client
  load/
    core              app.l2nx.load      load harness: load bots, scenarios, latency, server meters, report, gate (spec 009)
    protocol-p267     app.l2nx.load.protocol.p267  client adapter of the High Five client: login c621, then game p267
    protocol-p557     app.l2nx.load.protocol       client adapter of the 557 client, and the login c621 exchange both use
    app               app.l2nx.load.app  command line: settings, load scenarios, run and gate commands
build-logic/          Gradle convention plugins
```

What goes where:

- **`libs/`** holds infrastructure that knows no game rules. Login and every game server use it.
- **Wire protocols and their codec** are not modules of this repository: they are the `l2-protocol-*` artifacts of
  `nx-gs-adapter`, used by the servers and the load bots alike
  ([spec 008 §8](008-network.md#published-protocol-modules)).
- **`engine/`** knows _how_: moving, seeing a target, talking to L2NX.
- **`chronicles/<chronicle>/server`** knows _what_ the chronicle is: classes, damage formulas, enchanting,
  olympiad, the chronicle's client packets. Today almost all Mobius code lands here; it moves into `engine/`
  only once the chronicles are proven identical in it.
- **`scripts`** is a delivery unit of its own (§4.1).
- **`boot`** is the assembly module: the Spring Boot application class, `application.yaml`, the distribution
  and the Docker image. A chronicle's `boot` assembles `server`, `scripts`, `datapack`, `engine/*` and `libs/*`
  into one runnable server; it is the only module that sees `server` and `scripts` together. Its distribution
  has the Mobius `dist/` layout (`./config`, `./data`), and `run` starts from the installed distribution. Runtime details:
  [spec 002](002-spring-boot-runtime.md).

Rules:

- **Dependencies point down only.** `chronicles/* → engine/* → libs/*`, `login → libs/*`. Inside a chronicle,
  `scripts → server` and `boot → server, scripts`. `engine` does not know about chronicles, `libs` does not know
  about `engine`, chronicles do not depend on each other. The Gradle module boundaries enforce this: a module
  compiles only against the modules it declares.
- **Spring, Lombok and other de-facto standards are allowed in every module,** game logic included. The code
  is not kept framework-free; wiring and the layout of the game code: [spec 003](003-engine-core/wiring-layout.md).
- **The engine provides mechanisms, the chronicle provides rules.** Formulas, classes, skills, enchanting and
  game systems belong to the chronicle. The engine exposes extension points: SPI, handler registries.
- **The engine is not extracted up front.** With HF alone, `engine/` takes `geo`, `adapter` and `core`, where
  `core` holds only the chronicle-agnostic runtime of [spec 003](003-engine-core/spec.md): partition loops, clock,
  identity, sessions, replication and persistence mechanisms. A shared game mechanic is extracted once the overlap
  is proven by comparing the Mobius trees of the chronicles, which can happen before the second chronicle lands;
  the module's spec records the comparison and every SPI method is checked against both trees. `engine/mail`
  ([spec 010](010-mail/spec.md)) is the first such module; the rest are extracted when Essence arrives.
- **A datapack lives in its chronicle's directory.** Code and data change in one commit, so they cannot drift
  apart.
- **The package follows the path.** A module's root package is listed above; a new module picks its package by
  the same rule.
- **Gradle includes chronicles by property.** `-Pchronicles=high-five,essence` limits the build; the default is
  every chronicle.

### 4.1. Scripts as a delivery unit

`scripts` is released and versioned on its own (tag `high-five-scripts/vX.Y`), with a README that lists the
quests and NPC behaviour it covers. It is meant to become a recognisable unit that other builds take.

- **Now:** scripts compile against the chronicle's `server` (`Quest`, `Npc`, `Player`, as in Mobius). Builds on
  top of `nx-l2` (forks, operator customisations) consume the artifact as is.
- **Target:** a stable script API that other emulators implement, so the scripts run outside `nx-l2`. [#5](https://github.com/l2nx/nx-l2/issues/5).
- **Release:** stage 1 builds `scripts` as a module; the separate release and its README come later ([#11](https://github.com/l2nx/nx-l2/issues/11)).
- **Cost of a compiled module:** Mobius' runtime compilation of script sources is gone; a change to script code needs a
  rebuild. An operator changes scripts through their own build or a module on top. A changed script needs a restart, as
  does every table with live objects behind it ([spec 003, execution
  §7.3](003-engine-core/execution.md#73-single-writer-outside-entity-e6)).

How the server finds scripts (`server` cannot depend on `scripts`, so discovery goes through the classpath):

- **`ScriptEngine` scans `app.l2nx.highfive.scripts` with ClassGraph** and calls the
  `public static void main(String[])` of each top-level class, sorted by name, as Mobius did after compiling.
  `handlers.MasterHandler` and `handlers.EffectMasterHandler` run first. A script is named relative to that package
  (`quests.QuestMasterHandler`). Scripts of the new API ([spec 015](015-script-api.md)) have no `main`: the scan finds
  them by their type and `ScriptLoader` creates them.
- **`config/Scripts.xml` keeps its meaning:** an excluded folder or file name matches a package segment or a
  simple class name; `include` inside an excluded folder re-admits a class.
- **Script data stays on disk** in `datapack/data/scripts/<path>/`, the path Mobius used, so `HtmCache` and the
  core are unchanged. `Quest.getPath()` derives `<path>` from the class name: the `app.l2nx.highfive.scripts.`
  prefix is cut, the dots become `/`, the class name is dropped.

## 5. Stack

| Concern  | Choice                                                                       |
| -------- | ---------------------------------------------------------------------------- |
| Java     | 25 LTS (Mobius targets 27; the imported tree compiles on 25 as is)           |
| Build    | Gradle Kotlin DSL, version catalog, no committed jars but the Gradle wrapper |
| Format   | palantir-java-format via Spotless, checked by `build`; LF (spec 005)         |
| Local DB | `compose.yaml`: database only (`l2nx-db`), servers run from Gradle           |
| Host     | Spring Boot 4.1 (spec 002)                                                   |
| Network  | Netty for every connection: client↔game, client↔login, login↔game            |
| Database | PostgreSQL 18+, Liquibase, schema per server (§5.1, spec 006)                |
| Metrics  | Micrometer, Actuator, Prometheus scrape                                      |
| Logging  | Log4j2 (async)                                                               |
| Docs     | English; the public pages on `l2nx.dev` also in Russian                      |

**Versions:** every library, image and tool takes its latest LTS line, or its latest stable release where the
project has no LTS (PostgreSQL); Renovate keeps them current. A tool whose version must equal a runtime library takes
it from the Spring Boot BOM instead of pinning its own (`protoc` and `protoc-gen-grpc-java` follow `protobuf-java`
and grpc-java), so a Boot update moves it.

**The build does not verify the checksums of its libraries** (machine decision, 2026-12-24; SonarQube S6474 and S8569 stay
open for it, they are true).

- **Attacker:** somebody who replaces a published file in Maven Central, in the Gradle Plugin Portal or in our own
  repository. With a `gradle/verification-metadata.xml` the build would stop, without it the build takes the file.
- **What others do:** of ten projects looked at, Gradle and Elasticsearch keep such a file; Spring Boot, Spring Framework,
  Kafka, Micrometer, JUnit, Caffeine, Paper and Velocity do not.
- **Why not:** the sums come from the same repository as the files, so a new version is trusted at its first download
  anyway. Every update of a library would change the file, and nobody reads a list that a command writes anew each time.
- **What stands instead:** exact versions in the catalog and the BOM, no ranges and no snapshots; repositories named in
  `settings.gradle.kts` only, and `app.l2nx` taken from ours alone, so nobody can publish it elsewhere under our name; the
  Gradle distribution checked by its SHA-256 (spec 002 §2); GitHub Actions of others pinned by commit.
- **Our own docs workflow is called by `@main`, not by commit:** it runs a script of that repository's main with the publishing
  key, so whoever can write there changes the script, and a pinned workflow beside a newer script would only break.
- **To look at again** when a library we use is replaced after its release, or when others ship builds of this server.

### 5.1. Database

The database is chosen by what a game server needs from it, not by what Mobius was written for. Game state lives
in the JVM; the database persists it: a character is loaded at login, its changes are written back, and the data
must survive a crash. Analytics is not its job: the platform receives the data through the adapter.

The load, measured on a production snapshot of a large L2J-derived server (57k characters over its lifetime):

- **Small.** About 0.7 GB and 13M rows; the whole database fits in memory.
- **Many small writes.** A synchronous UPDATE per item change, upserts of character and quest variables, a periodic
  autosave of the whole character, DELETE + INSERT pairs for skills and shortcuts. Reads happen mostly at login and
  at boot.
- **Low concurrency.** A pool of 30 connections.
- **The main risk is a lost or duplicated item.** The imported code uses no transactions; character saves and item
  transfers become atomic as the code is reworked.

**PostgreSQL** fits this best:

- **Integrity in the schema:** CHECK and foreign keys, strict types with no silent truncation, partial unique
  indexes. Case-insensitive character and account names become a real UNIQUE constraint (`citext` or a
  nondeterministic collation); today they rely on the table collation alone.
- **Durability per transaction:** an item transfer commits synchronously, a routine autosave with
  `SET LOCAL synchronous_commit = off`. InnoDB only has a global setting.
- **Transactional DDL:** a failed Liquibase migration rolls back whole, instead of leaving an operator's server
  with a half-applied schema.
- **`jsonb` and arrays** for the structured values the imported schema keeps as strings.
- **Logical replication** (pgoutput) for change capture.

The case for InnoDB is cheap in-place UPDATEs and a clustered primary key. A PostgreSQL UPDATE writes a new row
version that vacuum later reclaims, and its indexes are rewritten when an indexed column changes. At this size
(everything in memory) and write rate the difference does not matter; `fillfactor` and autovacuum settings cover
the hot tables (`items`, character variables).

Rejected: SQLite (login and several game servers share one database), distributed SQL such as CockroachDB or
YugabyteDB (a network round trip on every write, nothing to gain at this size), key-value stores (no schema, no
constraints).

## 6. L2NX integration

Design: [spec 013](013-l2nx-adapter.md).

- **`engine/adapter` will host the adapter:** lifecycle, settings, connections, commands and events. The module is
  designed and does not exist yet.
- **A chronicle supplies only chronicle data through an SPI:** class and item mapping, hook points.
- **Integration is active only when it is enabled with platform credentials.** Without them the server runs as a
  plain emulator.
- **The engine tracks the latest adapter release.** An adapter release triggers:
  1. a bump in `nx-l2`;
  2. a build;
  3. a test server rollout;
  4. the adapter e2e suite.

## 7. Spatial engine

`engine/geo` (`app.l2nx.engine.geo`) answers geometry questions of the world: height, line of sight, move check,
furthest reachable point, path. Game code asks the SPI and never a cell or a mesh.

- **`GeoEngine` is the query SPI,** in world coordinates and with the instance as a required argument, so a check can
  no longer forget the doors of an instance ([#309](https://github.com/l2nx/nx-l2/issues/309)). Arguments are plain
  `int`s: line of sight runs on the hot path of combat and AI.
- **Doors and fences reach it through the port `Obstacles`,** which the chronicle implements. They are live game state,
  and an implementation of the SPI stays free of game types.
- **Pathfinding is a capability of the engine,** not a setting callers read: an engine without geodata has none, and
  loading no longer rewrites the configuration. The engine takes its settings at server start and keeps them:
  `//reload config` does not change a running engine.
- **A path search answers for an unreachable target too:** the walk to the reachable place nearest to it, by distance in
  all three axes and then by the shorter walk, and says that it ends short (`GeoPath.complete`). A monster in pursuit
  (an attackable whose intention is attack or cast) uses it so; `Creature` asks `Routes` of the
  slice `movement` for the way, and the first row that fits decides:

  | The way to the target                                                  | Where it walks                                                          | When it decides again                            |
  | ---------------------------------------------------------------------- | ----------------------------------------------------------------------- | ------------------------------------------------ |
  | In water, or in flight                                                 | Straight, without geodata                                               | With every move order                            |
  | Open up to the wanted distance                                         | Straight; a target it sees is followed by the client (`MoveToPawn`)     | With every move order                            |
  | Farther than `GeoEngine.longestPath` on one axis                       | As far as the straight way is open                                      | On arrival, or when the target moved             |
  | A path to the target                                                   | Along it, to the first turn within the wanted distance or to the point that far before the target | When the target leaves its cell or its height |
  | A path that a closed door or a fence crosses, or no path but a nearer place | Up to the door by its own body if that is nearer, or to that place | On arrival, or when the target moved             |
  | Nowhere nearer from here                                               | It stands. A cast ends, an attack stays until its timeout, which every hit it takes renews | When either of them moved, or the door opened |

  - Open means that the straight way ends less than 30 units short, unless the monster would have to stand there out of
    range. It counts terrain only: a monster in pursuit does not climb straight to a target it sees above or below.
  - On a path the client gets the place of each turn (`MoveToLocation`), never the target.
  - The search goes to the target itself: the point the wanted distance leaves before it can lie on a crate or in a ditch
    while the target can be reached. Without line of sight the wanted distance is 0.
  - A creature remembers its last search, so one place and one goal are searched once. The search knows no doors: a
    monster in pursuit and a summon ([#396](https://github.com/l2nx/nx-l2/issues/396)) ask about them at every order and
    every turn, all but the door they attack. A summon that stands in the thickness of a door, a castle wall it attacked
    or a gate that closed around it, may leave it on its own side, not through the middle. Neither looks for another way
    around a closed one. A player and a summon also look at the step they are about to take, so a door that closes before
    them stops them, on a path as well. Cut off by a door a summon ends its attack and goes back to its owner. Other
    walks do not ask: a monster on its way home would wait at the door for ever.
  - **A search steps to all eight sides** ([#829](https://github.com/l2nx/nx-l2/issues/829)), across a corner only where a walk may: both cells beside the step let it by. Its guess of the
    way that is left takes the cheapest step there is, so the way it finds is the cheapest one. It stepped to four sides and guessed for eight before, looked at too many cells and gave up on goals that
    can be reached: of 3,041 clicks with something in between, around castles and hunting places, it found a way for 1,168 and now for 1,910. Rejected: four sides with the right guess, 1,797 ways, but
    4 % longer than before on average and one in four by more than 5 %, since of many equally cheap ways it takes one with a right angle.
  - **Whoever strikes a door goes to the place before it** (`ClosedDoor.placeBefore`) when the straight way there is open; otherwise it looks for a way to the door itself. Of a gate of two wings each covers
    a part of the other, so on the way to the place of one a summon stands before the other, too far to strike.
  - **A way ends before the door that cuts it,** by the body of the creature, on its first part too. The place is found by halving that part, at most ten questions about doors. It ended at the last turn
    before the door, and without a turn there the monster did not go at all.
  - **A way, each step on it and the straightening of its turns ask about the same cells,** those of the true line from the
    exact place, for about 13 % more a step. Checked by one set of cells and walked by another, a way was promised and then torn.
  - **A monster no player is near walks without geodata,** except one that a script has marked sleepless, since it leads it
    through a dungeon. Any monster asks when its way rises.
  - Any other walk without a path (home, a route, a script) goes straight to its end, so nothing waits for it forever.
  - It replaces a grid of searches every 500 units around the target. Measured on all 207 tiles, 2,554 pursuits without a
    path: 13.6 searches a pursuit on average and up to 37 became one; the longest took 165 ms of the world loop and takes
    19 ms now; the distance left to the target fell from 1,228 to 741 units on average.
  - In 2% of the pursuits the monster stops farther away than with the grid, by 170 units in the median: the grid found
    a detour outside the area of one search. Accepted. A search expands at most 7,000 nodes; 14,000 and 28,000 leave the
    same 2% and take longer.
  - A walk of a player that no search has planned (farther than `GeoEngine.longestPath`, with the arrow keys, out of
    water) asks the geodata about every step. A step costs 0.2 µs, 0.4% of the world loop with 1,000 such walkers.
  - **A swimmer goes straight, and over whatever lies under water** (`GeoEngine.swim`, [#620](https://github.com/l2nx/nx-l2/issues/620)).
    Where the bed or a closed side of a cell bars the way, he first rises along it at the speed of a swim: above his goal
    too, but not above the surface nor into a deck. Ashore he climbs what a walker climbs in one step, so a quay holds
    him. A closed side holds him in a room, that is under a roof, and in shallow water; in open water it does not,
    since the geodata does not say how high a fence is and he was let over it from 40 above it before.
    Of 60,000 clicks on a steep sea bed, up to 200 units far, the rule before (no higher than the goal, held by closed
    sides at the bottom) refused 984 and ended 5,028 short. Now it is 8 and 56. Rejected: rise, but let closed sides
    hold him at the bottom. That refuses 816 and ends 4,223 short, nearly all at a closed side between two cells of about
    one height, on the slopes of an open sea.
  - **Where a player stands.** After a click the server walks him and the client follows; a client that has drifted away
    is told his place. With the arrow keys the client goes ahead, as far as he can have walked since the last place the
    server took over (`ReportedPlaces`): an allowance that grows with the time and his speed, up to 2 s of walking, so a
    late line and a late pass of the server both pass as a walk.
  - **Steps that wait together keep their places.** With a key held down the client sends a step every 45 to 95 ms. The
    commands of a player that wait for a pass run as one ([execution.md §3](003-engine-core/execution.md)); a step by the
    keys keeps the places of up to 20 before it, and the terrain is asked about each part of the way. The straight line
    to the last place would lead through the corner he has walked round, and send him back for it. More than 20 run as
    two commands. Twenty parts of a walk cost 1.4 µs, the same way in one 0.9 µs. A step and a click never run as one.
  - **A boarding that comes to nothing** leaves him on the pier for the server, while the side of the boat has often
    dropped his client into the water. It says where it is by the next click, or once it has been told that it is ashore.
    The first place it names then is taken over and ends the boarding: by the boat, no farther than it can have walked
    since it set out, with nothing between.
  - Searches a player causes, his summon's included, are limited in number. Over the limit he walks straight as far as he
    can.
- **The default implementation is classic L2J geodata:** `Geodata` holds the cells of the `.l2j` files;
  `ClassicGeoEngine` answers the queries over it. Geodata files are downloaded separately, as with Mobius. Without a
  file every direction is open and the height is the one asked for.
- **The cells lie outside the heap,** each tile in one `MemorySegment`. A full set of 207 tiles has 13.6 million blocks,
  two thirds of them flat; as an object for each block they took 1.2 GB of heap that never changes. Equal blocks of a
  tile share their values.
  - **The segments count against `-XX:MaxDirectMemorySize`,** as segments of `Arena.ofAuto` do and
    those of other arenas do not. When they do not fit, the start fails and says how much they need. Their size is the
    gauge `l2nx.geodata.memory.used`.
  - **A segment is never written.** An edit or a reload builds a new one and swaps it; the old one is freed by the
    collector once nobody reads it (`Arena.ofAuto`). So the editor works on a running engine. Only the world loop reads
    the cells today; other threads would need the swap published to them. An edit copies the whole tile, up to 30 MB, on
    the world loop, and may wait half a second for a collection when direct memory runs short: that is for a game master
    at work on the geodata, not for a server full of players. When the JDK cannot free enough in
    time the edit fails, not the server.
  - Rejected: arrays on the heap. The garbage collector would still count them, and G1 rounds each up to whole regions,
    which ate most of the gain. Rejected: mapping the files. A page that is not in memory would be read from the disk in
    the middle of a pass of the world loop.
- **The geodata editor of the admin commands works on `Geodata`,** not on the SPI: cells exist only in this
  implementation.
- **One engine per server, reached through a static bridge** by legacy code until its callers are beans
  ([#41](https://github.com/l2nx/nx-l2/issues/41)). The bridge carries the rules that need game types: what is always
  visible (doors, artefacts), and that objects in different instances never see each other.
- **`nx-physics` is the second implementation.** Its model (actor, position, speed, decision) is already
  game-agnostic. The navmesh is baked by the server operator with `navtools` from their own client. It covers single
  zones and has no line of sight, so it complements classic geodata where a mesh is loaded and does not replace it.
- **Movement is a second SPI, not part of this one.** The mover lives in `Creature` and moves to deadlines and periodic
  systems first ([spec 003 E7](003-engine-core/spec.md#6-migration)).

Rejected: one SPI for queries and movement (the callers differ, and movement keeps state per actor); cell coordinates
in the SPI (a mesh has none); passing doors as arguments of every query (every caller would repeat the lookup).

## 8. Login and multi-protocol

### Login

- **One login server for every chronicle.** Accounts are shared. Each client sees only the game servers of its own
  chronicle in the server list.
- **One port per login protocol variant.** On the login connection the server speaks first (`Init` with the RSA
  key and Blowfish), so the client version is unknown at that point. Each listening port is bound to one variant
  and its codec; the client or launcher points at its port. There is no detection heuristic, and the server-list
  filter follows from the port.
- **Layout inside `login/server`:** `protocol/<variant>/` (handshake, decoder, a handler per client packet) next to
  the shared domain: accounts, bans, sessions, GS-link. The variant's wire records and cipher come from its protocol
  artifact.
- **GS-link login↔game** runs on gRPC ([spec 008 §10](008-network.md#10-gs-link)) and is the same for every
  chronicle. A game server reports its chronicle when it registers.

### Game server

Inside a chronicle, the protocol adapter is selected by the client protocol version: the client speaks first
(`ProtocolVersion`), so the choice is deterministic. The game takes commands and emits view events through ports; an
adapter in `server/.../network/protocol/<id>/`, named by the client protocol version (`p267`), maps packets to them and back, so the game stays one and only the
clients differ ([spec 008 §8](008-network.md#8-ports-and-protocol-adapters)). The port framework and the High Five
adapter come with stage 4; the client protocol 557 replaces it as the target client (stage 8).

### Edge gateway

An edge gateway (the client wire terminated in a separate process, the game runtime headless behind S2S) is not
part of the layout. If it is needed, it becomes a top-level
`edge/` directory. [#4](https://github.com/l2nx/nx-l2/issues/4).

## 9. Test server

The test server:

- runs on our infrastructure (Komodo), as a separate stack;
- is protected by SAC anti-cheat;
- is non-commercial: no donations, no item sales, no advertising, no links to commercial servers;
- has its own site on a separate domain, with rules and the `LEGAL.md` disclaimer; it uses no publisher's name,
  trademark or artwork;
- limits registration (invites or a capped list) so it stays a test bed, not a game service;
- may wipe characters on releases;
- is deployed by chronicle tag, and the adapter e2e suite runs against it.

## 10. Upstream

- **[`docs/provenance.md`](../provenance.md)** records the Mobius commit the import started from, the path
  mapping, what was stripped and the labelling rules.
- **Upstream fixes are ported by hand** (cherry-pick with adaptation) once the structure diverges. This is the
  accepted cost of the fork.

## 11. Stages

Every stage ends with a server that builds and a client that logs in and plays. No stage breaks the game.

| #   | Stage                                                                           | Done when                                                                                                                               |
| --- | ------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------- |
| 0   | Repository and legal                                                            | `LICENSE`, `NOTICE`, `CONTRIBUTING.md`, README disclaimer                                                                               |
| 1   | Import HF with history (`git filter-repo` of Mobius), Gradle build              | server starts locally, an HF client logs in and plays                                                                                   |
| 2   | Spring Boot runtime ([spec 002](002-spring-boot-runtime.md))                    | Spring Boot hosts both servers, Actuator and metrics, graceful shutdown, boot smoke tests in CI                                         |
| 3   | PostgreSQL (§5.1)                                                               | Liquibase baseline written for PostgreSQL, the SQL ported and covered by Testcontainers tests                                           |
| 4   | Netty network                                                                   | own Netty transport in `libs/network`, all three connections, protocol ports ([spec 008](008-network.md))                               |
| 5   | L2NX built in ([#13](https://github.com/l2nx/nx-l2/issues/13))                  | latest adapter, commands and events work                                                                                                |
| 6   | Public test server                                                              | public access, adapter e2e in CI                                                                                                        |
| 7   | Geo SPI + open `nx-physics`                                                     | two implementations, movement on navmesh                                                                                                |
| 8   | HF multi-protocol                                                               | the game is played with the 557 client; built along with E8 and E10 ([spec 008 §8](008-network.md#two-clients-p557-and-p267)) |
| 9   | Essence + shared core extraction ([#2](https://github.com/l2nx/nx-l2/issues/2)) | second chronicle; `engine/` grows by real overlap                                                                                       |
| 10  | Interlude ([#3](https://github.com/l2nx/nx-l2/issues/3))                        | third chronicle                                                                                                                         |

Stage 1 lands the Mobius tree directly in the §4 layout and the `app.l2nx.*` packages: `git filter-repo` rewrites
both historical HF paths of Mobius into the target paths, so file history runs unbroken from 2016 without
`--follow`. Mapping and stripped files: [`docs/provenance.md`](../provenance.md).

Stage 3 replaced the schema in one step: the Liquibase baseline was written for PostgreSQL rather than ported from
the imported MySQL DDL, with UUIDv7 keys and wire handles allocated on load
([spec 003, identity](003-engine-core/persistence.md#1-persistent-identity)); schemas, migrations, static data and
repositories are in [spec 006](006-database.md). The adapter's change capture reads only MySQL and MariaDB today; its
PostgreSQL path ([#13](https://github.com/l2nx/nx-l2/issues/13)) is needed before stage 5.

A stage updates the living docs (this spec, `docs/provenance.md`, README). A new spec is created only for a
feature with its own lifecycle.

## 12. Defaults taken without explicit confirmation

These are recommendations from the design discussion. Each one can be overridden before stage 0.

1. **Host:** Spring Boot.

## 13. Deferred

- Pushing GPLv3 out of the build — [#1](https://github.com/l2nx/nx-l2/issues/1).
- Essence chronicle and shared core extraction — [#2](https://github.com/l2nx/nx-l2/issues/2).
- Interlude chronicle — [#3](https://github.com/l2nx/nx-l2/issues/3).
- Edge gateway / horizontal scale-out — [#4](https://github.com/l2nx/nx-l2/issues/4).
- Stable script API for other emulators — [#5](https://github.com/l2nx/nx-l2/issues/5).
- Moving a chronicle into its own repository — [#6](https://github.com/l2nx/nx-l2/issues/6).
- Datapack text review — [#9](https://github.com/l2nx/nx-l2/issues/9).
- Repository mirror outside GitHub — [#10](https://github.com/l2nx/nx-l2/issues/10).
- CLA or DCO enforcement before external contributions — [#7](https://github.com/l2nx/nx-l2/issues/7).
- Separate release of the High Five scripts — [#11](https://github.com/l2nx/nx-l2/issues/11).
- PostgreSQL in the adapter's change capture — [#13](https://github.com/l2nx/nx-l2/issues/13).
