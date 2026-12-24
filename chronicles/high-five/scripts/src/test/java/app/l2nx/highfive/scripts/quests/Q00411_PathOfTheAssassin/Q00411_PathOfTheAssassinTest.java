/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00411_PathOfTheAssassin;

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
class Q00411_PathOfTheAssassinTest {
    private static final String NAME = "Q00411_PathOfTheAssassin";
    private static final int CALPICO = 27036;
    private static final int SHILENS_TEARS = 1250;

    /** With the tears and the thing of an earlier step nobody would talk to the player any more. */
    @ParameterizedTest(name = "at step {0}: {1} tears, step {2}")
    @CsvSource({"1, 0, 1", "3, 0, 3", "5, 1, 6"})
    void calpico_shouldGiveTheTears_onlyOnceThePlayerIsSentForHim(int step, int tears, int nextStep) {
        final Bag bag = new Bag();
        try (ScriptPlay play = new ScriptPlay(new Q00411_PathOfTheAssassin(new Quests(), bag))) {
            final Player player = play.player();
            play.startQuest(player, NAME, step);

            play.kill(player, CALPICO);

            assertThat(bag.count(player, SHILENS_TEARS)).isEqualTo(tears);
            assertThat(play.stepOf(player, NAME)).isEqualTo(nextStep);
        }
    }
}
