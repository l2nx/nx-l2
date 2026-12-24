/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00033_MakeAPairOfDressShoes;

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
class Q00033_MakeAPairOfDressShoesTest {
    private static final String NAME = "Q00033_MakeAPairOfDressShoes";
    private static final int WOODLEY = 30838;
    private static final int LEATHER = 1882;
    private static final int THREAD = 1868;
    private static final int ADENA = 57;

    private final Bag bag = new Bag().with(LEATHER, 200).with(ADENA, 500_000);
    private final ScriptPlay play = new ScriptPlay(new Q00033_MakeAPairOfDressShoes(new Quests(), bag));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void woodley_shouldTakeLeatherThreadAndMoney_togetherOrNotAtAll() {
        play.startQuest(player, NAME, 3);

        play.click(player, WOODLEY, "30838-09.html");
        final Map<Integer, Long> withoutThread = bag.content();
        bag.with(THREAD, 600);
        play.click(player, WOODLEY, "30838-09.html");

        assertThat(play.pagesOf(player)).containsExactly("30838-10.html", "30838-09.html");
        assertThat(withoutThread).isEqualTo(Map.of(LEATHER, 200L, ADENA, 500_000L));
        assertThat(bag.content()).isEqualTo(Map.of(ADENA, 300_000L));
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
    }
}
