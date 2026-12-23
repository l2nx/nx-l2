/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: MIT
 */
package app.l2nx.highfive.scripts.quests.Q00457_LostAndFound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.config.RatesConfig;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.scripts.quests.QuestProgress;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

/** Gumiel is led out of the Sanctum; the recorder lets no timer run. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("RatesConfig")
class Q00457_LostAndFoundTest {
    private static final int ESCORT_CHECKER = 32764;
    private static final int PACKAGED_BOOK = 15716;

    private final float rate = RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER;
    private final HeldItems items = new HeldItems();
    private final MockedStatic<HtmCache> pages = mockStatic(HtmCache.class);
    private final MockedStatic<SpawnTable> spawns = mockStatic(SpawnTable.class);
    private final Q00457_LostAndFound quest = mock(Q00457_LostAndFound.class, CALLS_REAL_METHODS);
    private final Player player = items.player(80, 80, 1_000);
    private final QuestProgress progress = QuestProgress.of(player);
    private final Npc gumiel = mock(Npc.class);
    private final Npc exit = mock(Npc.class);

    @BeforeEach
    void setUp() {
        pages.when(HtmCache::getInstance).thenReturn(mock(HtmCache.class));
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = 1;
        items.template(PACKAGED_BOOK, "is_stackable", true);
        doNothing().when(quest).startQuestTimer(anyString(), anyLong(), any(), any());
        doNothing().when(quest).cancelQuestTimer(anyString(), any(), any());
        final SpawnTable table = mock(SpawnTable.class);
        final Spawn spawn = mock(Spawn.class);
        when(spawn.getLastSpawn()).thenReturn(exit);
        when(table.getSpawns(ESCORT_CHECKER)).thenReturn(List.of(spawn));
        spawns.when(SpawnTable::getInstance).thenReturn(table);
        when(gumiel.isScriptValue(anyInt()))
                .thenAnswer(call -> gumiel.getScriptValue() == call.<Integer>getArgument(0));
        WorldLoopExtension.runInPass(() -> quest.onSpawn(exit));
    }

    @AfterEach
    void close() {
        RatesConfig.QUEST_ITEM_DROP_AMOUNT_MULTIPLIER = rate;
        items.close();
        spawns.close();
        pages.close();
    }

    @ParameterizedTest(name = "at the exit {0}, the player {1} away, warned {2} times: a book {3}, over {4}")
    @CsvSource({
        "true, 100, 0, 1, true",
        "false, 100, 0, 0, false",
        "false, 1500, 0, 0, false",
        "false, 1500, 1, 0, false",
        "false, 1500, 2, 0, true",
        "false, 5001, 0, 0, true",
        "true, 5001, 0, 0, true"
    })
    void check_shouldGiveTheBook_onlyWhenGumielIsLedToTheExit(
            boolean atTheExit, double distance, int warnings, int books, boolean over) {
        when(gumiel.isInsideRadius2D(exit, 1_000)).thenReturn(atTheExit);
        when(gumiel.calculateDistance3D(player)).thenReturn(distance);
        when(gumiel.getScriptValue()).thenReturn(warnings);

        WorldLoopExtension.runInPass(() -> quest.onEvent("CHECK", gumiel, player));

        assertThat(WorldLoopExtension.<Long>callInPass(
                        () -> player.getInventory().getInventoryItemCount(PACKAGED_BOOK, -1)))
                .isEqualTo(books);
        assertThat(progress.hasEnded()).isEqualTo(over);
    }
}
