/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.script.timers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class TimerExecutorTest {

    @Nested
    class CancelTimersOf {
        @Test
        void cancelTimersOf_shouldCancelOnlyTheTimersOfTheNpc_whenSeveralEventsHoldTimers() {
            final Npc cancelled = mock(Npc.class);
            final Npc kept = mock(Npc.class);

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                final TimerExecutor<String> timers = new TimerExecutor<>(_ -> {}, _ -> {});
                timers.addTimer("a", 60_000, cancelled, null);
                timers.addTimer("a", 60_000, kept, null);
                timers.addTimer("b", 60_000, cancelled, null);
                timers.cancelTimersOf(cancelled);
                return List.of(
                        timers.hasTimer("a", cancelled, null),
                        timers.hasTimer("b", cancelled, null),
                        timers.hasTimer("a", kept, null));
            });

            assertThat(actual).containsExactly(false, false, true);
        }
    }
}
