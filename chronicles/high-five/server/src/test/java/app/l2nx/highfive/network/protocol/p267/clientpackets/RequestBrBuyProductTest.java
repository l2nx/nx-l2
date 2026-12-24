/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.holders.PrimeShopProductHolder;
import app.l2nx.highfive.data.xml.PrimeShopData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.ItemHolding;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PrimeShopManager;
import app.l2nx.highfive.mechanics.variables.AccountVariables;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.TransactionRecorder;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.PrimeShopTransactionRepository;
import app.l2nx.highfive.repository.item.model.PrimeShopTransaction;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GeneralConfig")
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestBrBuyProductTest {
    private static final int PRODUCT_ID = 1_080_001;
    private static final int ITEM_ID = 20_000_070;
    private static final int PAYMENT_ID = 20_000_071;
    private static final int POINTS = 1_000_000_000;

    private HeldItems items;
    private final UUID characterId = EntityIds.next();
    private final UUID accountId = EntityIds.next();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private Player player;
    private PlayerInventory inventory;
    private final GameClient client = mock(GameClient.class);
    private final PrimeShopProductHolder product = mock(PrimeShopProductHolder.class);
    private final PrimeShopTransactionRepository purchases = mock(PrimeShopTransactionRepository.class);
    private int paymentItem;

    @BeforeEach
    void customerOpensTheItemMall() {
        paymentItem = GeneralConfig.PRIME_SHOP_ITEM_ID;
        GeneralConfig.PRIME_SHOP_ITEM_ID = -1;
        items = new HeldItems();
        items.template(ITEM_ID, "is_stackable", true, "weight", 1);
        player = items.player(80, 80, 100_000);
        inventory = player.getInventory();
        new PrimeShopManager(
                purchases,
                new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)),
                new IdManager(items.registry()));

        when(product.getProductId()).thenReturn(PRODUCT_ID);
        when(product.getItemId()).thenReturn(ITEM_ID);
        when(product.getItemCount()).thenReturn(10);
        when(product.getPrice()).thenReturn(100);
        final PrimeShopData products = mock(PrimeShopData.class);
        when(products.getProduct(PRODUCT_ID)).thenReturn(product);
        bind(PrimeShopData.class, PrimeShopData::getInstance, products);
        final AccountVariables variables =
                WorldLoopExtension.callInPass(() -> new AccountVariables(accountId, Map.of()));
        when(client.getPlayer()).thenReturn(player);
        when(player.getObjectId()).thenReturn(items.registry().handleOf(characterId));
        when(player.getItemHolding()).thenReturn(new ItemHolding(() -> characterId, _ -> {}));
        when(player.getAccountId()).thenReturn(accountId);
        when(player.getAccountVariables()).thenReturn(variables);
        when(player.getGamePoints()).thenCallRealMethod();
        doCallRealMethod().when(player).setGamePoints(anyLong());
        WorldLoopExtension.runInPass(() -> player.setGamePoints(POINTS));
    }

    @AfterEach
    void closeTheItemMall() {
        bridges.forEach(MockedStatic::close);
        items.close();
        GeneralConfig.PRIME_SHOP_ITEM_ID = paymentItem;
    }

    @Nested
    class Run {
        @Test
        void run_shouldCommitThePointsTheItemsAndThePurchase_inOneTransaction() {
            final TransactionRecorder recorder = recordTransactions();

            buy(3);
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(recorder.events())
                    .containsExactly("begin", "items 30", "points " + (POINTS - 300), "purchase", "commit");
        }

        @Test
        void run_shouldCommitThePointsTheItemsAndThePurchaseAgain_whenTheCommitFailed() {
            final TransactionRecorder recorder = recordTransactions();
            recorder.failTheNextCommit();

            buy(3);
            WorldLoopExtension.passAfter(Duration.ZERO);
            assertThat(unsaved(accountId, characterId))
                    .as("unsaved after the failure")
                    .containsOnly(true);
            WorldLoopExtension.passAfter(Duration.ofSeconds(2));
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(recorder.events())
                    .containsExactly(
                            "begin",
                            "items 30",
                            "points " + (POINTS - 300),
                            "purchase",
                            "begin",
                            "items 30",
                            "points " + (POINTS - 300),
                            "purchase",
                            "commit");
            assertThat(unsaved(accountId, characterId))
                    .as("unsaved after the retry")
                    .containsOnly(false);
        }

        /** The points are kept as text in the database, and as the number that was set after that. */
        @ParameterizedTest(name = "read from the database: {0}")
        @ValueSource(booleans = {true, false})
        void run_shouldTakeThePrice_whenThePointsAreMoreThanAnIntHolds(boolean stored) {
            final long points = 3_000_000_000L;
            if (stored) {
                final AccountVariables variables = WorldLoopExtension.callInPass(
                        () -> new AccountVariables(accountId, Map.of("PRIME_POINTS", String.valueOf(points))));
                when(player.getAccountVariables()).thenReturn(variables);
            } else {
                WorldLoopExtension.runInPass(() -> player.setGamePoints(points));
            }

            buy(3);

            assertThat(held(ITEM_ID)).isEqualTo(30);
            assertThat(WorldLoopExtension.<Long>callInPass(player::getGamePoints))
                    .isEqualTo(points - 300);
        }

        @Test
        void run_shouldRefuse_whenThePriceOfAllPiecesExceedsThePoints() {
            when(product.getPrice()).thenReturn(50_000_000);

            buy(99);

            verifyNothingBought();
        }

        @Test
        void run_shouldRefuse_whenTheWeightOfAllPiecesExceedsTheLoad() {
            items.template(ITEM_ID, "is_stackable", true, "weight", 120);
            when(product.getItemCount()).thenReturn(1_000_000);

            buy(99);

            verifyNothingBought();
        }

        @Test
        void run_shouldTakeThePaymentItem_whenTheShopHasOne() {
            GeneralConfig.PRIME_SHOP_ITEM_ID = PAYMENT_ID;
            final EtcItem payment = items.template(PAYMENT_ID, "is_stackable", true);
            WorldLoopExtension.runInPass(() -> items.hold(inventory, payment, 350));

            buy(3);

            assertThat(held(PAYMENT_ID)).isEqualTo(50);
            assertThat(held(ITEM_ID)).isEqualTo(30);
            assertThat(WorldLoopExtension.callInPass(player::getGamePoints)).isEqualTo(POINTS);
        }

        private void verifyNothingBought() {
            assertThat(held(ITEM_ID)).isZero();
            verifyNoInteractions(purchases);
            assertThat(WorldLoopExtension.callInPass(player::getGamePoints)).isEqualTo(POINTS);
        }
    }

    private long held(int itemId) {
        return WorldLoopExtension.<Long>callInPass(() -> inventory.getInventoryItemCount(itemId, -1));
    }

    private TransactionRecorder recordTransactions() {
        final TransactionRecorder recorder = TransactionRecorder.install();
        doAnswer(_ -> {
                    recorder.record("purchase");
                    return null;
                })
                .when(purchases)
                .insert(any(PrimeShopTransaction.class));
        recorder.register(accountId, "points", player::getGamePoints);
        recorder.register(characterId, "items", () -> inventory.getInventoryItemCount(ITEM_ID, -1));
        return recorder;
    }

    private static List<Boolean> unsaved(UUID... ids) {
        return WorldLoopExtension.callInPass(() -> Stream.of(ids)
                .map(WorldPartition.writeBehind()::hasUnsavedChanges)
                .toList());
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void buy(int count) {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(PRODUCT_ID).writeIntLE(count);
        final RequestBrBuyProduct packet = new RequestBrBuyProduct();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        WorldLoopExtension.runInPass(packet::run);
    }
}
