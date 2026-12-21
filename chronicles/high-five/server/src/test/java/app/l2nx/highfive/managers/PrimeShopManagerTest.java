/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.PrimeShopTransactionRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PrimeShopManagerTest {
    private static final int CHARACTER = 268_435_456;

    private final PrimeShopTransactionRepository repository = mock(PrimeShopTransactionRepository.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final PrimeShopManager manager =
            new PrimeShopManager(repository, new BackgroundQueries(executor::add, mock(TaskScheduler.class)));

    @Nested
    class RecordPurchase {
        @Test
        void recordPurchase_shouldInsertOffTheLoop() {
            WorldLoopExtension.runInPass(() -> manager.recordPurchase(CHARACTER, 10_001, 2));

            verifyNoInteractions(repository);
            WorldLoopExtension.drain(executor);
            verify(repository).insert(eq(CHARACTER), eq(10_001), eq(2), any(Instant.class));
        }
    }

    @Nested
    class FindPurchasedProductIds {
        @Test
        void findPurchasedProductIds_shouldAnswerOnTheLoopWithTheRowsReadOffIt() {
            when(repository.findProductIds(CHARACTER)).thenReturn(List.of(10_002, 10_001));
            final List<Integer> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> manager.findPurchasedProductIds(CHARACTER, actual::addAll));
            verifyNoInteractions(repository);
            WorldLoopExtension.drain(executor);

            assertThat(actual).containsExactly(10_002, 10_001);
        }

        @Test
        void findPurchasedProductIds_shouldReadAfterThePurchaseRecordedBefore() {
            final List<String> order = new ArrayList<>();
            doAnswer(call -> order.add("insert"))
                    .when(repository)
                    .insert(eq(CHARACTER), eq(10_001), eq(1), any(Instant.class));
            when(repository.findProductIds(CHARACTER)).thenAnswer(call -> {
                order.add("read");
                return List.of(10_001);
            });

            WorldLoopExtension.runInPass(() -> {
                manager.recordPurchase(CHARACTER, 10_001, 1);
                manager.findPurchasedProductIds(CHARACTER, productIds -> {});
            });
            final int queuedWithTheInsert = executor.size();
            WorldLoopExtension.drain(executor);

            assertThat(queuedWithTheInsert)
                    .as("the read waits while the insert is in flight")
                    .isEqualTo(1);
            assertThat(order).containsExactly("insert", "read");
        }
    }
}
