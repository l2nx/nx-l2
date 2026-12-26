/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.custom.EchoCrystals;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.item.Inventory;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@ParameterizedClass(name = "{0}")
@ValueSource(ints = {31042, 31043})
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class EchoCrystalsTest {
    private static final int SCORE_OF_JOURNEY = 4410;
    private static final int CRYSTAL_OF_JOURNEY = 4411;

    @Parameter
    private int maestro;

    private final Bag bag = new Bag();

    @Test
    void talk_shouldOfferTheScores() {
        try (ScriptPlay play = new ScriptPlay(new EchoCrystals(bag))) {
            final Player player = play.player();

            play.talk(player, maestro);

            assertThat(play.pagesOf(player)).containsExactly("1.htm");
        }
    }

    @ParameterizedTest(name = "score {0}")
    @CsvSource({"4410, 03", "4409, 06", "4408, 09", "4420, 12", "4421, 15", "4419, 06", "4418, 06"})
    void link_shouldAskForTheScore_beforeTheAdena(int score, String page) {
        try (ScriptPlay play = new ScriptPlay(new EchoCrystals(bag))) {
            final Player player = play.player();

            play.click(player, maestro, String.valueOf(score));

            assertThat(play.pagesOf(player)).containsExactly(maestro + "-" + page + ".htm");
        }
    }

    @ParameterizedTest(name = "score {0}")
    @CsvSource({"4410, 02", "4409, 05", "4408, 08", "4420, 11", "4421, 14", "4419, 05", "4418, 05"})
    void link_shouldTakeNothing_whenOneAdenaIsMissing(int score, String page) {
        bag.with(score, 1).with(Inventory.ADENA_ID, 199);

        try (ScriptPlay play = new ScriptPlay(new EchoCrystals(bag))) {
            final Player player = play.player();

            play.click(player, maestro, String.valueOf(score));

            assertThat(play.pagesOf(player)).containsExactly(maestro + "-" + page + ".htm");
        }
        assertThat(bag.content()).isEqualTo(Map.of(score, 1L, Inventory.ADENA_ID, 199L));
    }

    @ParameterizedTest(name = "score {0}: crystal {1}")
    @CsvSource({
        "4410, 4411, 01",
        "4409, 4412, 04",
        "4408, 4413, 07",
        "4420, 4414, 10",
        "4421, 4415, 13",
        "4419, 4417, 16",
        "4418, 4416, 17"
    })
    void link_shouldGiveTheCrystal_andLeaveTheScore(int score, int crystal, String page) {
        bag.with(score, 1).with(Inventory.ADENA_ID, 200);

        try (ScriptPlay play = new ScriptPlay(new EchoCrystals(bag))) {
            final Player player = play.player();

            play.click(player, maestro, String.valueOf(score));

            assertThat(play.pagesOf(player)).containsExactly(maestro + "-" + page + ".htm");
        }
        assertThat(bag.content()).isEqualTo(Map.of(score, 1L, crystal, 1L));
    }

    @Test
    void link_shouldGiveTheCrystal_whenTheBagIsFull() {
        try (ScriptPlay play = new ScriptPlay(new EchoCrystals(new Items()))) {
            final Player player = play.player();
            final PlayerInventory full = player.getInventory();
            final Item score = mock(Item.class);
            when(full.getItemByItemId(SCORE_OF_JOURNEY)).thenReturn(score);
            when(full.validateCapacity(anyLong(), anyBoolean())).thenReturn(false);

            play.click(player, maestro, String.valueOf(SCORE_OF_JOURNEY));

            verify(full).addItem(ItemProcessType.QUEST, CRYSTAL_OF_JOURNEY, 1, player, null);
            assertThat(play.pagesOf(player)).containsExactly(maestro + "-01.htm");
        }
    }
}
