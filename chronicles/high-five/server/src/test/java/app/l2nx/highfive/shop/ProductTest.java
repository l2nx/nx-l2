/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.mechanics.buylist;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.xml.BuyListStockAggregate;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.taskmanagers.BuyListTaskManager;
import app.l2nx.highfive.util.StatSet;
import java.lang.reflect.Field;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ProductTest {
    private static final UUID STOCK_ID = AggregateIds.named(BuyListStockAggregate.TYPE);

    /** The singleton manager outlives a test; clear its scheduled restocks so no test sees another's. */
    @AfterEach
    void clearScheduledRestocks() throws ReflectiveOperationException {
        final Field products = BuyListTaskManager.class.getDeclaredField("products");
        products.setAccessible(true);
        final Map<?, ?> scheduled =
                (Map<?, ?>) products.get(WorldLoopExtension.callInPass(BuyListTaskManager::getInstance));
        WorldLoopExtension.runInPass(scheduled::clear);
    }

    @Nested
    class RestartRestockTask {

        @Test
        void restartRestockTask_shouldKeepStoredEndTime_whenRestockIsAhead(ManualGameClock clock) {
            // The template is only read on save, which a pending restock does not reach.
            final Product product = new Product(1, null, 10, 60, 5);
            final long expected = clock.wallMillis() + Duration.ofMinutes(30).toMillis();

            WorldLoopExtension.runInPass(() -> product.restartRestockTask(expected));

            final long actual = WorldLoopExtension.callInPass(
                    () -> BuyListTaskManager.getInstance().getRestockDelay(product));
            assertThat(actual).isEqualTo(expected);
        }
    }

    @Nested
    class StockChange {
        /** A product with limited stock, held by the registered stock aggregate. */
        private Product product() {
            return new Product(1, new EtcItem(new StatSet(Map.of("item_id", 1_060, "name", "Arrow"))), 10, 60, 5);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void stockChange_shouldLinkTheStockToTheMove_whenMadeInsideOne(Consumer<Product> change) {
            final Product product = product();

            final boolean actual = WorldLoopExtension.callInPass(() -> {
                WorldPartition.writeBehind().register(new BuyListStockAggregate(STOCK_ID, List.of()));
                WorldPartition.writeBehind().move(() -> {
                    WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                    change.accept(product);
                });
                return WorldPartition.writeBehind().isLinked(STOCK_ID);
            });

            assertThat(actual).isTrue();
        }

        static Stream<Named<Consumer<Product>>> changes() {
            return Stream.of(
                    Named.of("a sale", product -> product.decreaseCount(1)), Named.of("a restock", Product::restock));
        }
    }
}
