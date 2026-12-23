# 003 — Engine core: wiring and layout

How the game code is wired with Spring and where it lives. Part of [spec 003](spec.md). Host runtime, lifecycle and
shutdown order: [spec 002](../002-spring-boot-runtime.md).

## 1. Beans and plain objects

- **Spring beans** (singletons, constructor injection through Lombok `@RequiredArgsConstructor`):
  - static data registries ([entities.md §3](entities.md#3-static-data)): the constructor loads nothing, the world
    load calls `load()` in an explicit order, and nothing is loaded on demand;
  - systems (combat, casting, effects, movement, AI, regeneration);
  - global services and partition runtime, the wire-handle allocator, persistence services;
  - handler registries (commands, protocol adapters, admin commands, effect handlers);
  - the services scripts take through their constructor ([spec 015](../015-script-api.md)).
- **Plain objects, never beans:** entities (`Player`, `Npc`, `Item`, ...), their components, partition state,
  events, commands and messages. The engine creates them; they get collaborators from the systems that handle them,
  not through injection. No prototype-scoped beans on the hot path.
- **A bean is named by its full class name** (Spring's `FullyQualifiedAnnotationBeanNameGenerator`): slices and protocol
  adapters may hold classes of one simple name, which clash under the default names. Beans are injected by type;
  `@Bean` methods keep their method name. A component whose bean name is visible outside, such as a health indicator,
  states the name.
- **`getInstance()` singletons become beans** as their subsystem is migrated; callers receive the bean through their
  constructor. A script of the new API gets the services it uses the same way
  ([spec 015](../015-script-api.md)). `StaticLookupArchitectureTest` limits the number of calls of `getInstance()`; it
  only goes down.

## 2. Spring inside partitions

Partition and service loops own their threads ([execution.md §7](execution.md#7-threads)). Spring mechanisms that run
code on other threads are not used in partition code:

| Mechanism                            | In partition and service code | Elsewhere                                                                                                                                                           |
| ------------------------------------ | ----------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `@Scheduled`, `TaskScheduler`        | no: use partition deadlines   | maintenance jobs and background tasks ([execution.md §7.1](execution.md#71-work-routed-into-the-world-partition-e6)); anything touching game state goes to an inbox |
| `@Async`                             | no                            | no need                                                                                                                                                             |
| `@EventListener`, application events | no: use the game event system | lifecycle only                                                                                                                                                      |
| `@Transactional`                     | no                            | persistence services on the persistence executor                                                                                                                    |

## 3. Lifecycle and configuration

- **Start and stop are `SmartLifecycle` phases** after Tomcat's, in this order on start and the reverse on stop.
  The management endpoints answer while the world loads, with readiness `OUT_OF_SERVICE`; liveness stays `BROKEN`
  until the context has started (Boot publishes `CORRECT` only then), so a container healthcheck on liveness needs
  a start period above the load time.
  1. **Network** (`GameServer`, below the partition runtime): starts nothing itself, the Netty IO threads are a
     bean of their own. On stop, last: the farewell to the clients and the close of their connections, a wait for
     their sessions to close, then the accounts still online are reported as left and the GS-link shuts down.
  2. **Classes** (`LinkedClasses`, below the partition runtime): every class of the server is loaded and linked, none of
     its code runs ([#529](https://github.com/l2nx/nx-l2/issues/529)). The JVM would do it at the first use, and the first
     login after a start uses so many classes that it held the world for 44 to 77 ms; with them linked it takes 26 to 32 ms.
     It costs 0.3 s of the start (6,758 classes, CI, 2026-12-23). An AOT cache of the JDK was tried first: the JVM refused
     it, and it fits only the collector and flags it was made with.
  3. **Partition runtime** (`PartitionRuntime.PHASE`, `DEFAULT_PHASE - 512`): the loop threads start, the world
     loop is idle. On stop the loops drain and stop, bounded by `spring.lifecycle.timeout-per-shutdown-phase`.
  4. **World** (above the partition runtime): offers static data and world loading to the world loop as its first
     message, waits for it and until the loop has caught up with the work it left behind
     ([execution.md §7.1](execution.md#71-work-routed-into-the-world-partition-e6)). A
     failure makes `start()` throw: Boot closes the context and the process exits with code 1 before any port
     opens ([spec 002 §3](../002-spring-boot-runtime.md#start)). On stop it offers the shutdown work to the world
     loop and waits for it to the end, unless the loop hangs, as the synchronous save of spec 002 does: players logged out and saved
     ([persistence.md §4](persistence.md#4-write-behind)) and their accounts reported to the login server, the
     global saves (Seven Signs, olympiad, heroes, clans, manor, scripts).
  5. **Game port** (`DEFAULT_PHASE`): binds the port after the world is loaded, so no input reaches a world without
     its data, then starts the GS-link, so the login server lists the server only once it can take players. Boot sets readiness to `ACCEPTING_TRAFFIC` on
     `ApplicationReadyEvent`; no own availability event. On stop, first: the server channel closes and client reads
     stop, so nobody logs in or acts during the save, while the IO threads and the GS-link stay up for it.

- **Engine settings are `@ConfigurationProperties`:** pass budget and minimum, cadences, packets per pass, byte
  budgets, handle quarantine, write-behind interval, loop thread count. They move together with the game settings
  ([#17](https://github.com/l2nx/nx-l2/issues/17)).

## 4. Layout

### Engine

`engine/core` (`app.l2nx.engine.core`) is created by its first package, not at stage 9. A package lands on `main` as
soon as it is complete and tested (unit tests, its ArchUnit rule if any, no stubs or half-built API), ahead of its
first consumer when needed: the earlier the new architecture is in the tree, the earlier legacy code is refactored
onto it and the longer it is exercised. The order follows the stages: `clock` (E5), `identity` (stage 3),
`loop` and `partition` (E6 part 1, before stage 4: `session` implements `InputSource` of `loop.inbox`), `session`
(stage 4), `replication` (E8), `persistence` (E3, E4). It holds the chronicle-agnostic mechanisms:

| Package       | Contents                                                                                          |
| ------------- | ------------------------------------------------------------------------------------------------- |
| `loop`        | partition and service loops, pass phases, loop threads; sub-packages `inbox`, `timer`, `periodic` |
| `clock`       | `GameClock`, RNG                                                                                  |
| `partition`   | partitions, entity transfer, global service base                                                  |
| `identity`    | UUIDv7 generation, wire-handle allocator                                                          |
| `session`     | session queues and their drain, session states, command dispatch, `ClientPort`                    |
| `persistence` | write-behind, value transaction runner, outbox                                                    |
| `event`       | `DomainEvent`, the marker of a fact other slices react to                                         |

Only `session` depends on `libs/network` (its transport, settings and meters); an ArchUnit rule in `engine/core` keeps
the other packages transport-free.
`loop` and `session` know each other on purpose: `session` implements `InputSource` of `loop.inbox`, and `loop` opens
and wakes the network hand-off of a pass through `session.outbound.NetworkHandoff`, so the transport-free rule holds for
`loop` while the pass decides when the event loops wake ([008 §6](../008-network.md)).

Game mechanics shared by chronicles join `engine/` only by proven overlap
([spec 001 §4](../001-project-design.md#4-module-layout)). Such a module (`engine/mail` first) keeps the slice layout
below under `app.l2nx.engine.<module>`, and the chronicle implements its SPI in a slice of the same name.
`engine/geo` is no slice: its root is the query SPI and the package `classic` its default implementation, which the
chronicle's world loader and the geodata editor of the admin commands use directly, because the loader chooses the
implementation and cells exist only in this one ([spec 001 §7](../001-project-design.md#7-spatial-engine)).

### Chronicle

The chronicle server (`app.l2nx.highfive`) is cut by feature, not by technical layer:

```
app.l2nx.highfive
  entity      facades (Player, Npc, Item, ...) and templates
  network     pipeline, protocol registry, protocol/<id>/ adapters (packets), gslink/; no game logic
  session     shared session kernel: `GameContext` and `GameContexts` (the game contexts and their resolvers),
              `SessionKey`
  login       the game server's side of the login server: online accounts, server listing, LoginPort
  character   character list, selection, creation, deletion, restore, restart and enter world: commands and view events; how long
              a character is played
  movement    the periodic systems `player-movement` and `npc-movement`, the root bridge `Movement` for legacy callers;
              the way around what blocks a move (`Routes`); move commands and position view events
  replication what the clients are shown: the view events of doors, fixed objects, fences and `Despawned`, the changed state of creatures sent in the
              replication phase, an event for all who see a creature (the root bridge `Replication` for legacy callers);
              `ClientView` itself lies in `entity`, where
              `World` and `WorldObject` keep it without opening it to other packages
  message     system message keys and parameters, the `MessageShown` view event; sounds, camera, gestures and earthquakes;
              the places marked on the radar of a player, the maps and the compass
  action      the `ActionCancelled` view event
  enchant     the windows of an enchant scroll and an attribute stone; the rules of enchanting are still in the packets
  henna       the hennas of all classes of a player, their rows and what they add to the base stats; the static data is still in `data/xml`
  minigame    what a player keeps for the lottery, the monster race, Block Checker, Kratei's Cube and the Underground Coliseum; the
              games themselves are still in `managers` and `mechanics`
  party       the loot sharing a player offers with an invitation, which matching room a player is in; parties and rooms are still in
              `entity/groups`
  vitality    the vitality points of a player, their use by kills and their recovery; the recommendations a player has received and
              can give, the experience bonus they bring, their rows; Nevit's Blessing and the hunting that earns it
  clan        what a player is in their clan: rank, subunit, rights, social class, apprentice, sponsor; clans and their members are still in `entity/clan`
  couple      the engagement and the marriage of two players, the stored couples
  duel        the part of a player in a duel; the duels are still in `managers` and `entity/actor/holders`
  recipe      the recipe books and the private workshops of players, their rows; crafting is still in `managers`
  warehouse   the window of a warehouse: own, of the clan, freight; who may use it, deposit and withdrawal; the containers are in `entity/itemcontainer`
  shop        the shops of NPCs, of the board and of game masters: who may buy, the window shown last, prices with tax, deals, refund; the exchange by a list
              (multisell) and the points it takes and gives. The lists are still in `data/xml` and `mechanics`
  residence   what the map shows of castles, fortresses, clan halls and the entrances of the seeds; their rules are still in `managers`, `mechanics/siege`
              and `entity/residences`
  cursedweapon  which cursed weapons there are and where, for the map; their rules are still in `managers`
  trade       private stores and the sale of buffs; the lists of a store are still in `network/holders`
  exchange    the hand-to-hand exchange of two characters: who may have one, what both offer, how it ends
  teleport    the bookmarks of a player (My Teleports) and their rows; gatekeepers and scrolls of escape are still in the scripts
  fishing     the cast line of a player, the wait for a bite and the fight with the fish; the static data of fish, rods and lures is
              still in `mechanics/fishing` and `data/xml`, the championship in `managers`
  chat        chat commands, rules and delivery, the `ChatMessage` view event
  shortcut    the key mappings of a character, one per client format, the macros and the shortcuts
  manor       the list of castles with a manor; the rest is still in `managers`
  html        dialogs: `HtmlDialog`, filled in and opened by `Player.showHtml`, their view events; `DialogWindows`, what
              the open pages offer, the `FollowLink` command and the action types with their handlers
  script      scripts that implement `Script` ([spec 015](../015-script-api.md)): how they are found, created and
              registered, what they react to at NPCs, their timers, state and output; the old scripts are still in
              `mechanics/script`
  quest       the quest scope of a script, the quest list of an NPC and the talk about one quest, for old scripts too;
              the progress is still kept in `mechanics/script/QuestState`
  reflection  the reflection scope of a script and the entry into an instance, for old scripts too; the instances are still in
              `entity/instancezone` and `managers/InstanceManager`
  event       the event scope of a script; period, spawns and drops are still in `mechanics/script/LongTimeEvent`
  item  party  raidboss
              what scripts call: `Items`, `Parties`, `GrandBosses`; the rest of these modules is still in `entity` and `managers`
  sevensigns  the sky of the Seven Signs and its view event; opens the map of the world, which shows the period; the rest is still in `mechanics/sevensigns`
  partition   the world partition: world load and shutdown hook, `WorldSystem` (how a slice installs its periodic
              systems into the world loop), the static bridges of legacy code to the world loop and to background tasks
  mail        the chronicle SPI of `engine/mail`: item snapshots and moves, participants
  geo         the static bridge `Geo` of legacy code to `engine/geo` and the doors and fences the engine asks for; not
              a migrated slice
  world       the simulation core: kinds, stats, effects, skills, casting, combat, movement, ai, space
              ([entities.md §1.4](entities.md#14-one-module-for-the-core)); `view`, the read-only views mappers get;
              so far the services scripts call to move, spawn and kill creatures and to let NPCs cast and act
  trade  auction
  clan  siege  olympiad  ...
```

- **`world` is one module and not a slice per system:** its parts need each other, and its packages follow the directions of
  [entities.md §1.4](entities.md#14-one-module-for-the-core) instead of the fixed subpackages below. Slices sit above it; it never names one.
- **A slice owns** its components and systems, its static data loader and registry, its commands and their
  handlers, the view events it emits to clients, its repositories, tables and Liquibase changesets, its
  `@ConfigurationProperties`. Packets belong to the protocol adapters, not to slices
  ([spec 008 §8](../008-network.md#8-ports-and-protocol-adapters)).
- **Catch-all packages dissolve** into slices as code is reworked: `managers`, `util`, `holders`, `taskmanagers`,
  `data/xml`, and the stage 3 `repository` groups ([#49](https://github.com/l2nx/nx-l2/issues/49)).

#### Modules

The target of the migration: 46 modules in six layers. A module appears with its first delivery, and from then on Spring Modulith checks its
dependencies (`allowedDependencies`).

| Layer        | Modules                                                     |
| ------------ | ----------------------------------------------------------- |
| 0 engine     | `engine/core`, `engine/geo`, `libs/*`                       |
| 1 shown      | `message`                                                   |
| 2 simulation | `world`                                                     |
| 3 talk       | `html`, `chat`, `script`                                    |
| 4 base       | `item`, `party`, `clan`, `quest`, `reflection`, `residence` |
| 5 features   | all others                                                  |
| 6 operations | `admin`, `ban`, `autohunt`, `communityboard`                |

- **Dependencies point down only.** Inside a layer only the edges of the table below are allowed.
- **`combat` and `skill` are slices of their own for now,** although the target takes them into `world`: they were cut out of `Creature` and `Player` before `world` exists as a module. `combat` has the blows, restart points, resurrection and what a death costs, `skill` the casts, the hits of a
  skill, cooldowns, learning and who sees the icons of effects. The effects themselves are still in `mechanics.skill` and `entity`. `skill` depends on neither `inventory` nor `party`, which show what it tells.
- **Upwards there are two ways:** a lower module publishes a fact, or asks a rule through an interface it owns and a higher module implements.
- **Two modules that must call each other** first look for the direction with these two ways. They are one module only when the game itself makes them one thing.
- **No module without a rule or a state of its own.** What only shows something on the screen belongs to `message`.
- **`inventory` stands above `item`:** `item` holds what an item is and how it moves, `inventory` the commands of the player, which ask the exchange, the stores and fishing whether they may.
- **`couple` stands apart from `friend`:** engagement and marriage have their own rules and their own table and share nothing with the friend list but the check that the two are friends.

| Module                                                                          | Takes in                                                                                                                                                                                                        | May also depend on, inside its layer                                     |
| ------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------ |
| `message`                                                                       | message, action (the answer to a refused action), radar, scene, event, sound                                                                                                                                    | -                                                                        |
| `world`                                                                         | kinds, vitals, stats, effects, skill, casting, combat, movement, ai, class and level of `Player`, space, visibility, spawn, zone, transformation, vehicle movement, the hooks scripts answer, `PlayerLifecycle` | its packages: [entities.md §1.4](entities.md#14-one-module-for-the-core) |
| `html`                                                                          | html, typed dialog actions, tutorial window                                                                                                                                                                     | -                                                                        |
| `chat`                                                                          | chat, announcement, NPC speech, on the screen too                                                                                                                                                               | -                                                                        |
| `script`                                                                        | how a script registers, its links, timers and state (spec 015); the hooks themselves stay in `world`; quests, reflections and events bring their scopes                                                         | `html`, `chat`                                                           |
| `item`                                                                          | item, `GroundItem`, appearance, containers, value moves, equipment bonuses                                                                                                                                      | -                                                                        |
| `request`                                                                       | what one player asks another for: one open request each, its end                                                                                                                                                |
| `party`                                                                         | party, matching rooms, command channel, who shares the rewards and the loot of a kill                                                                                                                           | `item`                                                                   |
| `clan`                                                                          | clan, alliance, crests, clan skills, clan warehouse rules                                                                                                                                                       | `item`                                                                   |
| `quest`                                                                         | quest log with its commands and events, quest progress, the quest scope of a script                                                                                                                             | `item`, `party`, `clan`, `reflection`                                    |
| `reflection`                                                                    | instances: templates, entry conditions, lifetime                                                                                                                                                                | `party`                                                                  |
| `residence`                                                                     | castle, fort, clan hall: ownership, treasury, functions, doors                                                                                                                                                  | `clan`, `item`, `party`                                                  |
| `character`                                                                     | login lobby, creation, deletion, secondarypassword, world entry, play time, offline characters                                                                                                                  | -                                                                        |
| `henna`, `shortcut`, `rebirth`, `schemebuffer`                                  | the same                                                                                                                                                                                                        | -                                                                        |
| `vitality`                                                                      | vitality, recommendation, Nevit                                                                                                                                                                                 | -                                                                        |
| `pet`                                                                           | pet growth, food, inventory, mount, companions                                                                                                                                                                  | -                                                                        |
| `fishing`, `teleport`, `petition`, `duel`, `couple`, `raidboss`, `cursedweapon` | the same                                                                                                                                                                                                        | -                                                                        |
| `block`                                                                         | whom a player does not want to hear; asked by `friend`, `request`, `chat`, `mail`                                                                                                                                | -                                                                        |
| `friend`                                                                        | friends, private messages                                                                                                                                                                                        | -                                                                        |
| `enchant`, `augmentation`, `recipe`, `itemauction`                              | the same; attributes in `enchant`                                                                                                                                                                               | -                                                                        |
| `shop`                                                                          | shops of NPCs, of the board and of game masters: windows, prices, deals, refund; multisell                                                                                                                                                                                         | -     |
| `trade`                                                                         | privatestore, offline stores                                                                                                                                                                                    | `recipe`                                                                 |
| `loot`                                                                          | how the drop of a monster reaches a bag; picking up and putting on the ground; what a death costs                                                                                                               | -                                                                        |
| `exchange`                                                                      | exchange (hand to hand)                                                                                                                                                                                         | -                                                                        |
| `warehouse`                                                                     | the window of own warehouse, clan warehouse and freight                                                                                                                                                         | `exchange`, `clan`                                                       |
| `inventory`                                                                     | what a player does with its own bag: list, use, take off, drop, destroy, shots in automatic use                                                                                                                 |
| `premium`                                                                       | premium, itemmall, game points                                                                                                                                                                                  | -                                                                        |
| `manor`                                                                         | manor                                                                                                                                                                                                           | -                                                                        |
| `siege`                                                                         | siege, territorywar, siege guards                                                                                                                                                                               | -                                                                        |
| `sevensigns`                                                                    | sevensigns, festival                                                                                                                                                                                            | -                                                                        |
| `olympiad`                                                                      | olympiad, hero, observers                                                                                                                                                                                       | -                                                                        |
| `minigame`                                                                      | minigame, custom events, events with a period (`event`)                                                                                                                                                         | -                                                                        |
| `vehicle`                                                                       | boats, airships as a feature: routes, tickets, docking                                                                                                                                                          | -                                                                        |
| `admin`                                                                         | GM commands                                                                                                                                                                                                     | everything                                                               |
| `ban`                                                                           | ban, bot reports, captcha                                                                                                                                                                                       | `admin` no, everything below yes                                         |
| `autohunt`                                                                      | autohunt, offline play                                                                                                                                                                                          | everything below                                                         |
| `communityboard`                                                                | communityboard                                                                                                                                                                                                  | everything below                                                         |

Edges that point up today and how each is turned:

| Today                                                          | Turned by                                                                                                                                                                       |
| -------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `Creature` knows clan, party, duel, olympiad, siege            | `controller()`, hostility rule, components of the features                                                                                                                      |
| `residence` asks `siege` (22 shared classes)                   | `residence` owns the question "under siege?", `siege` answers it; ownership changes are facts                                                                                   |
| `clan` asks `residence` (14)                                   | a clan does not know its castle; `residence` finds the owner                                                                                                                    |
| `item` asks `pet` (15)                                         | a pet has a container of `item`; `item` does not know pets                                                                                                                      |
| `item` asks `enchant` (12)                                     | an item carries its values, `enchant` changes them through the API of `item`                                                                                                    |
| `item` asks `quest` (9)                                        | quest items are a flag of the template, quests listen to "item obtained"                                                                                                        |
| `world` asks `item`                                            | worn-equipment facts handed down as a value                                                                                                                                     |
| `character` sends the first packets of 15 slices               | `PlayerLifecycle.entered`                                                                                                                                                       |
| a hit or a cast takes arrows, shots and items                  | before the effect `world` asks once "take what this action consumes"; `item` takes all of it or refuses the action                                                              |
| `Attackable` drops items and shares experience                 | `CreatureDied` carries the damage shares; `loot` gives what drops, `party` says who gets it and shares the experience; `vitality` answers a rule of `party`                     |
| `World` creates and shows the item on the ground               | `GroundItem` extends `WorldObject` in the module `item`; `world` knows only the parent                                                                                          |
| castles, forts and halls change regeneration inside `Formulas` | they add a stat modifier with themselves as its source                                                                                                                          |
| a chat channel looks up a party, a clan or a petition          | `chat` owns the interface of a channel (who speaks, who hears, how often) and the modules register theirs; `friend` and `ban` answer "may it be delivered"                      |
| a dialog link calls a shop or a teleporter                     | a `DialogAction` is data; the module registers its handler, exactly one per kind of action, or the start fails                                                                  |
| picking up an item asks `siege` and `cursedweapon`             | `loot` owns the rule "may this player pick it up", asked before the item leaves the ground; dropped and picked up are facts                                                     |
| `item` reads the bonus tables of `enchant` and `augmentation`  | the tables lie in `item`, whose equipment function reads them; the rules of changing an item stay in the two modules                                                            |

#### Inside a slice

Each slice is a Spring Modulith application module. Its root package is its API; subpackages are internal unless
declared a named interface. The subpackage names are fixed, and a subpackage exists only when it has content:

```
app.l2nx.highfive.<slice>
  (root)       API: facade or service, outbound <Edge>Port, value types and enums carried by commands or view events
  command/     command records (public) and their handlers (package-private)      named interface
  view/        view events and read-only view interfaces                          named interface
  system/      systems                                                            internal
  model/       components read by more than their root class, internal types       internal
  template/    static data: templates, loader, registry                           internal
  repository/  @Repository classes, their row records and the slice's value    internal
               transactions (the only writers of the slice's tables)
```

- **`view/` is what an adapter may read:** the view events and the read-only views a mapper reads to serialize them.
  Components implement those view interfaces; they are mutable and owned by their system, so no adapter
  reaches them.
- **Domain events come with their first consumer.** A slice gets an `event/` package, and the engine a `DomainEvent` marker, when
  another slice reacts to one of its facts; the event is published synchronously inside the partition through
  Spring's `ApplicationEventPublisher` (`DomainEvents` for code that is no bean). Publishing `CreatureDied` to its listeners costs 0.5 µs and 1.3 KB (JMH `DomainEventBenchmark`, 2026-12-22). A listener that fails is logged and counted and stops neither the
  publisher nor the other listeners. Until then slices call each other's root API. The Mobius `On*` records of
  `EventDispatcher` stay scripting hooks (several carry a veto or a filter the caller waits for) and migrate to
  domain events slice by slice in E10.
- **A command and its one handler sit together** in `command/`; the handler class is package-private, so the named
  interface exposes the records only.
- **Value types that cross a port** (a chat type, a move input, a message key, a failure reason) are API and live in
  the root, not in `model/`.
- **Repositories are concrete classes,** not an interface and an adapter: there is one database and one
  implementation, and the repository is already the adapter of that edge. They are tested against PostgreSQL.
  One exception: the item rows of characters, which the value transactions of several slices write (mail, freight),
  are reached through the interface `ItemRows` in the root of the `item` slice, implemented by its repository. Another
  slice sees only a slice's root, so the rows need a root type; a root class forwarding to the repository would be a
  layer with no logic of its own, and a named interface on `item/repository` would open its row records and every
  repository in it.
- **Another slice is used only through its root API.**
- **A root may be a class of static methods** while the slice only reads and changes its own component (`EnchantWindows`). It may read `World` and send view
  events about its component. As soon as it needs a data table, a repository, the clock or another feature it is a bean, and legacy code reaches it over a
  bridge, as with `ChatService` and `Hennas`.

#### Ports

Ports exist only at the outer edges that are a network or another process. Game logic is not split into `api` /
`domain` / `infra`.

| Edge       | Into the game       | Out of the game                              | Adapter                                  |
| ---------- | ------------------- | -------------------------------------------- | ---------------------------------------- |
| client     | command and handler | view event to `ClientPort` (`engine/core`)   | `network/protocol/<id>/` (`P267Adapter`) |
| login link | command and handler | `LoginPort` (slice `login`)                  | `network/gslink/` (`LoginServerLink`)    |
| database   | —                   | `@Repository` class in `<slice>/repository/` | the repository itself                    |
| Kafka      | command and handler | a port in the owning slice                   | the L2NX adapter module (stage 5)        |

- **Everything that enters the game is a command,** whatever its source; there are no inbound port interfaces. A
  command is named as an intent (`KickAccount`, `SendChat`); the answer to a request the game made is a noun
  (`AuthenticationResult`). Its handler is `<Command>Handler`.
- **An outbound port is an interface named `<Edge>Port`.** `*Port` names only interfaces; the class implementing
  one is an adapter and may carry the `Adapter` suffix (`GameClientAdapter`). The suffixes `Impl` and `Gateway` are
  not used.
- **Adapters live under `network/`** (or in an integration module). Slices never depend on `network`; `network`
  sees a slice only through its root, `command/` and `view/`.

#### Verification

`SliceLayoutRules` in the `boot` tests checks the layout on every build:

- **Spring Modulith** `ApplicationModules.verify()` over the migrated slices: no cycles, no access to another slice's
  internals. Legacy packages are excluded, and the list of verified slices only grows as slices migrate.
- **ArchUnit:** the fixed subpackage names; by marker type, a `Command` is a public record in `command/`, a
  `CommandHandler` is package-private there with a non-public constructor and is named `<Command>Handler` after the
  command it handles, and `command/` holds nothing else; `ViewEvent` types only in `view/`; `*Port` only as interfaces in a slice root or `engine/core`; `@Repository` only in
  `<slice>/repository/`; no `*Impl` or `*Gateway` types; no slice depends on `network`.
- **Components:** `ComponentRules` checks that a feature component is plain state and that only its own slice changes it
  ([entities.md §1.5](entities.md#15-rules-checked-by-the-build)).
- **Legacy classes a slice still needs are named, not tolerated by pattern:** a slice migrated before the port
  framework covers its whole path may use a few legacy `network` classes (the game client, its disconnection, the
  server packets it still sends). They are listed in one constant of the rules (`LEGACY_NETWORK_FACADES`), every
  entry leaves the list when the slice moves to commands and view events, and the list never grows.
- **Engine modules** (`engine/<module>`, e.g. `engine/mail`) keep the same layout rules, and chronicle code reaches
  them only through their root and published packages, never their internals (`system`, `model`, `template`,
  `repository` of `engine/mail`).
- **Legacy violations are frozen,** not allowed: a rule the imported code breaks is a `FreezingArchRule` with its
  violation store in the repository. A new violation fails the build; fixed ones leave the store, so it only
  shrinks.

### Moves

The rework is thousands of moves. They are done slice by slice with `git mv`; a move and a content change are
always separate commits, so file history survives. Scripts follow the facades and are moved by the same rules.
