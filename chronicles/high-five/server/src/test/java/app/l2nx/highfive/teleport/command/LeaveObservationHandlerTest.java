/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.teleport.command;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class LeaveObservationHandlerTest {
    @ParameterizedTest(name = "observes {0}, Olympiad game {1}: {2}")
    @CsvSource({"true, -1, true", "true, 3, false", "false, -1, false"})
    void handle_shouldEndTheObservation_onlyOutsideTheOlympiad(boolean observes, int game, boolean ends) {
        final Player player = mock(Player.class);
        when(player.inObserverMode()).thenReturn(observes);

        WorldLoopExtension.runInPass(() -> {
            if (game >= 0) {
                OlympiadMatches.take(player, game);
            }
            new LeaveObservationHandler().handle(player, LeaveObservation.INSTANCE);
        });

        verify(player, times(ends ? 1 : 0)).leaveObserverMode();
    }
}
