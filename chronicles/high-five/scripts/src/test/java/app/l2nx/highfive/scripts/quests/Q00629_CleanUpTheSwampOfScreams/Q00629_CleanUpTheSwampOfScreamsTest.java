/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00629_CleanUpTheSwampOfScreams;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.managers.ScriptManager;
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
class Q00629_CleanUpTheSwampOfScreamsTest {
    private static final int TALON_OF_STAKATO = 7250;

    /** The Golden Ram Coins are a reward: what a quest names as its items is taken when it ends. */
    @Test
    void items_shouldBeTheTalonsOnly() {
        try (ScriptPlay _ = new ScriptPlay(new Q00629_CleanUpTheSwampOfScreams(new Quests(), new Bag()))) {
            final int[] items = WorldLoopExtension.callInPass(() -> ScriptManager.getInstance()
                    .getScript("Q00629_CleanUpTheSwampOfScreams")
                    .getRegisteredItemIds());

            assertThat(items).containsExactly(TALON_OF_STAKATO);
        }
    }
}
