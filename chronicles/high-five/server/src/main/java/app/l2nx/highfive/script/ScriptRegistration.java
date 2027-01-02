/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.Containers;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.item.OnItemTalk;
import app.l2nx.highfive.mechanics.events.listeners.AbstractEventListener;
import app.l2nx.highfive.mechanics.events.listeners.ConsumerEventListener;
import app.l2nx.highfive.mechanics.events.listeners.FunctionEventListener;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldFact;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.RequiredArgsConstructor;

/** Mistakes are collected, not thrown, so that one failed start names all of them. */
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
public final class ScriptRegistration {
    private final Script script;
    private final ScriptPages pages;
    private final ScriptGuard guard;
    private final ScriptEvents events;
    private final WorldFacts facts;
    private final List<String> mistakes;

    private final Map<Integer, Scoped<Talk>> talks = new HashMap<>();
    private final Map<Link, Scoped<Click>> links = new HashMap<>();
    private final Map<String, Consumer<PageClick>> linksOfNoNpc = new HashMap<>();
    private final List<AbstractEventListener> listeners = new ArrayList<>();
    private final Set<Hearing> hearings = new HashSet<>();
    private final Set<Class<? extends WorldFact>> factsHeard = new HashSet<>();
    private final List<Runnable> reactions = new ArrayList<>();
    private final List<Runnable> starts = new ArrayList<>();
    private final Set<Unfinished> unfinished = new LinkedHashSet<>();

    @Builder(toBuilder = true)
    private record Link(int npcId, String event) {}

    private record Hearing(int npcId, Class<? extends ScriptEvent> type) {}

    @Builder(toBuilder = true)
    private record Scoped<T>(Predicate<Npc> scope, Consumer<T> handler) {}

    // No record: two of the same text are two registrations.
    @RequiredArgsConstructor
    private static final class Unfinished {
        private final String what;
    }

    public Script script() {
        return script;
    }

    /** Runs once at the start of the server, when every script reacts already: the place for the first spawns. */
    public void whenLoaded(Runnable code) {
        starts.add(code);
    }

    /**
     * The script hears of it in the pass it happens in, after the quests and the scripts whose names come before its own. Who moves
     * hundreds of NPCs for it does so with {@link #runInTurn(String, Runnable)}.
     */
    public <F extends WorldFact> void happened(Class<F> type, Consumer<F> handler) {
        if (!factsHeard.add(type)) {
            mistake("two handlers for the fact " + type.getSimpleName());
            return;
        }
        reactions.add(() -> facts.listen(script.name(), type, handler));
    }

    int questId() {
        return pages.questId();
    }

    Set<String> events() {
        return Stream.concat(links.keySet().stream().map(Link::event), linksOfNoNpc.keySet().stream())
                .collect(Collectors.toUnmodifiableSet());
    }

    Set<Integer> npcs() {
        return Set.copyOf(talks.keySet());
    }

    /** @param conflicts gets one line for each first talk another script answers */
    void react(List<String> conflicts) {
        for (AbstractEventListener listener : listeners) {
            if (listener.getType() == EventType.ON_NPC_FIRST_TALK) {
                final NpcTemplate template = (NpcTemplate) listener.getContainer();
                template.getListeners(EventType.ON_NPC_FIRST_TALK)
                        .forEach(other -> conflicts.add(script.getClass().getName() + ": the first talk with the NPC "
                                + template.getId() + " belongs to "
                                + other.getOwner().getClass().getName()));
            }
            listener.getContainer().addListener(listener);
        }
        listeners.clear();
        reactions.forEach(Runnable::run);
        reactions.clear();
    }

    List<Runnable> starts() {
        return List.copyOf(starts);
    }

    public NpcHooks npc(int... npcIds) {
        return npcWhen(_ -> true, npcIds);
    }

    /** For a scope such as a reflection or an event: outside it the script is not asked. */
    public NpcHooks npcWhen(Predicate<Npc> scope, int... npcIds) {
        return new NpcHooks(this, scope, npcIds);
    }

    public SummonHooks summon(int... npcIds) {
        return new SummonHooks(this, npcIds);
    }

    public ZoneHooks zone(int... zoneIds) {
        return new ZoneHooks(this, zoneIds);
    }

    /** For all players, so a script that its setting turns off should not call this. */
    public PlayerHooks players() {
        return new PlayerHooks(this);
    }

    /** @param event the fixed text of the link after the name of the script; it works on a page of no NPC only */
    public void link(String event, Consumer<PageClick> handler) {
        if (linksOfNoNpc.putIfAbsent(event, handler) != null) {
            mistake("two handlers for the link \"" + event + "\" of no NPC");
        }
    }

    /** The link of the page of an item that names only this script. */
    public void itemOpened(int itemId, Consumer<ItemOpened> handler) {
        final ItemTemplate item = itemOf(itemId);
        if (item == null) {
            return;
        }
        listenAt(
                item,
                EventType.ON_ITEM_TALK,
                "item opened",
                (OnItemTalk opened) -> handler.accept(new ItemOpened(opened.player(), pages)));
    }

    /** For an item only a handler names: the start finds that the datapack lacks it, not the first player who comes. */
    public void requireItem(int itemId) {
        itemOf(itemId);
    }

    <E extends IBaseEvent> void listenToZone(int zoneId, EventType type, String hook, Consumer<E> handler) {
        final ZoneType zone = ZoneManager.getInstance().getZoneById(zoneId);
        if (zone == null) {
            mistake("no zone " + zoneId);
            return;
        }
        listenAt(zone, type, hook, handler);
    }

    <E extends IBaseEvent> void listenToPlayers(EventType type, String hook, Consumer<E> handler) {
        listenAt(Containers.Players(), type, hook, handler);
    }

    void addTalk(int npcId, Predicate<Npc> scope, Consumer<Talk> handler) {
        templateOf(npcId);
        if (talks.putIfAbsent(npcId, new Scoped<>(scope, handler)) != null) {
            mistake("two handlers for a talk with the NPC " + npcId);
        }
    }

    void addLink(int npcId, String event, Predicate<Npc> scope, Consumer<Click> handler) {
        templateOf(npcId);
        if (links.putIfAbsent(new Link(npcId, event), new Scoped<>(scope, handler)) != null) {
            mistake("two handlers for the link \"" + event + "\" of the NPC " + npcId);
        }
    }

    <E extends IBaseEvent> void listen(int npcId, EventType type, String hook, Consumer<E> handler) {
        final NpcTemplate template = templateOf(npcId);
        if (template != null) {
            listenAt(template, type, hook, handler);
        }
    }

    private <E extends IBaseEvent> void listenAt(
            ListenersContainer container, EventType type, String hook, Consumer<E> handler) {
        final Consumer<E> guarded = event -> guard.run(script.name(), hook, () -> handler.accept(event));
        listeners.add(new ConsumerEventListener(container, type, guarded, script));
    }

    /** @param allows asked before it happens; when it fails, it happens */
    <E extends IBaseEvent> void ask(int npcId, EventType type, String hook, Predicate<E> allows) {
        final NpcTemplate template = templateOf(npcId);
        if (template != null) {
            final Function<E, TerminateReturn> guarded = event -> {
                final boolean[] refused = new boolean[1];
                guard.run(script.name(), hook, () -> refused[0] = !allows.test(event));
                return new TerminateReturn(refused[0], false, false);
            };
            listeners.add(new FunctionEventListener(template, type, guarded, script));
        }
    }

    /** What the event tells of does not happen when it is one of {@code refused}, whatever becomes of the handler. */
    <E extends IBaseEvent> void refuse(
            int npcId, EventType type, String hook, Predicate<E> refused, Consumer<E> handler) {
        final NpcTemplate template = templateOf(npcId);
        if (template != null) {
            final Function<E, TerminateReturn> guarded = event -> {
                if (!refused.test(event)) {
                    return null;
                }
                guard.run(script.name(), hook, () -> handler.accept(event));
                return new TerminateReturn(true, false, false);
            };
            listeners.add(new FunctionEventListener(template, type, guarded, script));
        }
    }

    void hear(int npcId, Class<? extends ScriptEvent> type, Consumer<Heard<?>> handler) {
        templateOf(npcId);
        if (!hearings.add(new Hearing(npcId, type))) {
            mistake("two handlers for the event " + type.getSimpleName() + " of the NPC " + npcId);
            return;
        }
        reactions.add(() -> events.listen(
                type, npcId, heard -> guard.run(script.name(), "script event", () -> handler.accept(heard))));
    }

    /** One of hundreds of NPCs comes or goes, as a piece of {@link MassWork}; the pieces keep their order. */
    public void runInTurn(String hook, Runnable piece) {
        MassWork.run(MassWork.Kind.HOUR, () -> guard.run(script.name(), hook, piece));
    }

    /** What each of a crowd gets of a boss, as a piece of {@link MassWork}: before the player dies or leaves at the latest. */
    public void runInTurn(String hook, Player player, Runnable piece) {
        MassWork.run(MassWork.Kind.LOOT, player, () -> guard.run(script.name(), hook, piece));
    }

    Talk talkOf(Player player, Npc npc) {
        return new Talk(player, npc, pages);
    }

    PageClick pageClickOf(Player player) {
        return new PageClick(player, pages);
    }

    /** Pages that end in {@code .htm} open in the quest window from now on. */
    public void useQuestWindow(int questId) {
        pages.useQuestWindow(questId);
    }

    /** For a page a registration names; one that only a handler opens is not known at the start. */
    public void requirePage(String page) {
        if (!pages.has(page)) {
            mistake("no page " + page);
        }
    }

    Set<String> allPages() {
        return pages.all();
    }

    /**
     * Begins a registration of several calls; one that never gets its last call is a mistake.
     *
     * @return to run with the last call
     */
    public Runnable begin(String what) {
        final Unfinished begun = new Unfinished(what);
        unfinished.add(begun);
        return () -> unfinished.remove(begun);
    }

    void checkFinished() {
        unfinished.forEach(begun -> mistake(begun.what + " is not finished"));
    }

    public void mistake(String what) {
        mistakes.add(script.getClass().getName() + ": " + what);
    }

    boolean talk(Player player, Npc npc) {
        final Scoped<Talk> talk = talks.get(npc.getId());
        if ((talk == null) || !talk.scope().test(npc)) {
            return false;
        }

        guard.run(script.name(), "talk", () -> talk.handler().accept(talkOf(player, npc)));
        return true;
    }

    void click(Player player, Npc npc, String event, String input) {
        final Scoped<Click> link = links.get(new Link(npc.getId(), event));
        if ((link != null) && link.scope().test(npc)) {
            guard.run(script.name(), "link", () -> link.handler().accept(new Click(player, npc, input, pages)));
        }
    }

    void click(Player player, String event) {
        final Consumer<PageClick> handler = linksOfNoNpc.get(event);
        if (handler != null) {
            guard.run(script.name(), "link", () -> handler.accept(pageClickOf(player)));
        }
    }

    private ItemTemplate itemOf(int itemId) {
        final ItemTemplate item = ItemData.getInstance().getTemplate(itemId);
        if (item == null) {
            mistake("no item " + itemId);
        }
        return item;
    }

    private NpcTemplate templateOf(int npcId) {
        final NpcTemplate template = NpcData.getInstance().getTemplate(npcId);
        if (template == null) {
            mistake("no NPC " + npcId);
        }
        return template;
    }
}
