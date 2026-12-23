/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00216_TrialOfTheGuildsman;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00216_TrialOfTheGuildsmanTest {
    private static final int ALLTRANS_INSTRUCTIONS = 3122;
    private static final int NORMANS_INSTRUCTIONS = 3125;
    private static final int DUNINGS_INSTRUCTIONS = 3127;
    private static final int DUNINGS_KEY = 3128;
    private static final int NORMANS_LIST = 3129;
    private static final int GRANITE_WHETSTONE = 3131;
    private static final int GRANITE_GOLEM = 20083;
    private static final int BREKA_ORC = 20267;

    private final float rate = RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER;
    private final HeldItems items = new HeldItems();
    private final Player player = items.player(80, 80, 1_000);
    private final Q00216_TrialOfTheGuildsman quest = mock(Q00216_TrialOfTheGuildsman.class, CALLS_REAL_METHODS);

    @BeforeEach
    void startTheQuest() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = 1;
        final QuestState progress = mock(QuestState.class);
        when(progress.isStarted()).thenReturn(true);
        when(progress.getPlayer()).thenReturn(player);
        when(player.getQuestState(anyString())).thenReturn(progress);
    }

    @AfterEach
    void close() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = rate;
        items.close();
    }

    @ParameterizedTest(name = "with the list {0}, holds {1}")
    @CsvSource({"true, 63, 70", "true, 70, 70", "false, 7, 7"})
    void granite_shouldGiveWhetstones_onlyToWhoeverNeedsThem(boolean withTheList, int held, int after) {
        final EtcItem whetstone = stack(GRANITE_WHETSTONE);
        hold(1, stack(ALLTRANS_INSTRUCTIONS));
        if (withTheList) {
            hold(1, stack(NORMANS_LIST));
        }
        hold(held, whetstone);

        kill(GRANITE_GOLEM);

        assertThat(count(GRANITE_WHETSTONE)).isEqualTo(after);
    }

    /** Several keys at a time, or keys from before the instructions: the quest must not stop there. */
    @ParameterizedTest(name = "holds {0} keys")
    @CsvSource({"28, 1", "29, 0", "30, 0"})
    void breka_shouldTakeTheInstructions_onceTheKeysAreComplete(int keys, int instructions) {
        IntStream.of(ALLTRANS_INSTRUCTIONS, NORMANS_INSTRUCTIONS, DUNINGS_INSTRUCTIONS)
                .forEach(id -> hold(1, stack(id)));
        hold(keys, stack(DUNINGS_KEY));

        kill(BREKA_ORC);

        assertThat(count(DUNINGS_INSTRUCTIONS)).isEqualTo(instructions);
    }

    private EtcItem stack(int id) {
        return items.template(id, "is_stackable", true, "is_questitem", true);
    }

    private void hold(int count, EtcItem item) {
        WorldLoopExtension.runInPass(() -> items.hold(player.getInventory(), item, count));
    }

    private long count(int id) {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(id, -1));
    }

    private void kill(int npcId) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        WorldLoopExtension.runInPass(() -> quest.onKill(npc, player, false));
    }
}
