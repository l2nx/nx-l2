/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ChosenViewersTest {
    private final ChosenViewers chosen = new ChosenViewers();
    private final Player first = viewer(3);
    private final Player second = viewer(70);

    /** The nearest one is in the party as well, and has selected the player. */
    @Test
    void add_shouldTakeAViewerOnce_howeverManyReasonsItHas() {
        WorldLoopExtension.runInPass(() -> {
            chosen.add(second);
            chosen.add(first);
            chosen.add(second);

            assertThat(chosen).containsExactly(second, first);
            assertThat(chosen.numbers().stream()).containsExactly(3, 70);
        });
    }

    @Test
    void removeIf_shouldForgetTheViewer_soThatItMayBeAddedAgain() {
        WorldLoopExtension.runInPass(() -> {
            chosen.add(first);
            chosen.add(second);

            chosen.removeIf(viewer -> viewer == first);

            assertThat(chosen).containsExactly(second);
            assertThat(chosen.numbers().stream()).containsExactly(70);
            chosen.add(first);
            assertThat(chosen).containsExactly(second, first);
        });
    }

    private static Player viewer(int number) {
        final Player player = WorldTestObjects.player(number);
        WorldTestObjects.numberView(player, number);
        return player;
    }
}
