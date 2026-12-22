/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Merchant;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.CropProcure;
import app.l2nx.highfive.mechanics.siege.manor.Seed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ActionFailed;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Builder;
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
    private static final int OTHER_MANOR_ID = 4;
    private static final int REWARD_ID = 5078;

    private HeldItems items;
    private Player player;
    private PlayerInventory inventory;
    private EtcItem crop;
    private EtcItem adena;
    private final GameClient client = mock(GameClient.class);
    private final Merchant manager = mock(Merchant.class);
    private final CastleManorManager manor = mock(CastleManorManager.class);
    private final CropProcure stock = new CropProcure(CROP_ID, 10, 1, 10, 100);
    private final List<String> actual = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private int maxItemsInPacket;

    @BeforeEach
    void playerFacesTheManorManagerWithCrops() {
        items = new HeldItems();
        player = items.player(80, 80, 1000);
        inventory = player.getInventory();
        adena = items.template(Inventory.ADENA_ID, "is_stackable", true);
        crop = items.template(CROP_ID, "is_stackable", true);
        items.template(REWARD_ID, "is_stackable", true, "price", 50);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.getParameters()).thenReturn(new StatSet(Map.<String, Object>of("manor_id", MANOR_ID)));
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(MANOR_ID);
        when(manager.getTemplate()).thenReturn(template);
        when(manager.getCastle()).thenReturn(castle);
        when(manager.canInteract(player)).thenReturn(true);
        final MockedStatic<Talks> talks = mockStatic(Talks.class);
        talks.when(() -> Talks.npcOf(player)).thenReturn(manager);
        bridges.add(talks);
        when(manor.getCropProcure(MANOR_ID, CROP_ID, false)).thenReturn(stock);
        final Seed seed = mock(Seed.class);
        when(seed.getReward(1)).thenReturn(REWARD_ID);
        when(manor.getSeedByCrop(CROP_ID)).thenReturn(seed);
        bind(CastleManorManager.class, CastleManorManager::getInstance, manor);
        maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
    }

    @AfterEach
    void tearDown() {
        bridges.forEach(MockedStatic::close);
        items.close();
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    @Nested
    class Sell {
        @Test
        void run_shouldSaveTheCropStockWithTheSoldCrops_inOneMove() {
            doAnswer(_ -> actual.add("stock joined, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(manor)
                    .joinMove(MANOR_ID);

            WorldLoopExtension.runInPass(() -> {
                sell(line(crops(), MANOR_ID, 4));
                assertHeld(6, 8, 6);
            });

            assertThat(actual).containsExactly("stock joined, moving true");
        }

        @Test
        void run_shouldTakeAFee_whenTheCropsGoToAnotherManor() {
            when(manor.getCropProcure(OTHER_MANOR_ID, CROP_ID, false)).thenReturn(stock);

            WorldLoopExtension.runInPass(() -> {
                items.hold(inventory, adena, 100);
                sell(line(crops(), OTHER_MANOR_ID, 4));
                assertHeld(6, 8, 6);
                assertThat(inventory.getAdena()).isEqualTo(80);
            });
        }

        @Test
        void run_shouldSellNothing_whenThereIsNoAdenaForTheFee() {
            when(manor.getCropProcure(OTHER_MANOR_ID, CROP_ID, false)).thenReturn(stock);

            WorldLoopExtension.runInPass(() -> {
                sell(line(crops(), OTHER_MANOR_ID, 4));
                assertHeld(10, 0, 10);
            });
        }

        @Test
        void run_shouldSellNothing_whenTheLinesTogetherExceedWhatThePlayerHas() {
            WorldLoopExtension.runInPass(() -> {
                final int crops = items.hold(inventory, crop, 5).getObjectId();
                sell(line(crops, MANOR_ID, 4), line(crops, MANOR_ID, 4));
                assertHeld(5, 0, 10);
            });
        }

        @Test
        void run_shouldSellNothing_whenTheLinesTogetherExceedTheStock() {
            WorldLoopExtension.runInPass(() -> {
                final int crops = items.hold(inventory, crop, 20).getObjectId();
                sell(line(crops, MANOR_ID, 6), line(crops, MANOR_ID, 6));
                assertHeld(20, 0, 10);
            });
        }

        @Test
        void run_shouldAnswerActionFailed_whenAnAmountIsNegative() {
            WorldLoopExtension.runInPass(() -> sell(line(crops(), MANOR_ID, -1)));

            verify(player).sendPacket(ActionFailed.STATIC_PACKET);
        }
    }

    private int crops() {
        return items.hold(inventory, crop, 10).getObjectId();
    }

    private void assertHeld(long crops, long rewards, long wanted) {
        assertThat(inventory.getInventoryItemCount(CROP_ID, -1)).isEqualTo(crops);
        assertThat(inventory.getInventoryItemCount(REWARD_ID, -1)).isEqualTo(rewards);
        assertThat(stock.getAmount()).isEqualTo(wanted);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    @Builder(toBuilder = true)
    private record Line(int objectId, int manorId, long count) {}

    private static Line line(int objectId, int manorId, long count) {
        return Line.builder().objectId(objectId).manorId(manorId).count(count).build();
    }

    private void sell(Line... lines) {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(lines.length);
        for (Line line : lines) {
            frame.writeIntLE(line.objectId())
                    .writeIntLE(CROP_ID)
                    .writeIntLE(line.manorId())
                    .writeLongLE(line.count());
        }
        final RequestProcureCropList packet = new RequestProcureCropList();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
