/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q10284_AcquisitionOfDivineSword.Q10284_AcquisitionOfDivineSword;
import app.l2nx.highfive.scripts.quests.Q10285_MeetingSirra.Q10285_MeetingSirra;
import app.l2nx.highfive.scripts.quests.Q10286_ReunionWithSirra.Q10286_ReunionWithSirra;
import app.l2nx.highfive.scripts.quests.Q10287_StoryOfThoseLeft.Q10287_StoryOfThoseLeft;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class JiniaHideoutTest {
    private static final int JINIA = 32760;
    private static final int SIRRA = 32762;
    private static final int HIDEOUT = 7;

    private final InstanceManager manager = mock(InstanceManager.class);
    private final Instance instance = mock(Instance.class);
    private final InstanceWorld hideout = new InstanceWorld();
    private final InstanceWorld otherRun = new InstanceWorld();
    private final Npc jinia = mock(Npc.class);
    private final Player player = mock(Player.class);
    private final QuestState state = mock(QuestState.class);
    private final List<Integer> spawned = new ArrayList<>();
    private final List<MockedStatic<?>> statics = new ArrayList<>();

    @BeforeEach
    void setUp() {
        final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
        statics.add(pages);
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        final MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
        statics.add(managers);
        managers.when(InstanceManager::getInstance).thenReturn(manager);
        final MockedStatic<Quest> spawns = mockStatic(Quest.class);
        statics.add(spawns);
        spawns.when(() -> Quest.addSpawn(
                        anyInt(),
                        anyInt(),
                        anyInt(),
                        anyInt(),
                        anyInt(),
                        anyBoolean(),
                        anyLong(),
                        anyBoolean(),
                        anyInt()))
                .thenAnswer(call -> {
                    final int npcId = call.getArgument(0);
                    spawned.add(npcId);
                    final Npc npc = mock(Npc.class);
                    when(instance.getNpc(npcId)).thenReturn(npc);
                    return npc;
                });
        when(instance.getId()).thenReturn(HIDEOUT);
        when(jinia.getId()).thenReturn(JINIA);
        when(player.getObjectId()).thenReturn(1);
        when(player.getQuestState(any())).thenReturn(state);
        when(state.getState()).thenReturn(State.STARTED);
        when(state.isMemoState(1)).thenReturn(true);
        WorldLoopExtension.runInPass(() -> hideout.setInstance(instance));
    }

    @AfterEach
    void close() {
        statics.forEach(MockedStatic::close);
    }

    private void meet(boolean inTheHideout, InstanceWorld belongsTo) {
        when(manager.getWorld(jinia)).thenReturn(inTheHideout ? hideout : null);
        when(manager.getPlayerWorld(player)).thenReturn(belongsTo);
        if (belongsTo != null) {
            WorldLoopExtension.runInPass(() -> belongsTo.addAllowed(player));
        }
    }

    private String talk(Class<? extends Quest> type, String link, Map<String, Integer> notes) {
        when(state.getInt(anyString())).thenAnswer(call -> notes.getOrDefault(call.<String>getArgument(0), 0));
        final Quest quest = mock(type, CALLS_REAL_METHODS);
        return WorldLoopExtension.callInPass(
                () -> link == null ? quest.onTalk(jinia, player) : quest.onEvent(link, jinia, player));
    }

    private boolean belongsTo(InstanceWorld run) {
        return WorldLoopExtension.callInPass(() -> run.isAllowed(player));
    }

    /** The last answer to Jinia; without a link the talk itself is the end. */
    static Stream<Arguments> ends() {
        return Stream.of(
                arguments(
                        Q10284_AcquisitionOfDivineSword.class,
                        "32760-07.html",
                        Map.of("ex1", 1, "ex2", 1, "ex3", 1),
                        "32760-07.html"),
                arguments(Q10285_MeetingSirra.class, "32760-13.html", Map.of("ex", 5), "32760-13.html"),
                arguments(Q10286_ReunionWithSirra.class, "32760-07.html", Map.of("ex", 2), "32760-07.html"),
                arguments(Q10287_StoryOfThoseLeft.class, null, Map.of("ex1", 1, "ex2", 1), "32760-05.html"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ends")
    void leave_shouldEndTheRunForThePlayer(
            Class<? extends Quest> type, String link, Map<String, Integer> notes, String page) {
        meet(true, hideout);

        assertThat(talk(type, link, notes)).isEqualTo(page);

        verify(state).setMemoState(2);
        assertThat(belongsTo(hideout)).isFalse();
    }

    /** The player has left the hideout early, and it has closed. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("ends")
    void leave_shouldShowThePageToo_inTheOpenWorld(
            Class<? extends Quest> type, String link, Map<String, Integer> notes, String page) {
        meet(false, null);

        assertThat(talk(type, link, notes)).isEqualTo(page);

        verify(state).setMemoState(2);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ends")
    void leave_shouldNotTakeThePlayerOutOfAnotherRun(
            Class<? extends Quest> type, String link, Map<String, Integer> notes, String page) {
        meet(false, otherRun);

        talk(type, link, notes);

        assertThat(belongsTo(otherRun)).isTrue();
    }

    static Stream<Arguments> callsForSirra() {
        return Stream.of(
                arguments(Q10285_MeetingSirra.class, "32760-06.html", Map.of("ex", 2), true),
                arguments(Q10285_MeetingSirra.class, "32760-06.html", Map.of("ex", 2), false),
                arguments(Q10286_ReunionWithSirra.class, "32760-05.html", Map.of(), true),
                arguments(Q10286_ReunionWithSirra.class, "32760-05.html", Map.of(), false));
    }

    @ParameterizedTest(name = "{0}, in the hideout: {3}")
    @MethodSource("callsForSirra")
    void bringSirra_shouldBringHerOnce_andOnlyToTheHideout(
            Class<? extends Quest> type, String link, Map<String, Integer> notes, boolean inTheHideout) {
        meet(inTheHideout, null);

        assertThat(talk(type, link, notes)).isEqualTo(link);
        talk(type, link, notes);

        assertThat(spawned).isEqualTo(inTheHideout ? List.of(SIRRA) : List.of());
        verify(state, times(2)).setCond(anyInt(), anyBoolean());
    }
}
