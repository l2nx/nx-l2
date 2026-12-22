/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RaceBetsTest {
    private final Player player = WorldTestObjects.player(1);

    @Nested
    class IsFilledIn {
        @Test
        void isFilledIn_shouldBeTrue_onlyWithALaneAndAPrice() {
            WorldLoopExtension.runInPass(() -> {
                assertThat(RaceBets.isFilledIn(player)).isFalse();

                RaceBets.chooseLane(player, 3);
                assertThat(RaceBets.isLaneChosen(player)).isTrue();
                assertThat(RaceBets.isFilledIn(player)).isFalse();

                RaceBets.choosePrice(player, 2);
                assertThat(RaceBets.isFilledIn(player)).isTrue();

                RaceBets.takeBlankTicket(player);
                assertThat(RaceBets.isLaneChosen(player)).isFalse();
                assertThat(RaceBets.isFilledIn(player)).isFalse();
            });
        }
    }

    @Nested
    class ChooseLane {
        @Test
        void chooseLane_shouldKeepThePrice_whenThePlayerChangesTheLane() {
            WorldLoopExtension.runInPass(() -> {
                RaceBets.chooseLane(player, 3);
                RaceBets.choosePrice(player, 2);

                RaceBets.chooseLane(player, 5);

                assertThat(RaceBets.laneOf(player)).isEqualTo(5);
                assertThat(RaceBets.priceOf(player)).isEqualTo(2);
            });
        }
    }
}
