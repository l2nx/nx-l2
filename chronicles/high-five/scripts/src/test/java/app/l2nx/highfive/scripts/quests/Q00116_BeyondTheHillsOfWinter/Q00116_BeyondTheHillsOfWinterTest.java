/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00116_BeyondTheHillsOfWinter;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00116_BeyondTheHillsOfWinterTest {
    private static final String NAME = "Q00116_BeyondTheHillsOfWinter";
    private static final String HAND_OVER = "30535-05.html";
    private static final int FILAUR = 30535;
    private static final int THIEF_KEY = 1661;
    private static final int BANDAGE = 1833;
    private static final int ENERGY_STONE = 5589;
    private static final int SUPPLYING_GOODS = 8098;

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00116_BeyondTheHillsOfWinter(new Quests(), bag));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void filaur_shouldTakeWhatHeAskedFor_andLeaveTheRest() {
        bag.with(BANDAGE, 23).with(ENERGY_STONE, 5).with(THIEF_KEY, 11);
        play.startQuest(player, NAME, 1);

        play.click(player, FILAUR, HAND_OVER);

        assertThat(play.pagesOf(player)).containsExactly(HAND_OVER);
        assertThat(bag.content()).isEqualTo(Map.of(BANDAGE, 3L, THIEF_KEY, 1L, SUPPLYING_GOODS, 1L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(2);
    }

    @Test
    void filaur_shouldTakeNothing_whenOneKindIsShort() {
        bag.with(BANDAGE, 20).with(ENERGY_STONE, 4).with(THIEF_KEY, 10);
        play.startQuest(player, NAME, 1);

        play.click(player, FILAUR, HAND_OVER);

        assertThat(play.pagesOf(player)).containsExactly("30535-06.html");
        assertThat(bag.content()).isEqualTo(Map.of(BANDAGE, 20L, ENERGY_STONE, 4L, THIEF_KEY, 10L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(1);
    }
}
