# 003 — Engine core: wiring and layout

How the game code is wired with Spring and where it lives. Part of [spec 003](spec.md). Host runtime, lifecycle and
shutdown order: [spec 002](../002-spring-boot-runtime.md).

## 1. Beans and plain objects

- **Beans:** static data registries ([entities.md §3](entities.md#3-static-data)), systems, services, handler
  registries, what scripts take through their constructor ([spec 015](../015-script-api.md)). A registry loads nothing
  in its constructor and nothing on demand: the world load calls `load()` in an explicit order.
- **Never beans:** entities, components, partition state, events, commands. They get collaborators from the systems that
  handle them, not by injection.
- **A bean is named by its full class name,** since slices and adapters may hold classes of one simple name. A component
  whose bean name is visible outside, such as a health indicator, states the name.
- **`getInstance()` singletons become beans** as their subsystem is migrated; the number of calls only goes down
  (`StaticLookupArchitectureTest`).

## 2. Spring inside partitions

Loops own their threads ([execution.md §7](execution.md#7-threads)), so Spring mechanisms that run code on other threads
are not used in partition code:

| Mechanism | In partition and service code | Elsewhere |
| --- | --- | --- |
| `@Scheduled`, `TaskScheduler` | no: use partition deadlines | background tasks ([execution.md §7.1](execution.md#71-work-routed-into-the-world-partition-e6)); what touches game state goes to an inbox |
| `@Async` | no | no need |
| `@EventListener`, application events | only domain events, run synchronously on the loop (§4) | lifecycle only |
| `@Transactional` | no | persistence services on their executor |

## 3. Lifecycle and configuration

**Start and stop are `SmartLifecycle` phases** after Tomcat's, stopped in the reverse order. The management endpoints
answer while the world loads, with readiness `OUT_OF_SERVICE`; liveness stays `BROKEN` until the context has started, so
a health check on it needs a start period above the load time.

1. **Network:** starts nothing. On stop, last: farewell to the clients, their connections and sessions close, then the
   GS-link.
2. **Classes** (`LinkedClasses`): every class of the server is loaded and linked, every class of a library or the JDK they
   name, and what those name in turn; none of their code runs ([#529](https://github.com/l2nx/nx-l2/issues/529)). At first
   use it held the world for 44 to 77 ms with the first login, now 26 to 32 ms. With the classes of the server alone, the
   first item to change hands loaded 23 classes of fastutil in the pass, and on a busy disk that took 98 ms
   ([#568](https://github.com/l2nx/nx-l2/issues/568)). A test on the booted server lets the loop load none after the
   start. Followed all the way and not a step or two: each shorter rule left out classes that are used in play. The JDK
   is half of them, 2.5 s and 52 MB of metaspace: the scenes of the tests needed 16 classes of it for the first time.
   A string counts as well when a library names a class of its own jar in it: that is how it makes one, while it names
   one of another jar mostly to learn whether that is there. commons-logging names its table of loggers only so, and the
   JVM, which loads the classes in the signature of a method on the thread that asks to compile it, read one of them on
   the loop. The other rules cost more at the start (medians in one JVM each; the time and the metaspace against no
   strings on the same machine):

   | Strings that count | Classes | Time | Metaspace |
   | --- | --- | --- | --- |
   | none | 32,297 | 6.6 s and 7.6 s on two machines | 165 MB |
   | **of the same jar, not in the JDK** | 32,319 | +0.3 s | +0 MB |
   | of the same jar or module of the JDK | 34,306 (+6 %) | +0.6 s | +10 MB |
   | all in libraries, not in the JDK | 36,810 (+14 %) | +1.2 s | +22 MB |
   | all: javac, javadoc and the XML signatures of the JDK come with them | 44,215 (+37 %) | +2.4 s | +59 MB |

   An AOT cache of the JDK was tried first: the JVM refused it, and it fits only the collector and flags it was made with.
3. **Partition runtime:** the loop threads start. On stop the loops drain, bounded by
   `spring.lifecycle.timeout-per-shutdown-phase`.
4. **World:** loads in the first message of the loop and waits until the loop has caught up
   ([execution.md §7.1](execution.md#71-work-routed-into-the-world-partition-e6)); 300 path searches along walls at its
   end have that code compiled before a player asks for a way. A made-up character logs in 30 times (`LoginWarmUp`), with the
   messages of an entry in both protocols, and no table of messages is filled by reflection: the first player used to pay 190 to
   520 ms for it. What is left of the first entry is 12 ms, and 14 ms with the whole process on two threads; the next ones
   take 4 ms. Most of it are the 50 lambdas of the steps the warm-up cannot play, those that put a character into the world;
   `FirstEntry` in `HighFiveApplicationTest` limits their number, which is the same on every machine. A log of all packets, added
   to look at a client, makes it 40 to 58 ms: the JVM builds the `toString` of each record at its first use. Fights, exits, clans, spawns and quests are not rehearsed: measured, their first use stays under 50 ms. A failure ends the process with code 1 before any port
   opens ([spec 002 §3](../002-spring-boot-runtime.md#start)). On stop it logs the players out, saves
   ([persistence.md §4](persistence.md#4-write-behind)) and waits to the end, unless the loop hangs.
5. **Game port:** bound after the world is loaded, then the GS-link, so the login server lists the server only once it
   can take players. On stop, first: nobody logs in or acts during the save, while the IO threads and the GS-link stay
   up for it.

**Engine settings are `@ConfigurationProperties`;** they move together with the game settings
([#17](https://github.com/l2nx/nx-l2/issues/17)).

## 4. Layout

### Engine

`engine/core` holds the mechanisms that know no chronicle: `loop`, `clock`, `partition`, `identity`, `session`,
`persistence`, `item`, `event`.

- **A package lands as soon as it is complete and tested,** ahead of its first consumer when needed: the earlier it is
  in the tree, the longer it is exercised. No stubs, no half-built API.
- **Only `session` depends on `libs/network`** (ArchUnit). `loop` and `session` know each other on purpose: a session is
  an input source of the loop, and the pass decides when the event loops wake ([008 §6](../008-network.md)).
- **Game mechanics join `engine/` only by proven overlap** between chronicles
  ([spec 001 §4](../001-project-design.md#4-module-layout)). Such a module (`engine/mail`) keeps the slice layout below,
  and the chronicle implements its SPI in a slice of the same name.
- **`engine/geo` is no slice:** its root is the query SPI, `classic` the default implementation. The loader and the
  geodata editor use that directly, since cells exist only in this one
  ([spec 001 §7](../001-project-design.md#7-spatial-engine)).

### Chronicle

The chronicle server (`app.l2nx.highfive`) is cut by feature, not by technical layer. Beside the slices stand `entity`
(facades and templates until [entities.md §1.12](entities.md#112-the-way-there) is done), `network` (pipeline and
protocol adapters, no game logic), `session` (the game contexts) and `partition` with the bridges of legacy code to the
loop.

- **`world` is one module and not a slice per system:** its parts need each other, and its packages follow the
  directions of [entities.md §1.4](entities.md#14-one-module-for-the-core) instead of the fixed subpackages below.
  Slices sit above it; it never names one.
- **A slice owns** its components and systems, static data, commands and handlers, view events, repositories, tables and
  changesets, settings. Packets belong to the protocol adapters
  ([spec 008 §8](../008-network.md#8-ports-and-protocol-adapters)).
- **Catch-all packages dissolve** into slices as code is reworked: `managers`, `util`, `holders`, `taskmanagers`,
  `data/xml` ([#49](https://github.com/l2nx/nx-l2/issues/49)).

#### Modules

The target: some fifty modules in six layers. A module appears with its first delivery, and from then on Spring Modulith checks
its dependencies.

| Layer | Modules |
| --- | --- |
| 0 engine | `engine/core`, `engine/geo`, `libs/*` |
| 1 shown | `message` |
| 2 simulation | `world` |
| 3 talk | `html`, `chat`, `script` |
| 4 base | `item`, `party`, `clan`, `quest`, `reflection`, `residence` |
| 5 features | all others |
| 6 operations | `admin`, `ban`, `autohunt`, `communityboard` |

- **Dependencies point down only.** Inside a layer only the edges of the table below are allowed.
- **Upwards there are two ways:** a lower module publishes a fact, or asks a rule through an interface it owns and a
  higher module implements. Two modules that must call each other look for the direction with these two; they are one
  module only when the game makes them one thing.
- **No module without a rule or a state of its own.** What only shows something on the screen belongs to `message`.
- **The same for a class:** it needs a reason of its own, state with an owner, a rule or a boundary. A type with one caller and no
  rule goes back into its caller, and one implementation is no reason for an interface.
- **No hand-written class of the server over 1,000 lines** (owner, 2026-12-22), so that a person can read it; tables of ids are left
  out. An aim, not reached: 25 files are longer on 2027-01-02, tables included.
  `EntityFacadeSizeTest` counts the fields and methods of `Player` and `Creature` alone.
- **`inventory` stands above `item`:** `item` holds what an item is and how it moves, `inventory` the commands of the
  player, which ask the exchange, the stores and fishing whether they may.
- **`couple` stands apart from `friend`:** they share nothing but the check that the two are friends.

| Module | Takes in | May also depend on, inside its layer |
| --- | --- | --- |
| `message` | message, action (the answer to a refused action), radar, scene, event, sound | - |
| `world` | kinds, vitals, stats, effects, skill, casting, combat, movement, ai, class and level of `Player`, space, visibility, spawn, zone, transformation, vehicle movement, the hooks scripts answer, `PlayerLifecycle` | its packages: [entities.md §1.4](entities.md#14-one-module-for-the-core) |
| `html` | html, typed dialog actions, tutorial window | - |
| `chat` | chat, announcement, NPC speech, on the screen too | - |
| `script` | how a script registers, its links, timers and state (spec 015); the hooks themselves stay in `world`; quests, reflections and events bring their scopes | `html`, `chat` |
| `item` | item, `GroundItem`, appearance, containers, value moves, equipment bonuses | - |
| `request` | what one player asks another for: one open request each, its end | - |
| `party` | party, matching rooms, command channel, who shares the rewards and the loot of a kill | `item` |
| `clan` | clan, alliance, crests, clan skills, clan warehouse rules | `item` |
| `quest` | quest log with its commands and events, quest progress, the quest scope of a script | `item`, `party`, `clan`, `reflection` |
| `reflection` | instances: templates, entry conditions, lifetime | `party` |
| `residence` | castle, fort, clan hall: ownership, treasury, functions, doors | `clan`, `item`, `party` |
| `character` | login lobby, creation, deletion, secondarypassword, world entry, play time, offline characters | - |
| `henna`, `shortcut`, `schemebuffer` | the same | - |
| `vitality` | vitality, recommendation, Nevit | - |
| `pet` | pet growth, food, inventory, mount, companions | - |
| `fishing`, `teleport`, `petition`, `duel`, `couple`, `raidboss`, `cursedweapon` | the same | - |
| `block` | whom a player does not want to hear; asked by `friend`, `request`, `chat`, `mail` | - |
| `friend` | friends, private messages | - |
| `enchant`, `augmentation`, `recipe`, `itemauction` | the same; attributes in `enchant` | - |
| `shop` | shops of NPCs, of the board and of game masters: windows, prices, deals, refund; multisell | - |
| `trade` | privatestore, offline stores | `recipe` |
| `loot` | how the drop of a monster reaches a bag; picking up and putting on the ground | - |
| `death` | what the death of a player costs, and in which order | `loot`, `vitality` |
| `playerclass` | which classes a character has and which is in play | - |
| `subclass` | adding, changing and replacing a class, certificates | `playerclass` |
| `karma`, `fame`, `punishment` | the same; they exist apart so that a setting closes no circle | - |
| `exchange` | exchange (hand to hand); asks whether a store is open, never the other way round | `trade` |
| `warehouse` | the window of own warehouse, clan warehouse and freight | `exchange`, `clan` |
| `inventory` | what a player does with its own bag: list, use, take off, drop, destroy, shots in automatic use | - |
| `premium` | premium, itemmall, game points | - |
| `manor` | manor | - |
| `siege` | siege, territorywar, siege guards | - |
| `sevensigns` | sevensigns, festival | - |
| `olympiad` | olympiad, hero, observers | - |
| `minigame` | minigame, custom events, events with a period (`event`) | - |
| `vehicle` | boats, airships as a feature: routes, tickets, docking | - |
| `admin` | GM commands | everything |
| `ban` | ban, bot reports, captcha | `admin` no, everything below yes |
| `autohunt` | autohunt, offline play | everything below |
| `communityboard` | communityboard | everything below |

Edges that point up in the legacy code and how each is turned:

| Today | Turned by |
| --- | --- |
| `Creature` knows clan, party, duel, olympiad, siege | `controller()`, hostility rule, components of the features |
| `residence` asks `siege` (22 shared classes) | `residence` owns the question "under siege?", `siege` answers it; ownership changes are facts |
| `clan` asks `residence` (14) | a clan does not know its castle; `residence` finds the owner |
| `item` asks `pet` (15) | a pet has a container of `item`; `item` does not know pets |
| `item` asks `enchant` (12) | an item carries its values, `enchant` changes them through the API of `item` |
| `item` asks `quest` (9) | quest items are a flag of the template, quests listen to "item obtained" |
| `world` asks `item` | worn-equipment facts handed down as a value |
| `character` sends the first packets of 15 slices | `PlayerLifecycle.entered` |
| a hit or a cast takes arrows, shots and items | before the effect `world` asks once "take what this action consumes"; `item` takes all of it or refuses the action |
| `Attackable` drops items and shares experience | `CreatureDied` carries the damage shares; `loot` gives what drops, `party` says who gets it and shares the experience; `vitality` answers a rule of `party` |
| `World` creates and shows the item on the ground | `GroundItem` extends `WorldObject` in the module `item`; `world` knows only the parent |
| castles, forts and halls change regeneration inside `Formulas` | they add a stat modifier with themselves as its source |
| a chat channel looks up a party, a clan or a petition | `chat` owns the interface of a channel (who speaks, who hears, how often) and the modules register theirs; `friend` and `ban` answer "may it be delivered" |
| a dialog link calls a shop or a teleporter | a `DialogAction` is data; the module registers its handler, exactly one per kind of action, or the start fails |
| picking up an item asks `siege` and `cursedweapon` | `loot` owns the rule "may this player pick it up", asked before the item leaves the ground; dropped and picked up are facts |
| `item` reads the bonus tables of `enchant` and `augmentation` | the tables lie in `item`, whose equipment function reads them; the rules of changing an item stay in the two modules |

#### Inside a slice

Each slice is a Spring Modulith application module. Its root package is its API; subpackages are internal unless
declared a named interface. Their names are fixed, and one exists only when it has content:

```
app.l2nx.highfive.<slice>
  (root)       API: facade or service, outbound <Edge>Port, value types and enums carried by commands or view events
  command/     command records (public) and their handlers (package-private)      named interface
  view/        view events and read-only view interfaces                          named interface
  event/       domain events, once another slice reacts to one                    named interface
  system/      systems                                                            internal
  model/       components read by more than their root class, internal types       internal
  template/    static data: templates, loader, registry                           internal
  repository/  @Repository classes, their row records and the slice's value       internal
               transactions (the only writers of the slice's tables)
```

- **`view/` is what an adapter may read.** Components are mutable and owned by their system, so no adapter reaches them.
- **Domain events come with their first consumer,** published through Spring's `ApplicationEventPublisher` to
  `@EventListener` methods, synchronously on the loop: the one exception from §2 (`CreatureDied` to its listeners: 0.5
  µs). A listener that fails is logged and stops nobody. Until then slices call each other's root. The `On*` records of
  `EventDispatcher` stay scripting hooks, since several carry a veto the caller waits for.
- **A hook has a method for each event of the module that owns it, not for each wish of a slice.** `PlayerInventoryHook`
  knows what happens to an inventory: an item leaves, something is put on, what is worn or the weight has changed; and
  only what has to happen within that change goes through it, the rest can wait for a domain event.
- **A command and its one handler sit together;** the handler is package-private, so the named interface shows records
  only.
- **Value types that cross a port** are API and live in the root, not in `model/`.
- **Repositories are concrete classes,** tested against PostgreSQL: one database, one implementation, and the repository
  is already the adapter of that edge. The exception is `ItemRows` in the root of `item`, since value transactions of
  several slices write item rows; a named interface on `item/repository` would open every repository in it, and a root
  class that forwards to it would be a layer without logic.
- **Another slice is used only through its root.** The root may be a class of static methods while the slice only
  changes its own component; as soon as it needs a table, a repository, the clock or another feature it is a bean,
  reached by legacy code over a bridge.

#### Ports

Ports exist only where the edge is a network or another process. Game logic is not split into `api` / `domain` /
`infra`.

| Edge | Into the game | Out of the game | Adapter |
| --- | --- | --- | --- |
| client | command and handler | view event to `ClientPort` (`engine/core`) | `network/protocol/<id>/` (`P267Adapter`) |
| login link | command and handler | `LoginPort` (slice `login`) | `network/gslink/` (`LoginServerLink`) |
| database | — | `@Repository` class in `<slice>/repository/` | the repository itself |
| Kafka | command and handler | a port in the owning slice | the L2NX adapter module (stage 5) |

- **Everything that enters the game is a command,** whatever its source; there are no inbound port interfaces. It is
  named as an intent (`KickAccount`), the answer to a request of the game as a noun (`AuthenticationResult`), its
  handler `<Command>Handler`.
- **`*Port` names only an outbound interface,** `*Adapter` a class that implements one. No `Impl`, no `Gateway`.
- **Adapters live under `network/`** or in an integration module. Slices never depend on `network`, which sees a slice
  only through its root, `command/` and `view/`.

#### Verification

- **Spring Modulith and ArchUnit check the layout on every build** (`SliceLayoutRules`, `ComponentRules`,
  [entities.md §1.5](entities.md#15-rules-checked-by-the-build)) by marker type: `Command`, `CommandHandler`,
  `ViewEvent`. The list of verified slices only grows.
- **Legacy classes a slice still needs are named in one constant,** not tolerated by a pattern
  (`LEGACY_NETWORK_FACADES`); the list never grows.
- **Violations of the imported code are frozen** in a store that only shrinks.

### Moves

They are done slice by slice with `git mv`; a move and a content change are separate commits, so file history survives.
