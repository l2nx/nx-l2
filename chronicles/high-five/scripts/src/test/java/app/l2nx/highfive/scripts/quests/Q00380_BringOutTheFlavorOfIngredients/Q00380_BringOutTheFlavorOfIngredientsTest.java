/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00380_BringOutTheFlavorOfIngredients;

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
class Q00380_BringOutTheFlavorOfIngredientsTest {
    private static final String NAME = "Q00380_BringOutTheFlavorOfIngredients";
    private static final int ROLLAND = 30069;

    /** An earlier version of the quest ended the hunt with three fruits. */
    @ParameterizedTest(name = "with {0} fruits the player is at step {1}")
    @CsvSource({"3, 3", "4, 4"})
    void talk_shouldLeadBackToTheHunt_whenAFruitIsMissingAtItsEnd(int fruits, int step) {
        // Without the antidotes, or four fruits would be cooked at once.
        final Bag bag = new Bag().with(5895, fruits).with(5896, 20).with(5897, 10);
        try (ScriptPlay play = new ScriptPlay(new Q00380_BringOutTheFlavorOfIngredients(new Quests(), bag))) {
            final Player player = play.player();
            play.startQuest(player, NAME, 4);

            play.talk(player, ROLLAND);

            assertThat(play.pagesOf(player)).containsExactly("30069-07.html");
            assertThat(play.stepOf(player, NAME)).isEqualTo(step);
        }
    }
}
