/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ExtendWith(ClockBridgeExtension.class)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PvpFlagTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @Test
        void run_shouldStopEveryExpiredFlag_whenStoppingAFlagLeavesTheManager() {
            final PvpFlagTaskManager manager = WorldLoopExtension.callInPass(PvpFlagTaskManager::new);
            final Player first = leavingOnStop(manager);
            final Player second = leavingOnStop(manager);
            WorldLoopExtension.runInPass(() -> {
                manager.add(first);
                manager.add(second);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(first).stopPvPFlag();
            verify(second).stopPvPFlag();
        }
    }

    // A flag that ended long ago (getPvpFlagLasts() answers 0), whose stop leaves the manager as Player's does.
    private static Player leavingOnStop(PvpFlagTaskManager manager) {
        final Player player = mock(Player.class);
        doAnswer(_ -> {
                    manager.remove(player);
                    return null;
                })
                .when(player)
                .stopPvPFlag();
        return player;
    }
}
