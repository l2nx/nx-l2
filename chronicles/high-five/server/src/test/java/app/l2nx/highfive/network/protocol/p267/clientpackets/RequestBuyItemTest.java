/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.MerchantPriceConfigTable.MerchantPriceConfig;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class RequestBuyItemTest {
    private static final int LIST_ID = 1;
    private static final int ANOTHER_LIST_ID = 2;
    private static final int ARROW_ID = 20_000_050;
    private static final int MERCHANT = 268_439_081;

    private HeldItems items;
    private Player player;
    private PlayerInventory inventory;
    private EtcItem adena;
    private final Merchant merchant = mock(Merchant.class);
    private final GameClient client = mock(GameClient.class);
    private final Castle castle = mock(Castle.class);
    private final Product product = mock(Product.class);
    private MockedStatic<BuyListData> buyLists;
    private boolean taxed = true;
    private long maxAdena;
    private int maxItemsInPacket;

    @BeforeEach
    void playerFacesATaxedMerchant() {
        items = new HeldItems();
        player = items.player(80, 80, 1000);
        inventory = player.getInventory();
        adena = items.adena();
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);

        final MerchantPriceConfig prices = mock(MerchantPriceConfig.class);
        when(prices.getCastleTaxRate()).thenReturn(0.1);
        when(merchant.getMpc()).thenReturn(prices);
        when(merchant.getCastle()).thenReturn(castle);
        when(merchant.getObjectId()).thenReturn(MERCHANT);
        when(merchant.canInteract(player)).thenReturn(true);
        doCallRealMethod().when(merchant).showBuyWindow(any(), anyInt(), anyBoolean());

        sells(items.template(ARROW_ID, "is_stackable", true));
        when(product.getItemId()).thenReturn(ARROW_ID);
        when(product.getPrice()).thenReturn(100L);
        final BuyListHolder list = mock(BuyListHolder.class);
        when(list.isNpcAllowed(anyInt())).thenReturn(true);
        when(list.getProductByItemId(ARROW_ID)).thenReturn(product);
        final BuyListData data = mock(BuyListData.class);
        when(data.getBuyList(anyInt())).thenReturn(list);
        buyLists = mockStatic(BuyListData.class);
        buyLists.when(BuyListData::getInstance).thenReturn(data);

        maxAdena = PlayerConfig.MAX_ADENA;
        maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
        PlayerConfig.MAX_ADENA = 1_000_000;
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
    }

    @AfterEach
    void tearDown() {
        buyLists.close();
        items.close();
        PlayerConfig.MAX_ADENA = maxAdena;
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    @Nested
    class Buy {
        @Test
        void run_shouldChargeThePriceAndPayTheCastleTax_inOneMove() {
            doAnswer(_ -> {
                        assertThat(WorldPartition.writeBehind().isMoving()).isTrue();
                        return null;
                    })
                    .when(castle)
                    .depositTax(22);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(2);
                assertHeld(780, 2);
            });

            verify(castle).depositTax(22);
        }

        @Test
        void run_shouldTakeThePriceShown_whenItIncludesTheTax() {
            taxed = false;

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(2);
                assertHeld(800, 2);
            });

            verify(castle).depositTax(0);
        }

        /** The page that opens a list asks for the right to it, so a list that was not opened is not for this player. */
        @ParameterizedTest(name = "the merchant showed list {0}")
        @CsvSource({LIST_ID + ", 1", ANOTHER_LIST_ID + ", 0"})
        void run_shouldSell_onlyFromTheListTheMerchantShowed(int shown, int bought) {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(shown, 1);
                assertThat(inventory.getInventoryItemCount(ARROW_ID, -1)).isEqualTo(bought);
            });
        }

        @Test
        void run_shouldTakeNothing_whenThePlayerIsTooPoor() {
            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 100);
                buy(1);
                assertHeld(100, 0);
            });

            verify(player.getPort()).emit(MessageShown.of(MessageKey.YOU_DO_NOT_HAVE_ENOUGH_ADENA));
        }

        @Test
        void run_shouldTakeNothing_whenTheBagIsFull() {
            sells(items.template(ARROW_ID));
            when(player.getInventoryLimit()).thenReturn(1);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(1);
                assertHeld(1000, 0);
            });

            verify(player.getPort()).emit(MessageShown.of(MessageKey.YOUR_INVENTORY_IS_FULL));
        }

        @Test
        void run_shouldGiveTheSlotOfTheAdenaToWhatItPaysFor() {
            when(player.getInventoryLimit()).thenReturn(1);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 110);
                buy(1);
                assertHeld(0, 1);
            });
        }

        @ParameterizedTest(name = "{0} left, two lines of one")
        @CsvSource({"1, 0", "2, 2"})
        void run_shouldCountTheStockOfAllLines(long left, long bought) {
            when(product.hasLimitedStock()).thenReturn(true);
            when(product.getCount()).thenReturn(left);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 1000);
                buy(LIST_ID, 1, 1);
                assertHeld(1000 - (110 * bought), bought);
            });

            verify(product, times(bought > 0 ? 1 : 0)).decreaseCount(2);
        }
    }

    private void sells(EtcItem template) {
        when(product.getItem()).thenReturn(template);
    }

    private void assertHeld(long money, long arrows) {
        assertThat(inventory.getAdena()).isEqualTo(money);
        assertThat(inventory.getInventoryItemCount(ARROW_ID, -1)).isEqualTo(arrows);
    }

    private void buy(long count) {
        buy(LIST_ID, count);
    }

    private void buy(int shown, long... lines) {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(LIST_ID).writeIntLE(lines.length);
        for (long count : lines) {
            frame.writeIntLE(ARROW_ID).writeLongLE(count);
        }
        final RequestBuyItem packet = new RequestBuyItem();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        try (MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS)) {
            world.when(() -> World.findObject(MERCHANT)).thenReturn(merchant);
            merchant.showBuyWindow(player, shown, taxed);
            packet.run();
        }
    }
}
