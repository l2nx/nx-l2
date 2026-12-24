/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00347_GoGetTheCalculator;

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
class Q00347_GoGetTheCalculatorTest {
    private static final String NAME = "Q00347_GoGetTheCalculator";
    private static final String HINT_OF_SPIRON = "30532-02.html";
    private static final String HINT_OF_BALANKI = "30533-02.html";
    private static final int SILVERA = 30527;
    private static final int SPIRON = 30532;
    private static final int BALANKI = 30533;
    private static final int GEMSTONE_BEAST = 20540;
    private static final int ADENA = 57;
    private static final int GEMSTONE = 4286;
    private static final int STOLEN_CALCULATOR = 4285;

    private final Bag bag = new Bag();
    private final ScriptPlay play = new ScriptPlay(new Q00347_GoGetTheCalculator(new Quests(), bag));
    private final Player player = play.player();

    @AfterEach
    void close() {
        play.close();
    }

    @Test
    void guilds_shouldGiveTheirHints_inAnyOrder() {
        bag.with(ADENA, 200);

        play.startQuest(player, NAME, 1);
        play.click(player, BALANKI, HINT_OF_BALANKI);
        final int afterBalanki = play.stepOf(player, NAME);
        play.click(player, SPIRON, HINT_OF_SPIRON);
        final int afterBoth = play.stepOf(player, NAME);

        play.startQuest(player, NAME, 1);
        play.click(player, SPIRON, HINT_OF_SPIRON);
        final int afterSpiron = play.stepOf(player, NAME);
        play.click(player, BALANKI, HINT_OF_BALANKI);

        assertThat(afterBalanki).isEqualTo(2);
        assertThat(afterSpiron).isEqualTo(3);
        assertThat(afterBoth).isEqualTo(4);
        assertThat(play.stepOf(player, NAME)).isEqualTo(4);
        assertThat(bag.content()).isEmpty();
    }

    @Test
    void silvera_shouldTradeTheCalculator_forTenGemstones() {
        play.startQuest(player, NAME, 4);
        play.talk(player, SILVERA);
        play.talk(player, SILVERA);
        for (int kill = 0; kill < 12; kill++) {
            play.kill(player, GEMSTONE_BEAST);
        }
        final Map<Integer, Long> collected = bag.content();
        play.talk(player, SILVERA);

        assertThat(play.pagesOf(player)).containsExactly("30527-02.html", "30527-04.html", "30527-03.html");
        assertThat(collected).isEqualTo(Map.of(GEMSTONE, 10L));
        assertThat(bag.content()).isEqualTo(Map.of(STOLEN_CALCULATOR, 1L));
    }
}
