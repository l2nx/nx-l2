/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00020_BringUpWithLove;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.pet.BeastTamed;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00020_BringUpWithLoveTest {
    private static final String NAME = "Q00020_BringUpWithLove";
    private static final int INNOCENCE_JEWEL = 15533;
    private static final int MANY_BEASTS = 1_000;

    private final Quests quests = new Quests();

    @ParameterizedTest(name = "at step {0}")
    @ValueSource(ints = {1, 2})
    void beast_shouldBringOneJewel_alsoInPlaceOfALostOne(int step) {
        final Bag bag = new Bag();
        try (ScriptPlay play = new ScriptPlay(new Q00020_BringUpWithLove(quests, bag))) {
            final Player player = play.player();
            play.startQuest(player, NAME, step);

            tameManyBeasts(play, player);

            assertThat(bag.count(player, INNOCENCE_JEWEL)).isOne();
            assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        }
    }

    @Test
    void beast_shouldBringNothing_whenTheTamerIsNotOnTheQuest() {
        final Bag bag = new Bag();
        try (ScriptPlay play = new ScriptPlay(new Q00020_BringUpWithLove(quests, bag))) {
            tameManyBeasts(play, play.player());

            assertThat(bag.content()).isEmpty();
        }
    }

    private static void tameManyBeasts(ScriptPlay play, Player tamer) {
        for (int beast = 0; beast < MANY_BEASTS; beast++) {
            play.happens(new BeastTamed(tamer));
        }
    }
}
