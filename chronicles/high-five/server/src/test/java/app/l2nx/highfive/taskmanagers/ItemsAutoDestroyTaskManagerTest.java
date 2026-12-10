/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemLocation;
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
class ItemsAutoDestroyTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @Test
        void run_shouldDestroyEveryExpiredItem_whenADestroyDropsAnother() {
            final ItemsAutoDestroyTaskManager manager = WorldLoopExtension.callInPass(ItemsAutoDestroyTaskManager::new);
            final Item first = droppedLongAgo();
            final Item second = droppedLongAgo();
            final Item dropped = droppedLongAgo();
            when(first.decayMe()).thenAnswer(_ -> {
                manager.addItem(dropped);
                return true;
            });
            WorldLoopExtension.runInPass(() -> {
                manager.addItem(first);
                manager.addItem(second);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(first).decayMe();
            verify(second).decayMe();
            verify(dropped, never()).decayMe();

            WorldLoopExtension.runInPass(manager::run);

            verify(dropped).decayMe();
        }
    }

    // A mock keeps its drop time, so addItem does not reset it.
    private static Item droppedLongAgo() {
        final Item item = mock(Item.class);
        final ItemTemplate template = mock(ItemTemplate.class);
        when(template.getAutoDestroyTime()).thenReturn(1000);
        when(item.getTemplate()).thenReturn(template);
        when(item.getDropTime()).thenReturn(1L);
        when(item.getItemLocation()).thenReturn(ItemLocation.VOID);
        return item;
    }
}
