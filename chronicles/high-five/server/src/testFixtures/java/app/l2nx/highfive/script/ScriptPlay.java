/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.holders.IBaseEvent;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureAttacked;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureDeath;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureSee;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcFirstTalk;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcMoveRouteFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillFinished;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSkillSee;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcSpawn;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcTeleport;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAggroRangeEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableAttack;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableFactionCall;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableHate;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.mechanics.events.holders.item.OnItemTalk;
import app.l2nx.highfive.mechanics.events.returns.AbstractEventReturn;
import app.l2nx.highfive.mechanics.events.returns.TerminateReturn;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldFact;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.QuestLog;
import app.l2nx.highfive.quest.model.QuestStates;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Plays one script without the datapack: every NPC, item and page it names exists, a page is its own path.
 * The test class binds the world loop.
 */
public final class ScriptPlay implements AutoCloseable {
    private final Script script;
    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final ScriptGuard guard = new ScriptGuard(meters);
    private final WorldFacts facts = new WorldFacts(guard);
    private final Map<Class<?>, Map<Integer, Consumer<Heard<?>>>> ears = new HashMap<>();
    private final ScriptEvents events = new ScriptEvents(() -> ScriptEventsFixture.STEP_OF_THE_NPCS) {
        @Override
        void listen(Class<? extends ScriptEvent> type, int npcId, Consumer<Heard<?>> listener) {
            ears.computeIfAbsent(type, _ -> new HashMap<>()).put(npcId, listener);
        }
    };
    private final Scripts scripts = new Scripts(guard, events, facts);
    private final Map<Integer, NpcTemplate> templates = new HashMap<>();
    private final Map<Integer, ItemTemplate> itemTemplates = new HashMap<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final List<Object> mocks = new ArrayList<>();
    private final Map<String, String> texts = new HashMap<>();
    private final Set<String> folder;

    /** @param folder the pages a script finds that asks for all of its folder */
    public ScriptPlay(Script script, String... folder) {
        this.script = script;
        this.folder = Set.of(folder);
        stubTheDatapack();
        try {
            final List<String> mistakes = new ArrayList<>();
            WorldLoopExtension.runInPass(() -> {
                scripts.register(script, "", mistakes);
                mistakes.addAll(scripts.react());
            });
            assertThat(mistakes).isEmpty();
        } catch (RuntimeException | AssertionError e) {
            // Nobody gets an object to close, and an open static mock fails every later test of the thread.
            close();
            throw e;
        }
    }

    private void stubTheDatapack() {
        final NpcData npcs = mocked(NpcData.class);
        when(npcs.getTemplate(anyInt())).thenAnswer(call -> templateOf(call.getArgument(0)));
        final MockedStatic<NpcData> npcData = mockStatic(NpcData.class);
        npcData.when(NpcData::getInstance).thenReturn(npcs);
        statics.add(npcData);

        final ItemData items = mocked(ItemData.class);
        when(items.getTemplate(anyInt())).thenAnswer(call -> itemOf(call.getArgument(0)));
        final MockedStatic<ItemData> itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(items);
        statics.add(itemData);

        final HtmCache pages = mocked(HtmCache.class);
        when(pages.getHtm(any(), anyString())).thenAnswer(call -> {
            final String path = call.getArgument(1);
            return texts.getOrDefault(path.substring(path.lastIndexOf('/') + 1), path);
        });
        when(pages.pagesIn(anyString())).thenReturn(folder);
        final MockedStatic<HtmCache> cache = mockStatic(HtmCache.class);
        cache.when(HtmCache::getInstance).thenReturn(pages);
        statics.add(cache);
    }

    private ItemTemplate itemOf(int itemId) {
        return itemTemplates.computeIfAbsent(itemId, _ -> {
            final ItemTemplate item = mocked(ItemTemplate.class);
            when(item.isQuestItem()).thenReturn(true);
            when(item.addListener(any())).thenCallRealMethod();
            when(item.hasListener(any())).thenCallRealMethod();
            when(item.getListeners(any())).thenCallRealMethod();
            doCallRealMethod().when(item).collectListeners(any(), any());
            return item;
        });
    }

    private NpcTemplate templateOf(int npcId) {
        return templates.computeIfAbsent(
                npcId, id -> new NpcTemplate(new StatSet(Map.of("id", id, "baseHpMax", 1_000))));
    }

    /** From now on the page shows this text in place of its name. */
    public void write(String page, String text) {
        texts.put(page, text);
    }

    /** A player whose quest progress is real; everything else is for the test to stub. */
    public Player player() {
        final PlayerInventory inventory = mocked(PlayerInventory.class);
        final Player player = mocked(Player.class);
        final ClientPort port = mocked(ClientPort.class);
        when(player.getName()).thenReturn("Player");
        when(player.isOnline()).thenReturn(true);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getPort()).thenReturn(port);
        when(player.getQuestState(anyString()))
                .thenAnswer(call -> QuestLog.stateOf(player, call.<String>getArgument(0)));
        WorldLoopExtension.runInPass(() -> QuestStates.KEY.attach(player, new QuestStates(List.of())));
        return player;
    }

    static Scripts scriptsWith(ScriptGuard guard) {
        return new Scripts(guard, ScriptEventsFixture.events(), new WorldFacts(guard));
    }

    public void happens(WorldFact fact) {
        play(() -> facts.tell(fact));
    }

    /** Runs what the script does at the start of the server. */
    public void start() {
        play(scripts::start);
    }

    /** As if the player had come to this step. */
    public void startQuest(Player player, String quest, int step) {
        WorldLoopExtension.runInPass(() -> {
            final QuestState state =
                    ScriptManager.getInstance().getScript(quest).newQuestState(player);
            state.setState(State.STARTED);
            state.setCond(step);
        });
    }

    /** As if the player had completed it for good, long ago. */
    public void finishQuest(Player player, String quest) {
        WorldLoopExtension.runInPass(() -> ScriptManager.getInstance()
                .getScript(quest)
                .newQuestState(player)
                .setState(State.COMPLETED));
    }

    public int stepOf(Player player, String quest) {
        return WorldLoopExtension.callInPass(
                () -> QuestLog.stateOf(player, quest).getCond());
    }

    public void talk(Player player, int npcId) {
        talk(player, npc(npcId));
    }

    public void talk(Player player, Npc npc) {
        play(() -> assertThat(scripts.talk(script.name(), player, npc)).isTrue());
    }

    public void firstTalk(Player player, Npc npc) {
        fire(npc, new OnNpcFirstTalk(npc, player));
    }

    public void click(Player player, int npcId, String event) {
        click(player, npc(npcId), event);
    }

    public void click(Player player, Npc npc, String event) {
        play(() -> scripts.click(script.name(), event, player, npc));
    }

    /** The player opens the item by the link of its page. */
    public void open(Player player, int itemId) {
        final OnItemTalk opened = new OnItemTalk(mocked(Item.class), player);
        play(() -> itemOf(itemId)
                .getListeners(EventType.ON_ITEM_TALK)
                .forEach(listener -> listener.executeEvent(opened, null)));
    }

    /** The NPC appears; who it is comes from {@link #npc}. */
    public void spawn(Npc npc) {
        fire(npc, new OnNpcSpawn(npc));
    }

    /** @return whether the script refuses the swing of a weapon */
    public boolean swing(Player attacker, Npc npc) {
        final OnCreatureAttacked swing =
                OnCreatureAttacked.builder().attacker(attacker).target(npc).build();
        final List<AbstractEventReturn> answers = new ArrayList<>();
        play(() -> npc.getTemplate()
                .getListeners(EventType.ON_CREATURE_ATTACKED)
                .forEach(listener -> answers.add(listener.executeEvent(swing, TerminateReturn.class))));
        return answers.stream().anyMatch(answer -> answer instanceof TerminateReturn end && end.terminate());
    }

    public void attack(Player attacker, Attackable npc, boolean bySummon) {
        fire(npc, new OnAttackableAttack(attacker, npc, 1, null, bySummon));
    }

    /** @param skill {@code null} for a blow with the weapon */
    public void attack(Player attacker, Attackable npc, int damage, Skill skill) {
        fire(npc, new OnAttackableAttack(attacker, npc, damage, skill, false));
    }

    /** Somebody comes into the view of the NPC. */
    public void see(Npc npc, Creature seen) {
        fire(npc, new OnCreatureSee(npc, seen));
    }

    /** The player, or the summon, comes into the aggression range of the NPC. */
    public void approach(Player player, Attackable npc, boolean bySummon) {
        fire(npc, new OnAttackableAggroRangeEnter(npc, player, bySummon));
    }

    /** Whether the NPC, an aggressive one, attacks the player for coming near. */
    public boolean attacksOnSight(Attackable npc, Player player) {
        final boolean attacks =
                WorldLoopExtension.callInPass(() -> npc.getTemplate().getListeners(EventType.ON_NPC_HATE).stream()
                        .noneMatch(listener -> listener.executeEvent(
                                        new OnAttackableHate(npc, player, false), TerminateReturn.class)
                                .terminate()));
        assertNothingFailed();
        return attacks;
    }

    /** One of its clan is struck near the NPC. */
    public void callForHelp(Attackable npc, Npc caller, Player attacker) {
        fire(npc, new OnAttackableFactionCall(npc, caller, attacker, false));
    }

    /** The NPC sees the skill, which is meant for it. */
    public void cast(Player caster, Npc npc, Skill skill) {
        castBeside(caster, npc, npc, skill);
    }

    /** The NPC only sees the skill, which is meant for another one. */
    public void castBeside(Player caster, Npc witness, Npc target, Skill skill) {
        fire(witness, new OnNpcSkillSee(witness, caster, skill, List.of(target), false));
    }

    public void kill(Player killer, int npcId) {
        kill(killer, npc(npcId));
    }

    public void kill(Player killer, Attackable npc) {
        fire(npc, OnAttackableKill.builder().attacker(killer).target(npc).build());
    }

    public void finishCast(Npc npc, Skill skill) {
        fire(npc, OnNpcSkillFinished.builder().caster(npc).skill(skill).build());
    }

    /** The NPC has come to the end of its route. */
    public void finishRoute(Npc npc) {
        fire(npc, new OnNpcMoveRouteFinished(npc));
    }

    /** The NPC has stopped, wherever it was sent. */
    public void finishMove(Npc npc) {
        fire(npc, new OnNpcMoveFinished(npc));
    }

    /** The NPC hears what another one has told. */
    public void hear(Npc npc, Npc sender, ScriptEvent event) {
        play(() -> ears.get(event.getClass()).get(npc.getId()).accept(new Heard<>(npc, sender.getObjectId(), event)));
    }

    public void teleport(Npc npc) {
        fire(npc, new OnNpcTeleport(npc));
    }

    /** Nobody gets the credit. */
    public void die(Attackable npc) {
        fire(npc, OnCreatureDeath.builder().target(npc).build());
    }

    private void fire(Npc npc, IBaseEvent event) {
        play(() -> npc.getTemplate()
                .getListeners(event.getType())
                .forEach(listener -> listener.executeEvent(event, null)));
    }

    /** Lets the timers run that are due by then. */
    public void pass(Duration time) {
        WorldLoopExtension.passAfter(time);
        assertNothingFailed();
    }

    /** The names of all pages the player saw, without their folder. */
    public List<String> pagesOf(Player player) {
        final ArgumentCaptor<HtmlDialog> dialogs = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(player, atLeast(0)).showHtml(dialogs.capture());
        return dialogs.getAllValues().stream()
                .map(dialog -> dialog.getHtml().replaceAll("<[^>]*>", "").replaceAll(".*/", ""))
                .toList();
    }

    /** Every call is another NPC of this kind. */
    public Attackable npc(int npcId) {
        final NpcTemplate template = templateOf(npcId);
        final Attackable npc = mocked(Attackable.class);
        when(npc.getId()).thenReturn(npcId);
        when(npc.getTemplate()).thenReturn(template);
        when(npc.getObjectId()).thenReturn(npcId);
        doAnswer(call -> {
                    call.<Player>getArgument(0).showHtml(new HtmlDialog(npcId, call.getArgument(1)));
                    return null;
                })
                .when(npc)
                .insertObjectIdAndShowChatWindow(any(), anyString());
        return npc;
    }

    /** Lets the script react as the server does, without a play: the caller provides what it names. World loop only. */
    public static void register(Script script) {
        final Scripts scripts = scriptsWith(new ScriptGuard(new SimpleMeterRegistry()));
        final List<String> mistakes = new ArrayList<>();
        scripts.register(script, "", mistakes);
        mistakes.addAll(scripts.react());
        assertThat(mistakes).isEmpty();
    }

    public static Timers timers() {
        return new Timers(failingGuard());
    }

    /** The dates of the server for a script under test, see {@link ServerValuesFixture}. */
    public static SavedDates dates() {
        return new SavedDates(failingGuard());
    }

    /** What an earlier test left behind is skipped: its mocks are reset by now. */
    private static ScriptGuard failingGuard() {
        final int test = WorldLoopExtension.currentTest();
        return new ScriptGuard(new SimpleMeterRegistry()) {
            @Override
            void run(String script, String hook, Runnable handler) {
                if (test != WorldLoopExtension.currentTest()) {
                    return;
                }

                try {
                    handler.run();
                } catch (Throwable e) {
                    WorldLoopExtension.fail(e);
                }
            }
        };
    }

    private void play(Runnable action) {
        WorldLoopExtension.runInPass(action);
        assertNothingFailed();
    }

    /** The server goes on after a handler that failed, a test does not. */
    private void assertNothingFailed() {
        assertThat(meters.find("l2nx.script.failures").counter())
                .as("a handler failed, see the log")
                .isNull();
    }

    private <T> T mocked(Class<T> type) {
        final T mock = mock(type);
        mocks.add(mock);
        return mock;
    }

    /**
     * Mockito keeps a mock whose own answer leads back to it, with every call it has seen, until the JVM ends: over all
     * tests of the scripts that is more than their heap. So the players and NPCs answer nothing after this: a test asks them before.
     */
    @Override
    public void close() {
        statics.forEach(MockedStatic::close);
        statics.clear();
        mocks.forEach(Mockito::reset);
        mocks.clear();
        templates.clear();
    }
}
