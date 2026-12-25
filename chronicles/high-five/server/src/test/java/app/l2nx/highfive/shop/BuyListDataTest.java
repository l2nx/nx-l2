/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.BuylistStockRepository;
import app.l2nx.highfive.taskmanagers.BuyListTaskManager;
import app.l2nx.highfive.util.StatSet;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class BuyListDataTest {
    private static final int LIST_ID = 9_001;
    private static final int ITEM_ID = 1_060;

    @TempDir
    Path dir;

    private final BuyListData buyLists =
            new BuyListData(mock(BuylistStockRepository.class), mock(JdbcAggregateOperations.class)) {
                @Override
                BuyListReader reader(boolean refusesBadFiles) {
                    return new BuyListReader(refusesBadFiles) {
                        @Override
                        public boolean parseDatapackDirectory(String path, boolean recursive) {
                            return parseDirectory(dir.toFile(), recursive, 1);
                        }
                    };
                }
            };

    /** The singleton manager outlives a test. */
    @AfterEach
    void clearRestocks() {
        WorldLoopExtension.runInPass(() -> BuyListTaskManager.getInstance().clear());
    }

    @Nested
    class Load {
        @Test
        void load_shouldKeepTheStockLeftAndTheRestockTime_whenTheListsAreReloaded() throws IOException {
            storeList();
            final ItemData items = mock(ItemData.class);
            when(items.getTemplate(ITEM_ID))
                    .thenReturn(new EtcItem(new StatSet(Map.of("item_id", ITEM_ID, "name", "Arrow"))));

            try (MockedStatic<ItemData> itemData = mockStatic(ItemData.class)) {
                itemData.when(ItemData::getInstance).thenReturn(items);
                final Product sold = WorldLoopExtension.callInPass(() -> {
                    buyLists.load();
                    buyLists.restoreStock();
                    product().decreaseCount(3);
                    return product();
                });
                final List<Long> expected = stockOf(sold);
                // A restock counted from the reload would end later than the one the sale started.
                WorldLoopExtension.passAfter(Duration.ofMinutes(10));

                WorldLoopExtension.runInPass(buyLists::load);
                final Product reloaded = WorldLoopExtension.callInPass(BuyListDataTest.this::product);

                assertThat(reloaded).isNotSameAs(sold);
                assertThat(stockOf(reloaded)).isEqualTo(expected).startsWith(2L);
            }
        }
    }

    @Nested
    class Read {
        /** At the start such a file is skipped, and its shop would be gone. */
        @ParameterizedTest(name = "{0}")
        @ValueSource(strings = {"<list><item", "<list><item id=\"arrow\" /></list>"})
        void read_shouldNameTheFile_whenOneOfThemIsBad(String content) throws IOException {
            Files.writeString(dir.resolve("9002.xml"), content);

            assertThatThrownBy(buyLists::read).hasMessageContaining("9002.xml");
        }
    }

    private Product product() {
        return buyLists.getBuyList(LIST_ID).getProductByItemId(ITEM_ID);
    }

    /** The count left and the restock time. */
    private static List<Long> stockOf(Product product) {
        return WorldLoopExtension.callInPass(() ->
                List.of(product.getCount(), BuyListTaskManager.getInstance().getRestockDelay(product)));
    }

    private void storeList() throws IOException {
        final String schema = new File("data/xsd/buylist.xsd").toURI().toString();
        Files.writeString(dir.resolve(LIST_ID + ".xml"), """
            <?xml version="1.0" encoding="UTF-8"?>
            <list xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:noNamespaceSchemaLocation="%s">
                <item id="%d" price="10" count="5" restock_delay="60" />
            </list>
            """.formatted(schema, ITEM_ID));
    }
}
