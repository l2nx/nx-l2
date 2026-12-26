/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.script;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.zone.ZoneType;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.mechanics.events.EventType;
import app.l2nx.highfive.mechanics.events.ListenersContainer;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneEnter;
import app.l2nx.highfive.mechanics.events.holders.actor.creature.OnCreatureZoneExit;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.OnNpcFirstTalk;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableFactionCall;
import app.l2nx.highfive.mechanics.events.holders.actor.npc.attackable.OnAttackableKill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ScriptsTest {
    private static final int NPC = 30_001;
    private static final int OTHER_NPC = 30_002;

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();
    private final Scripts scripts = ScriptPlay.scriptsWith(new ScriptGuard(meters));
    private final NpcTemplate template = new NpcTemplate(new StatSet(Map.of("id", NPC, "baseHpMax", 1_000)));
    private final List<String> heard = new ArrayList<>();
    private MockedStatic<NpcData> npcs;

    @BeforeEach
    void setUp() {
        final NpcData known = mock(NpcData.class);
        when(known.getTemplate(NPC)).thenReturn(template);
        npcs = mockStatic(NpcData.class);
        npcs.when(NpcData::getInstance).thenReturn(known);
        WorldLoopExtension.runInPass(() -> {
            scripts.register(new Listening(), "", new ArrayList<>());
            scripts.react();
        });
    }

    @AfterEach
    void closeStatics() {
        npcs.close();
    }

    @Test
    void click_shouldDoNothing_onThePageOfAnotherNpc() {
        click(OTHER_NPC, "enter");

        assertThat(heard).isEmpty();
    }

    @Test
    void click_shouldRunTheHandlerOfTheWholeText() {
        click(NPC, "enter");
        click(NPC, "enter 3");

        assertThat(heard).containsExactly("enter");
    }

    @Test
    void kill_shouldReachTheOtherHandlers_whenOneFails() {
        final OnAttackableKill kill = OnAttackableKill.builder()
                .attacker(mock(Player.class))
                .target(mock(Attackable.class))
                .build();

        WorldLoopExtension.runInPass(() -> template.getListeners(EventType.ON_ATTACKABLE_KILL)
                .forEach(listener -> listener.executeEvent(kill, null)));

        assertThat(heard).containsExactly("kill");
        assertThat(meters.get("l2nx.script.failures")
                        .tag("script", "Listening")
                        .counter()
                        .count())
                .isEqualTo(1);
    }

    @Test
    void react_shouldAskQuestsByNumber_thenTheOtherScriptsByName() {
        final Scripts several = ScriptPlay.scriptsWith(new ScriptGuard(meters));
        heard.clear();
        WorldLoopExtension.runInPass(() -> {
            for (Killing script : List.of(
                    new Killing("B", 0), new Killing("A", 0), new Killing("Q00020", 20), new Killing("Q00003", 3))) {
                several.register(script, "", new ArrayList<>());
            }
            several.react();
            template.getListeners(EventType.ON_ATTACKABLE_KILL)
                    .forEach(listener -> listener.executeEvent(
                            OnAttackableKill.builder()
                                    .attacker(mock(Player.class))
                                    .target(mock(Attackable.class))
                                    .build(),
                            null));
        });

        assertThat(heard).containsSubsequence("Q00003", "Q00020", "A", "B");
    }

    /** Its client waits for that, also when it is shown a page, or none. */
    @ParameterizedTest(name = "in scope: {0}, the handler fails: {1}")
    @CsvSource({"true, false", "true, true", "false, false"})
    void firstTalk_shouldAnswerTheClick(boolean inScope, boolean fails) {
        final Player player = mock(Player.class);
        final Scripts several = ScriptPlay.scriptsWith(new ScriptGuard(meters));

        WorldLoopExtension.runInPass(() -> {
            several.register(
                    on -> on.npcWhen(_ -> inScope, NPC).firstTalk(_ -> {
                        heard.add("talk");
                        if (fails) {
                            throw new IllegalStateException("of the script");
                        }
                    }),
                    "",
                    new ArrayList<>());
            several.react();
            template.getListeners(EventType.ON_NPC_FIRST_TALK)
                    .forEach(listener -> listener.executeEvent(new OnNpcFirstTalk(mock(Npc.class), player), null));
        });

        assertThat(heard).hasSize(inScope ? 1 : 0);
        verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void zone_shouldTellWhoComesAndGoes_andRefuseOneThatIsNot() {
        final int zoneId = 40_101;
        final ListenersContainer listeners = new ListenersContainer();
        final ZoneType zone = mock(ZoneType.class);
        when(zone.addListener(any())).thenAnswer(call -> listeners.addListener(call.getArgument(0)));
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZoneById(zoneId)).thenReturn(zone);
        final Creature traveller = mock(Creature.class);
        final List<ZoneVisit> came = new ArrayList<>();
        final List<ZoneVisit> left = new ArrayList<>();
        final List<String> mistakes = new ArrayList<>();
        final Scripts several = ScriptPlay.scriptsWith(new ScriptGuard(meters));

        try (MockedStatic<ZoneManager> manager = mockStatic(ZoneManager.class)) {
            manager.when(ZoneManager::getInstance).thenReturn(zones);
            WorldLoopExtension.runInPass(() -> {
                several.register(
                        on -> {
                            on.zone(zoneId).enter(came::add).exit(left::add);
                            on.zone(7).enter(came::add);
                        },
                        "",
                        mistakes);
                several.react();
                listeners
                        .getListeners(EventType.ON_CREATURE_ZONE_ENTER)
                        .forEach(listener -> listener.executeEvent(new OnCreatureZoneEnter(traveller, zone), null));
                assertThat(left).isEmpty();
                listeners
                        .getListeners(EventType.ON_CREATURE_ZONE_EXIT)
                        .forEach(listener -> listener.executeEvent(new OnCreatureZoneExit(traveller, zone), null));
            });
        }

        assertThat(came).containsExactly(new ZoneVisit(traveller, zoneId));
        assertThat(left).containsExactly(new ZoneVisit(traveller, zoneId));
        assertThat(mistakes).singleElement().asString().contains("no zone 7");
    }

    @Test
    void requireItem_shouldBeAMistake_whenTheDatapackHasNoSuchItem() {
        final List<String> mistakes = new ArrayList<>();
        final Scripts several = ScriptPlay.scriptsWith(new ScriptGuard(meters));

        try (MockedStatic<ItemData> items = mockStatic(ItemData.class)) {
            items.when(ItemData::getInstance).thenReturn(mock(ItemData.class));
            WorldLoopExtension.runInPass(() -> several.register(on -> on.requireItem(9_912), "", mistakes));
        }

        assertThat(mistakes).singleElement().asString().contains("no item 9912");
    }

    @Test
    void calledForHelp_shouldNameWhoCallsAndWhoStruck() {
        final Npc helper = mock(Npc.class);
        final Npc caller = mock(Npc.class);
        final Player attacker = mock(Player.class);
        final List<CallForHelp> calls = new ArrayList<>();
        final Scripts several = ScriptPlay.scriptsWith(new ScriptGuard(meters));

        WorldLoopExtension.runInPass(() -> {
            several.register(on -> on.npc(NPC).calledForHelp(calls::add), "", new ArrayList<>());
            several.react();
            template.getListeners(EventType.ON_ATTACKABLE_FACTION_CALL)
                    .forEach(listener ->
                            listener.executeEvent(new OnAttackableFactionCall(helper, caller, attacker, true), null));
        });

        assertThat(calls).containsExactly(new CallForHelp(helper, caller, attacker, true));
    }

    private void click(int npcId, String event) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        WorldLoopExtension.runInPass(() -> scripts.click("Listening", event, mock(Player.class), npc));
    }

    @RequiredArgsConstructor
    private final class Killing implements Script {
        private final String name;
        private final int questId;

        @Override
        public String name() {
            return name;
        }

        @Override
        public void register(ScriptRegistration on) {
            on.useQuestWindow(questId);
            on.npc(NPC).kill(_ -> heard.add(name));
        }
    }

    private final class Listening implements Script {
        @Override
        public void register(ScriptRegistration on) {
            on.npc(NPC).link("enter", _ -> heard.add("enter"));
            on.npc(NPC).kill(_ -> {
                throw new IllegalStateException("broken handler");
            });
            on.npc(NPC).kill(_ -> heard.add("kill"));
        }
    }
}
