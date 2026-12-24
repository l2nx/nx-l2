/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00218_TestimonyOfLife;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00218_TestimonyOfLifeTest {
    private static final String NAME = "Q00218_TestimonyOfLife";
    private static final int LETO_LIZARDMAN_SHAMAN = 20581;
    private static final int PIECES = 6;
    private static final int HUNT_FOR_THE_SPEAR = 15;
    private static final int BRING_THE_PIECES = 16;

    @Test
    void lizardman_shouldSendBackToIsael_withTheLastPieceOfTheSpear() {
        final Bag bag = new Bag();
        try (ScriptPlay play = new ScriptPlay(new Q00218_TestimonyOfLife(new Quests(), bag))) {
            final Player player = play.player();
            play.startQuest(player, NAME, HUNT_FOR_THE_SPEAR);

            for (int kill = 1; kill < PIECES; kill++) {
                play.kill(player, LETO_LIZARDMAN_SHAMAN);
            }
            assertThat(play.stepOf(player, NAME)).isEqualTo(HUNT_FOR_THE_SPEAR);

            play.kill(player, LETO_LIZARDMAN_SHAMAN);
            play.kill(player, LETO_LIZARDMAN_SHAMAN);

            assertThat(play.stepOf(player, NAME)).isEqualTo(BRING_THE_PIECES);
            assertThat(bag.content())
                    .hasSize(PIECES)
                    .allSatisfy((_, count) -> assertThat(count).isOne());
        }
    }
}
