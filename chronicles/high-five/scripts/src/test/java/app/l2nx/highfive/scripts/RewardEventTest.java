/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.ai.others.MonumentOfHeroes.MonumentOfHeroes;
import app.l2nx.highfive.scripts.quests.Q00153_DeliverGoods.Q00153_DeliverGoods;
import app.l2nx.highfive.scripts.quests.Q00278_HomeSecurity.Q00278_HomeSecurity;
import app.l2nx.highfive.scripts.quests.Q00290_ThreatRemoval.Q00290_ThreatRemoval;
import app.l2nx.highfive.scripts.quests.Q00356_DigUpTheSeaOfSpores.Q00356_DigUpTheSeaOfSpores;
import app.l2nx.highfive.scripts.quests.Q00359_ForASleeplessDeadman.Q00359_ForASleeplessDeadman;
import app.l2nx.highfive.scripts.quests.Q00401_PathOfTheWarrior.Q00401_PathOfTheWarrior;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.verification.VerificationMode;

/** A page stays clickable after its conditions are gone, so the event checks them again. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RewardEventTest {
    private final Player player = mock(Player.class);
    private final QuestState state = mock(QuestState.class);
    private MockedStatic<Quest> statics;

    @BeforeEach
    void playerWithAStartedQuestAndNoItems() {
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
        run(script, event, mock(Npc.class));

        verifyGiven(never());
    }

    static Stream<Arguments> accepts() {
        return Stream.of(
                Arguments.of(Q00153_DeliverGoods.class, "30041-02.html", 30041),
                Arguments.of(Q00401_PathOfTheWarrior.class, "30010-06.htm", 30010));
    }

    @ParameterizedTest(name = "{0} {1}")
    @MethodSource("accepts")
    void onEvent_shouldGiveNothing_whenTheQuestWasAcceptedBefore(
            Class<? extends Quest> script, String event, int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);

        run(script, event, npc);

        verifyGiven(never());
    }

    @Test
    void onEvent_shouldPay_whenThePriceIsThere() {
        statics.when(() -> Quest.getQuestItemsCount(any(Player.class), anyInt()))
                .thenReturn(300L);

        run(Q00278_HomeSecurity.class, "31537-07.html", mock(Npc.class));

        verifyGiven(times(1));
        verify(state).exitQuest(true, true);
    }

    private void run(Class<? extends Quest> script, String event, Npc npc) {
        final Quest quest = mock(script, CALLS_REAL_METHODS);
        WorldLoopExtension.runInPass(() -> quest.onEvent(event, npc, player));
    }

    private void verifyGiven(VerificationMode times) {
        statics.verify(() -> Quest.giveItems(any(Player.class), anyInt(), anyLong()), times);
        statics.verify(() -> Quest.rewardItems(any(Player.class), anyInt(), anyLong()), never());
        statics.verify(() -> Quest.giveAdena(any(Player.class), anyLong(), anyBoolean()), never());
        statics.verify(() -> Quest.addExpAndSp(any(Player.class), anyLong(), anyInt()), never());
    }
}
