/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00645_GhostsOfBatur;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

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
class Q00645_GhostsOfBaturTest {
    private static final int KARUDA = 32017;
    private static final int CURSED_BURIAL_ITEMS = 14861;

    @ParameterizedTest(name = "with {0} items left the player is at step {1}")
    @CsvSource({"0, 1", "499, 1", "500, 2"})
    void continueHunting_shouldLeadBackToTheHunt_onceTheItemsAreSpent(int left, int step) {
        final Bag bag = new Bag().with(CURSED_BURIAL_ITEMS, left);
        try (ScriptPlay play = new ScriptPlay(new Q00645_GhostsOfBatur(new Quests(), bag))) {
            final Player player = play.player();
            when(player.getLevel()).thenReturn(80);
            play.startQuest(player, "Q00645_GhostsOfBatur", 2);

            play.click(player, KARUDA, "32017-08.html");

            assertThat(play.pagesOf(player)).containsExactly("32017-08.html");
            assertThat(play.stepOf(player, "Q00645_GhostsOfBatur")).isEqualTo(step);
        }
    }
}
