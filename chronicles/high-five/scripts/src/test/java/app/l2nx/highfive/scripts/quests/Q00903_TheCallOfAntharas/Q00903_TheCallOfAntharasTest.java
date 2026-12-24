/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00903_TheCallOfAntharas;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00903_TheCallOfAntharasTest {
    private static final String NAME = "Q00903_TheCallOfAntharas";
    private static final int BEHEMOTH_DRAGON = 29069;
    private static final int TARASK_DRAGON = 29190;
    private static final int TARASK_LEATHER = 21991;
    private static final int BEHEMOTH_LEATHER = 21992;

    /** One leather of each dragon, whatever the player has in the bag. */
    @Test
    void quest_shouldGoOn_whenBothDragonsAreDead() {
        final Bag bag = new Bag().with(TARASK_LEATHER, 1);
        try (ScriptPlay play = new ScriptPlay(new Q00903_TheCallOfAntharas(new Quests(), bag))) {
            final Player player = play.player();
            play.startQuest(player, NAME, 1);

            play.kill(player, BEHEMOTH_DRAGON);
            play.kill(player, BEHEMOTH_DRAGON);
            assertThat(play.stepOf(player, NAME)).isEqualTo(1);

            play.kill(player, TARASK_DRAGON);
            play.kill(player, TARASK_DRAGON);

            assertThat(play.stepOf(player, NAME)).isEqualTo(2);
            assertThat(bag.content()).isEqualTo(Map.of(BEHEMOTH_LEATHER, 1L, TARASK_LEATHER, 2L));
        }
    }
}
