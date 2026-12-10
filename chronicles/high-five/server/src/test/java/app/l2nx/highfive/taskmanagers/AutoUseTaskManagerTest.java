/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.AutoUseSettingsHolder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AutoUseTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class AutoUseTask {
        @Test
        void run_shouldStopEveryOfflinePlayer_whenStoppingLeavesThePool() {
            final AutoUseTaskManager manager = WorldLoopExtension.callInPass(AutoUseTaskManager::new);
            final Player first = offline();
            final Player second = offline();
            WorldLoopExtension.runInPass(() -> {
                manager.startAutoUseTask(first);
                manager.startAutoUseTask(second);
            });

            WorldLoopExtension.passAfter(Duration.ofMillis(300));

            verify(first.getAutoUseSettings()).resetSkillOrder();
            verify(second.getAutoUseSettings()).resetSkillOrder();
        }
    }

    private static Player offline() {
        final Player player = mock(Player.class);
        final AutoUseSettingsHolder settings = mock(AutoUseSettingsHolder.class);
        when(player.getAutoUseSettings()).thenReturn(settings);
        return player;
    }
}
