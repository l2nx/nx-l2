# 015 — Script API

Status: 2026-12-22, design accepted, not built. How game scripts (quests, bosses, instanced zones, events, NPC
behaviour) are written against the chronicle server: what a script is, how it registers, how it waits, where it keeps
state. Its own module `script` stands between the simulation core, which has the hooks, and `quest`, `reflection` and
the events, which build on it. What a client may click: [012](012-client-input.md) and 014 (dialog actions).

## 1. Today

The scripts module has 1,289 files. 417 of them are handlers (effects, item use, commands, old dialog commands), which
move with their own modules and are not a subject here. The other 872, 543 of them quests, build on `Quest` (5,095
lines), directly or through `Script`, `InstanceScript`, `Event` and `LongTimeEvent`. It is at once a registration of
listeners, a box of about a hundred static helpers and the quest dialog. Counted on `f49cfc460`:

| What | Files | Uses | What goes wrong |
| --- | --- | --- | --- |
| `onEvent(String event, Npc, Player)` | 695 | | one name space for a click, a timer and a scene step; the event is all the code gets to tell them apart |
| `startQuestTimer(name, ...)` | 158 | 962 | a timer is a string that comes back through `onEvent`, and 279 calls cancel by name |
| tasks put on the world loop directly | 45 | 118 | they belong to nobody and run after the NPC or the player they are about is gone ([#250](https://github.com/l2nx/nx-l2/issues/250)) |
| `onTalk` / `onKill` | 545 / 445 | | a `switch` over NPC ids; the step is checked by hand, or not |
| progress in `cond`, `memoState`, `memoStateEx` and string variables | 101 (`memoState`) | 784 + 640 + 384 | up to five places for one fact, all parsed from strings |
| `getRandomPartyMember` | 131 | 162 | chosen by hand; in six quests the item goes to the killer all the same ([#346](https://github.com/l2nx/nx-l2/issues/346)) |
| `InstanceWorld` looked up by hand | 50 | | every handler has to find its instance and may find none |
| instance state in a string map | | 328 | casts, typos, and static fields where the map was too clumsy ([#314](https://github.com/l2nx/nx-l2/issues/314)) |
| imports of `network` (packets) | 182 | | scripts are written against one protocol; the target client has another |

The module has eleven test files: creating a script already needs the static world.

## 2. Model

A script is a plain class. Its constructor takes the services it uses, `register` says what it reacts to, and every
reaction is a method.

```java
public interface Script {
    /** The name in links and in stored progress. */
    default String name() {
        return getClass().getSimpleName();
    }

    void register(ScriptRegistration on);
}
```

Three scopes narrow a registration. They replace the base classes `Quest`, `InstanceScript`, `Event` and
`LongTimeEvent`, and one script may use several of them, as a dungeon with its own quest does. Each comes from the
service of its module, so `script` knows none of them and a boss does not depend on quests.

| Scope | A handler runs only when | It also receives |
| --- | --- | --- |
| `quests.define(on, id)` | the player is at the step the registration names | the player's `QuestProgress` |
| `reflections.define(on, template, Run::new)` | it happens inside a reflection of that template | the typed state of that one reflection |
| `events.define(on, file)` | the event is running | nothing |

## 3. Decisions

- **D1. Found by type, created by Spring's constructor injection.** The start scans the scripts package for classes that
  implement `Script` (ClassGraph, as today), creates each with `AutowireCapableBeanFactory.createBean` and calls
  `register`. This ends 257 `main(String[])` methods, the `@RegisterEvent` reflection and the singletons. The instances
  are not beans: nothing else may ask for one.
- **D2. A click, a timer and a hook are three different things.**
  - `on.link(npc, "ENTER")` is the only way a client reaches script code. The handler gets the player, the NPC whose
    page it was and the typed input as a separate argument ([012](012-client-input.md), 014 D3).
  - A timer takes code. It has no name, so no client input can address it.
  - A link belongs to the NPCs it is registered for; the same text clicked on another NPC's page is refused. A page
    without an NPC (item, community board) registers with `on.link("...")` and is refused on an NPC's page.
- **D3. A quest link and a quest talk name their step.** `quest.link(npc, event)` returns a type with only `atStep(...)`
  and `atAnyStep()`, so leaving the check out does not compile. `accept` of the start block checks all start conditions
  again. This is the rule of [#322](https://github.com/l2nx/nx-l2/issues/322) in the API instead of in 695 methods.
- **D4. A quest kill names who gets the credit:** `byKiller()`, `byRandomMember()` or `byEveryMember()`. The handler's
  `player()` and `progress()` belong to that person.
  - Candidates are the members who are at the named step and within party range of the killed NPC. Some quests today
    draw from the whole party and give nothing when the draw falls on somebody without the quest; there the item will
    come more often, which is meant.
  - The kill hook runs once, after the rewards and before the decay. A handler that fails takes no reward back.
- **D5. A timer has an owner and dies with it.** `timers.with(owner...)` gives a `TimerScope`; owners are an NPC life, a
  player in the world, a reflection. When one of them ends, the timers of the scope are cancelled. `scope.cancelAll()`
  ends a phase of a fight. `timers.world()` is for the few that belong to nobody.
  - **A life is one object,** a core component of the world that starts when the NPC enters it and ends at its decay; a
    respawn is a new life although the `Npc` object is the same. For a player it lasts from `entered` to `leaving`.
    Timers and state (D7) both hang on it, so there is one way to end them.
  - **A corpse still has its life:** between death and decay its timers run. A script that must not act for a dead NPC
    cancels its scope in the kill handler. What has to happen after the boss is gone belongs to somebody else, as in
    §4.3.
  - **A lambda captures the NPC or player it needs, not the event object,** which would keep the attacker in memory for
    the whole fight.
- **D6. What must survive a restart is a saved timer.** `on.savedTimer("respawn", this::respawn)` names the code,
  `savedTimers.set(this, "respawn", instant)` stores the date in the table `script_timers` (script, name, due at). After
  a restart the date is read and the code runs when it comes, or at once when it has passed. The code is registered by
  name because a lambda cannot be stored. `TimerScope.after` refuses more than 24 hours and names `savedTimer` in its
  message. The respawn of an epic boss stays with the module that keeps the boss's status; a reflection does not survive
  a restart, so its end is a timer.
- **D7. State is typed and has an owner.** Four places, and no fifth:
  - the character: `QuestProgress` with the state, the step and named `int` counters (`QuestCounter KILLS =
    QuestCounter.named("kills")`). The 20 places that keep a string (chosen numbers, a list) turn it into counters;
  - an NPC life or a player in the world: `ScriptState<Duel> duels = ScriptState.of(Duel::new)`, read with
    `duels.of(npc)`; it is gone when that life or stay ends. Replaces `scriptValue`, `NpcVariables` and maps keyed by
    objects;
  - a reflection: the object made by `reflections.define(on, template, Run::new)`;
  - the script itself: ordinary fields, for what exists once in the world, such as the fight of an epic boss. A static
    field of a script is a constant. An ArchUnit rule refuses a static field that is not `final`; the static collections
    that are filled at run time go with their script.
  - State refers to others by handle. A state object and a `Run` have no field of a world object type, or a dismissed
    summon would stay in memory with it. An ArchUnit rule checks it.
  - A counter counts. A second position beside the step (the old `memoState`) is kept as a counter only where a quest
    has two threads that move independently, and the quest says so. Elsewhere it only repeats the step.
- **D8. No `ScriptContext`.** Not one object with all helpers: the services come through the constructor (`Items`,
  `Timers`, `Spawns`, `Quests`, `Parties`, ...). One context would again hold a hundred methods of twenty modules, and
  it would sit in the module `script`, which would then depend on all of them for the scripts' sake. A constructor says
  what a script touches, and a test passes just that. Cost: one line per service.
- **D9. An entity is read, a service changes it.** `npc.getLevel()` stays; `npc.say(...)`, `npc.deleteMe()`,
  `player.teleToLocation(...)` do not appear in a new script. Actions leave the entities for the systems of their
  modules, and a script is converted once, so it calls the module's API under its final name from the first day, even
  while that API still calls the old method inside. There is no layer of its own for scripts.
  - The services: `items` (give, take, exchange), `spawns` (spawn, despawn: it ends the life and knows about the
    respawn), `movement` (teleport, move, follow), `ai` (attack, hate, disposition), `casting`, `vitals` (heal, HP),
    `death` (kill), `speech` (what an NPC says), `quests`, `reflections`, `parties`, `timers`, `savedTimers`. `looks`
    (invisible, title, effect) comes with the first script that needs it. The audit entry of an item change names the
    script by itself.
  - An ArchUnit rule over the classes that implement `Script` covers every type that holds game state (world objects,
    items, party, clan, instance): only methods that start with `get`, `is`, `has` or `can` and distances, no public
    fields, and nothing that returns an AI, a container, an effect list or a changeable collection. It judges by the
    returned type, since a list of forbidden names is always behind. Violations are frozen and only shrink. Once events
    hand out read-only views, there is nothing left to change and the rule goes.
- **D10. Taking something says whether it worked.** `items.take(player, id, count)` takes all or nothing and returns a
  `boolean`; `items.exchange(player, cost, goods)` does both sides or neither. "All of them" is its own method,
  `takeAll`, not the count -1.
- **D11. Scripts show, they do not send packets.** Output goes to an audience (`zone`, `reflection`, `party`, one player)
  as view events: `audience.sound(...)`, `camera(...)`, `screenMessage(...)`. One event for many receivers is encoded
  once per protocol, which closes [#361](https://github.com/l2nx/nx-l2/issues/361). A view event is added with the first
  converted script that needs it. A frozen ArchUnit rule forbids scripts to depend on `network`.
- **D12. A hook may veto or filter, a fact is a domain event.** Hooks that ask return a value
  (`on.canSee(npc, (npc, player) -> ...)`); the first refusal wins. There is no `abort` any more
  ([#358](https://github.com/l2nx/nx-l2/issues/358)). Several handlers of one event run in a fixed order: quests by
  their number, then the other scripts by name. The registration methods are the ones in use, no more:

  | Kind | Hooks (registrations today) |
  | --- | --- |
  | dialog | talk (712), first talk (167), link, item talk (1) |
  | NPC life | kill (559), spawn (138), attack (125), skill seen (30), cast finished (27), aggro range (20), creature seen (18), script signal (11), faction call (7), move finished (6), node, route, teleport (1 each) |
  | asked | hate (4), can be seen |
  | zone | enter (20), leave (9) |
  | rare | olympiad match (3), summon spawn (2), siege, profession, trap, summon talk, skill learned (1 or 2 each) |

- **D13. The start fails on a broken script, with one list of all errors:** an NPC, item, zone or page that does not
  exist, two handlers for the same link or for the same NPC and step, two scripts with one name, a registration that was
  begun and never told what to do. Of a conflict it names both classes, so an operator who added a script sees which one
  it collides with. `ScriptRegistration` can list its links, which makes the page test of 014 D5 exact in both
  directions.
- **D14. An exception in a handler ends that handler only.** It is logged with the script and the hook and counted in a
  meter with the script as its tag; the other handlers of the same event run. What the handler did before the exception
  stays done, since memory is not rolled back: checks stand before the first action, and payment and goods go through
  one `exchange` (D10).

- **D15. What every quest does the same way, the quest scope does once:**
  - the quest list of an NPC: the quests that start at it or have a talk with it, by number, with the state of each; one
    quest opens at once. Old and new quests stand in one list, so the module `quest` handles `ListQuests` and
    `TalkToScript` for both;
  - the limits before a talk: 40 quests in progress, weight and slots of the inventory;
  - the end: `finish()` for a quest done once, `finishRepeatable()`, `finishDaily()` with the restart at 6:30 of the
    server's day. All three take the quest items away and write the journal;
  - the pages for "nothing for you here" and "already completed".

## 4. Before and after

The services are shown as they will be used; names of methods may still move when their module is cut.

### 4.1 A short quest: `Q00003_WillTheSealBeBroken`

Before: 145 lines. `onEvent("30141-03.htm")` starts the quest without looking at race and level; `onKill` picks a member
and passes them on by hand; `onTalk` is a switch over states with the step in an `else`.

After, without the id constants:

```java
@RequiredArgsConstructor
public final class Q00003_WillTheSealBeBroken implements Script {
    private static final int COLLECT = 1;
    private static final int RETURN = 2;

    private final Quests quests;
    private final Items items;

    @Override
    public void register(ScriptRegistration on) {
        final QuestRegistration quest = quests.define(on, 3).items(OMEN_BEAST_EYE, TAINT_STONE, SUCCUBUS_BLOOD);

        quest.start(TALLOTH)
                .requires(player -> player.getRace() == Race.DARK_ELF, "30141-00.htm")
                .requires(player -> player.getLevel() >= MIN_LEVEL, "30141-01.html")
                .offer("30141-02.htm")
                .accept("30141-03.htm");
        quest.talk(TALLOTH).atStep(COLLECT).open("30141-04.html");
        quest.link(TALLOTH, "30141-05.html").atStep(COLLECT).open();
        quest.talk(TALLOTH).atStep(RETURN).run(this::reward);

        quest.kill(OMEN_BEAST).atStep(COLLECT).byRandomMember().run(kill -> collect(kill, OMEN_BEAST_EYE));
        quest.kill(STINK_ZOMBIE, TAINTED_ZOMBIE)
                .atStep(COLLECT)
                .byRandomMember()
                .run(kill -> collect(kill, TAINT_STONE));
        quest.kill(LESSER_SUCCUBUS, LESSER_SUCCUBUS_TILFO, LESSER_SUCCUBUS_TUREN)
                .atStep(COLLECT)
                .byRandomMember()
                .run(kill -> collect(kill, SUCCUBUS_BLOOD));
    }

    private void collect(QuestKill kill, int item) {
        if (items.has(kill.player(), item)) {
            return;
        }

        items.giveQuestItem(kill.player(), item, 1);
        if (items.hasAll(kill.player(), OMEN_BEAST_EYE, TAINT_STONE, SUCCUBUS_BLOOD)) {
            kill.progress().advanceTo(RETURN);
        }
    }

    private void reward(QuestTalk talk) {
        items.give(talk.player(), ENCHANT, 1);
        talk.progress().finish();
        talk.open("30141-06.html");
    }
}
```

The pages for "nothing for you here" and "already completed" come from the scope (D15).

### 4.2 A long quest: the duels of `Q00230_TestOfTheSummoner`

Before: 1,450 lines. Six summoners offer the same duel with other ids, so every link, talk and hit stands there six
times. One duel, one of six copies:

```java
case PAKO_THE_CAT: {
    switch (npc.getScriptValue()) {
        case 0: {
            if (isSummon) {
                npc.getVariables().set("ATTACKER", attacker.getSummon());
                npc.setScriptValue(1);
                startQuestTimer("DESPAWN", 120000, npc, null);
                startQuestTimer("KILLED_ATTACKER", 5000, npc, null);
                final QuestState qs = getQuestState(attacker, false);
                if (hasQuestItems(attacker, CRYSTAL_OF_STARTING_1ST) && (qs != null) && qs.isStarted()) {
                    npc.say(ChatType.NPC_GENERAL, NpcStringId.WHHIISSHH);
                    takeItems(attacker, CRYSTAL_OF_STARTING_1ST, -1);
                    giveItems(attacker, CRYSTAL_OF_INPROGRESS_1ST, 1);
                    addAttackDesire(npc, attacker.getSummon(), 100000);
                }
            }
            break;
        }
        case 1: ... // 20 lines: another attacker breaks the rules
    }
    break;
}
```

After: a duel is a value, and the state of the running one belongs to the opponent's life.

```java
/** One summoner's test: who offers it, who fights, and the crystals that mark its stages. */
private record Duel(int summoner, int opponent, int arcana, Crystals crystals, NpcStringId greeting) {}

/** The summon that struck first; everybody else breaks the rules. */
private static final class Bout {
    /** Its handle, 0 while nobody struck. */
    private int challenger;
}

private final ScriptState<Bout> bouts = ScriptState.of(Bout::new);

@Override
public void register(ScriptRegistration on) {
    final QuestRegistration quest = quests.define(on, 230).items(QUEST_ITEMS);
    for (Duel duel : DUELS) {
        quest.link(duel.summoner(), duel.page("03")).atStep(DUELS_STEP).run(click -> explain(click, duel));
        quest.link(duel.summoner(), duel.page("04")).atStep(DUELS_STEP).run(click -> challenge(click, duel));
        quest.talk(duel.summoner()).atStep(DUELS_STEP).run(talk -> answer(talk, duel));
        on.attack(duel.opponent(), hit -> struck(hit, duel));
    }
}

private void struck(Attack hit, Duel duel) {
    final Npc opponent = hit.npc();
    final Bout bout = bouts.of(opponent);
    if (bout.challenger != 0) {
        if (!hit.isBySummon(bout.challenger)) {
            foul(hit, duel);
        }
        return;
    }
    if (hit.summon() == null) {
        return;
    }

    bout.challenger = hit.summon().getObjectId();
    final TimerScope untilItLeaves = timers.with(opponent);
    untilItLeaves.after(Duration.ofMinutes(2), () -> spawns.despawn(opponent));
    untilItLeaves.every(Duration.ofSeconds(5), () -> leaveWhenAlone(opponent, bout));
    if (quests.of(hit.player(), this).isStarted()
            && items.exchange(hit.player(), all(duel.crystals().starting()), one(duel.crystals().inProgress()))) {
        speech.say(opponent, duel.greeting());
        ai.attack(opponent, hit.summon());
    }
}
```

The six copies become one. The quest is still code: what the five stages mean is not something a table of objectives
could say.

### 4.3 An epic boss: `Antharas`

Before: `ENTER` (a click) stands in one switch with `SPAWN_ANTHARAS`, `CLEAR_ZONE` and the other timers, 23 event names
in all; eleven static fields hold the fight; ending it resets the fields and cancels six timers by name, and a seventh
added later is forgotten.

```java
case EVENT_CAMERA_1: {
    if (npc == null) {
        break;
    }
    nestZone().broadcastPacket(new SpecialCamera(npc, 700, 13, -19, 0, 10000, 20000, 0, 0, 0, 0, 0));
    startQuestTimer(EVENT_CAMERA_2, 3000, npc, null);
    break;
}
case EVENT_CAMERA_2: ...
```

After:

```java
@Override
public void register(ScriptRegistration on) {
    on.firstTalk(HEART).open("13001.html");
    on.link(HEART, "ENTER", this::enter);
    on.link(CUBE, "EXIT", click -> leave(click.player()));
    on.attack(Set.of(ANTHARAS, BOMBER, BEHEMOTH, TERASQUE), this::struck);
    on.kill(ANTHARAS, this::killed);
}

/** All that is true of one fight; a new fight is a new object. */
@RequiredArgsConstructor
private static final class Fight {
    private final TimerScope timers;
    private final Threat threat = new Threat();
    private Instant lastHit;
    private int minions;
}

private Fight fight;

private void begin() {
    fight = new Fight(timers.with(boss));
    bosses.setStatus(ANTHARAS, BossStatus.IN_FIGHT);
    movement.teleport(boss, ARENA);
    nest().sound("BS02_A");
    openingScene();
}

private void openingScene() {
    fight.timers.after(ofMillis(23), () -> nest().camera(boss, openingShot(-19, 0)));
    fight.timers.after(ofMillis(3_023), () -> nest().camera(boss, openingShot(0, 6_000)));
    ...
    fight.timers.after(ofMillis(25_923), this::startMoving);
}

private void startMoving() {
    fight.timers.every(ofMinutes(1), this::checkActivity);
    fight.timers.every(ofMinutes(5), this::spawnMinions);
}

/** Nobody fought for 15 minutes: the boss lives on, its fight does not. */
private void abandon() {
    fight.timers.cancelAll();
    fight = null;
    ...
}

private void killed(Kill kill) {
    fight.timers.cancelAll();
    fight = null;
    bosses.died(ANTHARAS, nextRespawn());

    final Npc cube = spawns.spawn(CUBE, CUBE_PLACE);
    timers.with(cube).after(ofMinutes(15), () -> {
        emptyNest();
        spawns.despawn(cube);
    });
}
```

No client input reaches `begin`. A timer of an ended fight cannot fire into the next one. The way out does not hang on
the boss, whose corpse decays long before: the teleport cube stands for the 15 minutes the players may stay, so it owns
the timer that empties the nest. The date of the return is stored by the module of the bosses (D6).

### 4.4 An instanced zone: `MithrilMine`

Before: `InstanceManager.getInstance().getWorld(npc)` at the head of every method, a counter in a string map, and
`scriptValue` 0, 1, 2 on two kinds of NPC.

```java
if (npc.isScriptValue(1)) {
    final int count = world.getParameters().getInt("count", 0);
    world.setParameter("count", count + 1);
}
if (world.getParameters().getInt("count", 0) >= 5) { ... cancelQuestTimer("BUFF", npc, player); ... }
```

After:

```java
/** One party's visit to the mine. */
private static final class Run {
    private int millipedesKilled;
    private TimerScope kegorsHelp;
}

private ReflectionScope<Run> mine;

@Override
public void register(ScriptRegistration on) {
    on.talk(Set.of(TARUN, KRUN), this::offerEntry);
    mine = reflections.define(on, TEMPLATE_ID, Run::new);
    mine.talk(KEGOR, this::handOverThePotion);
    mine.kill(MITHRIL_MILLIPEDE, this::millipedeDied);
    mine.kill(KEGOR, this::kegorDied);
}

private void offerEntry(Talk talk) {
    final QuestProgress sword = quests.of(talk.player(), Q10284_AcquisitionOfDivineSword.class);
    if (sword.isAtStep(FIND_KEGOR, ENTER_THE_MINE, WARM_KEGOR)) {
        mine.enter(talk.player(), START);
    }
}

private void millipedeDied(Run run, Kill kill) {
    run.millipedesKilled++;
    if (run.millipedesKilled == 5) {
        run.kegorsHelp.cancelAll();
        ...
    }
}
```

The old script asked for `memoState` 2, which that quest sets with step 3 and leaves with step 6, so the steps say the
same. The handler of a kill outside the mine is never called, so there is no lookup and no `null` to forget. When the
reflection is destroyed, `Run` and its timers go with it.

### 4.5 An event: `MasterOfEnchanting`

Before: a chain of `event.equalsIgnoreCase(...)`, and a purchase that ignores whether the price was taken:

```java
if (getQuestItemsCount(player, Inventory.ADENA_ID) > SCROLL_1_PRICE) {
    takeItems(player, Inventory.ADENA_ID, SCROLL_1_PRICE);
    giveItems(player, MASTER_YOGI_SCROLL, 1);
    htmltext = "32599-scroll-ok.htm";
} else {
    htmltext = "32599-s1-no.htm";
}
```

After:

```java
@Override
public void register(ScriptRegistration on) {
    final EventRegistration event = events.define(on, "MasterOfEnchanting/config.xml");
    event.firstTalk(MASTER_YOGI).open("32599.htm");
    event.link(MASTER_YOGI, "buy_scroll_1", click -> sellScrolls(click, 1, "32599-s1-no.htm"));
    event.link(MASTER_YOGI, "buy_scroll_10", click -> sellScrolls(click, 10, "32599-s10-no.htm"));
    event.link(MASTER_YOGI, "receive_reward", this::reward);
}

private void sellScrolls(Click click, int count, String tooPoor) {
    final boolean sold = items.exchange(click.player(), adena(count * SCROLL_PRICE), item(MASTER_YOGI_SCROLL, count));
    click.open(sold ? "32599-scroll-ok.htm" : tooPoor);
}
```

An event outside its dates has no handlers, so a page left open sells nothing. The 21 rewards by enchantment level
become a table.

## 5. What is standard, what stays own

- **Spring** creates the scripts (constructor injection). Its `@EventListener` is not used for hooks: it does not choose
  by NPC id, and publishing an object for each hit to every listener is the cost the hooks avoid today.
- **Timers as code owned by a scope** follow TrinityCore's
  [`TaskScheduler`](https://github.com/TrinityCore/TrinityCore/blob/master/src/common/Utilities/TaskScheduler.h), which
  schedules a function and cancels in groups. Here they are entries of the world loop's own timer queue; there is no
  second scheduler.
- **Own:** the registration by NPC id, the step of a quest and the receiver of a kill. Nothing but the game defines
  them.

## 6. Rejected

- **Quests as data.** TrinityCore has about 23 kinds of objectives because its client shows them. Here the text is a
  page, the short quests are short already, and the long ones would still be code. The start block of a quest is the one
  part that is the same everywhere, so it has its own form.
- **A scripting language, or scripts loaded at run time.** The compiler is what makes the conversion possible, and the
  live reload is gone (003, execution §7.3).
- **Keeping `Quest` as a base class with better methods.** The hundred helpers would stay in every script's reach, and
  "is this a click or a timer" would stay a string.
- **Splitting clicks from timers in the old scripts first.** It would touch 158 files that are rewritten anyway.
- **Spring beans for scripts.** A thousand singletons in the context for objects nobody injects; exclusion, order and
  the list of all errors would need own code on top.
- **A check of the step by annotation.** Nothing would fail when it is missing.

## 7. Cost

- **Per event nothing new.** The hooks stay lists on the NPC template that are looked at only when they have an entry. A
  handler is one interface call with the event object that is built today; a `switch` over NPC ids goes. A quest kill
  adds one small object, and only for a player at the step.
- **Hits, sight and aggro range** are the frequent hooks (125, 18 and 20 registrations). They keep the event object of
  today and add none.
- **A timer** is one entry in the loop's queue and one lambda, where it was an entry, a `QuestTimer` and a list searched
  by name.
- **No work grows with the players online.** Picking a party member looks at one party, as today.
- **Start:** creating the script objects by constructor injection instead of calling `main`. Measured in the first
  delivery against today's script load; a start slower by more than a second changes D1, not the budget.

## 8. Delivery

Old and new scripts run side by side: both register into the same lists, and a script name belongs to one of them. A
file is converted once and completely. Where the old code still asks for a `Quest` (progress, journal, quest abort,
login), a converted quest is represented by an empty one of its number and name; it goes with the last old quest.

1. **The API with the five scripts of §4,** the start checks, the ArchUnit rules (frozen), the recording run and the
   test support. The five prove the API; what they show to be clumsy is changed before anything else is converted.
2. **Bosses, instanced zones and the other scripts with timers** (158 files): static state and timers are where the bugs
   are ([#314](https://github.com/l2nx/nx-l2/issues/314), [#316](https://github.com/l2nx/nx-l2/issues/316)).
3. **Quests** in batches by number, the known wrong ones first ([#346](https://github.com/l2nx/nx-l2/issues/346)).
4. **The rest,** without the handlers; `Quest`, `QuestState`, `QuestTimer`, `InstanceScript`, `Event`, `LongTimeEvent`,
   `NpcVariables`, `scriptValue` and the five kinds of listeners are deleted.

**How a conversion is checked.** Before a script is converted, its answers are recorded, and the new version must give the
same record. Each difference is a line in the commit: a bug that was fixed, or a mistake.

- **The recording is one run, not handwork.** A test starts the server on the real datapack with a manual clock and a
  fixed seed and plays every quest: each state, each step and each `memoState` value its code names, once without the
  quest items and once with all of them; in each of these every link, talk and kill the script registers. It writes down
  the page, the change of items, experience and progress, and the NPCs that appeared. The first delivery builds it and
  states how much of the quests it reaches.
- **What a record cannot hold is checked otherwise,** and the commit of the script says how:

  | Part of a script | Checked by |
  | --- | --- |
  | quest: links, talks, kills | the record |
  | quest conditions the two item sets do not reach (partial counts, class, time of day) | tests of the script |
  | timers and scenes | tests with the manual clock: what runs when, and nothing after the owner is gone |
  | epic bosses | tests of the phases (entry, begin, idle, kill, restart in each status) and a fight in the client |
  | instanced zones | tests of entry, stages and end; a run in the client for those with a boss |
  | events | tests of their links inside and outside the period |

A script no longer needs the world, so its own tests create it with test services.

## 9. Effect on other work

- **014, step 3:** exactly one handler may exist per action type, so the route to the old scripts is a branch inside the
  handler of `ScriptEvent`, taken when no new script owns the name. The event is the fixed part of the link, possibly
  several words (`enter 3`); a script registers exactly that text. `TalkToScript` opens a talk and never runs an event.
- **`ON_PLAYER_BYPASS` goes** with the conversion of `ClassMaster`: its popup has no NPC, which `on.link("...")` covers.
- **`Npc` loses** `scriptValue` with its three methods and `NpcVariables`; `Player` loses the map of quest states with
  its accessors once the module `quest` owns the progress.
- **[#51](https://github.com/l2nx/nx-l2/issues/51)** (typed state instead of string variables) is met for quests: a row
  is a counter with a name and an `int`.
- **[#5](https://github.com/l2nx/nx-l2/issues/5)** (scripts on other emulators) comes closer, since scripts stop
  importing packets and managers, and is not promised here.
