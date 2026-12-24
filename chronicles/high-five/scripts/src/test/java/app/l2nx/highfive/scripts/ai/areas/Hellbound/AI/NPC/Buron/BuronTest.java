/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound.AI.NPC.Buron;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.script.ServerValuesFixture;
import java.util.Map;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BuronTest {
    private static final int BURON = 32_345;
    private static final int BADGE = 9_674;
    private static final int TUNIC = 9_670;

    /** The last three are the links "Back" of the pages that refuse. */
    @ParameterizedTest(name = "island of level {0}, {1} badges, {2}: {3}")
    @CsvSource({
        "5, 12, Tunic, , 2, 1",
        "5, 9, Tunic, 32345-noitems.htm, 9, 0",
        "1, 12, Tunic, 32345-lowlvl.htm, 12, 0",
        "3, 12, Rumor, 32345-3r.htm, 12, 0",
        "3, 12, 32345-02.htm, 32345-02.htm, 12, 0",
        "5, 9, 32345-02.htm, 32345-01a.htm, 9, 0",
        "1, 12, 32345-01.htm, 32345-01.htm, 12, 0"
    })
    void buron_shouldTakeBadges_onlyForWhatHeMakes(
            int level, int badges, String asked, String page, long badgesLeft, long tunics) {
        ServerValuesFixture.startEmpty();
        final Hellbound island = new Hellbound();
        WorldLoopExtension.runInPass(() -> island.setLevel(level));
        final Bag bag = new Bag().with(BADGE, badges);

        try (ScriptPlay play = new ScriptPlay(new Buron(bag, island))) {
            final Player player = play.player();
            play.click(player, BURON, asked);

            assertThat(play.pagesOf(player)).hasSize(page == null ? 0 : 1).allMatch(shown -> shown.endsWith(page));
        }
        assertThat(bag.content())
                .isEqualTo(tunics == 0 ? Map.of(BADGE, badgesLeft) : Map.of(BADGE, badgesLeft, TUNIC, tunics));
    }
}
