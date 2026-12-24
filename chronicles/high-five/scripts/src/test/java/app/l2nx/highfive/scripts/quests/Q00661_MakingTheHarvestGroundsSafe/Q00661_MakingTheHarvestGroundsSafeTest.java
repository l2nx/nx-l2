/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00661_MakingTheHarvestGroundsSafe;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00661_MakingTheHarvestGroundsSafeTest {
    private static final int NORMAN = 30210;

    @ParameterizedTest(name = "with the trophy {0}: {1}")
    @CsvSource({"8283, 30210-04.html", "8284, 30210-04.html", "8285, 30210-04.html", "57, 30210-05.html"})
    void talk_shouldOfferTheSale_withTrophiesOfAnyKind(int held, String page) {
        final Bag bag = new Bag().with(held, 1);
        try (ScriptPlay play = new ScriptPlay(new Q00661_MakingTheHarvestGroundsSafe(new Quests(), bag))) {
            final Player player = play.player();
            play.startQuest(player, "Q00661_MakingTheHarvestGroundsSafe", 1);

            play.talk(player, NORMAN);

            assertThat(play.pagesOf(player)).containsExactly(page);
        }
    }
}
