/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.holders.TradeList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.BuffSales;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
class RequestPrivateStoreBuyTest {
    private static final int SELLER_ID = 2;

    private final Player buyer = WorldTestObjects.player(1);
    private final Player seller = WorldTestObjects.player(SELLER_ID);
    private final TradeList items = mock(TradeList.class);
    private final int maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;

    @BeforeEach
    void setLimits() {
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
    }

    @AfterEach
    void restoreLimits() {
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    @Nested
    class Run {
        @ParameterizedTest(name = "sells buffs {0}: list asked {1} times")
        @CsvSource({"false, 1", "true, 0"})
        void run_shouldSellNoItems_whileTheSellerSellsBuffs(boolean sellsBuffs, int expected) {
            when(buyer.isInsideRadius3D(eq(seller), anyInt())).thenReturn(true);
            final AccessLevel access = mock(AccessLevel.class);
            when(access.allowTransaction()).thenReturn(true);
            when(buyer.getAccessLevel()).thenReturn(access);
            when(seller.getSellList()).thenReturn(items);
            when(items.privateStoreBuy(any(), any())).thenReturn(1);

            WorldLoopExtension.runInPass(() -> {
                PrivateStores.open(seller, PrivateStoreType.PACKAGE_SELL);
                if (sellsBuffs) {
                    BuffSales.open(seller);
                }
                try (MockedStatic<World> world = mockStatic(World.class)) {
                    world.when(() -> World.getPlayer(SELLER_ID)).thenReturn(seller);
                    buyOneItem();
                }
            });

            verify(items, times(expected)).privateStoreBuy(eq(buyer), any());
        }
    }

    private void buyOneItem() {
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(buyer);
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(SELLER_ID)
                .writeIntLE(1)
                .writeIntLE(500)
                .writeLongLE(1)
                .writeLongLE(100);
        final RequestPrivateStoreBuy packet = new RequestPrivateStoreBuy();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
