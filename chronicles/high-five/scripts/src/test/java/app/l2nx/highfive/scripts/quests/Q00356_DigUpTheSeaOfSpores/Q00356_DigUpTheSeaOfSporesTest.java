/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00356_DigUpTheSeaOfSpores;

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
class Q00356_DigUpTheSeaOfSporesTest {
    private static final int GAUEN = 30717;
    private static final int HERBIVOROUS_SPORE = 5866;

    @Test
    void handOverOnePouch_shouldLeadBackToTheHunt() {
        final Bag bag = new Bag().with(HERBIVOROUS_SPORE, 50);
        try (ScriptPlay play = new ScriptPlay(new Q00356_DigUpTheSeaOfSpores(new Quests(), bag))) {
            final Player player = play.player();
            play.startQuest(player, "Q00356_DigUpTheSeaOfSpores", 2);

            play.click(player, GAUEN, "30717-09.html");

            assertThat(play.pagesOf(player)).containsExactly("30717-09.html");
            assertThat(bag.content()).isEmpty();
            assertThat(play.stepOf(player, "Q00356_DigUpTheSeaOfSpores")).isEqualTo(1);
        }
    }
}
