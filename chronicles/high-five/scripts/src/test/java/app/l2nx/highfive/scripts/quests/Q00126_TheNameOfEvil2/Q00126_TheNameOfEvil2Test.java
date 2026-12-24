/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00126_TheNameOfEvil2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.script.QuestState;
import app.l2nx.highfive.mechanics.script.State;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00126_TheNameOfEvil2Test {
    private static final int WARRIORS_GRAVE = 32_122;
    private static final int BONE_POWDER = 8_783;
    private static final int SONG_IS_SUNG = 17;

    private final float rate = RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER;
    private final HeldItems items = new HeldItems();
    private final Q00126_TheNameOfEvil2 quest = mock(Q00126_TheNameOfEvil2.class, CALLS_REAL_METHODS);
    private final Player player = items.player(80, 80, 1_000);
    private final Npc grave = mock(Npc.class);

    @BeforeEach
    void singTheSong() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = 1;
        items.template(BONE_POWDER, "is_questitem", true);
        when(grave.getId()).thenReturn(WARRIORS_GRAVE);
        final QuestState progress = mock(QuestState.class);
        when(progress.isStarted()).thenReturn(true);
        when(progress.getState()).thenReturn(State.STARTED);
        when(progress.getPlayer()).thenReturn(player);
        when(progress.getCond()).thenReturn(SONG_IS_SUNG);
        when(progress.isCond(anyInt())).thenAnswer(call -> call.<Integer>getArgument(0) == SONG_IS_SUNG);
        when(player.getQuestState(any())).thenReturn(progress);
    }

    @AfterEach
    void close() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = rate;
        items.close();
    }

    /** The player has closed the page after the song, whose link gives the ashes. */
    @Test
    void grave_shouldGiveTheAshesOnce_whenThePlayerComesBackWithoutThem() {
        assertThat(talk()).isEqualTo("32122-7.html");
        assertThat(ashes()).isEqualTo(1);

        assertThat(talk()).isEqualTo("32122-7b.html");
        assertThat(ashes()).isEqualTo(1);
    }

    private String talk() {
        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
                    MockedStatic<Replication> _ = mockStatic(Replication.class)) {
                final HtmCache cache = mock(HtmCache.class);
                when(cache.getHtm(any(), anyString())).thenReturn("");
                pages.when(HtmCache::getInstance).thenReturn(cache);
                return quest.onTalk(grave, player);
            }
        });
    }

    private long ashes() {
        return WorldLoopExtension.<Long>callInPass(() -> player.getInventory().getInventoryItemCount(BONE_POWDER, -1));
    }
}
