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
class LotteryTest {
    private final Player player = WorldTestObjects.player(1);

    @Nested
    class Toggle {
        @Test
        void toggle_shouldOnlyClearMarks_whenTheTicketIsFull() {
            WorldLoopExtension.runInPass(() -> {
                for (int number = 1; number <= Lottery.NUMBERS_ON_TICKET; number++) {
                    Lottery.toggle(player, number);
                }

                Lottery.toggle(player, 9);
                assertThat(Lottery.markedBy(player)).containsExactly(1, 2, 3, 4, 5);

                Lottery.toggle(player, 2);
                Lottery.toggle(player, 9);
                assertThat(Lottery.markedBy(player)).containsExactly(1, 3, 4, 5, 9);
            });
        }
    }

    @Nested
    class TakeBlankTicket {
        @Test
        void takeBlankTicket_shouldForgetTheMarks() {
            WorldLoopExtension.runInPass(() -> {
                Lottery.toggle(player, 7);

                Lottery.takeBlankTicket(player);

                assertThat(Lottery.markedBy(player)).isEmpty();
            });
        }
    }
}
