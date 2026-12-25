/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.events.L2Day;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.item.Bag;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ScriptPlay;
import app.l2nx.highfive.scripts.events.RunningEvent;
import java.time.Instant;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class L2DayTest {
    private static final int MANAGER = 31854;
    private static final int E = 3877;
    private static final int[] LINEAGE_WITH_ONE_E = {3882, 3881, 3883, E, 3875, 3879, 3888};

    @Test
    void word_shouldNeedEveryLetterAsOftenAsItIsWritten() {
        final Bag bag = new Bag();
        IntStream.of(LINEAGE_WITH_ONE_E).forEach(letter -> bag.with(letter, 1));
        try (ScriptPlay play = new ScriptPlay(new L2Day(RunningEvent.since(Instant.EPOCH), bag))) {
            final Player player = play.player();

            play.click(player, MANAGER, "collect_l2");
            assertThat(bag.content()).hasSize(LINEAGE_WITH_ONE_E.length);

            bag.with(E, 1);
            play.click(player, MANAGER, "collect_l2");
            assertThat(bag.content()).as("one prize for all letters").hasSize(1).doesNotContainKey(E);
        }
    }
}
