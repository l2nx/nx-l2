/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00036_MakeASewingKit;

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
class Q00036_MakeASewingKitTest {
    private static final String NAME = "Q00036_MakeASewingKit";
    private static final int FERRIS = 30847;
    private static final int ENCHANTED_IRON = 7163;

    @Test
    void takeIron_shouldRefuseWithAPage_whenSomeIsMissing() {
        final Bag bag = new Bag().with(ENCHANTED_IRON, 4);
        try (ScriptPlay play = new ScriptPlay(new Q00036_MakeASewingKit(new Quests(), bag))) {
            final Player player = play.player();
            play.startQuest(player, NAME, 2);

            play.click(player, FERRIS, "30847-06.html");

            assertThat(play.pagesOf(player)).containsExactly("noquest.htm");
            assertThat(play.stepOf(player, NAME)).isEqualTo(2);
        }
    }
}
