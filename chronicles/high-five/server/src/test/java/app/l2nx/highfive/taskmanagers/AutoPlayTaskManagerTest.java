/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.autoplay.AutoPlayers;
import app.l2nx.highfive.entity.actor.Player;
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
class AutoPlayTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class AutoPlayTask {
        @Test
        void run_shouldStopEveryOfflinePlayer_whenStoppingLeavesThePool() {
            final AutoPlayTaskManager manager = WorldLoopExtension.callInPass(AutoPlayTaskManager::new);
            // Mocks answer isOnline() with false.
            final Player first = mock(Player.class);
            final Player second = mock(Player.class);
            WorldLoopExtension.runInPass(() -> {
                manager.startAutoPlay(first);
                manager.startAutoPlay(second);
            });

            WorldLoopExtension.passAfter(Duration.ofMillis(700));

            assertThat(WorldLoopExtension.callInPass(
                            () -> AutoPlayers.isPlaying(first) || AutoPlayers.isPlaying(second)))
                    .isFalse();
        }
    }
}
