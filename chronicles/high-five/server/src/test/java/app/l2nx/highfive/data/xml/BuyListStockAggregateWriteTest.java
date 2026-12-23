/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.BuylistStockRepository;
import app.l2nx.highfive.taskmanagers.BuyListTaskManager;
import app.l2nx.highfive.util.StatSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/**
 * The limited stock of the buy lists: what memory holds after a change is what the database holds after a save. It
 * sits in the buy lists' package, since the datapack parse is not part of what it pins.
 */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class BuyListStockAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID STOCK_ID = AggregateIds.named(BuyListStockAggregate.TYPE);
    private static final int LIST_ID = 9_001;
    private static final int STORED_ITEM = 1_060;
    private static final int FRESH_ITEM = 1_061;

    private final BuylistStockRepository stockRows = DATA.repository(BuylistStockRepository.class);
    private final BuyListData buyLists = new BuyListData(stockRows, DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private Product stored;
    private Product fresh;

    @BeforeEach
    void storeStock() {
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM buylist_stocks").update();
        final Instant restock = WorldLoopExtension.WALL_START.plus(Duration.ofHours(1));
        JDBC.sql("""
            INSERT INTO buylist_stocks (buylist_id, item_template_id, stock_count, restocks_at) VALUES (?, ?, 3, ?)\
            """)
                .params(LIST_ID, STORED_ITEM, restock.atOffset(ZoneOffset.UTC))
                .update();
        WorldLoopExtension.runInPass(() -> {
            final BuyListHolder list = new BuyListHolder(LIST_ID);
            stored = new Product(LIST_ID, template(STORED_ITEM), 10, 60, 5);
            fresh = new Product(LIST_ID, template(FRESH_ITEM), 10, 60, 5);
            list.addProduct(stored);
            list.addProduct(fresh);
            list.addProduct(new Product(LIST_ID, template(1_062), 10, 0, -1));
            buyLists.restoreStock(new BuyLists(Map.of(LIST_ID, list), List.of(stored, fresh)));
        });
    }

    @AfterEach
    void clearRestocks() {
        WorldLoopExtension.runInPass(() -> BuyListTaskManager.getInstance().clear());
    }

    private static EtcItem template(int itemId) {
        return new EtcItem(new StatSet(Map.of("item_id", itemId, "name", "Arrow")));
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(STOCK_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheStockAsMemoryHoldsIt(Consumer<BuyListStockAggregateWriteTest> change) {
            WorldLoopExtension.runInPass(() -> change.accept(BuyListStockAggregateWriteTest.this));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(stockRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(buyLists::stockRows));
        }

        static Stream<Named<Consumer<BuyListStockAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of("insert: the first sale of a product", t -> t.fresh.decreaseCount(2)),
                    Named.of("update: another sale", t -> t.stored.decreaseCount(1)),
                    Named.of("update: a restock", t -> t.stored.restock()));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(STOCK_ID));

            assertThat(actual).isFalse();
        }
    }
}
