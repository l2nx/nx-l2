/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.holders.PrimeShopProductHolder;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.data.xml.PrimeShopData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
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
import java.time.Clock;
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

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final UUID characterId = EntityIds.next();
    private final UUID accountId = EntityIds.next();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final GameClient client = mock(GameClient.class);
    private final PrimeShopProductHolder product = mock(PrimeShopProductHolder.class);
    private final PrimeShopTransactionRepository purchases = mock(PrimeShopTransactionRepository.class);
    private int paymentItem;
    private long itemsHeld;

    @BeforeEach
    void customerOpensTheItemMall() {
        paymentItem = GeneralConfig.PRIME_SHOP_ITEM_ID;
        GeneralConfig.PRIME_SHOP_ITEM_ID = -1;
        new PrimeShopManager(
                purchases, new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)), new IdManager(registry));

        when(product.getProductId()).thenReturn(PRODUCT_ID);
        when(product.getItemId()).thenReturn(ITEM_ID);
        when(product.getItemCount()).thenReturn(10);
        when(product.getPrice()).thenReturn(100);
        final PrimeShopData products = mock(PrimeShopData.class);
        when(products.getProduct(PRODUCT_ID)).thenReturn(product);
        bind(PrimeShopData.class, PrimeShopData::getInstance, products);
        final ItemTemplate template = mock(ItemTemplate.class);
        when(template.isStackable()).thenReturn(true);
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(ITEM_ID)).thenReturn(template);
        bind(ItemData.class, ItemData::getInstance, items);

        final AccountVariables variables =
                WorldLoopExtension.callInPass(() -> new AccountVariables(accountId, Map.of()));
        when(client.getPlayer()).thenReturn(player);
        when(player.getObjectId()).thenReturn(registry.handleOf(characterId));
        when(player.getAccountId()).thenReturn(accountId);
        when(player.getAccountVariables()).thenReturn(variables);
        when(player.getInventory()).thenReturn(inventory);
        when(inventory.validateCapacity(anyLong())).thenReturn(true);
        when(inventory.validateWeight(anyLong())).thenReturn(true);
        when(player.getGamePoints()).thenCallRealMethod();
        doCallRealMethod().when(player).setGamePoints(anyLong());
        when(player.addItem(any(), eq(ITEM_ID), anyLong(), any(), anyBoolean())).thenAnswer(call -> {
            // The inventory joins the running move with its holder.
            WorldPartition.writeBehind().join(characterId);
            itemsHeld += call.<Long>getArgument(2);
            return null;
        });
        WorldLoopExtension.runInPass(() -> player.setGamePoints(POINTS));
    }

    @AfterEach
    void closeTheItemMall() {
        bridges.forEach(MockedStatic::close);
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
                    .containsExactly("begin", "points " + (POINTS - 300), "items 30", "purchase", "commit");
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
                            "points " + (POINTS - 300),
                            "items 30",
                            "purchase",
                            "begin",
                            "points " + (POINTS - 300),
                            "items 30",
                            "purchase",
                            "commit");
            assertThat(unsaved(accountId, characterId))
                    .as("unsaved after the retry")
                    .containsOnly(false);
        }

        @Test
        void run_shouldRefuse_whenThePriceOfAllPiecesExceedsThePoints() {
            when(product.getPrice()).thenReturn(50_000_000);

            buy(99);

            verifyNothingBought();
        }

        @Test
        void run_shouldRefuse_whenTheWeightOfAllPiecesExceedsTheLoad() {
            when(product.getItemWeight()).thenReturn(120);
            when(product.getItemCount()).thenReturn(1_000_000);
            when(inventory.validateWeight(11_880_000_000L)).thenReturn(false);

            buy(99);

            verifyNothingBought();
        }

        @Test
        void run_shouldGiveNothing_whenThePaymentItemWasNotTaken() {
            GeneralConfig.PRIME_SHOP_ITEM_ID = PAYMENT_ID;
            when(inventory.getInventoryItemCount(PAYMENT_ID, -1)).thenReturn(300L);

            buy(3);

            verify(inventory).destroyItemByItemId(eq(ItemProcessType.FEE), eq(PAYMENT_ID), eq(300L), any(), any());
            verifyNothingBought();
        }

        private void verifyNothingBought() {
            verify(player, never()).addItem(any(), anyInt(), anyLong(), any(), anyBoolean());
            verifyNoInteractions(purchases);
            assertThat(WorldLoopExtension.callInPass(player::getGamePoints)).isEqualTo(POINTS);
        }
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
        recorder.register(characterId, "items", () -> itemsHeld);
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
