/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.BuyListData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.mechanics.buylist.BuyListHolder;
import app.l2nx.highfive.mechanics.buylist.Product;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestPreviewItemTest {
    private static final int MERCHANT = 268_439_061;
    private static final int MERCHANT_NPC_ID = 30_001;
    private static final int LIST_ID = 3_000_100;
    private static final int ITEM_ID = 68;

    private final Player player = WorldTestObjects.player(268_439_060);

    @ParameterizedTest(name = "in reach: {0}, a list of this merchant: {1}")
    @CsvSource({"true, true, true", "true, false, false", "false, true, false"})
    void run_shouldTryOn_onlyTheListOfTheMerchantInReach(boolean inReach, boolean ownList, boolean triesOn) {
        final Npc merchant = mock(Npc.class);
        when(merchant.getObjectId()).thenReturn(MERCHANT);
        when(merchant.getId()).thenReturn(MERCHANT_NPC_ID);
        when(merchant.canInteract(player)).thenReturn(inReach);
        final BuyListHolder list = mock(BuyListHolder.class);
        when(list.isNpcAllowed(MERCHANT_NPC_ID)).thenReturn(ownList);
        when(list.getProductByItemId(ITEM_ID)).thenReturn(mock(Product.class));
        final BuyListData lists = mock(BuyListData.class);
        when(lists.getBuyList(LIST_ID)).thenReturn(list);
        final AccessLevel accessLevel = mock(AccessLevel.class);
        when(accessLevel.allowTransaction()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(accessLevel);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(0)
                .writeIntLE(LIST_ID)
                .writeIntLE(1)
                .writeIntLE(ITEM_ID);
        final RequestPreviewItem packet = new RequestPreviewItem();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<BuyListData> data = mockStatic(BuyListData.class);
                    MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS)) {
                data.when(BuyListData::getInstance).thenReturn(lists);
                world.when(() -> World.findObject(MERCHANT)).thenReturn(merchant);
                NpcServices.open(player, NpcService.EQUIPMENT_PREVIEW, merchant);
                packet.run();
            }
        });

        verify(list, times(triesOn ? 1 : 0)).getProductByItemId(anyInt());
    }
}
