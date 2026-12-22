/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.enums.player.PrivateStoreType;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.holders.TradeList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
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
class SetPrivateStoreListBuyTest {
    private static final int STEM_ID = 1864;
    private static final int THREAD_ID = 1868;

    private final Player player = mock(Player.class);
    private final GameClient client = mock(GameClient.class);
    private MockedStatic<ItemData> items;
    private MockedStatic<AttackStanceTaskManager> stances;
    private long maxAdena;
    private int maxItemsInPacket;

    @BeforeEach
    void setUp() {
        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(STEM_ID)).thenReturn(template(STEM_ID));
        when(data.getTemplate(THREAD_ID)).thenReturn(template(THREAD_ID));
        items = mockStatic(ItemData.class);
        items.when(ItemData::getInstance).thenReturn(data);
        stances = mockStatic(AttackStanceTaskManager.class);
        stances.when(AttackStanceTaskManager::getInstance).thenReturn(mock(AttackStanceTaskManager.class));

        final AccessLevel accessLevel = mock(AccessLevel.class);
        when(accessLevel.allowTransaction()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(accessLevel);
        when(player.getPrivateBuyStoreLimit()).thenReturn(10);
        when(player.getBuyList()).thenReturn(new TradeList(player));
        when(client.getPlayer()).thenReturn(player);
        when(client.getFloodProtectors()).thenReturn(mock(FloodProtectors.class, _ -> true));

        maxAdena = PlayerConfig.MAX_ADENA;
        maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
        PlayerConfig.MAX_ADENA = 1_000_000;
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
    }

    @AfterEach
    void tearDown() {
        items.close();
        stances.close();
        PlayerConfig.MAX_ADENA = maxAdena;
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    @Nested
    class Run {
        @Test
        void run_shouldOpenTheStore_whenEveryTemplateIsListedOnce() {
            final PrivateStoreType actual = storeAfter(STEM_ID, THREAD_ID);

            assertThat(actual).isEqualTo(PrivateStoreType.BUY);
        }

        // The client merges a repeated template in its list: a repeat is crafted input.
        @Test
        void run_shouldCloseTheStore_whenATemplateRepeats() {
            final PrivateStoreType actual = storeAfter(STEM_ID, THREAD_ID, STEM_ID);

            assertThat(actual).isEqualTo(PrivateStoreType.NONE);
        }

        @Test
        void run_shouldCloseTheStore_whenAPriceIsNegative() {
            final PrivateStoreType actual = WorldLoopExtension.callInPass(() -> {
                PrivateStores.open(player, PrivateStoreType.BUY_MANAGE);
                send(-1, new int[] {STEM_ID});
                return PrivateStores.kindOf(player);
            });

            assertThat(actual).isEqualTo(PrivateStoreType.NONE);
        }
    }

    private PrivateStoreType storeAfter(int... listed) {
        return WorldLoopExtension.callInPass(() -> {
            PrivateStores.open(player, PrivateStoreType.BUY_MANAGE);
            send(listed);
            return PrivateStores.kindOf(player);
        });
    }

    private static EtcItem template(int itemTemplateId) {
        return new EtcItem(new StatSet(Map.of("item_id", itemTemplateId, "name", "Material", "is_stackable", true)));
    }

    private void send(int... itemTemplateIds) {
        send(0, itemTemplateIds);
    }

    private void send(long price, int... itemTemplateIds) {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(itemTemplateIds.length);
        for (int itemTemplateId : itemTemplateIds) {
            frame.writeIntLE(itemTemplateId)
                    .writeIntLE(0)
                    .writeLongLE(1)
                    .writeLongLE(price)
                    .writeIntLE(0)
                    .writeIntLE(0)
                    .writeIntLE(0)
                    .writeIntLE(0);
        }
        final SetPrivateStoreListBuy packet = new SetPrivateStoreListBuy();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
