/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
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
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.html.Talks;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.manor.SeedProduction;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.util.FloodProtectors;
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
class RequestBuySeedTest {
    private static final int MANOR_ID = 3;
    private static final int SEED_ID = 5016;

    private final Player player = mock(Player.class);
    private final GameClient client = mock(GameClient.class);
    private final Castle castle = mock(Castle.class);
    private final CastleManorManager manor = mock(CastleManorManager.class);
    private final List<String> actual = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private long maxAdena;
    private int maxItemsInPacket;

    @BeforeEach
    void playerFacesTheManorManager() {
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);

        final Merchant manager = mock(Merchant.class);
        final NpcTemplate template = mock(NpcTemplate.class);
        when(template.getParameters()).thenReturn(new StatSet(Map.<String, Object>of("manor_id", MANOR_ID)));
        when(manager.getTemplate()).thenReturn(template);
        when(manager.canInteract(player)).thenReturn(true);
        final MockedStatic<Talks> talks = mockStatic(Talks.class);
        talks.when(() -> Talks.npcOf(player)).thenReturn(manager);
        bridges.add(talks);
        final PlayerInventory inventory = mock(PlayerInventory.class);
        when(inventory.validateWeight(anyLong())).thenReturn(true);
        when(inventory.validateCapacity(anyLong())).thenReturn(true);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getAdena()).thenReturn(1_000L);

        when(manor.getSeedProduct(MANOR_ID, SEED_ID, false)).thenReturn(new SeedProduction(SEED_ID, 10, 50, 10));
        bind(CastleManorManager.class, CastleManorManager::getInstance, manor);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastleById(MANOR_ID)).thenReturn(castle);
        bind(CastleManager.class, CastleManager::getInstance, castles);
        final ItemData items = mock(ItemData.class);
        when(items.getTemplate(SEED_ID)).thenReturn(mock(ItemTemplate.class));
        bind(ItemData.class, ItemData::getInstance, items);

        maxAdena = PlayerConfig.MAX_ADENA;
        maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
        PlayerConfig.MAX_ADENA = 1_000_000;
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
    }

    @AfterEach
    void tearDown() {
        bridges.forEach(MockedStatic::close);
        PlayerConfig.MAX_ADENA = maxAdena;
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    @Nested
    class Buy {
        @Test
        void run_shouldChargeThePriceAndFillTheTreasury_inOneMove() {
            when(player.reduceAdena(eq(ItemProcessType.BUY), eq(200L), any(), eq(false)))
                    .thenAnswer(_ -> {
                        actual.add("price taken, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return true;
                    });
            doAnswer(_ -> actual.add("treasury filled, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(castle)
                    .deposit(200L);

            WorldLoopExtension.runInPass(() -> buy(4));

            assertThat(actual).containsExactly("price taken, moving true", "treasury filled, moving true");
        }

        @Test
        void run_shouldSaveTheSeedStockWithThePrice_inOneMove() {
            when(player.reduceAdena(eq(ItemProcessType.BUY), eq(200L), any(), eq(false)))
                    .thenAnswer(_ -> {
                        actual.add("price taken, moving "
                                + WorldPartition.writeBehind().isMoving());
                        return true;
                    });
            doAnswer(_ -> actual.add("stock joined, moving "
                            + WorldPartition.writeBehind().isMoving()))
                    .when(manor)
                    .joinMove(MANOR_ID);

            WorldLoopExtension.runInPass(() -> buy(4));

            assertThat(actual).containsExactly("price taken, moving true", "stock joined, moving true");
        }
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void buy(long count) {
        final ByteBuf frame = Unpooled.buffer()
                .writeIntLE(MANOR_ID)
                .writeIntLE(1)
                .writeIntLE(SEED_ID)
                .writeLongLE(count);
        final RequestBuySeed packet = new RequestBuySeed();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
