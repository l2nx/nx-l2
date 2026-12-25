/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.shop.repository.PrimeShopTransaction;
import app.l2nx.highfive.shop.repository.PrimeShopTransactionRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.PlatformTransactionManager;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PrimeShopManagerTest {
    private final PrimeShopTransactionRepository repository = mock(PrimeShopTransactionRepository.class);
    private final List<Runnable> executor = new ArrayList<>();
    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final UUID characterId = EntityIds.next();
    private final int character = registry.handleOf(characterId);
    private final PrimeShopManager manager = new PrimeShopManager(
            repository, new BackgroundQueries(executor::add, mock(TaskScheduler.class)), new IdManager(registry));

    @BeforeEach
    void writeOnTheExecutor() {
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                mock(JdbcTemplate.class),
                mock(PlatformTransactionManager.class),
                executor::add,
                new SimpleMeterRegistry()));
    }

    @Nested
    class RecordPurchase {
        @Test
        void recordPurchase_shouldInsertThePurchaseOfTheCharacterOffTheLoop() {
            WorldLoopExtension.runInPass(() -> manager.recordPurchase(character, 10_001, 2));

            verifyNoInteractions(repository);
            WorldLoopExtension.drain(executor);
            final ArgumentCaptor<PrimeShopTransaction> row = ArgumentCaptor.captor();
            verify(repository).insert(row.capture());
            assertThat(row.getValue().characterId()).isEqualTo(characterId);
            assertThat(row.getValue().productId()).isEqualTo(10_001);
            assertThat(row.getValue().quantity()).isEqualTo(2);
        }

        @Test
        void recordPurchase_shouldInsertTheSameRowAgainAfterAPause_andHoldTheReadsUntilStored_whenTheInsertFails() {
            doThrow(new QueryTimeoutException("statement timeout"))
                    .doNothing()
                    .when(repository)
                    .insert(any(PrimeShopTransaction.class));
            final List<Integer> read = new ArrayList<>();
            when(repository.findProductIds(character)).thenReturn(List.of(10_001));

            WorldLoopExtension.runInPass(() -> {
                manager.recordPurchase(character, 10_001, 1);
                manager.findPurchasedProductIds(character, read::addAll);
            });
            WorldLoopExtension.drain(executor);
            assertThat(read)
                    .as("the read waits while the purchase is not stored")
                    .isEmpty();
            // The handle may be gone by the retry: the row keeps the character it named at the purchase.
            registry.release(character);
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            WorldLoopExtension.drain(executor);

            final ArgumentCaptor<PrimeShopTransaction> rows = ArgumentCaptor.captor();
            verify(repository, times(2)).insert(rows.capture());
            assertThat(rows.getAllValues()).as("the retry writes the same row").containsOnly(rows.getValue());
            assertThat(rows.getValue().characterId()).isEqualTo(characterId);
            assertThat(read).containsExactly(10_001);
        }

        @Test
        void recordPurchase_shouldHoldTheReadsUntilEveryPurchaseIsStored_whenTheCharacterBuysTwice() {
            final List<Integer> read = new ArrayList<>();
            when(repository.findProductIds(character)).thenReturn(List.of(10_002, 10_001));
            WorldLoopExtension.runInPass(() -> manager.recordPurchase(character, 10_001, 1));
            WorldLoopExtension.runInPass(() -> {
                manager.recordPurchase(character, 10_002, 1);
                manager.findPurchasedProductIds(character, read::addAll);
            });

            executor.removeFirst().run();
            WorldLoopExtension.passAfter(Duration.ZERO);
            assertThat(read).as("the second purchase is not stored yet").isEmpty();
            WorldLoopExtension.drain(executor);

            assertThat(read).containsExactly(10_002, 10_001);
        }
    }

    @Nested
    class FindPurchasedProductIds {
        @Test
        void findPurchasedProductIds_shouldAnswerOnTheLoopWithTheRowsReadOffIt() {
            when(repository.findProductIds(character)).thenReturn(List.of(10_002, 10_001));
            final List<Integer> actual = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> manager.findPurchasedProductIds(character, actual::addAll));
            verifyNoInteractions(repository);
            WorldLoopExtension.drain(executor);

            assertThat(actual).containsExactly(10_002, 10_001);
        }

        @Test
        void findPurchasedProductIds_shouldReadAfterThePurchaseRecordedBefore() {
            final List<String> order = new ArrayList<>();
            doAnswer(call -> order.add("insert")).when(repository).insert(any(PrimeShopTransaction.class));
            when(repository.findProductIds(character)).thenAnswer(call -> {
                order.add("read");
                return List.of(10_001);
            });

            WorldLoopExtension.runInPass(() -> {
                manager.recordPurchase(character, 10_001, 1);
                manager.findPurchasedProductIds(character, productIds -> {});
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
