# nx-l2

Open-source Lineage 2 server: public L2J Mobius refactored in place. Docs are English throughout.

## Principle

**Minimum custom code, maximum reuse of industry standards.** Before writing infrastructure (host, config, logging,
metrics, health, persistence, migrations, tests), take the framework default or the established library and its
conventions as is: Spring Boot defaults, standard Actuator endpoints and Micrometer meter names, Log4j2, Liquibase,
Testcontainers. Custom code only for what is specific to Lineage 2. A departure from a standard is a decision
recorded in the spec with its reason, not a silent choice.

## Invariants

- **The world never stands still.** This is what the rewrite is for: no pass of the world loop takes longer than 50 ms
  (`pass-budget`), with 2,500 players in one place as well. Work that grows with the crowd (a teleport of many, the start
  and the end of a siege, a view that fills, a broadcast about everybody) goes in portions with a budget of their own.
  A longer pass is a bug, whatever caused it and however rare it is. Design:
  [spec 003, execution §8](docs/specs/003-engine-core/execution.md#8-budget-and-metrics).
- **Game code never reads the system clock or a global random generator.** Legacy code uses
  `app.l2nx.highfive.clock.ClockBridge` (game time vs wall-clock time per mechanic); an ArchUnit test in
  `chronicles/high-five/boot` enforces it. Design: [spec 003, execution](docs/specs/003-engine-core/execution.md).
- **Game code starts no threads of its own:** game work runs on the world loop (`WorldPartition`), work without game
  state goes to `BackgroundTasks`; no `Timer`, thread, executor, `*Async` future or parallel stream, since any other
  thread is a second writer and a timer thread dies silently on the first exception. Nor does it block: no `sleep`,
  `wait`, `join`, `park`, latch or future wait, since a blocked task freezes the whole world; a pause is a loop timer. The only exceptions are the
  static data parse pool (`IXmlReader`) and the `partition` bridges (ArchUnit `ScheduledWorkRules`, same module).
- **Game code reads no file while the world runs:** everybody would wait for the disk. Data is read by the load, before the
  port opens, or by a `//reload` of a game master; an ArchUnit test in `chronicles/high-five/boot` (`FileReadRules`) enforces
  it, and a singleton that reads a file is made at the start.
- **Game code holds no concurrency primitive** (concurrent collection, lock, atomic, `volatile`, `synchronized`)
  outside a shrink-only allowlist of types that run off the loop by design; a package-wide frozen ArchUnit gate in
  `chronicles/high-five/boot` (`SingleWriterRules`) enforces it. Holders keep a zone id
  and look the zone up on use, never the object. Design:
  [spec 003, execution §7.3](docs/specs/003-engine-core/execution.md).
- **`Player` and `Creature` only shrink.** New state goes into a component of its slice, new logic into its system;
  `EntityFacadeSizeTest` in `chronicles/high-five/boot` limits their number of fields and methods and `ComponentRules` keeps a component plain state. Design:
  [spec 003, entities §1](docs/specs/003-engine-core/entities.md#1-entity-model).
- **Chronicle slices keep one layout.** A migrated slice `app.l2nx.highfive.<slice>` has its API in the root and only
  the fixed subpackages, commands, handlers and view events are checked by their marker types
  (`Command`, `CommandHandler`, `ViewEvent`), adapters live under `network/` and no slice depends on it;
  `SliceLayoutArchitectureTest` in `chronicles/high-five/boot` checks it with Spring Modulith and ArchUnit, legacy violations frozen in
  `src/test/archunit-store`. Design: [spec 003, wiring and layout §4](docs/specs/003-engine-core/wiring-layout.md#4-layout).

## Found bugs

**Every bug found and not fixed in the current change is filed at once**, so it is not lost in a report: a GitHub
issue in `l2nx/nx-l2` with issue type **Bug** (the org type, not a label), added to Project "L2NX" with status
Backlog. This includes pre-existing Mobius bugs noticed in passing
and review findings left out of scope. The issue holds the failure scenario with file and line. A flaky test is not
filed: it is fixed at once, in the session that met it.

## Pointers

- Design, module layout, stack, stages: [docs/specs/001-project-design.md](docs/specs/001-project-design.md).
- Specs index: [docs/CLAUDE.md](docs/CLAUDE.md); deferred work: [docs/TODO.md](docs/TODO.md), generated from the open
  issues by `.github/scripts/todo.sh`, never edited by hand.
- Developer runbooks (metrics queries, baselines, the Compose `load` stack): `docs/runbooks/`.
- Database (schema per server, Liquibase baseline edited in place before 1.0, UUIDv7 keys): [docs/specs/006-database.md](docs/specs/006-database.md).
- Import mapping from Mobius: [docs/provenance.md](docs/provenance.md).
- Code style (palantir, LF): [docs/specs/005-code-formatting.md](docs/specs/005-code-formatting.md).
- Java canon (Lombok allow-list, field naming, records, SLF4J): [docs/specs/007-java-conventions.md](docs/specs/007-java-conventions.md).
- Tests on the started server: a new scene goes into the file of its group, by the alphabet: [spec 007 §10](docs/specs/007-java-conventions.md#10-scenes-on-the-started-server).
- Public pages (l2nx.dev/l2): `docs/public/{en,ru}/`.
