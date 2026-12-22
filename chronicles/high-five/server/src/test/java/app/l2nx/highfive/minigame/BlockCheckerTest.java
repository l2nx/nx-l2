/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.minigame;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.HandysBlockCheckerManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BlockCheckerTest {
    private final Player player = WorldTestObjects.player(1);
    private final HandysBlockCheckerManager manager = mock(HandysBlockCheckerManager.class);

    @Nested
    class Leaving {
        @Test
        void leaving_shouldTakeThePlayerOutOfTheMatch_whenThePlayerIsPlaying() {
            leave(() -> BlockChecker.enter(player, 0));

            verify(manager).onDisconnect(player);
        }

        @Test
        void leaving_shouldDoNothing_whenThePlayerIsNotPlaying() {
            leave(() -> {});

            verify(manager, never()).onDisconnect(player);
        }

        private void leave(Runnable before) {
            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<HandysBlockCheckerManager> managers = mockStatic(HandysBlockCheckerManager.class)) {
                    managers.when(HandysBlockCheckerManager::getInstance).thenReturn(manager);
                    before.run();
                    new BlockChecker().leaving(player);
                }
            });
        }
    }
}
