# 015 — Script API

Status: built, every script of the High Five server is written for it. How game scripts (quests, bosses, instanced zones, events, NPC
behaviour) are written against the chronicle server: what a script is, how it registers, how it waits, where it keeps
state. Its own module `script` stands between the simulation core, which has the hooks, and `quest`, `reflection` and
the events, which build on it. What a client may click: [012](012-client-input.md) and [014](014-dialog-actions.md) (dialog
actions). How to change a script and prove what has changed: [runbook](../runbooks/script-change.md). The handlers of effects, items and
commands are no subject here.

## 1. Why

The scripts of L2J Mobius were built on one base class. It was at once a registration of listeners, a box of about a hundred static
helpers and the quest dialog:

| What | What went wrong |
| --- | --- |
| one method for every event, told apart by a string | one name space for a click, a timer and a scene step; the event was all the code got to tell them apart |
| timers by name | a timer was a string that came back through the same method, and was cancelled by name |
| tasks put on the world loop directly | they belonged to nobody and ran after the NPC or the player they were about was gone ([#250](https://github.com/l2nx/nx-l2/issues/250)) |
| one method for the talks and one for the kills of all NPCs | a `switch` over NPC ids; the step was checked by hand, or not |
| progress in the step, two more numbers beside it and string variables | up to five places for one fact, all parsed from strings |
| a member of the party drawn by the script | chosen by hand; in some quests the item went to the killer all the same ([#346](https://github.com/l2nx/nx-l2/issues/346)) |
| the instance looked up by hand | every handler had to find its instance and might find none |
| the state of an instance in a string map | casts, typos, and static fields where the map was too clumsy ([#314](https://github.com/l2nx/nx-l2/issues/314)) |
| packets sent by scripts | they were written against one protocol; another client has another |

Creating a script needed the static world, so hardly any had a test.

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

`on.npc(ids...)` names the NPCs, and the calls after it what the script reacts to at them (D12). Besides them there are `on.summon`,
`on.zone` and `on.players`; `on.link` for a link on a page of no NPC; `on.itemOpened` for an item opened by the link of its own page;
`on.requireItem` for an item the script gives or takes without a hook at it, so that a datapack without it stops the start;
`on.happened` for a change of the whole world (D17). `on.whenLoaded(code)` runs once every script reacts already: the place for the first
spawns.

Three scopes narrow a registration. One script may use several of them, as a dungeon with its own quest does. Each comes from the
service of its module, so `script` knows none of them and a boss does not depend on quests.

| Scope | A handler runs only when | It also receives |
| --- | --- | --- |
| `quests.define(on, id)` | the player is at the step the registration names | the player's `QuestProgress` |
| `reflections.of(template, Run.class, Run::new)` | it happens inside a reflection of that template | nothing; `mine.of(npc)` is the typed state of that one reflection |
| `events.define(on)` | the event is running, by `events/<name of the script>/config.xml` | nothing |

**A group enters a reflection by one call,** `enterTogether`, which answers `NEW`, `RETURNED` or `REFUSED`. That nobody is in two
reflections and the reset of the template are always asked inside. A game master is asked only whether another run of its own is open.
Nobody is brought into a reflection that has closed.

**A paused NPC does nothing by itself** (`NpcAi`): its script leads it. It neither walks home nor forgets who has wounded it.

## 3. Decisions

- **D1. Found by type, created by Spring's constructor injection.** The start scans the scripts package for classes that
  implement `Script` (ClassGraph), creates each with `AutowireCapableBeanFactory.createBean` and calls `register`. The instances
  are not beans: nothing else may ask for one. Once all of them are registered, each begins to react, and only then the code of
  `whenLoaded` runs, so what one script spawns meets the reactions of all others.
- **D2. A click, a timer and a hook are three different things.**
  - `on.npc(HEART).link("ENTER", this::enter)` is the only way a client reaches script code. The handler gets the player, the NPC whose
    page it was and the typed input as a value of its own, `click.input()` ([012](012-client-input.md), [014](014-dialog-actions.md) D3).
  - A timer takes code. It has no name, so no client input can address it.
  - A link belongs to the NPCs it is registered for; the same text clicked on another NPC's page is refused. A page
    without an NPC (item, community board) registers with `on.link("...")` and is refused on an NPC's page.
- **D3. A quest link and a quest talk name their step.** `quest.link(npc, event)` returns a type with only `atStep(...)`
  and `atAnyStep()`, so leaving the check out does not compile. `accept` of the start block checks all start conditions
  again. This is the rule of [#322](https://github.com/l2nx/nx-l2/issues/322) as a part of the API.
- **D4. A quest kill names who gets the credit:** `byKiller()`, `byRandomMember()`, `byEveryMember()`, or for a boss
  `byEveryRaidMember()` and `byRaidOnly(reach)`. The handler's `player()` and `progress()` belong to that person.
  - `byEveryMember()` credits the members who are at the named step and within party range of the killed NPC.
  - `byRandomMember()` draws among the members at the named step, wherever they are, and the killer has three lots, each
    other member one. When the draw falls on a member out of party range, nobody gets the item. This is one rule for all
    quests (`PartyDraw`), decided in [#514](https://github.com/l2nx/nx-l2/issues/514). Whether retail
    does the same is not known. Some quests name another number of lots for the killer (`byRandomMemberWithKillerLots`).
  - `byEveryRaidMember()` does for the command channel what `byEveryMember()` does for the party; with `byRaidOnly(reach)` a player without a
    party gets nothing.
  - The kill hook runs once, after the rewards and before the decay: seconds after the death, or with the end of the body when a skill consumes
    it sooner. So the state a script keeps on the NPC is there. It is gone only when a script deletes the NPC, so a timer that ends the stay of
    a called NPC leaves a dead one alone. A handler that fails takes no reward back.
  - Of the end of a fight a script hears in this order: `died` with the death itself, where a boss records it; then the last
    `attack`, whose NPC is dead already; then, seconds later, `kill`. So a script that listens to both the
    blow and the death asks `isDead` before it acts on a blow.
    The HP that `attack` reads are those after the blow, so full HP are no sign of the first one: a mark on the NPC is.
  - The killer themselves is always in reach: the hook runs seconds after the kill, when they may have walked on. The other members
    are measured from the corpse.

- **D5. A timer has an owner and dies with it.** `timers.with(owner...)`, with the first of several owners that goes, gives a `TimerScope`; owners are an NPC life, a
  player in the world, a reflection. When one of them ends, the timers of the scope are cancelled. `scope.cancelAll()`
  ends a phase of a fight. A timer that belongs to nobody in the world hangs on a life of the script's own (D7).
  - **A life is one object** (`Life`), a component that the module `script` hangs on an object of the world; it starts with its first use and ends at the decay of the NPC; a
    respawn is a new life although the `Npc` object is the same. For a player it lasts from `entered` to `leaving`.
    Timers and state (D7) both hang on it, so there is one way to end them.
  - **A corpse still has its life:** between death and decay its timers run. A script that must not act for a dead NPC
    cancels its scope in the kill handler. What has to happen after the boss is gone belongs to somebody else, as in
    §4.3.
  - **A lambda captures the NPC or player it needs, not the event object,** which would keep the attacker in memory for
    the whole fight.
- **D6. What must survive a restart is a date, a number of the server (D7).** `dates.runAt(COMES_AT, instant,
  this::comeBack)` stores it and runs the code when it comes; at the start of the server `dates.resume(COMES_AT,
  this::comeBack)` names the code again, which runs soon when the date has passed. It runs once: a date that has come is
  gone, also for the next start. The script names the code because a lambda cannot be stored. A date that is only compared
  needs no `SavedDates`. `TimerScope.after` refuses more than 24 hours. The return of an epic boss stays with the module
  that keeps the boss's status (`GrandBosses.returnAt`); a reflection does not survive a restart, so its end is a timer.
- **D7. State is typed and has an owner.** Five owners, and no sixth:
  - the character: a number outside a quest is a `CharacterValue`, such as the time of the next purchase, a constant of
    the script: `CharacterValue.named("PriestOfBlessing", "voiceAgainAt")`. A quest has `QuestProgress` with the state, the step and named `int` counters (`QuestCounter KILLS =
    QuestCounter.named("kills")`). A choice or a list is kept in counters too;
  - an NPC life or a player in the world: `ScriptState<Duel> duels = ScriptState.of(Duel.class, Duel::new)`, read with
    `duels.of(npc)`; it is gone when that life or stay ends. It stands in for every map keyed by objects;
  - a reflection: the object made by `reflections.of(template, Run.class, Run::new)`;
  - these numbers share one table, `character_script_values`, with the script, the name and one `bigint`. It is the only
    store with names that is left, and only for scripts: they are an open set, and a table for each of some twenty
    times and yes-or-no marks would mean that nobody adds an event without a change of the schema. It takes no strings
    and nothing is parsed. A slice has columns of its own instead. The build refuses a name that is made up while the
    script runs, and two values under one name;
  - the server: a number for all, such as the end of a period, is a `ServerValue`, kept and named the same way in
    `server_script_values`;
  - the world until a restart, the last choice, when no NPC, reflection, zone or raid owns the state: the script keeps
    `private final Life world = Lives.begin()`, reads `ScriptState` with `kills.of(world)` and sets timers with
    `timers.with(world)`. The state is a class with named fields, never a bare map; what belongs to a zone that has no
    life of its own is a map by zone number in that class, and its name says so (`beetlesByZone`). What must outlive a
    restart is a `ServerValue`;
  - no field of the script remembers a fight, a run or a called NPC: it would outlive them until a restart, and one for all
    instances disturbs the other groups. Such state lives in the instance, on the NPC (`ScriptState`; `CalledNpc` for the
    one a player has called, `CalledNpcs` for those of several players) or on the player, and a timer belongs to what it is
    about. An ArchUnit rule refuses a field that is set, or a collection that is changed, after the start, with a frozen list that only
    shrinks. A static field of a script is a constant.
  - What a script has brought it keeps at once, from what `spawns.spawn(...)` returns. The reaction `spawn` runs a pass later: a
    fight may have ended in between, its list been emptied, and an NPC that is put on the list there stays in the world.
  - State refers to others by handle. A state object and a `Run` have no field of a world object type, or a dismissed
    summon would stay in memory with it. An ArchUnit rule checks it.
  - A counter counts. A second position beside the step is kept as a counter only where a quest
    has two threads that move independently, and the quest says so. Elsewhere it only repeats the step.
- **D7a. One certain character or item is kept by how long it is meant.** Until an NPC is gone: a `ScriptState` on that NPC
  (`CalledNpc` for who called it). Until a quest ends, also through a restart: a `QuestSubject` of its `QuestProgress`, by the id
  that outlives a restart. An object id is another one after a restart, so a `QuestCounter` never holds it.
- **D8. No `ScriptContext`.** Not one object with all helpers: the services come through the constructor (`Items`,
  `Timers`, `Spawns`, `Quests`, `Parties`, ...). One context would again hold a hundred methods of twenty modules, and
  it would sit in the module `script`, which would then depend on all of them for the scripts' sake. A constructor says
  what a script touches, and a test passes just that. Cost: one line per service.
  What several scripts do the same way is a class of its own beside them, a `@Component` with its services, which each of
  them takes through the constructor and gives what differs: `SagaCourse` and one `Saga` for each of the 34 quests for a
  third class. A script itself is no bean. Rejected: a base class, whose fields and helpers every subclass would see.
- **D9. An entity is read, a service changes it.** `npc.getLevel()` stays; `npc.say(...)`, `npc.deleteMe()`,
  `player.teleToLocation(...)` do not appear in a script. It calls the API of the module under its final name, also where that API still
  calls a method of the entity inside. There is no layer of its own for scripts.
  - The services, each in the module that will own the rule: `Items` (give, take, exchange, collect the trophies of a hunt),
    `Spawns`, `Movements`, `NpcAi` (attack, cast when free, pause), `Casting` (at once), `Death`, `Speech`, `Quests`, `Reflections`,
    `Events`, `Parties`, `GrandBosses`, `Drops`, `Neighbours`, and in the module `script` itself `Timers`, `SavedDates`,
    `ScriptEvents`, `Messages`, `Scenes` and `SwingWatch` (the swings at one player, while a script waits for them). A service gets a method with the first script that needs it. `Items` makes the fraction of the rate of quest items a chance of one more: cut off, a rate below 1
    left none of a single trophy, and hardly a quest with a hunt could be finished. In the audit log an item change of a script is a change of the type `QUEST`;
    it names the script once `item` owns the change.
  - An ArchUnit rule over the classes that implement `Script` covers every type that holds game state (world objects,
    items, party, clan, instance): only methods that start with `get`, `is`, `has` or `can` and distances, no public
    fields, and nothing that returns an AI, a container, an effect list or a changeable collection. It judges by the
    returned type, since a list of forbidden names is always behind. There is no violation, so the rule holds without a frozen list. Once events
    hand out read-only views, there is nothing left to change and the rule goes.
  - What is reached without a constructor argument (`World`, managers, data tables, the clock) is closed too: `ScriptRules` lists the few
    calls that have no service yet, and that list only shrinks.
- **D10. Taking something says whether it worked.** `items.take(player, id, count)` takes all or nothing and returns a
  `boolean`; `items.exchange(player, cost, goods)` does both sides or neither and says which of three it was: `DONE`, `NOT_ENOUGH`
  (nothing was said, the page is up to the script) or `REFUSED` (no slot, too heavy, too much adena: the player has read why). "All of them" is
  its own method, `takeAll`, not the count -1.
  - Whoever takes something for an item uses `exchange`, or the script has to think of the full bag alone; `ScriptRules` lists those that still
    do, and the list only shrinks. A gift and the reward of a quest go through `give` and never fail for want of room.
  - An item that chance picks goes through `exchangeForOneOf(player, cost, possible, draw)`: every possible one has to fit before one is
    drawn. A refusal after the draw would tell what was drawn, and the player could try for nothing until the best one comes.
- **D11. Scripts show, they do not send packets.** Output goes to an audience as view events: `scenes.in(zone)`, `scenes.forPlayers(players)`,
  `scenes.forPlayer(player)` and `scenes.everywhere()` give a `Scene` with `sound`, `camera`, `movie`, `gesture`, `screenLine` and
  `earthquake`. The name of a file says whether `sound` plays a sound,
  music (`BS02_A`) or a voice (`tutorial_voice_001a`), so a script never names the kind (`SoundPlayed`). One event for many receivers is encoded
  once per protocol, which closes [#361](https://github.com/l2nx/nx-l2/issues/361). A view event is added with the first
  script that needs it. An ArchUnit rule forbids scripts to depend on `network`.
- **D12. A hook may answer, a fact is a domain event.** `attacksOnSight(player -> ...)` answers whether the NPC attacks who comes near, and
  `refuseSwings(npc -> ...)` runs in place of a blow with a weapon. The first answer that is given counts, and no listener keeps the others
  from hearing of the event ([#358](https://github.com/l2nx/nx-l2/issues/358)). Several handlers of one event run in a fixed order: quests by
  their number, then the other scripts by name. A hook comes with the first script that needs it:

  | Kind | Hooks |
  | --- | --- |
  | dialog, `on.npc(ids)` | `firstTalk`, `talk`, `link`, `pages`, `allPages`, `manorMenu` |
  | life of an NPC, `on.npc(ids)` | `spawn`, `attack`, `died`, `kill`, `castFinished`, `skillSeen`, `sees`, `aggroRange`, `calledForHelp`, `hears`, `moveFinished`, `nodeReached`, `routeFinished`, `teleported`, `disarmed` |
  | with an answer, `on.npc(ids)` | `attacksOnSight`, `refuseSwings` |
  | summon, `on.summon(ids)` | `appears`, `clicked`, `struckAt`, `died` |
  | any player, `on.players()` | `entered`, `levelChanged`, `classTransferred`, `markPressed`, `itemReceived` |
  | zone, `on.zone(ids)` | `enter`, `exit` |

  A player who has just entered the game is left alone until they act (`Npc.isLeavingAlone`): `sees`, `aggroRange` and
  `Neighbours.anyPlayer` tell of them only then, and no harmful cast of an NPC begins at them. A script that draws an enemy from a
  list of its own asks too, or its boss stands idle before one it may not strike.

- **D13. The start fails on a broken script, with one list of all errors:** an NPC, a zone, a quest item or a page a registration names
  that does not exist, two handlers for the same link or for the same NPC and step, two scripts with one name or with one first
  talk, a registration that was begun and never told what to do. Of a conflict it names both classes, so an operator who added a
  script sees which one it collides with.
  - A page only a handler opens is not known at the start; the tests of the script open it.
  - `Scripts.eventsOf` lists the links of a script. A test over all pages of the datapack holds every link to a script
    against it ([014](014-dialog-actions.md) D5).

- **D14. An exception in a handler ends that handler only.** It is logged with the script and the hook and counted in a
  meter with the script as its tag; the other handlers of the same event run. What the handler did before the exception
  stays done, since memory is not rolled back: checks stand before the first action, and payment and goods go through
  one `exchange` (D10).
  The return of an epic boss is no handler: it runs from the module `raidboss`, and the loop logs its failure.

- **D15. What every quest does the same way, the quest scope does once:**
  - the quest list of an NPC: the quests that start at it or have a talk with it, by number, with the state of each; one
    quest opens at once. The module `quest` handles `ListQuests` and `TalkToScript`;
  - the limits before a talk: 40 quests in progress, weight and slots of the inventory;
  - the end: `finish()` for a quest done once and for a daily one, which says so at its start (`daily(page)`) and can be begun
    again from 6:30 of the server's day; `finishRepeatable()` for one that can be begun again at once; `drop()` for a player who
    gave up, `fail()` for one who has no second try. All of them take the quest items away and write the journal;
  - the pages for "nothing for you here" and "already completed"; the second one is shown where the quest starts, elsewhere a
    player who has done it is told the first.

- **D16. NPCs tell each other something by a script event.** It is a record of the script that sends it
  (`record Warning(int attackerHandle) implements ScriptEvent`), sent with `scriptEvents.send(npc, radius, event)` and heard with
  `on.npc(ids).hears(Warning.class, this::warned)`. A type cannot be misspelt, and only who names it hears it. The rule about state holds for it: handles and numbers, no objects.
  - Who is within the radius, alive and in the same reflection when it is sent, hears it in the next pass, never inside the code that
    sent it; alive and in the reflection is asked again before each handler, since a neighbour may have died or been deleted by the one before. The sender
    is a handle too, and `heard.sender()` may be empty: many events tell of the sender's own death.
  - Events are heard in the order they were sent, each by the handles of the listeners. A type nobody listens to looks for no neighbours.
  - An event sent while one is heard comes with the next step of the NPCs (`l2nx.movement.npc-cadence`): so two NPCs that answer
    each other for ever cost the world a few calls a second by themselves, not whatever a budget leaves them.

- **D17. A script hears of a change of the whole world as a fact.** `on.happened(SeedOfInfinityStageBegan.class, this::show)` takes any
  `WorldFact`: a `DomainEvent` of a slice that scripts live by. One method serves all of them, so a new fact adds nothing to the
  registration. It runs in the pass the fact happens in, for one script after another in the order of D12, and one that fails does not stop
  the others. Whoever moves hundreds of NPCs for a fact brings and sends them away in turns.
  A fact may name the players it is about: `OlympiadMatchFought` tells of each match once, with who has won, lost and tied. It may also
  be about one player alone, as a click in the tutorial window (`TutorialLinkFollowed`) is.

## 4. Examples

Each is an excerpt of the script it names; the file has the rest.

### 4.1 A short quest: `Q00003_WillTheSealBeBroken`

Without the constants for ids. `accept` asks for race and level again (D3), and the member of the party who gets the trophy comes with the
kill (D4).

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

Six summoners offer the same duel with other ids. A duel is a value, one table holds the six, and the state of the running one belongs to
the opponent's life.

```java
/** One summoner's test: who offers it, who fights, and what the opponent says at the start and at the end. */
private record Duel(
        int summoner, int opponent, int arcana, Crystals crystals, NpcStringId greeting, NpcStringId farewell) { ... }

/** What an opponent knows of the duel it is in. */
private static final class Bout {
    /** Object ids of the players who struck by hand before a summon did. */
    private final Set<Integer> strikers = new HashSet<>();

    /** Object id of the summon that struck first, 0 while none has. */
    private int challenger;
    /** Object id of the player who owns the challenger, 0 while there is none. */
    private int owner;
}

private final ScriptState<Bout> bouts = ScriptState.of(Bout.class, Bout::new);

@Override
public void register(ScriptRegistration on) {
    final QuestRegistration quest = quests.define(on, 230).items(questItems());

    ... // the start, Lara and her lists

    for (Duel duel : DUELISTS) {
        quest.talk(duel.summoner()).atAnyStep().run(talk -> talkAboutTheDuel(talk, duel));
        quest.link(duel.summoner(), duel.page("03")).atAnyStep().run(click -> explain(click, duel));
        quest.link(duel.summoner(), duel.page("04")).atAnyStep().run(click -> challenge(click, duel));
        on.npc(duel.opponent()).attack(hit -> struck(hit, duel));
        quest.kill(duel.opponent()).atAnyStep().byKiller().run(kill -> won(kill, duel));
    }
}

private void struck(Attack hit, Duel duel) {
    final Npc opponent = hit.npc();
    final Bout bout = bouts.of(opponent);

    ... // a blow by hand, by another summon or after the death

    bout.challenger = summon.getObjectId();
    bout.owner = owner;
    Health.fillHpMp(opponent);
    final TimerScope untilItLeaves = timers.with(opponent);
    untilItLeaves.after(Duration.ofMinutes(2), () -> leave(opponent));
    untilItLeaves.every(Duration.ofSeconds(5), () -> leaveWhenAlone(opponent, bout));
    if (hasTheQuest(hit.player()) && items.has(hit.player(), duel.crystals().starting())) {
        speech.say(opponent, duel.greeting());
        items.takeAll(hit.player(), duel.crystals().starting());
        items.give(hit.player(), duel.crystals().inProgress(), 1);
        ai.attack(opponent, summon, DETERMINED);
    }
}
```

The quest is still code: what the five stages mean is not something a table of objectives could say.

### 4.3 An epic boss: `Antharas`

All that is true of one fight is one object, and its timers end with it.

```java
@Override
public void register(ScriptRegistration on) {
    on.npc(HEART_OF_WARDING).firstTalk("13001.html").link("ENTER", this::enter);
    on.npc(TELEPORT_CUBE).link("EXIT", click -> movements.teleport(click.player(), somewhereOutside()));
    on.npc(ANTHARAS).attack(this::struck).castFinished(this::castFinished).died(this::died);
    on.npc(BEHEMOTH, TERASQUE).kill(this::minionDied);
    on.npc(BOMBER)
            .attack(this::bomberStruck)
            .aggroRange(this::bomberMet)
            .moveFinished(bomber -> explode(bomber, null));
    on.whenLoaded(this::restore);
    bosses.operate(ANTHARAS, this);
}

@RequiredArgsConstructor
private static final class Fight {
    private final TimerScope timers;
    private final Threat threat = new Threat();
    private long lastHit = ClockBridge.gameMillis();
    private int minions;
    private int wave;
    /** Stays set for some minutes after the sandstorm, so the next one does not follow at once. */
    private boolean sandstorm;
}

private Fight fight;

private void begin() {
    waiting = null;
    fight = new Fight(timers.with(boss));
    ai.pause(boss);
    movements.teleport(boss, ARENA);
    bosses.setStatus(ANTHARAS, BossStatus.IN_FIGHT);
    scene().sound("BS02_A");
    openingScene();
}

private void openingScene() {
    at(23, () -> scene().camera(boss, shot(700, 13, -19, 0, 20)));
    at(3_023, () -> scene().camera(boss, shot(700, 13, 0, 6_000, 20)));
    at(13_023, () -> {
        scene().camera(boss, shot(3_700, 0, -3, 0, 10));
        scene().gesture(boss, 1);
    });
    at(13_223, () -> scene().camera(boss, shot(1_100, 0, -3, 22_000, 30)));
    at(18_223, () -> scene().gesture(boss, 2));
    at(24_023, () -> scene().camera(boss, shot(1_100, 0, -3, 300, 7)));
    at(25_923, this::startMoving);
}

private void watchTheFight() {
    fight.timers.every(CHECK_PERIOD, this::checkActivity);
    fight.timers.every(CHECK_PERIOD, this::slowItsRecovery);
    fight.timers.every(MINION_PERIOD, this::spawnMinions);
}

private void died(Npc corpse) {
    if (fight != null) {
        fight.timers.cancelAll();
        fight = null;
    }

    ... // the door that waits, the minions, the closing scene

    final Instant back = nextReturn();
    bosses.died(ANTHARAS, back, this::comeBack);

    // The corpse decays long before the players have to leave, so the cube keeps the time.
    final Npc cube = spawns.spawn(TELEPORT_CUBE, CUBE_PLACE);
    timers.with(cube).after(TIME_TO_LEAVE, () -> {
        // A game master may have called the boss back, and the players inside are its next raid.
        if (boss == null) {
            emptyNest(_ -> true);
        }
        spawns.despawn(cube);
    });
}
```

No client input reaches `begin`. A timer of an ended fight cannot fire into the next one. The way out does not hang on
the boss, whose corpse decays long before: the teleport cube stands for the 15 minutes the players may stay, so it owns
the timer that empties the nest. The date of the return is stored by the module of the bosses (D6).

### 4.4 An instanced zone: `MithrilMine`

The state of one visit is an object, made with the reflection and gone with it.

```java
/** One player's visit to the mine. */
private static final class Run {
    /** The handles of those still alive. */
    private final Set<Integer> raiders = new HashSet<>();

    private boolean potionGiven;
    /** {@code null} until the potion is given. */
    private TimerScope blessings;
}

private final ReflectionScope<Run> mine;

MithrilMine(Reflections reflections, …) {
    mine = reflections.of(TEMPLATE_ID, Run.class, Run::new);
    …
}

@Override
public void register(ScriptRegistration on) {
    on.npc(TARUN, KRUN).talk(this::enter);
    mine.npc(on, KEGOR).firstTalk(this::greet).talk(this::handOverThePotion).kill(this::kegorDied);
    mine.npc(on, MITHRIL_MILLIPEDE).kill(this::millipedeDied);
}

private void millipedeDied(Kill kill) {
    final Run run = mine.of(kill.npc());
    // The other millipedes of the mine do not count.
    if (!run.raiders.remove(kill.npc().getObjectId()) || !run.raiders.isEmpty()) {
        return;
    }

    // The mine stays open a little longer than his body lies there.
    final Npc kegor = mine.find(kill.npc(), KEGOR);
    if ((kegor == null) || kegor.isDead()) {
        return;
    }

    final Player player = kill.player();
    final QuestProgress sword = swordOf(player);
    if (isLookingForKegor(sword)) {
        run.blessings.cancelAll();
        sword.advanceTo(KEGOR_IS_SAFE);
        timers.with(kegor, player).after(Duration.ofSeconds(3), () -> thank(kegor, player));
    }
}
```

The handler of a kill outside the mine is never called, so there is no lookup and no `null` to forget. When the
reflection is destroyed, `Run` and its timers go with it.

### 4.5 An event: `MasterOfEnchanting`

A purchase is one `exchange`, and the page follows from what it says (D10).

```java
@Override
public void register(ScriptRegistration on) {
    event = events.define(on);
    event.npc(MASTER_YOGI)
            .firstTalk("32599.htm")
            .pages("32599.htm", "32599-1.htm", "32599-2.htm", "32599-participate.htm")
            .link("buy_staff", this::sellStaff)
            .link("buy_scroll_1", click -> sellScrolls(click, 1, "32599-s1-no.htm"))
            .link("buy_scroll_10", click -> sellScrolls(click, 10, "32599-s10-no.htm"))
            .link("buy_scroll_24", this::sellTheDailyScrolls)
            .link("receive_reward", this::reward);
}

private void sellScrolls(Click click, int count, String tooPoor) {
    openAfter(
            items.exchange(click.player(), adena((long) count * SCROLL_PRICE), item(SCROLL, count)),
            click,
            "32599-scroll-ok.htm",
            tooPoor);
}

private static void openAfter(Exchanged outcome, Click click, String sold, String tooPoor) {
    if (outcome != Exchanged.REFUSED) {
        click.open(outcome.isDone() ? sold : tooPoor);
    }
}
```

An event outside its dates has no handlers, so a page left open sells nothing. The rewards by enchantment level are a table.

## 5. What is standard, what stays own

- **Spring** creates the scripts (constructor injection). Its `@EventListener` is not used for hooks: it does not choose
  by NPC id, and publishing an object for each hit to every listener is the cost the hooks avoid.
- **Timers as code owned by a scope** are known from other servers: a function is scheduled, and a group is cancelled at
  once. Here they are entries of the world loop's own timer queue; there is no second scheduler.
- **Own:** the registration by NPC id, the step of a quest and the receiver of a kill. Nothing but the game defines
  them.

## 6. Rejected

- **Quests as data.** Where the client shows the objectives, a server has some 23 kinds of them. Here the text is a
  page, the short quests are short already, and the long ones would still be code. The start block of a quest is the one
  part that is the same everywhere, so it has its own form.
- **A scripting language, or scripts loaded at run time.** The compiler names every script that a change of the API
  breaks, and a script does not change while the server runs ([003, execution
  §7.3](003-engine-core/execution.md#73-single-writer-outside-entity-e6)).
- **A base class for quests with better methods.** A hundred helpers would stay in every script's reach, and
  "is this a click or a timer" would stay a string.
- **Spring beans for scripts.** A thousand singletons in the context for objects nobody injects; exclusion, order and
  the list of all errors would need own code on top.
- **A check of the step by annotation.** Nothing would fail when it is missing.

## 7. Cost

- **Per event:** one hit on an NPC with one listening script takes 40 ns (`ScriptHookBenchmark`), the guard, the scope and the event object of
  the API among them. The hooks are lists on the NPC template that are looked at only when they have an entry. A quest kill adds one more small
  object, and only for a player at the step.
- **Hits, sight and aggro range** are the frequent hooks. At 2,300 hits a second the 40 ns are 92 µs of the loop per second.
- **A timer** is one entry in the loop's queue and one lambda.
- **No work grows with the players online.** Picking a party member looks at one party.
- **Start:** the scripts are created one after the other on the world loop, before the port opens.

## 8. What a script does, and how a change of it is checked

**A change of the shape of a script changes no rule of the game.** Where the journal and the pages of the client agree against the code, the
client wins, and the commit names it. A chance that words promise, on a page or in a setting, means itself. A number nobody has promised
keeps its outcome.

> 🤖 Machine decision, 2026-12-25: the order of the two sources, instead of keeping the old code in every case. Not validated by a human.

**How a change is checked:** the answers of the quest are recorded before and after it, and each difference has a reason
([runbook](../runbooks/script-change.md)).

- **The recording is one run, not handwork.** The Gradle task `recordQuests` starts the server on the real datapack with a
  fixed clock and seed and plays every quest as a player does: a talk or a kill, then every link the shown page offers. It
  writes down the page, the quest log of the client, the change of items, experience, place and progress, and the NPCs that appeared.
  - It begins at every point a player really reaches from the start of the quest, and also at each step the script names, without the quest
    items, with all of them and with all but one.
  - A quest that asks for a class or a level is played with each class it names and around each level.
  - An answer by chance is the set of the answers of 64 seeds, since a changed script may draw in another order.
  - The cases are stored with the record, so the next version plays the same ones.
  - It compares any two versions of a quest, so a change of a common rule is compared on the quests it can reach.
- **What a record cannot hold is checked otherwise,** and the commit of the script says how:

  | Part of a script | Checked by |
  | --- | --- |
  | quest: links, talks, kills, hits, skills | the record |
  | quest conditions the item sets do not reach (partial counts, class, time of day) | tests of the script |
  | timers and scenes | tests with the manual clock: what runs when, and nothing after the owner is gone |
  | epic bosses | tests of the phases (entry, begin, idle, kill, restart in each status) and a fight in the client |
  | instanced zones | tests of entry, stages and end; a run in the client for those with a boss |
  | events | tests of their links inside and outside the period |

A script does not need the world, so its own tests create it with test services.

**What single quests, bosses and areas do by a decision no human has confirmed yet:**

> 🤖 Machine decision, 2026-12-25: Path of the Warrior (401) gives 591,724 experience at level 18, as the other quests of
> the first class change do, instead of 160,267 ([#849](https://github.com/l2nx/nx-l2/issues/849)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: the Ragna Orcs of Expulsion of Evil Spirits (311) give their amulet with the chance the
> table of the quest names, 64 to 75 percent, instead of one minus it ([#857](https://github.com/l2nx/nx-l2/issues/857)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: Mimyu of Little Wing (420) takes one Fairy Dust for the food or the armor of the
> hatchling, as many as the quest gives, instead of two ([#862](https://github.com/l2nx/nx-l2/issues/862)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: Pano of Coins of Magic (336) gives a Blood Dragon to who has won the game for it, as
> the other collectors do, instead of a Silver Dragon ([#862](https://github.com/l2nx/nx-l2/issues/862)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: the requests 13H and 15A to 15C of The Song of the Hunter (335) come into the list
> with lines of our wording, as the datapack has none for them ([#862](https://github.com/l2nx/nx-l2/issues/862)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: who gives a request of The Song of the Hunter (335) up loses all Laurel Leaf Pins, as
> both pages of Tor say, not one ([#863](https://github.com/l2nx/nx-l2/issues/863)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: Hagger, Lorain and Page of Coins of Magic (336) exchange at 1:10, as their pages say
> and the other collectors do, not at 1:5 ([#863](https://github.com/l2nx/nx-l2/issues/863)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: a Dragon Knight Warrior leaves blue blood for Refined Dragon Blood (905), as the journal of the
> client and the page of the quest say, instead of red ([#871](https://github.com/l2nx/nx-l2/issues/871)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: each reward of a table of Completely Lost (454) comes in 11 or 12 cases of a hundred and the last
> one in the rest; the old comparison gave one of them 1 and another 22 ([#871](https://github.com/l2nx/nx-l2/issues/871)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: a raid boss that a quest calls (604, 610, 616) leaves after twenty quiet minutes in a row and
> never in the middle of a fight; Bumbalump (625) stays until it is killed ([#872](https://github.com/l2nx/nx-l2/issues/872)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: every match that was fought counts for Olympiad Starter and Veteran (551, 552), a tie and a match
> of teams too; for Undefeated (553) a tie leaves the wins as they are and a defeat begins them anew ([#869](https://github.com/l2nx/nx-l2/issues/869)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: in the quests of clan reputation (508, 509, 510) and in Pursuit of Clan Ambition (503) the
> leader is there when they are as near to the monster as a member of a party who has a share, and one who has fallen in the
> fight counts too: the pages ask the leader only to stand there ([#878](https://github.com/l2nx/nx-l2/issues/878)). The keymaster of 503 leaves after ten
> minutes. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: for the lord of Aden (713) count five different members of the clan who finish For a Sleepless
> Deadman (359), for the lord of Innadril (711) ten who return a barrel in Black Swan (351), while the lord is in the game. The
> pages say how many and which quest, not what of it ([#883](https://github.com/l2nx/nx-l2/issues/883), [#884](https://github.com/l2nx/nx-l2/issues/884)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: the two spirits of Path to Becoming a Lord - Goddard (715) may also fall by a member of the
> clan while the lord is in the game, as the chamberlain says to trust the followers and wait. In Rune (716) only the pagans count
> that the chosen confidant has killed. Not validated by a human.

> 🤖 Machine decision, 2026-12-25: in the dungeons of the fortresses and castles (511, 726, 727) everybody who was let in and is
> inside at the end has won, whoever kills the last monster, and the party is asked only when it enters for the first time. The
> level for Hope within the Darkness (727) stays 80: one of its pages says 75, another 80 ([#877](https://github.com/l2nx/nx-l2/issues/877)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: each of the ten Dark Choir Captains of the Last Imperial Tomb leaves two Soul Breaking Arrows,
> and whoever enters brings none in. Players tell of arrows from the monsters inside, and nothing else in the game gives any. The
> number is counted from the fight: seventeen songs in 25 minutes, an arrow silences two, and as many again for those that come too
> late ([#598](https://github.com/l2nx/nx-l2/issues/598)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: the ring in the coffin of Beleth waits for the leader of the raid until Beleth comes back, also
> after a restart; before, a restart lost it. The leader is marked with the date of that return, so the mark is worth nothing after the
> next death, and mark and ring are saved together ([#598](https://github.com/l2nx/nx-l2/issues/598)). Not validated by a human.

> 🤖 Machine decision, 2026-12-25: from the fifth level of Hellbound on its watchmen and summoners (22320, 22321) come without
> the natives they have enslaved, instead of with them on every level. The script of the island has always asked for it, and nothing
> listened. On the first level Buron begs to rescue the brethren led astray by the minions of Darion, on the fifth his home is his
> own again. Not validated by a human.
