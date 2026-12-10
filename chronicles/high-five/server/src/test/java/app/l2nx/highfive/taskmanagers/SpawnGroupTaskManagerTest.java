/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.spawns.SpawnGroup;
import app.l2nx.highfive.entity.spawns.SpawnGroupEntry;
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
class SpawnGroupTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @Test
        void run_shouldSpawnEveryDueReplacement_whenASpawnQueuesAnother() {
            final SpawnGroupTaskManager manager = WorldLoopExtension.callInPass(SpawnGroupTaskManager::new);
            final SpawnGroup group = mock(SpawnGroup.class);
            final SpawnGroupEntry first = mock(SpawnGroupEntry.class);
            final SpawnGroupEntry second = mock(SpawnGroupEntry.class);
            final SpawnGroupEntry later = mock(SpawnGroupEntry.class);
            when(group.spawnUnits(first, 1)).thenAnswer(_ -> {
                manager.add(group, later, ClockBridge.gameMillis() + 60_000);
                return 1;
            });
            WorldLoopExtension.runInPass(() -> {
                manager.add(group, first, 0);
                manager.add(group, second, 0);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(group).spawnUnits(first, 1);
            verify(group).spawnUnits(second, 1);
            verify(group, never()).spawnUnits(later, 1);
        }

        @Test
        void run_shouldSpawnEachPendingReplacement_whenOneEntryHasSeveral() {
            final SpawnGroupTaskManager manager = WorldLoopExtension.callInPass(SpawnGroupTaskManager::new);
            final SpawnGroup group = mock(SpawnGroup.class);
            final SpawnGroupEntry entry = mock(SpawnGroupEntry.class);
            WorldLoopExtension.runInPass(() -> {
                manager.add(group, entry, 0);
                manager.add(group, entry, 0);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(group, times(2)).spawnUnits(entry, 1);
        }

        @Test
        void run_shouldSkipTheRest_whenASpawnClearsThePendingReplacements() {
            final SpawnGroupTaskManager manager = WorldLoopExtension.callInPass(SpawnGroupTaskManager::new);
            final SpawnGroup group = mock(SpawnGroup.class);
            final SpawnGroupEntry first = mock(SpawnGroupEntry.class);
            final SpawnGroupEntry second = mock(SpawnGroupEntry.class);
            when(group.spawnUnits(first, 1)).thenAnswer(_ -> {
                manager.clear();
                return 1;
            });
            WorldLoopExtension.runInPass(() -> {
                manager.add(group, first, 0);
                manager.add(group, second, 0);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(group, never()).spawnUnits(second, 1);
        }
    }
}
