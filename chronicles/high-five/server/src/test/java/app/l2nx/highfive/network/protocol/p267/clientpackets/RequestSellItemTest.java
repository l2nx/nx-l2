/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.ints.IntList;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GeneralConfig")
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class RequestSellItemTest {
    private static final int LIST_ID = 1;
    private static final int ARROW_ID = 20_000_050;
    private static final int RING_ID = 20_000_051;

    private final GameClient client = mock(GameClient.class);
    private final boolean allowRefund = GeneralConfig.ALLOW_REFUND;
    private final long maxAdena = PlayerConfig.MAX_ADENA;
    private final int maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
    private HeldItems items;
    private EtcItem adena;
    private EtcItem arrows;
    private EtcItem ring;
    private Player player;
    private PlayerInventory inventory;
    private MockedStatic<BuyListData> buyLists;

    @BeforeEach
    void setUp() {
        GeneralConfig.ALLOW_REFUND = true;
        PlayerConfig.MAX_ADENA = 1_000_000;
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
        items = new HeldItems();
        adena = items.template(Inventory.ADENA_ID, "is_stackable", true);
        arrows = items.template(ARROW_ID, "is_stackable", true, "price", 100);
        ring = items.template(RING_ID, "price", 1000);
        player = items.player(80, 80, 1000);
        inventory = player.getInventory();
        when(player.isGM()).thenReturn(true);
        when(player.hasRefund()).thenReturn(true);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);

        final BuyListData data = mock(BuyListData.class);
        when(data.getBuyList(LIST_ID)).thenReturn(mock(BuyListHolder.class));
        buyLists = mockStatic(BuyListData.class);
        buyLists.when(BuyListData::getInstance).thenReturn(data);
    }

    @AfterEach
    void tearDown() {
        WorldLoopExtension.runInPass(items::forgetTheItems);
        buyLists.close();
        items.close();
        GeneralConfig.ALLOW_REFUND = allowRefund;
        PlayerConfig.MAX_ADENA = maxAdena;
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    @Nested
    class Sell {
        @ParameterizedTest(name = "refund {0}")
        @ValueSource(booleans = {true, false})
        void sell_shouldPayThePriceAndTakeTheItem(boolean refund) {
            GeneralConfig.ALLOW_REFUND = refund;

            WorldLoopExtension.runInPass(() -> {
                final Item stack = items.hold(inventory, arrows, 10);
                sell(stack, 4);

                assertThat(stack.getCount()).isEqualTo(6);
                assertThat(inventory.getAdena()).isEqualTo(200);
                assertThat(player.getRefund().getSize()).isEqualTo(refund ? 1 : 0);
            });
        }

        @Test
        void sell_shouldWork_whenTheBagIsFullAndHoldsNoAdena() {
            when(player.getInventoryLimit()).thenReturn(1);

            WorldLoopExtension.runInPass(() -> {
                sell(items.hold(inventory, arrows, 10), 4);
                assertThat(inventory.getAdena()).isEqualTo(200);
            });
        }

        @Test
        void sell_shouldSellNothing_whenThePriceOfAllWouldPassTheAdenaLimit() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 999_400);
                final Item stack = items.hold(inventory, arrows, 10);
                final Item sold = items.hold(inventory, ring, 1);
                sell(stack, 4, sold, 1);

                assertThat(stack.getCount()).isEqualTo(10);
                assertThat(inventory.getItemByItemId(RING_ID)).isSameAs(sold);
                assertThat(inventory.getAdena()).isEqualTo(999_400);
            });

            verify(player.getPort()).emit(MessageShown.of(MessageKey.YOU_HAVE_EXCEEDED_YOUR_OUT_OF_POCKET_ADENA_LIMIT));
        }

        @Test
        void sell_shouldSellNothing_whenAMailInFlightReservedOneOfTheItems() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = items.hold(inventory, arrows, 10);
                final Item sold = items.hold(inventory, ring, 1);
                final IntList handle = IntList.of(stack.getObjectId());
                WorldPartition.pendingItems().reserve(handle);
                try {
                    sell(sold, 1, stack, 4);
                } finally {
                    WorldPartition.pendingItems().release(handle);
                }

                assertThat(stack.getCount()).isEqualTo(10);
                assertThat(inventory.getItemByItemId(RING_ID)).isSameAs(sold);
                assertThat(inventory.getAdena()).isZero();
            });
        }
    }

    @Nested
    class BuyBack {
        /** The refund keeps the twelve sold last, in the order of the sale. */
        @Test
        void refund_shouldForgetWhatWasSoldFirst() {
            WorldLoopExtension.runInPass(() -> {
                final Item last = items.hold(inventory, ring, 1);
                for (int id = RING_ID + 1; id <= RING_ID + 11; id++) {
                    sell(items.hold(inventory, items.template(id, "is_stackable", true), 1), 1);
                }
                sell(items.hold(inventory, arrows, 1), 1, last, 1);

                assertThat(player.getRefund().getItems()).hasSize(12).endsWith(last);
                assertThat(player.getRefund().getItemByItemId(RING_ID + 1)).isNull();
            });
        }

        @Test
        void refund_shouldGiveBackTheItemThatWasSold_forItsPrice() {
            WorldLoopExtension.runInPass(() -> {
                final Item sold = items.hold(inventory, ring, 1);
                sold.setEnchantLevel(5);
                items.hold(inventory, adena, 100);
                sell(sold, 1);
                assertThat(inventory.getItemByItemId(RING_ID)).isNull();

                buyBack(0);

                assertThat(inventory.getItemByItemId(RING_ID)).isSameAs(sold);
                assertThat(sold.getEnchantLevel()).isEqualTo(5);
                assertThat(inventory.getAdena()).isEqualTo(100);
                assertThat(player.getRefund().getSize()).isZero();
            });
        }

        @Test
        void refund_shouldTakeNoAdena_whenTheBagIsFull() {
            WorldLoopExtension.runInPass(() -> {
                sell(items.hold(inventory, ring, 1), 1);
                items.hold(inventory, adena, 100);
                when(player.getInventoryLimit()).thenReturn(1);

                buyBack(0);

                assertThat(inventory.getAdena()).isEqualTo(600);
                assertThat(player.getRefund().getSize()).isEqualTo(1);
            });

            verify(player.getPort()).emit(MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
        }
    }

    private void sell(Item item, long count) {
        run(new RequestSellItem(), line(list(1), item, count));
    }

    private void sell(Item item, long count, Item another, long anotherCount) {
        run(new RequestSellItem(), line(line(list(2), item, count), another, anotherCount));
    }

    private void buyBack(int index) {
        run(new RequestRefundItem(), list(1).writeIntLE(index));
    }

    private static ByteBuf list(int lines) {
        return Unpooled.buffer().writeIntLE(LIST_ID).writeIntLE(lines);
    }

    private static ByteBuf line(ByteBuf frame, Item item, long count) {
        return frame.writeIntLE(item.getObjectId()).writeIntLE(item.getId()).writeLongLE(count);
    }

    private void run(ClientPacket packet, ByteBuf frame) {
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
