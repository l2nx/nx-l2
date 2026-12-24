/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.quests.Q00700_CursedLife;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Items;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.quest.Quests;
import app.l2nx.highfive.script.ScriptPlay;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class Q00700_CursedLifeTest {
    private static final int MUTANT_BIRD = 22602;
    private static final int SWALLOWED_SKULL = 13872;
    private static final int KILLS = 2_000;

    /** Asked one after another, each with a chance that a champion raises, the skull would never come. */
    @Test
    void kill_shouldBringOneTrophyByOneRoll() {
        final List<Integer> found = new ArrayList<>();
        final Items items = mock(Items.class);
        when(items.collect(any(), any(), anyInt(), eq(1), eq(0))).thenAnswer(call -> found.add(call.getArgument(2)));
        try (ScriptPlay play = new ScriptPlay(new Q00700_CursedLife(new Quests(), items))) {
            final Player player = play.player();
            play.startQuest(player, "Q00700_CursedLife", 1);

            for (int i = 0; i < KILLS; i++) {
                play.kill(player, MUTANT_BIRD);
            }
        }

        assertThat(found).hasSizeBetween(1_870, 1_980);
        assertThat(found.stream().filter(item -> item == SWALLOWED_SKULL).count())
                .isBetween(1_550L, 1_750L);
    }
}
