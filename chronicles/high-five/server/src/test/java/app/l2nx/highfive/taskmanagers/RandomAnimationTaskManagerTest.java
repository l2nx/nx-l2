/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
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
class RandomAnimationTaskManagerTest {
    private static final Duration PAST_ANY_DELAY = Duration.ofHours(1);

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @Test
        void run_shouldSkipAnNpc_whenAnEarlierAnimationRemovesIt(ManualGameClock clock) {
            final RandomAnimationTaskManager manager = WorldLoopExtension.callInPass(RandomAnimationTaskManager::new);
            final Npc first = npc();
            final Npc second = npc();
            doAnswer(_ -> {
                        manager.remove(second);
                        return null;
                    })
                    .when(first)
                    .onRandomAnimation(anyInt());
            WorldLoopExtension.runInPass(() -> {
                manager.add(first);
                manager.add(second);
            });
            clock.advance(PAST_ANY_DELAY);

            WorldLoopExtension.runInPass(manager::run);

            verify(first).onRandomAnimation(anyInt());
            verify(second, never()).onRandomAnimation(anyInt());
        }

        @Test
        void run_shouldNotScheduleTheNextAnimation_whenTheAnimationRemovesTheNpc(ManualGameClock clock) {
            final RandomAnimationTaskManager manager = WorldLoopExtension.callInPass(RandomAnimationTaskManager::new);
            final Npc npc = npc();
            doAnswer(_ -> {
                        manager.remove(npc);
                        return null;
                    })
                    .when(npc)
                    .onRandomAnimation(anyInt());
            WorldLoopExtension.runInPass(() -> manager.add(npc));
            clock.advance(PAST_ANY_DELAY);
            WorldLoopExtension.runInPass(manager::run);
            clock.advance(PAST_ANY_DELAY);

            WorldLoopExtension.runInPass(manager::run);

            verify(npc, times(1)).onRandomAnimation(anyInt());
        }
    }

    private static Npc npc() {
        final Npc npc = mock(Npc.class);
        when(npc.hasRandomAnimation()).thenReturn(true);
        when(npc.isInActiveRegion()).thenReturn(true);
        return npc;
    }
}
