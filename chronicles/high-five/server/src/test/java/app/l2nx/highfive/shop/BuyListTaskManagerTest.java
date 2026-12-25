/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;

@Execution(ExecutionMode.SAME_THREAD)
@ExtendWith(ClockBridgeExtension.class)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class BuyListTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class ProductTask {
        @Test
        void run_shouldRestockEachExpiredProductOnceInAddOrder_whenTheSavesRun() {
            final BuyListTaskManager manager = WorldLoopExtension.callInPass(BuyListTaskManager::new);
            final Product first = mock(Product.class);
            final Product pending = mock(Product.class);
            final Product second = mock(Product.class);
            WorldLoopExtension.runInPass(() -> {
                manager.add(first, 0);
                manager.add(pending, ClockBridge.wallMillis() + 60_000);
                manager.add(second, 0);
            });
            WorldLoopExtension.runInPass(() -> manager.new BuyListProductTask().run());

            WorldLoopExtension.runInPass(() -> {
                manager.new BuyListSaveTask().run();
                manager.new BuyListSaveTask().run();
                manager.new BuyListSaveTask().run();
            });

            final InOrder order = inOrder(first, second);
            order.verify(first).restock();
            order.verify(second).restock();
            verify(pending, never()).restock();
        }
    }
}
