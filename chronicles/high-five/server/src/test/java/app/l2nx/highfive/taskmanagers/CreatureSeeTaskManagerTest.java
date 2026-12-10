/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.entity.actor.Creature;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CreatureSeeTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @Test
        void run_shouldSkipACreature_whenAnEarlierUpdateRemovesIt() {
            final CreatureSeeTaskManager manager = WorldLoopExtension.callInPass(CreatureSeeTaskManager::new);
            final Creature first = mock(Creature.class);
            final Creature second = mock(Creature.class);
            doAnswer(_ -> {
                        manager.remove(second);
                        return null;
                    })
                    .when(first)
                    .updateSeenCreatures();
            WorldLoopExtension.runInPass(() -> {
                manager.add(first);
                manager.add(second);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(first).updateSeenCreatures();
            verify(second, never()).updateSeenCreatures();
        }
    }
}
