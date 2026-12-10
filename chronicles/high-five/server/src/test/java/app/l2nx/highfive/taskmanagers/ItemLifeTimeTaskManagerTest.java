/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.item.instance.Item;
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
class ItemLifeTimeTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @Test
        void run_shouldSkipAnItem_whenAnEarlierEndOfLifeRemovesIt() {
            final ItemLifeTimeTaskManager manager = WorldLoopExtension.callInPass(ItemLifeTimeTaskManager::new);
            final Item first = mock(Item.class);
            final Item second = mock(Item.class);
            doAnswer(_ -> {
                        manager.remove(second);
                        return null;
                    })
                    .when(first)
                    .endOfLife();
            WorldLoopExtension.runInPass(() -> {
                manager.add(first, 0);
                manager.add(second, 0);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(first).endOfLife();
            verify(second, never()).endOfLife();
        }
    }
}
