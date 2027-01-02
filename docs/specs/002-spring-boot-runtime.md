# 002 — Spring Boot runtime

How the login and game servers run on Spring Boot: build, lifecycle, shutdown and restart, host configuration,
the database pool, logging, the HTTP management surface, packaging and tests. Introduced at stage 2
([spec 001 §11](001-project-design.md#11-stages)).

## 1. Principles

- **Framework defaults first.** A Spring Boot default, a standard Actuator endpoint or a standard Micrometer meter
  is taken as is; a departure is written down here with its reason.
- **Spring is allowed in every module**, game logic included, together with Lombok and the other de-facto
  standards. The code is not kept framework-free.
- **Stage 2 changes the host, not the game.** The Mobius startup sequence, singletons (`getInstance()`) and the
  game `.ini` settings stay (the login server is already on Spring: `@ConfigurationProperties`, `JdbcClient`,
  `TaskScheduler`, and no service locator: its components, the c621 handlers, their route table and the server list
  mapper included, are beans wired by constructor injection). The game code moves to Spring beans and Spring Boot configuration in later work:
  [#17](https://github.com/l2nx/nx-l2/issues/17) (settings), [spec 003](003-engine-core/wiring-layout.md)
  (architecture and wiring of the game code).

## 2. Build

- **Spring Boot 4.1.x**, versions from the Spring Boot BOM through the version catalog; Spring artifacts carry no
  versions of their own. `nx-l2.java-conventions` imports the BOM as a platform in every module, since Spring is
  allowed everywhere (§1).
- **`nx-l2.spring-boot-conventions`** in `build-logic` (renamed from `nx-l2.launcher-conventions`) is applied by
  every `boot` module:
  - the `org.springframework.boot` plugin for the BOM and `springBoot { buildInfo { … } }` without the time of the build; `bootJar` is disabled, the
    plain `jar` and the Gradle `application` distribution stay (§8);
  - the JVM flags both servers share (§8);
  - `com.gorylenko.gradle-git-properties` for the git section of `info`: the id and the time of the commit only. So two
    builds of one commit give the same jars, whoever builds them, and a class cache of the JVM made for one fits the other;
  - `spring-boot-starter-logging` excluded from every configuration; `spring-boot-starter-log4j2` and
    `com.lmax:disruptor` instead (§6);
  - starters `actuator`, `webmvc` (Tomcat), `jdbc`, plus `micrometer-registry-prometheus`;
  - tests: `spring-boot-starter-test`, `spring-boot-testcontainers`, Testcontainers (`testcontainers-postgresql`, see §9).
- **Main classes:** `app.l2nx.login.boot.LoginApplication` and `app.l2nx.highfive.boot.HighFiveApplication`
  (`@SpringBootApplication(scanBasePackages = "app.l2nx.login")` and `"app.l2nx.highfive"`, so the beans of `server`
  are found; the beans of `libs/boot` come through auto-configuration, not scanning). `boot` stays the assembly module: it is the only one that sees `server` and `scripts` together.
- **The Gradle distribution is checked by its SHA-256** (`distributionSha256Sum` in `gradle-wrapper.properties`, the value
  Gradle publishes on its [checksum page](https://gradle.org/release-checksums/)): the build stops on a changed archive.
  Renovate replaces the value together with the version. Rejected: a sum computed from a download, which only proves
  that the same file was downloaded twice.
- **No CLI tools.** The Mobius `account-manager` and `game-server-register` are removed with their start scripts
  and `console.cfg`.

## 3. Lifecycle

### Start

- `GameServer` and `LoginServer` are `@Component`s implementing Spring's `SmartLifecycle`: `start()` runs the
  Mobius startup sequence unchanged (the body of the former constructor), `stop()` runs the shutdown actions. Not
  bean initialisation (`@PostConstruct`): a minute-long datapack load there would block context creation, and the
  stop would have no ordered counterpart. Not `ApplicationRunner`: it has no stop. No adapter class and no shared
  base class: `SmartLifecycle` is the shared contract.
- Phase `SmartLifecycle.DEFAULT_PHASE`: Tomcat starts in an earlier phase, so the management endpoints answer
  while the datapack loads (readiness `OUT_OF_SERVICE`; liveness `BROKEN` until the context has started, so a
  liveness healthcheck needs a start period above the load time). Boot sets readiness to
  `ACCEPTING_TRAFFIC` on `ApplicationReadyEvent`, after the engine has started and opened its client port.
- **A startup failure is an exception, never `System.exit`.** The exits in `LoginServer` (fatal init, bind
  failure) and `ServerConfig` (subnet auto-configuration) throw instead.
  Spring calls `stop()` only on components that started, so a failing `start()` shuts down what it has already
  started (loop threads, listeners) before it rethrows; no non-daemon thread keeps a half-started
  process alive. Boot logs `Application run failed`, closes the context and the process exits with code 1.
- From the E6 cutover `GameServer.start()` is split into the world load on the world loop and the port opening,
  each a phase of its own ([spec 003](003-engine-core/wiring-layout.md#3-lifecycle-and-configuration)); the
  `ThreadPool` executors are gone.

### Stop

- The Mobius JVM shutdown hook is removed. SIGTERM reaches Spring's shutdown hook, which closes the context.
- Close order, all standard: readiness `REFUSING_TRAFFIC` → engine `stop()` (players disconnected and saved,
  `saveData()`: Seven Signs, Olympiad, heroes, clans, manor, scripts, global variables; executors shut down) →
  Tomcat → `DataSource`. `Shutdown` no longer closes the pool; Spring closes it after the engine. From the E6
  cutover the engine stop is split into phases (game port, world save on the world loop, partition runtime,
  network: [spec 003](003-engine-core/wiring-layout.md#3-lifecycle-and-configuration)) and the executors are
  gone.
- The game server stops accepting clients first, so nobody logs in during the save; the network closes after the
  save, in a `finally`.
- `stop()` is synchronous, so `spring.lifecycle.timeout-per-shutdown-phase` neither bounds nor extends it: the save
  runs to the end. Two things end the wait. A database that takes no saves any more: `LastSavesLimit`, [spec 003 persistence](003-engine-core/persistence.md#4-write-behind).
  And a hung world loop: once a pass of other work has held the stop for that timeout,
  the server stops without the save ([spec 003 §7](003-engine-core/execution.md#7-threads)). Container and service definitions give the process a stop timeout well above the save time
  (Docker's default of 10 s is not enough).
- The engine's partition runtime ([spec 003](003-engine-core/wiring-layout.md#3-lifecycle-and-configuration)) is
  the exception: its stop is asynchronous, so Spring waits for it at most
  `spring.lifecycle.timeout-per-shutdown-phase` (Boot's default 30 s) and the runtime stops waiting for its loop
  threads after the same time, logging those still running. A shutdown hook of a loop that never returns cannot
  hold the process; the work of those hooks (the player save once players live in the world partition) has to fit
  in that timeout, which is raised with the save time.

### Countdown shutdown and restart

- `//server_shutdown`, `//server_restart`, `ServerRestartManager`, `PrecautionaryRestartManager` and the deadlock
  watcher keep the `Shutdown` countdown. From the E6 cutover the countdown runs as game-time timers of the world
  loop, since its steps are delays that must not follow a step of the wall clock, and a loop watchdog replaces the deadlock watcher and `RestartOnDeadlock`
  ([spec 003](003-engine-core/execution.md#71-work-routed-into-the-world-partition-e6)). At its end `Shutdown` calls `ServerExit.exit(ServerExitCode)`, so the
  shutdown actions run once, through `stop()`.
- `LoginServer.shutdown()` calls the same in place of `Runtime.exit`.
- **`ServerExit`** is a bean of `libs/boot` (auto-configuration `app.l2nx.boot.BootAutoConfiguration`), shared by both servers:
  `System.exit(SpringApplication.exit(context, code))` on a thread of its own (`server-exit`). A caller running on
  a pool thread (the scheduled restart) would otherwise close the context from inside the pool that
  the close waits for. **`ServerExitCode`** is an enum next to it,
  `SHUTDOWN(0)`, `CRASH(1)` and `RESTART(2)`, implementing Spring's `ExitCodeGenerator`; the codes below live in
  this one place. `CRASH` ends the process when an engine loop thread dies
  ([spec 003](003-engine-core/execution.md#7-threads)); Boot sets 1 by itself on a failed start.

### Exit codes

| Code | Meaning                       | Supervisor       |
| ---- | ----------------------------- | ---------------- |
| 0    | stopped on purpose (shutdown) | does not restart |
| 1    | startup failure or crash      | restarts         |
| 2    | restart requested             | restarts         |
| 3    | out of memory                 | restarts         |
| 4    | stopped, not everything saved | restarts, unless it stopped the server itself |
| 143  | stopped by SIGTERM (128 + 15) | does not restart |

A stop that could not save everything ends with 4, also after a SIGTERM or a requested restart. A shutdown asked for in the game stays 0: the code tells the supervisor
what to do, and it would start the server on the very database somebody wants to repair. The log says what is lost.

The process never restarts itself: the Mobius singletons hold static state, so a fresh context in the same JVM
is not possible. Both servers run with `-XX:+ExitOnOutOfMemoryError` (code 3): after an `OutOfMemoryError` the JVM
state is unknown, and a login server that survived one kept its port open while refusing clients. The flag covers only
the errors the JVM throws itself (heap, metaspace, native threads). Direct memory runs out in Java code (Netty's
`OutOfDirectMemoryError`, `ByteBuffer.allocateDirect`), and there the server does not exit on purpose: the failing
connection closes and frees its buffers, while an exit would let a flood of connections restart the server for everyone
([#143](https://github.com/l2nx/nx-l2/issues/143)). On a loop thread such an error is fatal like any other
`OutOfMemoryError` ([spec 003](003-engine-core/execution.md#7-threads)). Restarting is the supervisor's job: `restart: on-failure` in Compose, `Restart=on-failure` with
`RestartForceExitStatus=2` and `SuccessExitStatus=143` in systemd. A JVM stopped by SIGTERM exits with 143; `docker stop`
and `systemctl stop` are not restarted.

## 4. Configuration

- **Standard Spring Boot locations:** defaults in `application.yaml` on the classpath of each `boot` module,
  operator overrides in `config/application.yaml` of the distribution (Spring Boot reads `./config/` by default,
  next to the `.ini` files), environment variables on top (`SPRING_DATASOURCE_PASSWORD`).
- **Shared defaults** (datasource, `server.address`, management) live once in
  `libs/boot/src/main/resources/l2nx-defaults.yaml`. An `EnvironmentPostProcessor` of `libs/boot`
  (`DefaultsEnvironmentPostProcessor`, registered in `META-INF/spring.factories`) adds it as the lowest-priority
  property source, so a server needs no `spring.config.import`; each server's `application.yaml` adds only its own keys (`spring.application.name`, `server.port`, pool size).
- **A name under `l2nx` that no setting has stops the start** (`UnknownSettings` in `libs/boot`), before a bean is made:
  Boot leaves the default in place without a word. What exists is read from the metadata Boot's annotation processor puts
  into each jar, so a module with a `@ConfigurationProperties` class needs `spring-boot-configuration-processor`, and a
  setting read by `@Value` stands in `additional-spring-configuration-metadata.json`. Variables of the machine are
  checked only in groups we have.
- **The database password has no default.** One in the sources is known to everybody, and an operator who forgets to set
  another would run with it without a word. `.env.example` holds the one for development, on a database only the machine
  itself reaches. A password is not demanded as such, since a database may let the server in by certificate: only when it
  asks for one and there is none, the start fails with the name of the setting (`DatabaseSchemaCheck`).
- **Moved to `application.yaml` at stage 2:** `spring.datasource.*`, `server.*`, `management.*`, `logging.*`. `Database.ini` and `DatabaseConfig` are removed.
- **Login settings are `application.yaml`:** `@ConfigurationProperties` under `l2nx.login.*` (client endpoints,
  game server registration, ban, scheduled restart, `auto-create-accounts`). `Server.ini`, `Network.ini` and `Threads.ini` are removed from the login distribution and Dockerfile.
- **Network settings of both servers are `l2nx.network.*`** from stage 4 ([spec 008 §3](008-network.md#3-configuration)):
  they replace `l2nx.login.network.*`, the connection limits of `l2nx.login.flood-protection` and the game server's
  `Network.ini`. The GS-link uses Spring Boot's `spring.grpc.*` properties and `l2nx.gslink.*`; they replace the
  game-server endpoint of `l2nx.login.*` and `LoginHost` / `LoginPort` of `Server.ini`.
- **The host of the game server is `application.yaml`** ([#17](https://github.com/l2nx/nx-l2/issues/17)): `l2nx.game.*`,
  `l2nx.geo.*` and `l2nx.development.*` replace `Server.ini`, `GeoEngine.ini` and `Development.ini`. Each group is a record
  (`GameSettings`); one that a reload changes reaches a bean as a `Supplier`. An old file in `config/` stops the start.
- **The pages with all settings are written from the code** (`./gradlew writeSettingsReference`), and a test keeps them equal
  to it: names and defaults from the metadata of Boot and the `application.yaml` of the server, the words from the `@param` of
  each record. A setting without one fails the test. Rejected: the words of the metadata, which Boot's processor loses when only
  a part of a module is compiled again, and which it never has for a group.
- **A mistake in an XML file stops the start**, under `data` and `config`, with the file and the line, the id or the number:
  a break of the schema, an id that does not exist, the same id twice. One reader does it for all (`IXmlReader`), and a rule
  lets no other class parse XML. Skipped with a warning, a mistake was found by a player, months later: a clan that did not
  grow, a shop that was gone. Rejected: a default for what cannot be read, which nobody knows of.
- **A file in a `custom` folder replaces the shipped one of the same id**, whole, with an `INFO` line that names both: an item,
  a skill, an NPC, an exchange, a shop. That is what the folder is for: the files of the server stay as they came. The same id
  twice within one layer stops the start. Our own files in `custom` repeat no id of the official game.
- **The rules of the game moved the same way.** What is left in `config/Custom/*.ini` are three additions to the official
  game (`FreeMounts.ini`, `MerchantZeroSellPrice.ini`, `Rebirth.ini`), which go too
  ([#17](https://github.com/l2nx/nx-l2/issues/17)). An old file of an addition that is gone stops the start and says so.
- **How a setting is written:**
  - **Setting or data.** One rule of the server is a setting. A row for each level, rank or place of the world is data of the
    datapack, XML with a schema, read at the start only: `ResidenceFunctions.xml`, `ClanLevels.xml`.
  - **The default is what the shipped file held,** not the second argument in the old code nor the comment: the three often
    differed. Whoever never touched the old file keeps the server they had, or is told what has changed. An old file in
    `config/` stops the start and names each changed value under its new name (`moved-settings.txt`).
  - **It says what it means:** a word instead of 0, 1 and 2, a duration instead of a number of minutes, one time of day instead
    of an hour and a minute, one choice instead of three switches. A duration carries `@NotNull` and `@DurationMin`.
  - **It is read at the moment it is used,** never kept in a field, a static initializer or a variable that a timer or a lambda
    captures: that copy would keep the old value after `//reload config`. What can be read only once stands in
    `GameSettings.OF_THE_START`, all others in `RELOADABLE`. The build finds static initializers and constructors
    (`StaticConfigArchitectureTest`, `ReloadableSettingArchitectureTest`), not a captured variable.
  - **Where entering and leaving both depend on it, the server remembers what it gave** and takes back exactly that (`ZoneMark`
    for the zones). Rejected: asking the setting again at the exit, which after a change leaves a mark for ever, or takes away one
    that another zone gave.
  - **What a command changes in play is a state,** not a setting (`ServerListing`).
  - **The record lives in the slice whose rule it changes.** Where that would close a circle of slices it gets a slice of its own
    (`karma`, `fame`, `npc`, `punishment`) or stays in `config`. `GameSettings.X.get()` ties two slices although no import shows it.
  - **A record of a group is nested in the record of that group.** From a file of its own Boot takes it only with
    `@NestedConfigurationProperty`; without it the start refuses its names as unknown.
  - **A number on one of our pages comes from the setting** (`%l2nx…%`). A page of the client keeps the text of the client, and
    the description of the setting says what that text promises.

  > 🤖 Machine decision, 2026-12-25: these rules were set while the files moved, instead of a one-to-one copy of the old keys. Not validated by a human.
- **What this server adds to the official game is off out of the box** ([#784](https://github.com/l2nx/nx-l2/issues/784)),
  the default in the code included. On are four things (keys: [operations](../public/en/operations.md)):
  - the way back into an instance after a lost connection, the distance between private stores, and the four languages
    (owner, 2026-12-24);
  - the tools for the staff: chat bans by voiced commands, and a game master who enters the world unseen and
    invulnerable. No player can use them.

    > 🤖 Machine decision, 2026-12-24: the tools for the staff are on, instead of off like the other additions. Not validated by a human.

## 5. Database pool

- `spring-boot-starter-jdbc` creates the `HikariDataSource` from `spring.datasource.*`. Only
  `maximum-pool-size`, `connection-timeout`, `pool-name`, `schema` and the driver's connection properties are set; the Mobius timeouts
  (connection 60 s, idle 5 min, lifetime 10 min, minimum idle of a tenth of the pool) give way to the Hikari defaults.
- **A silent connection is bounded by the driver:** `socketTimeout` 60 s and `tcpKeepAlive`, and Liquibase connects
  outside the pool, without the timeout ([spec 006 §1](006-database.md#1-one-database-a-schema-per-server)).
- Both servers read and write through repositories on `JdbcClient`; `DatabaseFactory` is removed
  ([spec 006 §5](006-database.md#5-access-from-code)).
- The driver is pgjdbc (PostgreSQL); the schema, its role and the Liquibase wiring are in [spec 006](006-database.md).

## 6. Logging

- **Log4j2 behind Spring Boot.** One `log4j2-spring.xml` in `libs/boot`, shared by both servers (a channel file
  is created on first use only); an operator replaces
  it with the standard `logging.config`.
- **The code logs through SLF4J** (`@Slf4j`, spec 007 §6). JDK platform logging that still goes to JUL reaches
  Log4j2 through the `Log4jBridgeHandler` that Boot installs (`log4j-jul` comes with `spring-boot-starter-log4j2`);
  no `java.util.logging.manager` flag is set. `log.cfg`, `ServerLogManager` and the JUL handlers, formatters and
  filters of the former `commons/log` are removed.
- **Async throughout:** `AsyncLoggerContextSelector` with the LMAX Disruptor. The calling thread formats the message
  and puts the event into a ring buffer; one background thread hands it on to a queue in front of each destination
  (an `Async` appender for the console, `server.log`, `error.log` and every channel), whose own thread does the layout
  and the I/O. Boot's `LoggingSystem` stops Log4j2 after the context has closed, so an ordinary stop writes the queues
  out, waiting at most a minute for a destination that stands still.
  - **Whoever logs never waits** ([#664](https://github.com/l2nx/nx-l2/issues/664)). A console nobody reads or a disk
    that hangs fills only the queue in front of it (`blocking="false"`), and what comes then is lost for this
    destination alone. Until 2026-12-24 the caller waited for a free slot, so that no line was lost; but the world loop
    logs too, and with it everybody in the game would wait as long as the disk does.
  - **What is lost is told:** a `CountingNoOp` behind each queue counts, `LogQueues` publishes `l2nx.log.lost` and
    `l2nx.log.waiting` by `destination` and warns with the number once the lines flow again.
  - **The items are lost last:** their queue holds 262,144 events, two minutes of 2,184 a second; the others hold
    16,384. A queue is an array of references, the events take heap only while they wait.
  - **The ring** overflows only when more than its 4,096 events come at once, since the thread behind it does no I/O;
    `LoseWhenFull` drops and counts them. Rejected: Log4j's `Discard` policy, which lets everything above its threshold
    wait and prints a warning on the thread that logs.
  - **Log4j's own failures,** such as a file that cannot be written, go to the log through a `StatusListener` once the
    context is up. Printed, as by default, they would stop the thread behind the ring together with the console. At most
    ten of these lines a minute: the line about a full disk goes to the same disk and fails again, and Log4j does not
    limit the failures of a rollover.
  - **It is not allocation-free.** `log4j2.isWebapp=false` lets Log4j reuse its events and message buffers; the Servlet
    class that Tomcat brings would otherwise switch that off to protect a servlet container that redeploys
    applications, which an embedded Tomcat never does. Boxed arguments, `toString()` of game objects, exceptions and
    messages over 518 characters still allocate. The setting also turns Log4j's own JVM shutdown hook on by default;
    Boot sets it off, so the log outlives the shutdown save.
  - **Ring size 4096, pinned** (`log4j2.asyncLoggerRingBufferSize`). Log4j's default depends on the mode: 4,096 slots
    with reuse, 262,144 without, so a changed classpath would change the memory use silently. The value is the
    documented default of the mode in use. Rejected: keeping 262,144, since with reuse every slot keeps its event and
    text buffer (128 to 518 characters) for good, an estimated 100 MB or more of the login server's 512 MB heap. An
    operator overrides it with the system property of the same name. Measured on 2026-12-21: 1,000 fighting load bots
    log nothing in two minutes and 1,000 logins log 1,000 events.
- **Audit events stay asynchronous.** Log4j recommends logging audit messages synchronously, and offers it for a
  configuration that mixes `AsyncRoot` with synchronous loggers. Here `item`, `accounting` and `audit` are written on the
  world loop (item creation and changes, character selection and logout, `AuditLog`), as is `gmaudit`, so
  a synchronous logger would put file I/O into every pass of the loop, which must not block.
  - **Accepted loss:** a process killed without a shutdown (`SIGKILL`, a JVM crash, the exit on `OutOfMemoryError`)
    loses the events still in the ring and the queues, normally the last milliseconds.
  - **What survives it:** who owns what is in the database rows, never in a log. The database ledger has the movements
    of value transactions only ([persistence.md §3.2](003-engine-core/persistence.md#32-which-transfers-are-value-transactions));
    trades, drops and warehouse moves are linked moves without a ledger, so for them the `item` channel is the only
    history and the loss above is a gap in it.
  - Rejected: synchronous loggers for these channels alone, for the reason above and since they need every other logger
    to go through the slightly slower mixed mode.
- **Console:** the Spring Boot default pattern; JSON through Boot's built-in structured logging
  (`logging.structured.format.console: ecs | logstash | gelf`).
- **Channels:** `accounting`, `audit`, `chat`, `enchant.items`, `enchant.skills`, `gmaudit`, `gmvalues`, `item`, `olympiad`
  are named loggers with `additivity="false"`, each with its own `RollingFile` in `./log/`, rolled daily and by
  size. A class writes to a channel through its own `private static final Logger X_LOG` field (spec 007 §6).
  `PatternLayout` replaces the custom JUL formatters. The layout escapes line breaks (`%enc{%m}{CRLF}`): chat text and
  the command of a Game Master come from the client, and a raw line break would let it forge another line.
- **A Game Master's action is one line of `gmaudit`** (`GMAudit`): `name>action>target>parameters`, the parameters left
  out when there are none. It used to open and write a file per Game Master on the world loop for every action. Rejected: a file per Game Master through a `RoutingAppender`; the name
  is in the line, and one ordered file shows what several of them did together.
- **A command that gives or takes values is written to `gmvalues`** (`ValueDeed`,
  [#755](https://github.com/l2nx/nx-l2/issues/755)), whatever the setting `l2nx.audit.game-masters` says. The handler lists these
  commands in `valueCommands()` and names the player where it changes them (`ValueDeed.changes`): what they hold is
  taken at that moment and again when the command is over (`Holdings`), and the difference is the line. Rejected:
  guessing the player from the target of the Game Master. Some commands change the Game Master, the owner of an item or
  somebody named in the command, and the line then spoke of the wrong one. What no single player holds is told with
  `ValueDeed.add`, an answer that comes later with `ValueDeed.answerLater`. An attempt that changed nothing, failed or
  was refused leaves a line too. A crowd is never compared one by one, it is told by number and names: ten thousand
  snapshots in one pass would hold up the world. The channel has a queue of its own, so no other line can push these
  out. The scenes of the server play every such command, and ask a reason of every command that is not one.
  What the log does not see is listed in the operations page: mostly what the game does later by its own rules.
- **`server.log`** takes everything the console shows. Every file in `./log` is rolled daily and at 100 MB and
  compressed; compressed files older than 30 days are deleted, except those of `gmaudit` and `gmvalues`: what a Game Master did is
  asked about later than that, and the files are small.
- **`error.log`** takes every event at `WARN` and above (`ThresholdFilter`). Mobius kept there only records with
  an exception, through a filter of its own; Log4j2 has no standard filter for that, and the threshold is the
  standard equivalent.

## 7. HTTP management surface

- **Tomcat serves Actuator only;** there are no application controllers, so the management port is
  `server.port` itself. Defaults: `server.address: 127.0.0.1`, login `8106`, game `8777`.
- **No Spring Security on it.** Protection is the network: the port is bound to loopback (the Docker image binds
  all interfaces inside the container and publishes nothing by default). Exposing it publicly is a configuration
  error.

| Endpoint     | Purpose                                                                    | Access       |
| ------------ | -------------------------------------------------------------------------- | ------------ |
| `health`     | liveness and readiness probes; `db` in the readiness group                 | read-only    |
| `info`       | `build`, `git`, `java`, `os`, `process`                                    | read-only    |
| `prometheus` | scrape                                                                     | read-only    |
| `loggers`    | change log levels at runtime without restarting a server with players      | unrestricted |
| `threaddump` | thread dump without `jstack` or shell access; the server is deadlock-prone | read-only    |

`management.endpoints.access.default: none`, every endpoint above enabled explicitly, `show-details: always`.

Left out on purpose: `heapdump` (gigabytes of memory with credentials in it; `jcmd` exists), `env` and
`configprops` (leak secrets), `shutdown` (SIGTERM and the admin commands are enough), `metrics` (duplicates
`prometheus`).

### Metrics

- Pull only: Prometheus-compatible scrape of `/actuator/prometheus`; no push exporter.
- The standard Boot binders: JVM, process, system, `log4j2.events`, `hikaricp.*`, `tomcat.*`; percentile
  histograms for `jvm.gc.pause` and `hikaricp.connections.acquire`; common tag `application`
  (`${spring.application.name}`).
- The login scheduler is a Spring `TaskScheduler`; Boot binds its executor metrics (`executor.*`).
- The game's background tasks run on Boot's auto-configured `TaskScheduler` and `applicationTaskExecutor`, whose
  `executor.*` metrics Boot binds; the static data parse pool is wrapped with `ExecutorServiceMetrics.monitor`
  (`name=l2nx-datapack-parse`) while it lives. The network executors (I/O and packets) are bound with
  `ExecutorServiceMetrics` (`executor.*` gauges, tag `name`).
- The login's blocking executor of virtual threads publishes `executor.*` with tag `name=l2nx-login-tasks`, timers
  included ([spec 008 §11](008-network.md#11-metrics)).
- Game meters: `l2nx.players.online`, `l2nx.items.live` and `l2nx.items.ground` (gauges, published once per world pass); the engine loop meters `l2nx.engine.*`;
  the run time of legacy packets `l2nx.legacy.packet`
  ([spec 003 execution.md §8](003-engine-core/execution.md#8-budget-and-metrics)). New meters arrive with the
  dashboard or alert that needs them.

## 8. Packaging

- **Gradle `application` distribution** (`bin/`, `lib/*.jar`, `config/`, `data/`), as before; Spring Boot runs
  from the flat classpath. `bootJar` and `bootBuildImage` are not used: the datapack relies on the distribution
  layout and relative paths (`./config`, `./data`, `./log`).
- **JVM flags of both servers** live in the start scripts (`applicationDefaultJvmArgs`), so a distribution and an image
  run alike; `JAVA_OPTS` and `GAME_SERVER_OPTS` / `LOGIN_SERVER_OPTS` are appended and win. Besides the heap, ZGC and
  the exit on `OutOfMemoryError` (§3):
  - the game server takes its whole heap at the start (`-Xms` equals `-Xmx`, `-XX:+AlwaysPreTouch`): the world loop would
    otherwise pay in play for each part of it that is used for the first time;
  - so does its code cache (`-XX:InitialCodeCacheSize` equals `-XX:ReservedCodeCacheSize`, 240 MB): it would grow by 64 KB
    under a lock of the JVM, and the loop slept for 45 to 155 ms while another process read `smaps_rollup` of the server
    ([#708](https://github.com/l2nx/nx-l2/issues/708));
  - `malloc` takes 64 MB from the kernel at a time (`GLIBC_TUNABLES`, `glibc.malloc.top_pad`), in the image and in the unit
    of systemd, since the JVM has no flag for it. A compiler thread waited in `malloc` under the lock of the compile queue
    while `smaps_rollup` was read ([#568](https://github.com/l2nx/nx-l2/issues/568)): 1,065 requests in a run of four
    minutes, 11 with it, the resident memory the same. Rejected: one arena for all threads, 161 requests and one
    lock for the compilers, the collector and the network;
  - **not cured:** metaspace grows by 64 KB in play, mostly for the profiles of methods, and a new thread asks for its stack.
    The loop was seen to wait up to 0.1 s for that while `smaps_rollup` was read. The JDK has no flag that takes
    metaspace ahead, and an archive of classes (CDS) holds no profiles, so nobody may read `smaps` of the server
    ([operations](../public/en/operations.md));
  - `--enable-native-access=ALL-UNNAMED`: Netty 4.2 does not use `Unsafe` on Java 25 and then prefers `malloc` and
    `free` called directly, which needs native access; without it Netty falls back to shared memory segments, whose
    release stops every thread for a handshake and, for unpooled buffers, waits for the collector. `ALL-UNNAMED`, since
    the servers run from the class path. Rejected: allowing `Unsafe` again, a deprecated path the JDK is removing.
  - `-XX:MaxDirectMemorySize`, 1 GB for the game server and 128 MB for the login server: without it the limit equals
    the heap, and heap plus direct memory exceed the container, whose kill leaves neither a log nor a dump. **It limits
    two counters, each to its full value:** Netty takes it as the limit of a counter of its own and appears in no
    counter of the JDK, and the JDK counts the memory segments of the geodata tiles
    ([spec 001 §7](001-project-design.md#7-spatial-engine)). So the network buffers cannot take the room of the tiles,
    and a container needs twice the value. The JDK counts segments of `Arena.ofAuto` only, those of the other arenas
    have no limit. The login server's `max-frame` is 2 KB for this limit: 10,000 connections (`max-connections`), each with an
    unfinished frame, hold 20 MB instead of the 160 MB of the shared 16 KB, and the rest is for its small answers.
  - `-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=log/heap.hprof`: the exit on `OutOfMemoryError` would otherwise destroy the
    only evidence. `log` is the directory both images let the server user write to. The JVM never overwrites a dump, so
    with a fixed file name a restart loop leaves one, the first, instead of filling the disk. A dump holds everything the heap does, credentials included, and is created readable by its owner
    only; the `heapdump` endpoint stays off (§7). Rejected: a volume of its own, which every operator would have to
    create for an event most never see.
  - The arithmetic of heap, direct memory and the rest against the container limits is on the public
    [operations page](../public/en/operations.md#memory). Metaspace and code cache get no flags of their own: a cap set
    without measurements ends a healthy server.
- **One `Dockerfile` per `boot` module** on top of `installDist`: `eclipse-temurin:25-jre` until the JDK is
  chosen ([#16](https://github.com/l2nx/nx-l2/issues/16)), a non-root user, `WORKDIR` at the distribution root,
  `HEALTHCHECK` on `/actuator/health/readiness`, geodata mounted as a volume.
- **`compose.yaml`** starts the database, and with the profile `load` both servers from their images for a load run
  ([spec 009](009-load-harness.md)). It is no layout for an operator: the link between the servers has no TLS and the
  secrets are fixed. How an operator runs both images is on the
  [operations page](../public/en/operations.md#docker).

## 9. Tests

- **Boot smoke test per server:** `@SpringBootTest(webEnvironment = RANDOM_PORT)` with a Testcontainers database:
  a PostgreSQL Testcontainers container from the test fixtures of `libs/database`, wired with `@ServiceConnection`. The
  fixture creates the servers' default schemas (`login`, `game`) as an operator would, and the server's own Liquibase
  changelog migrates its schema at start; the datapack is the real one. It checks that the engine
  starts, readiness turns `UP`, the client port accepts TCP, `health`, `info` and `prometheus` answer, and closing
  the context runs the shutdown actions without `System.exit`. Missing geodata is not an error (regions without a
  file are empty), so the test runs in CI as is. A login and game pair cannot run in one JVM (both use the static
  state of the game server), so the tests of the task `serverTest` start the two as processes of their own, from their
  distributions, and play through both ([spec 009 §9](009-load-harness.md#9-tests-and-trust)).
- **Shared base:** `BootSmokeTest` in the test fixtures of `libs/boot` (`app.l2nx.boot.integration`) holds the
  database container, the HTTP and port helpers; the smoke tests live in `<boot package>.integration`.
- **Shared defaults without a container** (`login/boot`, which has the driver, the pool, Liquibase, Log4j Core and Tomcat
  on one class path): `DatabaseDefaultsTest` (connection properties of the pool, Liquibase outside it),
  `LoggingDefaultsTest` (event reuse, ring size, the escaped line of a channel).
- **A test that depends on a setting names its value** with `ChangedSetting.of(…)` and closes it afterwards. Otherwise it runs on
  the default of the record and changes its meaning with it. Before, an unloaded setting was 0, false or null, and a dozen tests
  lived on that by accident.
- **Unit tests** for the failure cleanup of `start()`: `LoginServerTest` occupies the client port, `GameServerTest`
  gives the engine a `DataSource` that always fails; both check that `start()` rethrows and leaves no pool threads.
  `ServerExit` has no unit test: it is one call into Spring Boot followed by `System.exit`.
- CI runs them in `./gradlew build`; the GitHub-hosted runner provides Docker.

## 10. Documentation

- `README.md`: stage, quick start, management ports.
- `docs/public/{en,ru}/`: an operator page on configuration (`config/application.yaml`, environment variables),
  health and metrics, log channels, the Docker image, and restart by exit code with Docker and systemd examples.
