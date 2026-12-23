# 003 — Engine core: entities, events, global services

How game objects are modelled, how they refer to each other, how static data is held, how events and side effects
flow inside a partition, and how state shared by several partitions is owned. Part of [spec 003](spec.md).

## 1. Entity model

Decision of 2026-12-21 for [#348](https://github.com/l2nx/nx-l2/issues/348), replacing "the facades stay". In short:
**a flat set of kinds, composed of components, changed only by systems.** No class inherits game behaviour from another.

### 1.1 What is wrong with the class tree

`WorldObject` → `Creature` → `Playable` / `Npc` → `Attackable` → `Monster` and 82 classes in total answer five different
questions with one mechanism, the class:

| Question                      | How the tree answers                                                                     | Measured on `26b58e7c1`                                                                                                                |
| ----------------------------- | ---------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------- |
| What is it?                   | subclass, `isX()`, `asX()`, `instanceof`                                                 | 3,160 checks and casts in 655 files; `Creature` asks **its own** type 182 times                                                        |
| What can it do?               | a subclass switches inherited behaviour off with an empty override                       | of 601 overrides 30 are empty and 77 return a constant; `Door` 11 of 27, `StaticObject` 12 of 18                                       |
| Who does it belong to?        | `asPlayer()` returned the owner for a summon, trap, decoy, effect point and even an item | 691 calls; a decoy is a `Creature` but not a `Playable`, a trap is an `Npc`, so each rule about "a player's side" has to remember them |
| May A attack B?               | `isAutoAttackable`, `isAggressive`, `canBeAttacked` overridden per type                  | 25, 4 and 8 classes, plus `instanceof` in `AttackableAI`                                                                               |
| What does it offer in a talk? | an NPC class per profession, found by `Class.forName` from the `type` in the datapack    | 40 of the 64 types under `Npc` have no field of their own                                                                              |

Two more costs follow from it. **Order is hidden in `super` calls:** a death runs through up to five `doDie` overrides, and
`Creature.doDie` still has to ask `isMonster()`, `isAttackable()` and `instanceof GrandBoss`. **An item in a bag is a world object:** every
`Item` carries a position, a region, viewers and listeners, although only an item on the ground is in the world.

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

- **Kind.** Eight final classes. `WorldObject`, `Damageable` and `Creature` above them are abstract, hold only identity, place and components, and
  have no method to override. `Player`, `Npc` and `Summon` are creatures; `Door`, `StaticObject`, `Fence`, `Vehicle` and
  `GroundItem` are not. `Playable`, `Attackable`, `Monster` and the profession classes disappear; a trap, a decoy and an effect
  point are NPCs with a master, a monster is an NPC with an aggro list and a drop table.
- **`Damageable`** is the target type of damage: a creature or a door, which have vitals and stats. It is a sealed class above the two, not an
  interface, since what is struck is always an object of the world: a walk over the world finds it and a blow knows its place without a
  cast. It holds the vitals and says what a blow and a skill read of their target, nothing else.
- **Component.** A small class with the state of one concern, keeping only its own invariants (HP stays between 0 and
  the maximum). It knows no other component, no packet and no rule of the game, and starts no timer.
- **System.** A bean with the logic of one concern. It holds no state of a single entity; an index such as "creatures
  moving now" is allowed. Only the system that owns a component changes it.
- **Master.** `master` is the handle (§2) of the entity a summon, trap, decoy or effect point belongs to. `controller()` answers "which
  player stands behind this": the player itself, the master, or `null`. "Is it a player" is `instanceof Player`. The two
  meanings of the old `asPlayer()` are separated; only scripts still call it. An item has an owner, not a controller.
- **What it is, who drives it and how it looks are three things.** None follows from another:
  - A `Player` is a character with its saved state. Its session is optional: an offline store or a character playing by itself is
    the same `Player` without a session, driven by its `ai`. A command from the client and a decision of the AI call the same
    systems, and no game rule asks whether there is a session.
  - `looks` holds the form shown: the model of an NPC template or the figure of a character (race, class, hair, items). A fake
    player and a decoy are NPCs with the figure of a character. A mapper chooses the packet by the form, never by the kind.
- **Hostility.** One rules class, `Hostility` in `world.combat`, answers `attacksOnClick(attacker, target)`, `mayAttack(target)`,
  `aggressiveTo(npc, target)`, `takesDamage(target)` and `areSiegeAllies(player, target)`. The relation belongs to a pair, so it is never state of one entity, and the shared state of
  an entity can be serialized once for all viewers.
  - The rules of a question stand in their order of precedence, and the first one that applies answers. `HostilityTest` is that order as a table.
  - The side an NPC takes is data, its `Disposition` (peaceful, dummy, monster, guard, escort, friendly, defender, siege feature). A script changes the
    disposition, never a flag beside it.
  - Whether an NPC takes damage follows from its disposition and not from its class ([#353](https://github.com/l2nx/nx-l2/issues/353)): a peaceful NPC
    loses no HP by any way, a hit, an area, a reflection or a damage over time.
  - Range, sight and stealth are what an AI perceives, not hostility: the AI asks for them itself.
  - What `attacksOnClick` costs, against the rules it replaced (JMH `HostilityBenchmark`, ns per pair, 2026-12-22, no allocation in either):

    | Pair                    | Before     | `Hostility` |
    | ----------------------- | ---------- | ----------- |
    | players in a field      | 38 ± 7     | 64 ± 19     |
    | players of clans at war | 55 ± 9     | 105 ± 7     |
    | players in an arena     | 42 ± 10    | 60 ± 6      |
    | a player and an NPC     | 12.7 ± 0.3 | 7.9 ± 0.4   |

    Sieges and castles are not measured. Players cost more because more is asked: peace zones of both sides and their masters, the command
    channel, the allies of a siege. A walk over all pairs of a crowd is therefore done in portions: 2,000 players in one place are 4 million
    pairs, about 0.4 s by this table.

  - **Kept:** the class was first a port of about 30 overrides. A test asked the old and the new rules the same 895,920 questions (831,600 between players, the rest
    about NPCs, doors and siege objects) and found no difference; it was deleted together with the overrides.
  - **Changed on purpose, each in its own commit.** These are decisions and not facts about the retail server:
    - a peace zone protects from both sides: it is enough that the attacker, its master or the target is in one;
    - a summon is judged by its master, as attacker and as target;
    - a command channel is spared like a party, but opponents of an olympiad match or an event fight even if they share one;
    - the side in a siege is never stored in a player ([#394](https://github.com/l2nx/nx-l2/issues/394)): a clan takes part in several sieges at once, and
      its members come and go. `SiegeSides` in `siege` answers from the registration of the siege, in a territory war from the territory; a player keeps only the
      siege zone it stands in. The sign of an ally over a player follows the same rule as the attack. Who takes part in several sieges and stands in none
      of them shows its side at a castle before a fort before a clan hall: our choice, the client has room for one. A click, a forced attack, a skill, an area skill
      and a cubic get the same answer, and it holds both ways when only one of the two is in the siege zone. In the siege of a fort or a clan hall only area
      skills and cubics spare the own side;
    - no harmful skill, trap or area reaches the opponent before the olympiad match starts;
    - a hit that takes no HP has no consequence: no absorption, no reflection, no hate, no triggered skill;
    - a guard looks for the summon it attacks, not for its hidden master.
  - `Hostility` still asks the class of siege objects, traps and beasts. These cases become dispositions or checks of their slice with steps 4 and 9. The
    template flag `attackable`, which nothing reads, gets its meaning with the roles of step 4.
- **NPC roles.** What an NPC offers in a talk is a stateless handler chosen by the template's `type`, registered as a bean.
  `Class.forName` goes away; the datapack does not change.
- **Place** is a space (the open world or one reflection) with coordinates in it. Both change in one step: `World.enter`, `World.move`, `World.leave`. Nothing
  sees an object that is half in the world. How it arrives (appeared, summoned, teleported) is an argument of `enter`, not state.
- **Visibility** changes in one place, `World.visibilityChanged(object)`, whatever the cause: a new place, invisibility, a GM
  right, a discovered trap. A cause is never listed there; whoever changes an input of the rule calls it.

### 1.3 Two groups of components

|              | Core                                                          | Feature                                                     |
| ------------ | ------------------------------------------------------------- | ----------------------------------------------------------- |
| Examples     | vitals, stats, movement, effects, skills, combat, casting, ai | duel, fishing, henna, private store, recipe book            |
| Who reads it | many systems, on every hit or pass                            | its own slice                                               |
| Where it is  | a final field of the kind: `target.vitals()`                  | a slot of the entity, found by a key only the slice can see |
| Absent       | never: a kind has it or its type has no such method           | `null`: the player is not in a duel                         |

- **`aggro` is a core component of `Npc`,** because the AI and every hit on a monster read it. Every NPC has it, a merchant too: it
  stays empty there, and its map is created with the first hate. Whether an NPC may be attacked is a question for hostility.
- **An NPC pays only for what differs from its template.** Skills and stat functions point to the template's shared tables until the
  first change and are copied then; the slots and every map inside a component are created on first use. Today each monster gets
  its own skill map, aggro map and absorber map when it spawns.

- **Why slots.** With one field per feature `Player` would know about dozens of slices, every slice would depend on `Player` and `Player` on
  every slice. A slot turns that around: `ComponentKey<Duelist>` is private to `Duels`, the root of the slice `duel`, so no other class reaches
  the state, and a new slice adds nothing to `Player`. Other slices ask the root API: `duels.isInDuel(player)`.
- **The key hides the slot.** All access goes through `ComponentKey` (`get`, `attach`, `detach`), so the layout behind it can change after
  a measurement without touching a slice.
- **Scripts may attach state of their own** with a key held in a constant of the script class. A script class is loaded once with the server and a
  reload only makes a new instance of it, so the key stays the same and no old class loader is kept. The state survives the reload; therefore
  it is plain data and never refers to the script object.
- **Why not slots for everything.** `target.vitals()` is checked by the compiler and cannot be `null`; a slot is neither.
- **Why not a map in the system** (`Map<Player, Duel>`). It needs no code in `Player`, but each slice then has to clean up at
  every way out of the world, and a forgotten one leaks a player. A component leaves memory with its entity.

### 1.4 One module for the core

The kinds, the core components and their systems are one module, `world`. A creature holds its stats, effects and combat state as fields, and
these systems need the creature: as separate slices they would form a cycle, which Spring Modulith rejects. Its packages:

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

- **No interfaces between these packages;** ArchUnit pins the directions. They hold between components and systems; systems may take a
  kind as a parameter, which is why `kind` stands apart: it knows components only, and a component knows no kind.
- **An effect that deals damage does not turn `effects` against `combat`:** the package keeps the list and calls the handler of the effect, which lives above the core and
  asks the damage system.
- **Facts go up, rules are asked.** The core never names a feature module. It publishes what happened (`CreatureDied`, `TeleportStarted`), and it asks rules
  through interfaces it owns: hostility and damage reduction, answered by siege, duel or olympiad, and what an attack or a cast consumes, answered by `item`. `ai` learns the same way that an attack
  ended, a creature arrived or was hit.
- **Items are above the core,** and so is `GroundItem`: it extends `WorldObject` in the module `item`, and the core knows only the parent. The module `item` hands the core one value with the facts of what is worn: weapon type, bonuses, granted skills.

### 1.5 Rules checked by the build

1. Kinds and components declare no overridable method; no class extends a kind (ArchUnit).
2. A component depends on no system, repository or packet and starts no timer; it may keep the handle of a deadline its system started.
3. A method of a component that is not in its read-only view is called only from the slice that owns it. The build checks production code; in
   tests the slice's own tests call everything, and a test of another slice sets the state through the root API or the test fixtures of the owner.
4. A script's component has no field of a script type.
5. `EntityFacadeSizeTest` limits the fields and methods of `Player` and `Creature` until they are kinds as above.

### 1.6 Contact with the other parts

- **Replication.** Each entity has one `Changes` object: a mask with a bit per group below, and the world's list of changed entities. A component gets it at
  creation, and its setter sets the bit of its group; the first bit puts the entity on the list. So no caller can forget a mark, and a component knows
  neither its entity nor replication. Replication drains the list once per pass and merges all groups of an entity into one update. Values are read only in the replication phase, since stats are final after the side effects. Each
  component has a read-only view interface; mappers get the views of an entity and never the entity. A group whose state still lies in
  `Player`, `Npc` or `Summon` gets its view from a wrapper class over today's getters, so views do not wait for the components. What depends on the
  viewer (attackable, a GM seeing the invisible) comes from hostility and visibility beside the shared state.
  The groups are agreed with E8 and checked against protocol 557. A group never mixes what viewers see with what only the owner sees,
  or a change of fame would send the looks of a player to a whole siege. Groups do not follow the packets of one client: a mapper
  reads the views it needs, whichever group changed.

  | Group        | Seen by | Holds                                                                                                                                                                                                                                              |
  | ------------ | ------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
  | place        | viewers | coordinates, heading, seat in a vehicle                                                                                                                                                                                                            |
  | vitals       | viewers | HP, MP, CP with maximums, dead                                                                                                                                                                                                                     |
  | speed        | viewers | speeds and multipliers, attack and cast speed, running, swimming, flying                                                                                                                                                                           |
  | identity     | viewers | level, class, base class, race, sex, GM                                                                                                                                                                                                            |
  | looks        | viewers | form, name and title (text or client string id), colours, hair and hair accessory, collision, transformation, mount and its NPC, agathion, cubics, abnormal visual effects, team; NPC: champion, display and colour effect, name shown, targetable |
  | equipment    | viewers | shown items, augmentations, enchant effect, talisman slots; weapons and armour in an NPC's hands                                                                                                                                                   |
  | standing     | viewers | karma, PvP flag, noblesse, hero, recommendations received, cursed weapon, siege and olympiad side                                                                                                                                                  |
  | clan         | viewers | clan, leader, reputation, alliance, crests, pledge class and type                                                                                                                                                                                  |
  | activity     | viewers | sitting, in combat, feigning death, invisible, private store, fishing and its float, party matching room                                                                                                                                           |
  | combat stats | owner   | attack, defence, accuracy, evasion, critical, base stats, attributes                                                                                                                                                                               |
  | progress     | owner   | exp, SP, load, limits, fame, PK and PvP kills, raid points, recommendations left, vitality, crafting, clan privileges                                                                                                                              |

- **Persistence.** A slice registers a bean per table, `PlayerTable`: its name, how to read it, the key of a row and the rows the component has now. The rows read at load reach the slice in `loaded` ([persistence.md §4.1](persistence.md#41-aggregates-and-parts)).
  `CharacterParts` collects these beans instead of naming about 30 repositories and `Player` methods. Tables and the diff stay.
- **Coming, going and changing class.** Today `restore`, `leaveWorld`, `setActiveClass`, `stopAllTimers` and `PlayerWorldEntry` know nearly every
  feature. A slice that keeps something for a player registers one bean, `PlayerLifecycle`, and overrides what it needs:

  | Call           | When                                                                                                                                                                                         | What a slice does there                                                                             |
  | -------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------- |
  | `loaded`       | rows are read, the character is not in the world yet                                                                                                                                         | attach the component built from its rows                                                            |
  | `entered`      | the character is in the world                                                                                                                                                                | start deadlines, send its view events                                                               |
  | `leaving`      | still in the world, party and clan still reachable                                                                                                                                           | stop deadlines and keep the time left, give back what is borrowed, leave its groups                 |
  | `classChanged` | another class is active, by a switch of the class index or a class transfer, its skills are in; after a switch the limits of HP, MP and CP and the client follow. Not called before `loaded` | exchange what the class gives the stats, send view events, end what does not survive a class change |
  | `classRemoved` | the class at an index is gone or about to be replaced                                                                                                                                        | forget what was kept for this class                                                                 |
  - The character service runs the steps in a fixed order: load, `loaded`, stats, enter the world, `entered`; `leaving`, leave the world, save, forget. The save
    follows `leaving`, so nothing a slice does there is lost; a server stop lets all players leave before its last save.
  - `leaving` runs once for each `entered`: a character created, or dropped before it entered the world, does not leave it. Characters restored at the start of the
    server (offline stores, offline play) enter like any other.
  - Slices do not depend on each other's order inside a step. What the client must get in a fixed order at world entry is a step of the
    service, before `entered`.
  - **A failure never costs saved rows.** The save compares memory with the database, so a component that is missing would delete
    the rows of the player. Hence:
    - `loaded` fails: the character does not enter, nothing of it is saved, the error is logged. For a new character it runs before the insert, so a failure
      refuses the creation.
    - `leaving` fails: the error is logged and the others still run. The component stays attached, so its rows are saved in their last state. On a server stop
      `leaving` starts no value transaction and breaks up no group of offline characters: nobody would finish the first, and the second would be saved.
    - `entered`, `classChanged` and `classRemoved` fail: the error is logged and the others still run.

  - **State per class is kept for all classes at once,** by class index in one component; the active one is found by the index of the player. A change of
    class so builds nothing and cannot fail half way, and a removed class loses its rows in the same save as the subclass itself. What a class gives to others (a source of stats) is
    exchanged in one operation in `classChanged`: whoever takes it away first and gives it anew lets the client and the limits of HP see the moment between, which costs the player HP. If the
    new one cannot be built, the character is left without it and never with that of the old class.

  - It is an interface and not a set of events, because owning state for a player means answering all of these questions, and they stand in one place.

- **Deadlines (E7).** Combat, casting and regeneration keep one next step per creature in their system instead of a chain of
  `schedule` calls from the entity.
- **Death.** `DeathSystem` marks the creature dead, publishes `CreatureDied`, the first domain event of
  [wiring-layout §4](wiring-layout.md#inside-a-slice), and runs the fixed steps in one readable method. Until `DeathSystem` is there (step 7), `Creature.doDie` is final and the steps are the
  overrides of `die`. The order of a death: the script hook `ON_CREATURE_DEATH`, which for a player or a summon runs before the death and may refuse it; the creature is marked dead; `CreatureDied`,
  which nobody can refuse; for others than players and summons the script hook; the common steps (a summon, a pet and the towers of a siege do something of their own before the mark); in the side-effect phase the drop and then `ON_ATTACKABLE_KILL`. The event comes before the steps, so a
  listener finds the items still in the bag and the effects still on, and a cast is over before either goes. A listener that fails is logged and counted by `DomainEventMulticaster`, and the steps go
  on. Slices react to it: clan reputation, arena points, announcements. A reaction that revives or moves the dead is a task of its own, after the steps. Rewards stay in the side-effect phase (§4).
  Listeners never depend on each other's order. Where one step decides about another (a player who drops a cursed weapon loses no items to karma), both are
  steps of `DeathSystem`, not listeners. For a player these steps are `Death` in the slice `death` already: the kill is rewarded and announced; a cursed weapon or a flag falls, or else items, clan reputation and experience go;
  cubics, a channelled skill and the agathion end; the death penalty may rise; the karma goes last, since what falls and the penalty are reckoned from it.
- **Scripts** keep receiving `Player`, `Npc` and `Creature`. Actions move from the entity to the script context (§7):
  `npc.doCast(skill)` becomes `ctx.casting().cast(npc, skill)`.

### 1.7 Models compared

|                       | A. Tree plus components                               | **B. Flat kinds plus components**                | C. Archetype ECS                                                             | D. Primitive arrays plus thin objects |
| --------------------- | ----------------------------------------------------- | ------------------------------------------------ | ---------------------------------------------------------------------------- | ------------------------------------- |
| Understand            | the five questions stay mixed; order stays in `super` | one place per question; a kind lists what it has | one mechanism for everything, but "what is a door" is found only at run time | two representations of one thing      |
| Test                  | a rule needs a whole `Player`                         | a rule needs two components                      | as B                                                                         | as B, plus index bookkeeping          |
| Hot path              | pointer to the object, then to the state              | the same number of steps                         | fast walks over one archetype; a hit is a random lookup                      | the fastest walk                      |
| Scripts (1,290 files) | unchanged                                             | same types, actions renamed mechanically         | 17,500 typed calls become lookups by id                                      | as today                              |
| Verdict               | rejected: keeps the cause                             | **chosen**                                       | rejected                                                                     | kept as a tool inside B               |

**The reasons against ECS, checked again.** Two of the old ones are weak. "No precedent" is not an argument, and the
script volume alone is a cost, not a flaw. What decides is this:

- **Decoupling is the real gain of ECS, and B has it.** In the talk on Overwatch (about 46 systems and 103 components on the client) the stated
  reasons are coupling and complexity; speed is a side benefit. Its rules are taken over: state without behaviour,
  behaviour without state, side effects deferred to one place.
- **The speed gain has little to work on here.** ECS is fast when a system walks many entities of one shape. In the
  measured crowd about 75% of loop time is broadcasts and about 10% simulation, and a hit or a cast goes to one random target.
  Unity's documentation says the same of its own ECS: a query is the most efficient access, a lookup by entity is for when
  it cannot be avoided.
- **Java has no arrays of structures.** A column of components is an array of references, so an archetype table gives no
  locality unless each component is split into primitive arrays by hand. That is D, and it can be done for one component where a profile asks for it.
- **Parallel work, the other gain, B allows too.** The 10,000 target needs more than one thread, and a component with one writer is what
  makes that safe. Four phases only read components and may run on workers: building the updates of replication, the search
  of the AI for targets, line of sight and paths, and the write-behind diff. In such a phase nobody writes: the loop waits, workers
  get read-only views, and their results are applied by the loop afterwards in a fixed order. A setter keeps its owner check, so
  a write from a worker fails.

**What others do.** Unreal: an actor is a container of components, and the Gameplay Ability System is one component any actor can
own; that is B. TrinityCore: `Unit` keeps threat and combat in helper objects, and a door or a destructible
building is a `GameObject` with its own health, not a `Unit`. The header of its `Player` alone is still 175,000 characters long: helper
objects do not stop the growth, the rules of §1.5 do. EVE's Dogma was looked at too, but no first-hand description of its design was found, so nothing here rests on it.

### 1.8 Five cases

**A hit: attack, damage, death, drop.**

```java
// B: combat system                                   // C: ECS
void hit(Creature attacker, Damageable target) {      void hit(World w, int attacker, int target) {
    if (!hostility.mayAttack(attacker, target)) {         if (!hostility.mayAttack(w, attacker, target)) {
        return;                                               return;
    }                                                     }
    double damage = formulas.physical(                    double damage = formulas.physical(
            attacker.stats(), target.stats());                    w.get(attacker, STATS), w.get(target, STATS));
    damageSystem.apply(attacker, target, damage);         w.get(DAMAGE_QUEUE).add(attacker, target, damage);
}                                                     }

// damage system: the one place HP goes down          // a later system drains the queue; death is a tag
void apply(Creature attacker, Damageable target,      for (Damage d : w.get(DAMAGE_QUEUE)) {
           double damage) {                               Vitals v = w.getOrNull(d.target(), VITALS);
    double taken = rules.reduce(attacker, target,         if (v == null || v.isDead()) continue;
            damage);                                      v.lose(rules.reduce(w, d));
    target.vitals().lose(taken);                          if (v.hp() == 0) w.add(d.target(), DEAD);
    if (target.vitals().hp() == 0) {                  }
        deaths.die(target, attacker);                 // the drop system asks for DEAD + DROP_TABLE
    }
}
```

Today the same path is `combat.Blow` → `combat.Damage`, one method for each kind of target → `doDie` (21 classes) →
`calculateRewards`. In B it is three systems read top to bottom; a test needs two entities with vitals and stats. In C the
steps are as clear, but the order lives in the schedule of systems, and every read may miss.

**A buff changes stats.** B: `effects.add(target, buff)` puts the buff into `Effects` and its modifiers into `Stats`; the setter
marks the stats as changed, and the client view is built in the replication phase. The stats have worked so since 2026-12-22
([stats.md](stats.md)). C is the same with lookups by id.

**A door in a siege.** B: `Door` has `Vitals` and is `Damageable`, so it can be hit and cannot cast, move or be
buffed: such code does not compile. "Only siege weapons hurt a wall" is one rule of the siege slice in `rules.reduce`. Today it is a creature
with 11 methods switched off. In C a door is an entity with vitals and no movement: as short as B, checked at run time.

**A pet fights for its master.** B: `Summon` is a creature, so combat needs no special case. Experience, karma, the PvP flag and
the drop owner ask `attacker.controller()`. With `asPlayer()` each place had to know that it may be the owner. C is the
same, with the master in a component.

**A player without a client.** B: the same `Player` with no session, its `ai` calls the same systems; view events for it go nowhere. The reverse, an NPC that looks
like a player, is an `Npc` with another form in `looks`. Today the first is a set of flags in `Player` and the second is
`isFakePlayer()` in 46 places of the server. C handles both as well, by leaving the session out or adding looks.

Both finalists read well in all five cases. B wins on understanding, because the compiler says what a door can do, and on the
way there: the types scripts use stay.

### 1.9 Where every class goes

All 82 classes of today. Role: a talk handler (§1.2). Rule: hostility or damage rules. The state of an NPC that belongs to one feature goes
to a component of that slice.

| Today                                                                                                                                                                       | Becomes                                                                                                                                                                                  |
| --------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `WorldObject`, `Creature`                                                                                                                                                   | stay as abstract parents, `Creature` of three kinds                                                                                                                                      |
| `Playable`                                                                                                                                                                  | gone: "on a player's side" is `controller() != null`                                                                                                                                     |
| `Player`, `Npc`, `Door`, `StaticObject`, `Fence`                                                                                                                            | kinds of the same name                                                                                                                                                                   |
| `Summon`, `Pet`, `BabyPet`, `Servitor`                                                                                                                                      | kind `Summon`. A pet has the component pet growth (level, exp, food, control item, inventory), a servitor its contract (lifetime, item upkeep); a baby pet is a pet with a supporting AI |
| `Vehicle`, `Boat`, `AirShip`, `ControllableAirShip`                                                                                                                         | kind `Vehicle` with passengers and route; the vehicle type is data; a controllable airship adds a component with captain, fuel and owner clan                                            |
| `Item`                                                                                                                                                                      | not a world object; on the ground a `GroundItem` holds it                                                                                                                                |
| `Decoy`, `Trap`, `EffectPoint`                                                                                                                                              | `Npc` with a master; a decoy has the form of its master, a trap a component with charge, lifetime and who discovered it                                                                  |
| `Attackable`, `Monster`                                                                                                                                                     | `Npc`: aggro is core, spoil, seed, absorb, over-hit and minions are components, drop comes from the template                                                                             |
| `RaidBoss`, `GrandBoss`                                                                                                                                                     | `Npc`; status and respawn belong to the spawn record of the slice `raidboss`, curse and vitality rules read the template                                                                 |
| `Chest`, `RiftInvader`, `FestivalMonster`, `EventMonster`, `Block`                                                                                                          | `Npc` with a component of the slice (special drop, festival bonus, event flags, block colour) and a rule                                                                                 |
| `FeedableBeast`, `TamedBeast`                                                                                                                                               | `Npc`; a tamed beast has a master and a component with food, home and lifetime                                                                                                           |
| `Guard`, `QuestGuard`, `FriendlyMob`                                                                                                                                        | `Npc` and a rule                                                                                                                                                                         |
| `Defender`, `FortCommander`                                                                                                                                                 | `Npc`, a component that names its residence, a rule and the siege AI                                                                                                                     |
| `Artefact`, `SiegeFlag`, `Tower`, `ControlTower`, `FlameTower`, `TerritoryWard`, `UCTower`                                                                                  | `Npc`, a component of the slice (siege, clan, team, trap zones) and a damage rule                                                                                                        |
| `TerrainObject`, `FlyTerrainObject`                                                                                                                                         | `Npc`, template flags                                                                                                                                                                    |
| `Folk`, `Trainer`, `Adventurer`, `Merchant`, `Fisherman`, `PetManager`, `Teleporter`, `Warehouse`                                                                           | `Npc` and a role; the price list of a merchant is template data                                                                                                                          |
| `VillageMaster`, `VillageMasterDElf`, `VillageMasterDwarf`, `VillageMasterFighter`, `VillageMasterKamael`, `VillageMasterMystic`, `VillageMasterOrc`, `VillageMasterPriest` | `Npc` and one role with the race and class rule as data                                                                                                                                  |
| `Doorman`, `CastleDoorman`, `ClanHallDoorman`, `FortDoorman`, `ClanHallManager`, `FortManager`, `FortLogistics`, `Auctioneer`, `BroadcastingTower`                          | `Npc` and a role of the slices `residence` and `siege`; pending bids of the auctioneer belong to its slice                                                                               |
| `SignsPriest`, `DawnPriest`, `DuskPriest`, `FestivalGuide`, `DungeonGatekeeper`                                                                                             | `Npc` and a role of `sevensigns`; the festival a guide serves is data                                                                                                                    |
| `OlympiadManager`, `RaceManager`, `KrateisCubeManager`, `KrateisMatchManager`, `UCHelper`, `UCManager`, `SchemeBuffer`                                                      | `Npc` and a role of the slice; the arena of a match manager is data                                                                                                                      |

What is often taken for a kind and is not:

- **Cubic:** a component of the character with its cubics; never in the world.
- **Agathion:** a number in `looks`.
- **Mount:** a component of the player (NPC template, level, food) that changes speed and looks; the pet leaves the world while it is ridden.
- **Siege weapon:** a `Summon` whose template has the race siege weapon; what it may damage is a rule.
- **Cursed weapon:** a record of the slice `cursedweapon` about one item, held by a player or lying as a `GroundItem`.

### 1.10 First slice: the enchant windows

Two windows open and close on their own, so they are two components: `ScrollWindow` with the scroll, the support item and the moment the target was put in, and `StoneWindow` with
the attribute stone. **Open means that the component is there:** no empty state, no flag. What
the move kept as it was, for the slice `enchant` to decide on:

- **What closes a window:** the client cancels it, the enchant ends or is refused, its scroll or stone leaves the inventory, the player deposits or takes
  something at a warehouse or exchanges an item with a pet (the scroll window only). **Not** a teleport, a death, a class change or
  walking away from an NPC. While a window is open, the player cannot log out or restart.
- **An item in a window cannot be given away.** The ways to do it ask one of three gates, and these ask `EnchantWindows.holds`:

  | Gate                              | Ways out                                                                                           |
  | --------------------------------- | -------------------------------------------------------------------------------------------------- |
  | `Player.checkItemManipulation`    | sale to a shop, purchase from a private store, exchange, warehouse, freight, mail, giving to a pet |
  | `Player.validateItemManipulation` | drop on the ground, an item put into an exchange                                                   |
  | `Item.isAvailable`                | the lists offered for a sale, exchange, warehouse and mail                                         |
  | the packet itself                 | destroy, list in a private store                                                                   |

  Before the move the first two protected the scroll only and destroying asked nothing. An item in a window is still used up by a multisell or a quest and drops at the
  death of a player killer; then the window closes.

### 1.11 How a feature leaves `Player`

The recipe of step 2, taken from the enchant windows. One feature is one delivery.

1. **List the state.** All fields of the feature, every reader and writer of them (`git grep` over `server` and `scripts`), and what ends the state today: logout,
   death, teleport, class change, an item that goes away. This list goes into the task before any code.
2. **Cut the component by its life.** What opens and closes on its own is a component of its own. The component exists while the state does, so
   "is it open" is "is it there": no flag, no empty value, no `isEmpty`. What never changes after opening is `final`. It holds plain state and handles,
   never a `Player`, an `Item` or a timer that outlives it.
3. **Place it.** The component is a private nested type of the root class that owns it, next to its private `ComponentKey`: a reader finds the state and
   its rules in one file. It gets a file of its own, `<slice>/model/<Component>`, only when something else reads it, such as the `PlayerTable` of its rows. The
   result of a root method (`Duels.DuelRefusal`) is a public nested type. A root class of over 300 to 400 lines holds two subjects: split it by subject, not by
   kind of type. The slice goes on the list of migrated ones, so the build checks it from the first commit.
4. **Write the root in the words of the game** (`openWithScroll`, `holds`, `takeOut`), not as getters and setters of the old fields. It is a class with static methods
   while it only touches its own component, and a bean as soon as it needs a repository, a port or `PlayerLifecycle`. A method that needs the component says so
   in its comment and does not check for `null`; a question answers for an absent component.
5. **Rewrite the callers and delete the old members** in the same delivery. No delegate stays in `Player`. Lower the limits of `EntityFacadeSizeTest`.
6. **Keep the behaviour, write down what is odd.** A rule that looks wrong is kept and listed for the slice, or fixed in a commit of its own that says so.
7. **State with rows or a class** implements `PlayerLifecycle` (§1.6): `loaded` builds the component from its rows, for all classes at
   once; `classChanged` exchanges what the class gives to others, `classRemoved` forgets a class; `leaving` stops its deadlines. The rows go to the slice with the repository: a `PlayerTable`
   bean per table. Its `rows` does not check whether the component is there: a save that took a missing component for an empty one would delete the rows. A row record with an
   array needs its own `equals`, or every save writes it again. Table and row record stay as they are.
8. **Tests:** the root against a mocked `Player` inside a pass (`WorldLoopExtension`), and one test per way in or out that the feature guards, through the packet or method that
   uses it. A component read outside a pass throws, so tests of old callers may need the extension too.

For the reviewer: every rewritten condition against the old one, negations included; every method that needs the component, reached without it; what an open state blocks,
on all ways an item, a session or a class can change.

### 1.12 The way there

Every step lands on `main` in pieces of hours, and the server is playable after each. Steps 2 to 4 run in parallel, by slice.

| #   | Step                                                                                               | Who                                 | Removes                                                                   |
| --- | -------------------------------------------------------------------------------------------------- | ----------------------------------- | ------------------------------------------------------------------------- |
| 1   | The size limit; `ComponentKey` and the slots; the build rules of §1.5                              | l2_8                                | -                                                                         |
| 2   | Feature components: each slice takes its state out of `Player`, with its rows and its script calls | the slice's lane, unowned ones l2_8 | most fields of `Player`                                                   |
| 3   | `controller()` and hostility: split `asPlayer()`, collect `isAutoAttackable` and `isAggressive`    | l2_8                                | about 37 overrides                                                        |
| 4   | NPC roles instead of profession classes                                                            | l2_8                                | 20 classes at once, the stateful ones after their slices; `Class.forName` |
| 5   | Core components: vitals, effects, combat, casting, ai                                              | l2_1 (E7)                           | most of `Creature`                                                        |
| 6   | Place and movement, read-only views                                                                | l2_2 (E8)                           | `sendInfo`, the separate setters                                          |
| 7   | Damage and death as systems, `CreatureDied`                                                        | l2_8 with l2_1                      | `doDie` and `reduceCurrentHp` overrides                                   |
| 8   | Doors, static objects and vehicles leave `Creature`; `Item` splits into item and `GroundItem`      | l2_8, item with l2_4                | empty overrides                                                           |
| 9   | `Playable`, `Attackable`, `Monster` go; the kinds become final                                     | l2_8                                | the tree                                                                  |

- **Step 2 starts with two pilots,** enchant (state only) and henna (saved rows, class change, stats). The form of a slice is fixed after them; the
  groups with the fewest links to others follow first, class, session, item operations and death last.
- **A constructor starts nothing.** The `Player` constructor starts the vitality timer today, so an object that never entered the world is held by the loop until
  somebody stops it. The slice `vitality` is done when its timer starts in `entered` and stops in `leaving`.
- **Order inside a step:** the component and its system come first and the old method calls the system; the callers are
  rewritten in the next commit; the old method is deleted in the same delivery. No delegate survives a delivery.
- **Callers are rewritten mechanically** with Refaster templates of Error Prone (Apache-2.0, on Maven Central), run by hand and never part of the
  server build; a template is a before and an after method checked by the compiler. It leaves method references alone, of which there
  are 20 on `Player`. OpenRewrite was the first choice, but its new versions are no longer published to Maven Central. Actions in
  scripts are renamed once, after the shape of the script context is decided.
- **Saves** do not change: a part moves from `Player` to its slice with the same table and row record.
- **Items (step 8) in two deliveries:** first `GroundItem` with drop and pickup; then `Item` stops being a world object. Every item in memory is in `LiveItems` by
  its handle, wherever it is; a `GroundItem` lies in `World` under the handle of the item it holds, as the client sees one id. The handle is released once, when the
  item is in neither, and both registries remove only the very object they are given. The two classes move to the module `item` together and only when `WorldObject` is
  in a module: Spring Modulith rejects a module class whose parent is in none, and `GroundItem` writes the place of its item through a package-private method.
- **What this does not decide:** how stats are calculated and cached, the skill engine, AI behaviour and the script API. They have their own
  designs and find their state in a component.

Sources: [Overwatch, GDC 2017](https://gdcvault.com/play/1024001) (read in a [Chinese translation](https://juejin.cn/post/6844903635864780813)),
[Unreal actors](https://dev.epicgames.com/documentation/en-us/unreal-engine/actors-in-unreal-engine) and
[components](https://dev.epicgames.com/documentation/en-us/unreal-engine/components-in-unreal-engine),
[GAS documentation](https://github.com/tranek/GASDocumentation) (community),
[Unity lookups](https://docs.unity3d.com/Packages/com.unity.entities@1.4/manual/systems-looking-up-data.html) and
[structural changes](https://docs.unity3d.com/Packages/com.unity.entities@1.4/manual/optimize-structural-changes.html),
[Bevy storage](https://docs.rs/bevy_ecs/latest/bevy_ecs/), TrinityCore
[`Unit.h`](https://github.com/TrinityCore/TrinityCore/blob/master/src/server/game/Entities/Unit/Unit.h) and
[`GameObject.h`](https://github.com/TrinityCore/TrinityCore/blob/master/src/server/game/Entities/GameObject/GameObject.h) (names only).

## 2. Handles and registries

- **Every live entity has a wire handle** (`int`, [persistence.md §2](persistence.md#2-wire-handles)). The partition
  keeps a registry `handle → entity` (fastutil `Int2ObjectOpenHashMap`).
- **Entities refer to each other by handle,** not by Java reference: target, attacker, effector, summon owner,
  party members. A lookup that misses means the entity left the partition or despawned; the caller treats it as
  gone. This removes dangling references after despawn and accidental shared memory across partitions.
- **Persistent identity** (UUIDv7) is used only for persistence and for the outside world (adapter, web), never on
  the hot path.

## 3. Static data

- **Templates and game data are immutable registries:** skills, items, NPCs, zones, multisells and the like, each a
  Spring bean filled once at the start. A changed template needs a restart; what reloads live is listed in [execution.md
  §7.3](execution.md#73-single-writer-outside-entity-e6).
- **Instances keep a template id,** not a reference to a template object; they resolve it through the registry.

## 4. Events and side effects

- **Synchronous typed dispatch inside a partition.** The Mobius event system (89 event types, script listeners)
  stays as the mechanism and runs on the partition thread. An event object is built only if its type has a
  listener (the existing `hasListener` guards), so idle event types cost nothing. Its `On*` records are scripting
  hooks, not the domain events of the slice layout ([wiring-layout §4](wiring-layout.md#inside-a-slice)); E10 moves
  them slice by slice.
- **No asynchronous events in process.** `notifyEventAsync` and `notifyEventAsyncDelayed` go away (E7; from the E6
  cutover until then they run as the loop's `execute` and `schedule`): a delayed reaction is a timer deadline, a
  reaction in another partition or service is a message.
- **Side effects are deferred to one place.** Death, drop, rewards, experience, karma, packets to third parties are
  queued during a pass and executed in the side-effect phase ([execution.md §2](execution.md#2-pass-phases)) in a
  fixed order. Systems stay free of each other's consequences, and the order is deterministic. Work deferred by
  deferred work runs after its generation in the same phase, FIFO, up to `trigger-depth` generations.
  - The first consumer (E7) is an attackable's death: the death itself stays synchronous, and in the side-effect phase
    of the same pass its drop, then its event drop, then its experience, SP and vitality run, then the kill
    notification (`OnAttackableKill`). They read a snapshot taken at the death (damage per attacker, over-hit share,
    maximum HP, champion flag, vitality rate), because the rest of the death, or a script that deletes the corpse in
    the same stack, clears the aggro list and the over-hit and stops the effects that raise the maximum HP, and a
    corpse hit again in the same pass would add damage. Two things are evaluated when the phase runs, not at the
    death: the party range of each attacker and whether the attacker is in the corpse's surrounding region (the
    region itself comes from the snapshot). The listeners' `onKillDelay` (2.5 s) counts from the side-effect phase,
    so a listener sees the drop and the rewards done.
- **Events to the outside** (adapter, Kafka) for value operations go through the transactional outbox
  ([persistence.md §5](persistence.md#5-outbox)); other events are published after the pass.

## 5. Global services

Frozen ([#262](https://github.com/l2nx/nx-l2/issues/262)): one world loop holds the measured load, and a service with
an inbox makes every clan and party action asynchronous. Started only when a load run shows the world pass over
budget, and then reflections and olympiad matches move to loops of their own first, with the shared state kept in one
place.

State that spans partitions has its own single writer:

| Service  | Owns                                                    |
| -------- | ------------------------------------------------------- |
| clan     | clans, alliances, members, clan skills, clan warehouse  |
| party    | all parties: membership, leader, loot rules             |
| olympiad | registration, points, match making, periods             |
| siege    | castle and fortress ownership, siege schedule and state |
| auction  | auctions and bids                                       |
| events   | scripted world events with global state                 |

- **Each service is a loop with an inbox**, the same mechanism as a partition, without space.
- **Partitions send commands, services answer with results.** "Player X joins clan Y" goes to the clan service; the
  result returns to the player's partition inbox, which updates the player and the client.
- **Reads go through immutable snapshots.** A service publishes a new snapshot after a change; partitions read it
  without locks (the clan name over a character's head, castle owners).
- **Global script listeners** (`Containers.Global` today) run in the loop of their home service, not on the thread of
  whichever partition raised the event; the event is delivered there as a message.

## 6. Entity transfer

Moving an entity between partitions (entering a reflection, an olympiad match, leaving them):

1. the source partition detaches the entity at a pass boundary: removes it from its registry, visibility and timer
   queue (its timer entries are cancelled), and serializes nothing: the object moves as is;
2. remaining time of its deadlines is converted to durations ([effects.md §8](effects.md#8-partition-transfer));
3. a transfer message carries the object to the target inbox; the target attaches it, re-registers its deadlines
   against its own clock and adds it to visibility;
4. the session queue follows ([execution.md §3](execution.md#3-inbox-and-session-queues)).

Between steps 1 and 3 no thread owns the object except through the message, so there is no shared access.

## 7. Scripts

- **A script gets the services it uses through its constructor** ([spec 015](../015-script-api.md)): spawns, timers, items,
  speech and so on. Scripts are not beans, do not see Spring, and do not call `getInstance()`
  ([#5](https://github.com/l2nx/nx-l2/issues/5) requires a script API that does not need a Spring context).
- **Script callbacks run on the partition thread** of the entity concerned, or on their home service for global
  listeners. A timer of a script is a partition deadline and ends with the life of its owner.
- **Script state is partition- or service-confined.** Static mutable fields shared across partitions are not
  allowed in migrated scripts.
