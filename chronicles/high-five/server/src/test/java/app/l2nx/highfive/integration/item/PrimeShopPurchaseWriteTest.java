/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.item;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PrimeShopManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.PrimeShopTransactionRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.DefaultTransactionStatus;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PrimeShopPurchaseWriteTest extends RepositoryTest {
    private final UUID characterId = insertCharacter();
    private final int character = registry.handleOf(characterId);
    private final LosingAnswers transactions = new LosingAnswers(DATA_SOURCE);
    private final PrimeShopManager manager = new PrimeShopManager(
            new PrimeShopTransactionRepository(JDBC, registry),
            new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)),
            new IdManager(registry));

    @BeforeEach
    void writeToTheDatabase() {
        WorldLoopExtension.installWriteBehind(
                new AggregateWriter(JDBC_TEMPLATE, transactions, Runnable::run, new SimpleMeterRegistry()));
    }

    @Nested
    class RecordPurchase {
        @Test
        void recordPurchase_shouldStoreThePurchaseOnce_whenTheAnswerOfItsCommitWasLost() {
            final List<Integer> read = new ArrayList<>();
            transactions.answersToLose = 1;

            WorldLoopExtension.runInPass(() -> {
                manager.recordPurchase(character, 10_001, 2);
                manager.findPurchasedProductIds(character, read::addAll);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);
            assertThat(storedProducts()).as("committed, the answer lost").containsExactly(10_001);
            assertThat(read).as("the read waits for a known outcome").isEmpty();
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(transactions.commits).isEqualTo(2);
            assertThat(storedProducts()).containsExactly(10_001);
            // The read starts once the outcome is known and answers on the pass after.
            WorldLoopExtension.passAfter(Duration.ZERO);
            assertThat(read).containsExactly(10_001);
        }

        @Test
        void recordPurchase_shouldStoreEveryPurchase_whenOneSaveHoldsTwoOfTheSameProduct() {
            WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind().move(() -> {
                manager.recordPurchase(character, 10_001, 1);
                manager.recordPurchase(character, 10_001, 1);
            }));
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(transactions.commits).isEqualTo(1);
            assertThat(storedProducts()).containsExactly(10_001, 10_001);
        }
    }

    private List<Integer> storedProducts() {
        return JDBC.sql("SELECT product_id FROM prime_shop_transactions WHERE character_id = ?")
                .param(characterId)
                .query(Integer.class)
                .list();
    }

    /** Commits, and for the first commits reports a failure all the same. */
    private static final class LosingAnswers extends DataSourceTransactionManager {
        private int answersToLose;
        private int commits;

        private LosingAnswers(DataSource dataSource) {
            super(dataSource);
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            super.doCommit(status);
            commits++;
            if (answersToLose > 0) {
                answersToLose--;
                throw new TransactionSystemException("connection lost after the commit");
            }
        }
    }
}
