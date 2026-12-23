/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.reflection.view;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.reflection.Reentries;
import app.l2nx.highfive.reflection.model.ReentryLocks;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ReentryLocksShownTest {
    private static final long NOW = WorldLoopExtension.WALL_START.toEpochMilli();
    private static final int CAVERNS = 80;
    private static final int TOMB = 81;

    private final Player player = mock(Player.class);
    private final InstanceManager instances = mock(InstanceManager.class);

    @Nested
    class Of {
        @Test
        void of_shouldLeaveOutALockThatHasEnded() {
            assertThat(shown())
                    .isEqualTo(new ReentryLocksShown(
                            true, null, List.of(new ReentryLocksShown.Lock(TOMB, Duration.ofSeconds(90)))));
        }

        @Test
        void of_shouldNameTheReflectionThePlayerBelongsTo() {
            final InstanceWorld world = mock(InstanceWorld.class);
            when(world.getTemplateId()).thenReturn(CAVERNS);
            when(instances.getPlayerWorld(player)).thenReturn(world);

            assertThat(shown().currentTemplateId()).isEqualTo(CAVERNS);
        }

        private ReentryLocksShown shown() {
            return WorldLoopExtension.callInPass(() -> {
                ReentryLocks.KEY.attach(player, new ReentryLocks());
                Reentries.lock(player, CAVERNS, NOW);
                Reentries.lock(player, TOMB, NOW + 90_000);
                try (var manager = mockStatic(InstanceManager.class)) {
                    manager.when(InstanceManager::getInstance).thenReturn(instances);
                    return ReentryLocksShown.of(player, true);
                }
            });
        }
    }
}
