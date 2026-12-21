/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ai.others.MonumentOfHeroes.MonumentOfHeroes;
import app.l2nx.highfive.scripts.quests.Q00278_HomeSecurity.Q00278_HomeSecurity;
import app.l2nx.highfive.scripts.quests.Q00290_ThreatRemoval.Q00290_ThreatRemoval;
import app.l2nx.highfive.scripts.quests.Q00356_DigUpTheSeaOfSpores.Q00356_DigUpTheSeaOfSpores;
import app.l2nx.highfive.scripts.quests.Q00359_ForASleeplessDeadman.Q00359_ForASleeplessDeadman;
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

/** A page stays clickable after its conditions are gone: here the player holds none of the items it asked for. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class StaleRewardEventTest {
    private final Player player = mock(Player.class);
    private final QuestState state = mock(QuestState.class);
    private MockedStatic<Quest> statics;

    @BeforeEach
    void playerWithAStartedQuestAndNoItems() {
        when(state.isStarted()).thenReturn(true);
        when(state.isCond(anyInt())).thenReturn(true);
        when(state.getCond()).thenReturn(2);
        when(player.getQuestState(any())).thenReturn(state);
        statics = mockStatic(Quest.class);
    }

    @AfterEach
    void closeStatics() {
        statics.close();
    }

    static Stream<Arguments> rewards() {
        return Stream.of(
                Arguments.of(Q00278_HomeSecurity.class, "31537-07.html"),
                Arguments.of(Q00290_ThreatRemoval.class, "30201-06.html"),
                Arguments.of(Q00356_DigUpTheSeaOfSpores.class, "30717-09.html"),
                Arguments.of(Q00356_DigUpTheSeaOfSpores.class, "30717-14.html"),
                Arguments.of(Q00356_DigUpTheSeaOfSpores.class, "FINISH"),
                Arguments.of(Q00359_ForASleeplessDeadman.class, "30857-10.html"),
                Arguments.of(MonumentOfHeroes.class, "6611"));
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("rewards")
    void onEvent_shouldGiveNothing_whenTheConditionsOfThePageAreGone(Class<? extends Quest> script, String event) {
        final Quest quest = mock(script, CALLS_REAL_METHODS);

        WorldLoopExtension.runInPass(() -> quest.onEvent(event, mock(Npc.class), player));

        statics.verify(() -> Quest.giveItems(any(Player.class), anyInt(), anyLong()), never());
        statics.verify(() -> Quest.rewardItems(any(Player.class), anyInt(), anyLong()), never());
        statics.verify(() -> Quest.giveAdena(any(Player.class), anyLong(), anyBoolean()), never());
        statics.verify(() -> Quest.addExpAndSp(any(Player.class), anyLong(), anyInt()), never());
    }
}
