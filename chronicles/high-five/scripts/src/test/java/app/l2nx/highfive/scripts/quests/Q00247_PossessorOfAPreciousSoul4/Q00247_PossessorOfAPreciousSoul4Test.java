/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00247_PossessorOfAPreciousSoul4;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.data.xml.SkillData;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.playerclass.PlayerClasses;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

/** Only a subclass may do this quest, so the record of the quests never comes as far as its end. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00247_PossessorOfAPreciousSoul4Test {
    private static final String BLESSING = "31745-5.html";
    private static final int NOBLESS_TIARA = 7694;

    private final float rate = RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER;
    private final HeldItems items = new HeldItems();
    private final Q00247_PossessorOfAPreciousSoul4 quest =
            mock(Q00247_PossessorOfAPreciousSoul4.class, CALLS_REAL_METHODS);
    private final Player player = items.player(80, 80, 1_000);
    private final QuestState progress = mock(QuestState.class);
    private int step = 2;

    @BeforeEach
    void startTheQuest() {
        // Nothing has loaded the rates, and 0 would let a test of nothing pass.
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = 1;
        items.template(NOBLESS_TIARA);
        when(progress.isStarted()).thenReturn(true);
        when(progress.isCond(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) == step);
        when(player.getQuestState(anyString())).thenReturn(progress);
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 1));
    }

    @AfterEach
    void close() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = rate;
        items.close();
    }

    @ParameterizedTest(name = "rate {0}")
    @ValueSource(ints = {1, 3})
    void ladyOfTheLake_shouldMakeNoble_andGiveOneTiara(int multiplier) {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = multiplier;

        assertThat(askForTheBlessing()).isEqualTo(BLESSING);

        assertThat(tiaras()).isEqualTo(1);
        verify(player).setNoble(true);
        verify(progress).exitQuest(false, true);
    }

    @Test
    void ladyOfTheLake_shouldGiveNothing_beforeHerTurn() {
        step = 1;

        askForTheBlessing();

        assertThat(tiaras()).isZero();
        verify(player, never()).setNoble(true);
    }

    @Test
    void ladyOfTheLake_shouldGiveNothing_toABaseClass() {
        WorldLoopExtension.runInPass(() -> PlayerClasses.setIndex(player, 0));

        assertThat(askForTheBlessing()).isEqualTo("no_sub.html");

        assertThat(tiaras()).isZero();
        verify(player, never()).setNoble(true);
    }

    private String askForTheBlessing() {
        try (MockedStatic<SkillData> skills = mockStatic(SkillData.class)) {
            skills.when(SkillData::getInstance).thenReturn(mock(SkillData.class));
            return WorldLoopExtension.callInPass(() -> quest.onEvent(BLESSING, mock(Npc.class), player));
        }
    }

    private long tiaras() {
        return WorldLoopExtension.<Long>callInPass(
                () -> player.getInventory().getInventoryItemCount(NOBLESS_TIARA, -1));
    }
}
