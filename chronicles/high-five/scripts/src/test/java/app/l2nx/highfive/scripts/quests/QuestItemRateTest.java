/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.script.Quest;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.Q00042_HelpTheUncle.Q00042_HelpTheUncle;
import app.l2nx.highfive.scripts.quests.Q00224_TestOfSagittarius.Q00224_TestOfSagittarius;
import app.l2nx.highfive.scripts.quests.Q00415_PathOfTheOrcMonk.Q00415_PathOfTheOrcMonk;
import app.l2nx.highfive.scripts.quests.Q00637_ThroughOnceMore.Q00637_ThroughOnceMore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** With a rate the trophies come several at a time, and their count may pass the number the quest asks for. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class QuestItemRateTest {
    private static final int MAP_PIECE = 7548;
    private static final int MAP = 7549;
    private static final int HUNTERS_1ST_RUNE = 3298;
    private static final int ANT_GUARD = 20086;
    private static final int NECRO_HEART = 8066;
    private static final int LEATHER_POUCH_4TH = 1607;
    private static final int LEATHER_POUCH_4TH_FULL = 1608;
    private static final int[] POUCH_MONSTERS = {20014, 20017, 20024, 20359};

    private final float rate = RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER;
    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000);
    private final QuestState progress = mock(QuestState.class);
    private int step;
    private int memoState;

    @BeforeEach
    void startTheQuest() {
        when(player.getQuestState(anyString())).thenReturn(progress);
        when(progress.isStarted()).thenReturn(true);
        when(progress.isCond(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) == step);
        when(progress.isMemoState(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) == memoState);
        doAnswer(call -> step = call.getArgument(0)).when(progress).setCond(anyInt(), anyBoolean());
        doAnswer(call -> memoState = call.getArgument(0)).when(progress).setMemoState(anyInt());
    }

    @AfterEach
    void close() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = rate;
        items.close();
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void helpTheUncle_shouldGoOn_onceTheMapPiecesAreEnough(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(MAP_PIECE, MAP);
        final Quest quest = mock(Q00042_HelpTheUncle.class, CALLS_REAL_METHODS);
        step = 2;

        final int kills = killUntil(quest, 0, 3, 30);
        final String page =
                WorldLoopExtension.callInPass(() -> quest.onEvent("30828-06.html", mock(Npc.class), player));

        assertThat(kills).isEqualTo(Math.ceilDiv(30, multiplier));
        assertThat(page).isEqualTo("30828-06.html");
        assertThat(step).isEqualTo(4);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void testOfSagittarius_shouldGoOn_onceTheRunesAreEnough(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(HUNTERS_1ST_RUNE);
        final Quest quest = mock(Q00224_TestOfSagittarius.class, CALLS_REAL_METHODS);
        step = 3;
        memoState = 3;

        final int kills = killUntil(quest, ANT_GUARD, 4, 10);

        assertThat(kills).isEqualTo(Math.ceilDiv(10, multiplier));
        assertThat(memoState).isEqualTo(4);
    }

    /** One heart a kill, not from each. */
    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void throughOnceMore_shouldGoOn_onceTheHeartsAreEnough(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(NECRO_HEART);
        when(progress.getState()).thenReturn(State.STARTED);
        step = 1;

        killUntil(mock(Q00637_ThroughOnceMore.class, CALLS_REAL_METHODS), 0, 2, 200);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void pathOfTheOrcMonk_shouldFillThePouch_withTheTrophiesOfFourKinds(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;
        questItems(LEATHER_POUCH_4TH, LEATHER_POUCH_4TH_FULL, 1609, 1610, 1611, 1612);
        WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), items.template(LEATHER_POUCH_4TH), 1));
        final Quest quest = mock(Q00415_PathOfTheOrcMonk.class, CALLS_REAL_METHODS);
        step = 11;

        // Each kind until it gives no more, then the next one, and once more around.
        for (int kill = 0; (kill < 32) && (step != 12); kill++) {
            kill(quest, POUCH_MONSTERS[(kill / 4) % POUCH_MONSTERS.length]);
        }

        assertThat(step).isEqualTo(12);
    }

    private void questItems(int... ids) {
        for (int id : ids) {
            items.template(id, "is_stackable", true, "is_questitem", true);
        }
    }

    private int killUntil(Quest quest, int npcId, int nextStep, int mostKills) {
        int kills = 0;
        while ((step != nextStep) && (kills < mostKills)) {
            kill(quest, npcId);
            kills++;
        }
        assertThat(step).as("the step after %d kills", kills).isEqualTo(nextStep);
        return kills;
    }

    private void kill(Quest quest, int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        when(npc.isScriptValue(1)).thenReturn(true);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc, player, false));
    }
}
