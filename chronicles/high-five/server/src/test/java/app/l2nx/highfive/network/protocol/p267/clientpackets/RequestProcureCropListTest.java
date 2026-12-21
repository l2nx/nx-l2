/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.ItemTemplate;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class RequestProcureCropListTest {
    private static final int MANOR_ID = 3;
    private static final int CROP_ID = 5073;
    private static final int CROP_OBJECT_ID = 268_435_610;
    private static final int REWARD_ID = 5078;

    private final Player player = mock(Player.class);
    private final GameClient client = mock(GameClient.class);
    private final Merchant manager = mock(Merchant.class);
    private final CastleManorManager manor = mock(CastleManorManager.class);
    private final List<String> actual = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private int maxItemsInPacket;

    @BeforeEach
    void playerFacesTheManorManagerWithCrops() {
        when(client.getPlayer()).thenReturn(player);
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.getParameters()).thenReturn(new StatSet(Map.<String, Object>of("manor_id", MANOR_ID)));
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(MANOR_ID);
        when(manager.getTemplate()).thenReturn(template);
        when(manager.getCastle()).thenReturn(castle);
        when(manager.canInteract(player)).thenReturn(true);
        when(player.getLastFolkNPC()).thenReturn(manager);
        final Item crops = mock(Item.class);
        when(crops.getId()).thenReturn(CROP_ID);
        when(crops.getCount()).thenReturn(10L);
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.getItemByObjectId(CROP_OBJECT_ID)).thenReturn(crops);
        when(inventory.validateWeight(anyLong())).thenReturn(true);
        when(inventory.validateCapacity(anyLong())).thenReturn(true);
        when(player.getInventory()).thenReturn(inventory);

        when(manor.getCropProcure(MANOR_ID, CROP_ID, false)).thenReturn(new CropProcure(CROP_ID, 10, 1, 10, 100));
        final Seed seed = mock(Seed.class);
        when(seed.getReward(1)).thenReturn(REWARD_ID);
        when(manor.getSeedByCrop(CROP_ID)).thenReturn(seed);
        bind(CastleManorManager.class, CastleManorManager::getInstance, manor);
        final ItemTemplate reward = mock(ItemTemplate.class);
        when(reward.isStackable()).thenReturn(true);
        when(reward.getReferencePrice()).thenReturn(50);
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(REWARD_ID)).thenReturn(reward);
        bind(ItemData.class, ItemData::getInstance, items);

        maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
    }

    @AfterEach
    void tearDown() {
        bridges.forEach(MockedStatic::close);
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    @Nested
    class Sell {
        @Test
        void run_shouldSaveTheCropStockWithTheSoldCrops_inOneMove() {
            when(player.destroyItem(ItemProcessType.FEE, CROP_OBJECT_ID, 4, manager, true))
                    .thenAnswer(_ -> {
                        actual.add("crops taken, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return true;
                    });
            doAnswer(_ -> actual.add("stock joined, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(manor)
                    .joinMove(MANOR_ID);

            WorldLoopExtension.runInPass(() -> sell(4));

            assertThat(actual).containsExactly("crops taken, moving true", "stock joined, moving true");
        }
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void sell(long count) {
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(1)
                .writeIntLE(CROP_OBJECT_ID)
                .writeIntLE(CROP_ID)
                .writeIntLE(MANOR_ID)
                .writeLongLE(count);
        final RequestProcureCropList packet = new RequestProcureCropList();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
