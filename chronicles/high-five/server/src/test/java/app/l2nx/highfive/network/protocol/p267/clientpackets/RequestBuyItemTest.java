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
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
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
    private static final int ARROW_ID = 17;
    private static final int MERCHANT = 268_439_081;

    private final Player player = WorldTestObjects.player(268_439_080);
    private final Merchant merchant = mock(Merchant.class);
    private final GameClient client = mock(GameClient.class);
    private final Castle castle = mock(Castle.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final ItemTemplate arrow = mock(ItemTemplate.class);
    private final List<String> actual = new ArrayList<>();
    private MockedStatic<BuyListData> buyLists;
    private long maxAdena;
    private int maxItemsInPacket;

    @BeforeEach
    void playerFacesATaxedMerchant() {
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
        when(inventory.validateWeight(anyLong())).thenReturn(true);
        when(inventory.validateCapacity(anyLong())).thenReturn(true);
        when(player.getInventory()).thenReturn(inventory);

        final Product product = mock(Product.class);
        when(arrow.isStackable()).thenReturn(true);
        when(product.getItem()).thenReturn(arrow);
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
        PlayerConfig.MAX_ADENA = maxAdena;
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    @Nested
    class Buy {
        @Test
        void run_shouldChargeThePriceAndPayTheCastleTax_inOneMove() {
            when(player.reduceAdena(eq(ItemProcessType.BUY), eq(220L), any(), eq(false)))
                    .thenAnswer(_ -> {
                        actual.add("price taken, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return true;
                    });
            doAnswer(_ -> actual.add(
                            "tax paid, moving " + WorldPartition.writeBehind().isMoving()))
                    .when(castle)
                    .depositTax(anyLong());

            WorldLoopExtension.runInPass(() -> buy(2));

            assertThat(actual).containsExactly("price taken, moving true", "tax paid, moving true");
        }

        /** The page that opens a list asks for the right to it, so a list that was not opened is not for this player. */
        @ParameterizedTest(name = "the merchant showed list {0}")
        @CsvSource({LIST_ID + ", 1", ANOTHER_LIST_ID + ", 0"})
        void run_shouldSell_onlyFromTheListTheMerchantShowed(int shown, int bought) {
            WorldLoopExtension.runInPass(() -> buy(shown, 1));

            verify(player, times(bought)).reduceAdena(any(), anyLong(), any(), anyBoolean());
        }

        @Test
        void run_shouldCountASlot_forAnotherItemThatDoesNotStack() {
            when(arrow.isStackable()).thenReturn(false);
            when(inventory.getItemByItemId(ARROW_ID)).thenReturn(mock(Item.class));

            WorldLoopExtension.runInPass(() -> buy(1));

            verify(inventory).validateCapacity(1L);
        }
    }

    private void buy(long count) {
        buy(LIST_ID, count);
    }

    private void buy(int shown, long count) {
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(LIST_ID)
                .writeIntLE(1)
                .writeIntLE(ARROW_ID)
                .writeLongLE(count);
        final RequestBuyItem packet = new RequestBuyItem();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        try (MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS)) {
            world.when(() -> World.findObject(MERCHANT)).thenReturn(merchant);
            merchant.showBuyWindow(player, shown, false);
            packet.run();
        }
    }
}
