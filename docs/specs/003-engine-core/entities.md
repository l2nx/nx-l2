# 003 — Engine core: entities, events, global services

How game objects are modelled, how they refer to each other, how events and side effects flow inside a partition, and
how state shared by several partitions is owned. Part of [spec 003](spec.md).

## 1. Entity model

Decision of 2026-12-21 for [#348](https://github.com/l2nx/nx-l2/issues/348): **a flat set of kinds, composed of
components, changed only by systems.** No class inherits game behaviour from another.

### 1.1 What is wrong with the class tree

82 classes under `WorldObject` answered five different questions with one mechanism, the class (measured on
`26b58e7c1`):

- **What is it?** 3,160 checks and casts in 655 files; `Creature` asked its own type 182 times.
- **What can it do?** Subclasses switch inherited behaviour off: of 601 overrides 30 are empty and 77 return a constant.
- **Who does it belong to?** `asPlayer()` returned the owner for a summon, a trap, even an item, so every rule about "a
  player's side" had to remember who is not a `Playable`.
- **May A attack B?** Overridden in 25 classes, besides `instanceof` in the AI.
- **What does it offer in a talk?** A class per profession, found by `Class.forName`; 40 of 64 have no field of their
  own.

Order hides in `super` calls (a death ran through up to five overrides), and an item in a bag was a world object with a
position and viewers.

### 1.2 The model

```mermaid
flowchart LR
    subgraph Kind["Kind: what it is"]
        Player & Npc & Summon --> Creature
        Creature & Door --> Damageable
        Damageable & StaticObject & Fence & Vehicle & GroundItem --> WorldObject
    end
    Creature --> Core["Core components: vitals, stats, movement, effects, skills, combat, casting, ai"]
    Npc --> N["aggro"]
    Door --> V["vitals, stats"]
    Player --> F["Feature components: duel, fishing, private store, henna ..."]
    Systems["Systems (beans of the slices)"] -->|"the only writers"| Core & N & F & V
```

- **Kind.** Eight final classes; the abstract ones above hold identity, place and components and have no method to
  override. A trap, a decoy and an effect point are NPCs with a master, a monster is an NPC with an aggro list and a
  drop table.
- **`Damageable`** is what a blow can strike, a creature or a door. A sealed class and not an interface, since what is
  struck is always in the world: a blow knows its place without a cast.
- **HP goes down in one class,** `Damage`, with a method for each kind of target that is read from top to bottom. HP, MP and CP
  live in `Vitals`, which knows no packet, timer or rule and is written through `Health`; `VitalsArchitectureTest` holds both. A
  target that decides for itself who can hurt it, such as a gate, a siege flag or a ward, says so through `DamageRule`. Rejected:
  overrides in fifteen classes, where a blow at a player had to be read in four files.
- **Component.** The state of one concern and its own invariants (HP between 0 and the maximum). It knows no other
  component, packet or rule and starts no timer.
- **System.** The logic of one concern, without state of a single entity. Only the system that owns a component changes
  it.
- **Master.** `master` is a handle (§2); `controller()` answers which player stands behind something. "Is it a player"
  is `instanceof Player`. An item has an owner, not a controller.
- **What it is, who drives it and how it looks are three things.**
  - A `Player` may have no session (an offline store, a character playing by itself): client and AI call the same
    systems, and no game rule asks whether there is a session.
  - `looks` holds the form shown. A decoy has the figure of its owner; a mapper chooses the packet by the form, never by
    the kind.
- **NPC roles.** What an NPC offers in a talk is a stateless handler, a bean chosen by the template's `type`. The
  datapack does not change.
- **Place** is a space with coordinates in it, changed in one step (`World.enter`, `move`, `leave`), so nothing sees an
  object half in the world. The open world is no instance: who asks for the instance of a player gets one or `null`, and
  neither 0 nor -1 names any.
- **Visibility** changes in one place, `World.visibilityChanged(object)`, whatever the cause: whoever changes an input
  of the rule calls it.
- **Hostility.** `Hostility` answers who may attack whom, who attacks on sight and what takes damage. The relation
  belongs to a pair and is never state of one entity, so the shared state of an entity can be serialized once for all
  viewers.
  - The first rule that applies answers; `HostilityTest` is that order as a table.
  - The side of an NPC is data, its `Disposition`; a script changes that and no flag beside it. Whether it takes damage
    follows from it, not from the class ([#353](https://github.com/l2nx/nx-l2/issues/353)).
  - Range, sight and stealth are what an AI perceives, not hostility.
  - A question between two players costs 60 to 105 ns (`HostilityBenchmark`; 38 to 55 before, when less was asked).
    Sieges and castles are not measured. All pairs of 2,000 players are about 0.4 s, so a walk over the pairs of a crowd
    is done in portions.
  - **Decided by us, not known of the retail server:**
    - a peace zone protects from both sides: one of attacker, master and target in it is enough;
    - a summon is judged by its master, as attacker and as target;
    - a command channel is spared like a party, but opponents of an olympiad match or an event fight even if they share
      one;
    - the side in a siege is never stored in a player ([#394](https://github.com/l2nx/nx-l2/issues/394)), since a clan
      takes part in several at once and its members come and go: `SiegeSides` answers from the registration. Who stands
      in none of its sieges shows a castle before a fort before a clan hall, as the client has room for one. Every way
      to attack gets the same answer, also when only one of the two is in the zone; in the siege of a fort or a clan
      hall only area skills and cubics spare the own side;
    - the attackers of a castle spare each other until it changes hands for the first time; from then on only the own side is
      spared, and who attacked together is an enemy;
    - nothing harmful reaches the opponent before the olympiad match starts;
    - a hit that takes no HP has no consequence: no absorption, reflection, hate or triggered skill;
    - a guard looks for the summon it attacks, not for its hidden master.
  - It still asks the class of siege objects, traps and beasts until steps 4 and 9 (§1.12).

### 1.3 Two groups of components

|              | Core                                                          | Feature                                                     |
| ------------ | ------------------------------------------------------------- | ----------------------------------------------------------- |
| Examples     | vitals, stats, movement, effects, skills, combat, casting, ai | duel, fishing, henna, private store, recipe book            |
| Who reads it | many systems, on every hit or pass                            | its own slice                                               |
| Where it is  | a final field of the kind: `target.vitals()`                  | a slot of the entity, found by a key only the slice can see |
| Absent       | never: a kind has it or its type has no such method           | `null`: the player is not in a duel                         |

- **`aggro` is a core component of every `Npc`,** empty for a merchant: the AI and every hit read it. Whether an NPC may
  be attacked is a question for hostility.
- **An NPC pays only for what differs from its template:** shared tables are copied on the first change, slots and maps
  are made on first use.
- **Why slots.** With a field per feature `Player` and every slice depend on each other. The `ComponentKey` is private
  to the root of its slice, so nobody else reaches the state, and the layout behind the key can change without touching
  a slice.
- **A component is found without a walk.** A player in a fight has 30 to 38 of them, nearly every NPC has one (load bots,
  2026-12-24). Each key takes a number with its first component, the entity has one bit for each number that is there, and
  the bits below tell the place in the array. A single one is kept without an array. A test of the build holds the number
  of keys below the number of bits.
- **What it costs,** beside 36 others (`ComponentBenchmark`, 2026-12-24, CI run 51649271963): one that is there 6.3 ns, an
  absent one 4.1 ns against 4.8 ns for a plain field, attach and detach together 77 ns. The walk it replaced took 21.5 ns
  where this way took 5.8 ns (both in run 51647079604; the two runs had different machines).
- **An attach or detach outside the world loop corrupts more than its own state:** it may shift the places, and another
  key then gets a component that is not its own. Without `-ea` nothing reports it, so a `ClassCastException` at a
  component means an attach or detach from a wrong thread.
- **Why not slots for everything:** `target.vitals()` is checked by the compiler and cannot be `null`.
- **Why not a map in the system:** each slice would have to clean up at every way out of the world, and a forgotten one
  leaks a player. A component leaves memory with its entity.
- **A script may attach state of its own** with a key in a constant of its class: plain data that never refers to the
  script.

### 1.4 One module for the core

The kinds, the core components and their systems are one module, `world`: they need each other, and as slices they would
form a cycle, which Spring Modulith rejects.

| Package    | Holds                                                | May know                                          |
| ---------- | ---------------------------------------------------- | ------------------------------------------------- |
| `kind`     | the kinds, `Damageable`, `ComponentKey`              | the components of every package, no system        |
| `stats`    | stats and vitals                                     | nobody                                            |
| `effects`  | the effects on a creature: stacking, duration, ticks | `stats`                                           |
| `space`    | place, regions, visibility                           | nobody                                            |
| `movement` | movement and routes                                  | `stats`, `space`                                  |
| `skills`   | known skills, cooldowns                              | `stats`                                           |
| `combat`   | attack, damage, death, aggro                         | `stats`, `effects`, `space`, `movement`, `skills` |
| `casting`  | casts and their targets                              | the same and `combat`                             |
| `ai`       | what a creature does next                            | all of them; nobody knows `ai`                    |

- **No interfaces between these packages;** ArchUnit pins the directions, between components and systems. A component
  knows no kind; systems may take one as a parameter.
- **An effect that deals damage does not turn `effects` against `combat`:** its handler lives above the core and asks
  the damage system.
- **Facts go up, rules are asked.** The core names no feature: it publishes what happened (`CreatureDied`), and it asks
  rules through interfaces it owns (hostility, damage reduction, what an attack consumes).
- **Items are above the core,** `GroundItem` too. `item` hands the core one value with the facts of what is worn.
- **An object of the world stays in `entity.actor`, its rules go into the slice** (`Door`, `Vehicle`). The class holds only its
  state there: where it is, how it moves, who is on board. Packets, routes, licences and timetables are of the slice. Rejected:
  the class in the slice, since `movement` asks a player for its ship and `vehicle` ends the walk of a passenger, a circle.
- **Which classes a character has and which is in play is of the slice `playerclass`,** and everybody asks it there; `subclass`
  above it adds, changes and replaces them. Shortcuts, recipes and hennas ask for the class while a change of the class calls
  them, so one slice for both would be a circle. Rejected: leaving the questions on `Player`.
- **What a death costs and in which order is a slice of its own,** `death`, above `combat`, `loot`, `vitality` and `clan`; only
  `Player` calls it. In `combat` it would close a circle, since vitality and loot depend on combat already. Rejected: an event with
  listeners, which promise no order.

> 🤖 Machine decision, 2026-12-24: these three places were chosen by us while the code moved. Not validated by a human.

### 1.5 Rules checked by the build

1. Kinds and components declare no overridable method; no class extends a kind (ArchUnit).
2. A component depends on no system, repository or packet and starts no timer; it may keep the handle of a deadline its
   system started.
3. A method of a component that is not in its read-only view is called only from the slice that owns it. In tests the
   slice's own tests call everything, others set the state through the root API or the owner's fixtures.
4. A script's component has no field of a script type.
5. `EntityFacadeSizeTest` limits the fields and methods of `Player` and `Creature` until they are kinds as above.

### 1.6 Contact with the other parts

- **Replication.** A setter marks the group of its component, so no caller can forget it, and a component knows neither
  its entity nor replication. The values are read once per pass, after the side effects. Mappers get read-only views,
  never the entity; what depends on the viewer comes from hostility and visibility beside them.
- **The groups are decided by who sees them, not by the packets of one client,** and never mix viewers with the owner,
  or a change of fame would send a player's looks to a whole siege. *Viewers:* place, vitals, speed, identity (level,
  class, race), looks, equipment, standing (karma, PvP flag, hero, side), clan, activity (sitting, store, fishing).
  *Owner:* combat stats, progress (exp, SP, load, fame, vitality).
- **Persistence.** A slice registers a `PlayerTable` bean per table; the rows reach it in `loaded`
  ([persistence.md §4.1](persistence.md#41-aggregates-and-parts)).
- **Coming, going and changing class** is one interface, `PlayerLifecycle`, and not a set of events: owning state for a
  player means answering all of these questions, in one place.

  | Call | When | What a slice does there |
  | --- | --- | --- |
  | `loaded` | rows are read, not in the world yet | attach the component built from its rows |
  | `entered` | in the world | start deadlines, send its view events |
  | `leaving` | still in the world, party and clan still reachable; once for each `entered` | stop deadlines and keep the time left, give back what is borrowed |
  | `classChanged` | another class is active and its skills are in; the limits of HP and the client follow | exchange what the class gives, end what does not survive |
  | `classRemoved` | the class at an index is gone or about to be replaced | forget what was kept for it |

  - The save follows `leaving`, so nothing done there is lost. Slices do not depend on each other's order inside a step;
    what the client must get in a fixed order at world entry is a step of the service, before `entered`.
  - **A failure never costs saved rows.** The save compares memory with the database, so a missing component would
    delete rows. `loaded` fails: the character does not enter and nothing of it is saved. `leaving` fails: the component
    stays attached and is saved as it is. The others are logged, and the remaining slices still run.
  - A stopping server starts no value transaction in `leaving` and breaks up no group of offline characters: nobody
    would finish the first, and the second would be saved.
  - **State per class is kept for all classes at once,** so a change of class builds nothing and cannot fail half way.
    What a class gives is exchanged in one operation: between taking away and giving anew the limits of HP would cost
    the player HP. If the new one cannot be built, the character is left without it and never with that of the old
    class.

- **Death.** One place marks the creature dead, publishes `CreatureDied` and runs the fixed steps; until step 7 it is
  `Creature.doDie`, final, with overrides of `die`, and for a player `Death`.
  - The script hook of a player or a summon runs before the death and may refuse it; nobody can refuse `CreatureDied`.
    It comes before the steps, so a listener finds the items still in the bag and the effects still on.
  - Listeners never depend on each other's order. Where one step decides about another (who drops a cursed weapon loses
    no items to karma), both are steps. Karma goes last, since what falls and the penalty are reckoned from it. Reviving
    or moving the dead is a task of its own, after the steps.
- **Scripts** keep receiving `Player`, `Npc` and `Creature`; actions move to the script context (§7).

### 1.7 Models compared

|                       | A. Tree plus components                               | **B. Flat kinds plus components**                | C. Archetype ECS                                                             | D. Primitive arrays plus thin objects |
| --------------------- | ----------------------------------------------------- | ------------------------------------------------ | ---------------------------------------------------------------------------- | ------------------------------------- |
| Understand            | the five questions stay mixed; order stays in `super` | one place per question; a kind lists what it has | one mechanism for everything, but "what is a door" is found only at run time | two representations of one thing      |
| Test                  | a rule needs a whole `Player`                         | a rule needs two components                      | as B                                                                         | as B, plus index bookkeeping          |
| Hot path              | pointer to the object, then to the state              | the same number of steps                         | fast walks over one archetype; a hit is a random lookup                      | the fastest walk                      |
| Scripts (1,290 files) | unchanged                                             | same types, actions renamed mechanically         | 17,500 typed calls become lookups by id                                      | as today                              |
| Verdict               | rejected: keeps the cause                             | **chosen**                                       | rejected                                                                     | kept as a tool inside B               |

- **Decoupling is the real gain of ECS, and B has it:** state without behaviour, behaviour without state, side effects
  deferred to one place (the rules of Overwatch's ECS).
- **The speed has little to work on.** ECS is fast when a system walks many entities of one shape; here about 75 % of
  loop time in a crowd is broadcasts, 10 % simulation, and a hit goes to one random target.
- **Java has no arrays of structures,** so an archetype gives no locality unless a component is split into primitive
  arrays by hand. That is D, for one component where a profile asks for it.
- **B allows parallel work too:** in a phase that only reads (updates of replication, targets of the AI, sight and
  paths, the diff of a save) workers may get read-only views while the loop waits and applies their results afterwards
  in a fixed order. A write from a worker fails at the owner check.
- **B says at compile time what a door can do,** and the types scripts use stay.
- **Others:** an Unreal actor is a container of components, that is B. A game server that gave its
  player helper objects still has a header of 175,000 characters for it: they do not stop the growth, the rules of §1.5
  do.

### 1.8 Where every class goes

All 82 classes of today. Role: a talk handler (§1.2). Rule: hostility or damage rules. The state of an NPC that belongs
to one feature goes to a component of that slice.

| Today | Becomes |
| --- | --- |
| `WorldObject`, `Creature` | stay as abstract parents, `Creature` of three kinds |
| `Playable` | gone: "on a player's side" is `controller() != null` |
| `Player`, `Npc`, `Door`, `StaticObject`, `Fence` | kinds of the same name |
| `Summon`, `Pet`, `BabyPet`, `Servitor` | kind `Summon`. A pet has the component pet growth (level, exp, food, control item, inventory), a servitor its contract (lifetime, item upkeep); a baby pet is a pet with a supporting AI |
| `Vehicle`, `Boat`, `AirShip`, `ControllableAirShip` | kind `Vehicle` with passengers and route; the vehicle type is data; a controllable airship adds a component with captain, fuel and owner clan |
| `Item` | not a world object; on the ground a `GroundItem` holds it |
| `Decoy`, `Trap`, `EffectPoint` | `Npc` with a master; a decoy has the form of its master, a trap a component with charge, lifetime and who discovered it |
| `Attackable`, `Monster` | `Npc`: aggro is core, spoil, seed, absorb, over-hit and minions are components, drop comes from the template |
| `RaidBoss`, `GrandBoss` | `Npc`; status and respawn belong to the spawn record of the slice `raidboss`, curse and vitality rules read the template |
| `Chest`, `RiftInvader`, `FestivalMonster`, `EventMonster`, `Block` | `Npc` with a component of the slice (special drop, festival bonus, event flags, block colour) and a rule |
| `FeedableBeast`, `TamedBeast` | `Npc`; a tamed beast has a master and a component with food, home and lifetime |
| `Guard`, `QuestGuard`, `FriendlyMob` | `Npc` and a rule |
| `Defender`, `FortCommander` | `Npc`, a component that names its residence, a rule and the siege AI |
| `Artefact`, `SiegeFlag`, `Tower`, `ControlTower`, `FlameTower`, `TerritoryStructure`, `TerritoryWard`, `UCTower` | `Npc`, a component of the slice (siege, clan, team, trap zones) and a damage rule |
| `TerrainObject`, `FlyTerrainObject` | `Npc`, template flags |
| `Folk`, `Trainer`, `Adventurer`, `Merchant`, `Fisherman`, `PetManager`, `Teleporter`, `Warehouse` | `Npc` and a role; the price list of a merchant is template data |
| `VillageMaster`, `VillageMasterDElf`, `VillageMasterDwarf`, `VillageMasterFighter`, `VillageMasterKamael`, `VillageMasterMystic`, `VillageMasterOrc`, `VillageMasterPriest` | `Npc` and one role with the race and class rule as data |
| `Doorman`, `CastleDoorman`, `ClanHallDoorman`, `FortDoorman`, `ClanHallManager`, `FortManager`, `FortLogistics`, `Auctioneer`, `BroadcastingTower` | `Npc` and a role of the slices `residence` and `siege`; pending bids of the auctioneer belong to its slice |
| `SignsPriest`, `DawnPriest`, `DuskPriest`, `FestivalGuide`, `DungeonGatekeeper` | `Npc` and a role of `sevensigns`; the festival a guide serves is data |
| `OlympiadManager`, `RaceManager`, `KrateisCubeManager`, `KrateisMatchManager`, `UCHelper`, `UCManager`, `SchemeBuffer` | `Npc` and a role of the slice; the arena of a match manager is data |

What is often taken for a kind and is not:

- **Cubic:** a component of the character with its cubics; never in the world.
- **Agathion:** a number in `looks`.
- **Mount:** a component of the player (NPC template, level, food) that changes speed and looks; the pet leaves the
  world while it is ridden.
- **Siege weapon:** a `Summon` whose template has the race siege weapon; what it may damage is a rule.
- **Cursed weapon:** a record of the slice `cursedweapon` about one item, held by a player or lying as a `GroundItem`.

### 1.9 First slice: the enchant windows

Two windows open and close on their own, so they are two components, and open means that the component is there.

- **What closes a window:** the client, the end or refusal of the enchant, its scroll or stone leaving the inventory, a
  warehouse or an exchange with a pet (the scroll window only). Not a teleport, a death or walking away. While one is
  open, the player cannot log out.
- **An item in a window cannot be given away.** Every way out asks `EnchantWindows.holds`, through
  `Player.checkItemManipulation`, `Player.validateItemManipulation`, `Item.isAvailable` or, for destroying and listing
  in a store, itself. A multisell or a quest may still use it up, and it drops at the death of a player killer; then the
  window closes.

### 1.10 How a feature leaves `Player`

One feature is one delivery.

1. **List the state:** every reader and writer, and what ends it today (logout, death, teleport, class change, an item
   that goes).
2. **Cut the component by its life.** What opens and closes on its own is a component of its own: no flag, no empty
   value. It holds plain state and handles, never a `Player`, an `Item` or a timer that outlives it.
3. **Place it** as a private nested type beside its key in the root class; a file of its own only when something else
   reads it. A root of over 300 to 400 lines holds two subjects.
4. **Write the root in the words of the game** (`holds`, `takeOut`), not as setters. Static methods while it touches
   only its component, a bean as soon as it needs a repository or `PlayerLifecycle`.
5. **Rewrite the callers and delete the old members** in the same delivery; no delegate stays. Lower the limits of
   `EntityFacadeSizeTest`.
6. **Keep the behaviour, write down what is odd,** or fix it in a commit of its own.
7. **State with rows:** `PlayerTable.rows` does not check whether the component is there: a save that took a missing one
   for an empty one would delete the rows. A row record with an array needs its own `equals`, or every save writes it
   again.
8. **Test** the root inside a pass, and each way in or out that the feature guards through the packet that uses it.

For the reviewer: every rewritten condition against the old one, negations included; every method that needs the
component, reached without it.

### 1.11 A constructor starts nothing

An object that never entered the world would be held by the loop until somebody stops it. Timers start in `entered` and
stop in `leaving`.

### 1.12 The way there

Every step lands in pieces of hours, and the server is playable after each.

| #   | Step                                                                                               | Removes                                                                   |
| --- | -------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------- |
| 1   | The size limit; `ComponentKey` and the slots; the build rules of §1.5                              | -                                                                         |
| 2   | Feature components: each slice takes its state out of `Player`, with its rows and its script calls | most fields of `Player`                                                   |
| 3   | `controller()` and hostility                                                                       | about 37 overrides                                                        |
| 4   | NPC roles instead of profession classes                                                            | 20 classes at once, the stateful ones after their slices; `Class.forName` |
| 5   | Core components: vitals, effects, combat, casting, ai                                              | most of `Creature`                                                        |
| 6   | Place and movement, read-only views                                                                | `sendInfo`, the separate setters                                          |
| 7   | Damage and death as systems, `CreatureDied`                                                        | `doDie` and `reduceCurrentHp` overrides                                   |
| 8   | Doors, static objects and vehicles leave `Creature`; `Item` splits into item and `GroundItem`      | empty overrides                                                           |
| 9   | `Playable`, `Attackable`, `Monster` go; the kinds become final                                     | the tree                                                                  |

- **Callers are rewritten mechanically** with Refaster templates of Error Prone, run by hand and never part of the
  build. OpenRewrite was the first choice, but its new versions are no longer published to Maven Central.
- **Items (step 8) in two deliveries:** first `GroundItem`, then `Item` stops being a world object. Every item in memory
  is in `LiveItems`, a `GroundItem` in `World`, both under one handle, as the client sees one id; it is released once,
  when the item is in neither. The two move to the module `item` only when `WorldObject` is in a module, since Spring
  Modulith rejects a class whose parent is in none.
- **Accepted as the aim, not built:**
  - **Each reflection gets a sparse map of regions of its own.** Today all of them share the grid of the open world, and objects
    are told apart by comparing the instance.
  - **An NPC has one current state out of a closed set; a player has a queue of actions and does not think.** Today it is the
    imported model of `CreatureAI` and `AttackableAI`. With it "the target is out of reach" shall be something the AI knows: the
    monster then takes another target or goes home ([001](../001-project-design.md) §7 tells what it does today).
  - **The targets of a skill are data (origin, shape, filter), a `Skill` never changes, an unknown effect stops the start.** Today
    each kind of target is a handler, and an unknown effect is a warning.
- **Decided elsewhere:** how stats are calculated ([stats](stats.md)), the script API ([015](../015-script-api.md)).

### 1.13 What stays in `Player`, and why

The aim of [#348](https://github.com/l2nx/nx-l2/issues/348) is not a class without fields but a reason for each that is
left (2026-12-25). A new field needs a row here; `EntityFacadeSizeTest` only counts.

| Fields | Why they stay |
| --- | --- |
| client, its view, address, account and character ids, language, date of creation, looks, access level | who the player is: every packet, log line and save asks, and each player always has them |
| online, entered, left at, the rows of the entry, the deadlines of a teleport and of the status, the timers of others on this player | whether they are in the world: the kind begins and ends it |
| inventory, warehouse, freight, the holding of items, whether the bag is closed | containers a player always has; the save takes them together |
| summon, trap, tamed beasts, party, clan, the ship they are on | a tie between participants of the world: a component is plain state and holds no world object (§1.5), and at blows and in the walk over a crowd it would add a search |
| the penalties of a clan, the level at which the academy was joined, whether they want peace | they go with the clan, when its membership moves |
| the fists of the class | the weapon of who holds none, asked at every blow |
| when the character is to be deleted | only carried: the save writes the row whole |

Sources: [Overwatch, GDC 2017](https://gdcvault.com/play/1024001) (read in a
[Chinese translation](https://juejin.cn/post/6844903635864780813)),
[Unreal actors](https://dev.epicgames.com/documentation/en-us/unreal-engine/actors-in-unreal-engine),
[GAS documentation](https://github.com/tranek/GASDocumentation) (community),
[Unity lookups](https://docs.unity3d.com/Packages/com.unity.entities@1.4/manual/systems-looking-up-data.html),
[Bevy storage](https://docs.rs/bevy_ecs/latest/bevy_ecs/).

## 2. Handles and registries

- **Entities refer to each other by wire handle** (`int`, [persistence.md §2](persistence.md#2-wire-handles)), not by
  Java reference. A lookup that misses means that the entity is gone: no dangling reference after a despawn, no memory
  shared across partitions.
- **Persistent identity** (UUIDv7) is for persistence and the outside world, never on the hot path.

## 3. Static data

**Templates and game data are immutable registries,** filled once at the start; what reloads live is in
[execution.md §7.3](execution.md#73-single-writer-outside-entity-e6). Instances keep a template id.

## 4. Events and side effects

- **Synchronous typed dispatch inside a partition.** An event object is built only if its type has a listener. The `On*`
  records are scripting hooks, not the domain events of the slices
  ([wiring-layout §4](wiring-layout.md#inside-a-slice)).
- **No asynchronous events in process:** a delayed reaction is a deadline, one in another partition or service is a
  message.
- **Side effects are deferred to one place.** Death, drop, rewards and packets to third parties run in the side-effect
  phase ([execution.md §2](execution.md#2-pass-phases)) in a fixed order, generation by generation, so systems stay free
  of each other's consequences.
- **The rewards of a kill read a snapshot taken at the death** (damage per attacker, over-hit, maximum HP, champion,
  vitality rate): the rest of the death, or a script that deletes the corpse, clears them. Then come drop, event drop,
  experience and the kill notification. Only the party range and whether the attacker is still near are asked when the
  phase runs. `onKillDelay` counts from that phase, so a listener finds the rewards done.
- **Events to the outside** go through the transactional outbox for value operations
  ([persistence.md §5](persistence.md#5-outbox)), others after the pass.

## 5. Global services

Frozen ([#262](https://github.com/l2nx/nx-l2/issues/262)): one world loop holds the measured load, and a service with an
inbox makes every clan and party action asynchronous. Started only when a load run shows the world pass over budget, and
then reflections and olympiad matches move to loops of their own first.

State that spans partitions (clans, parties, olympiad, sieges, auctions, world events) would then have a loop of its own
as single writer, without space. Partitions send commands and get results through their inbox; reads go through
immutable snapshots without locks. A global script listener runs in the loop of its home service, not on the thread that
raised the event.

## 6. Entity transfer

To move between partitions, the source detaches the entity at a pass boundary (registry, visibility, timers) and sends
the object itself in a message; the target attaches it and arms its deadlines against its own clock from the time left
([effects.md §8](effects.md#8-partition-transfer)). The session queue follows
([execution.md §3](execution.md#3-inbox-and-session-queues)). In between only the message holds the object, so nothing
is shared.

## 7. Scripts

- **A script gets its services through its constructor** ([spec 015](../015-script-api.md)); it is no bean, does not see
  Spring ([#5](https://github.com/l2nx/nx-l2/issues/5)) and does not call `getInstance()`.
- **Callbacks run on the partition thread** of the entity concerned, global listeners on their home service. A script's
  timer is a partition deadline and ends with its owner.
- **Script state is confined to a partition or service:** no static mutable fields shared across partitions.
