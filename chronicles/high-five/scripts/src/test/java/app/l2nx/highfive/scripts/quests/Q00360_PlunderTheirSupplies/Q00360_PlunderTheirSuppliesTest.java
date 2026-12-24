/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00360_PlunderTheirSupplies;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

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
class Q00360_PlunderTheirSuppliesTest {
    private static final String QUEST = "Q00360_PlunderTheirSupplies";
    private static final int COLEMAN = 30873;

    @Test
    void whoQuits_shouldBeOfferedTheQuestAgain() {
        try (ScriptPlay play = new ScriptPlay(new Q00360_PlunderTheirSupplies(new Quests(), new Bag()))) {
            final Player player = play.player();
            when(player.getLevel()).thenReturn(52);
            play.startQuest(player, QUEST, 1);

            play.click(player, COLEMAN, "30873-10.html");
            play.talk(player, COLEMAN);

            assertThat(play.pagesOf(player)).containsExactly("30873-10.html", "30873-02.htm");
        }
    }
}
