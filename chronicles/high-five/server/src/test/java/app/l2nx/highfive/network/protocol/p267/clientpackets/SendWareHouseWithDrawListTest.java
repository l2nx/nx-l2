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

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.entity.itemcontainer.PlayerWarehouse;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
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
class SendWareHouseWithDrawListTest {
    private static final int OWNER = 268_435_501;
    private static final int ARROW_ID = 20_000_051;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem arrows =
            new EtcItem(new StatSet(Map.of("item_id", ARROW_ID, "name", "Arrow", "is_stackable", true)));
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = new PlayerInventory(player);
    private final PlayerWarehouse warehouse = new PlayerWarehouse(player);
    private final GameClient client = mock(GameClient.class);
    private MockedStatic<ItemData> itemData;
    private int maxItemsInPacket;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));

        final Field field = Player.class.getDeclaredField("inventory");
        field.setAccessible(true);
        field.set(player, inventory);
        when(player.getObjectId()).thenReturn(OWNER);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getActiveWarehouse()).thenReturn(warehouse);
        when(player.getWareHouseLimit()).thenReturn(100);
        when(player.isGM()).thenReturn(true);
        when(player.getInventoryLimit()).thenReturn(80);
        when(player.getMaxLoad()).thenReturn(1_000);
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);

        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(ARROW_ID)).thenReturn(arrows);
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(data);

        maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
    }

    @AfterEach
    void tearDown() {
        itemData.close();
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
    }

    @Nested
    class Withdraw {
        @Test
        void withdraw_shouldMoveTheAmount() {
            final long[] actual = WorldLoopExtension.callInPass(() -> {
                final Item stack = stored(10);
                try {
                    withdraw(stack, 4);
                    return new long[] {stack.getCount(), inventory.getInventoryItemCount(ARROW_ID, -1)};
                } finally {
                    World.removeObject(stack);
                }
            });

            assertThat(actual).containsExactly(6, 4);
        }

        // The window is a copy: the fee of a clan hall or another member may have taken the rest since.
        @Test
        void withdraw_shouldTellThePlayerAndPunishNobody_whenTheWarehouseHoldsLessThanTheWindowShows() {
            try (MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class)) {
                final long[] actual = WorldLoopExtension.callInPass(() -> {
                    final Item stack = stored(10);
                    try {
                        withdraw(stack, 11);
                        return new long[] {stack.getCount(), inventory.getSize()};
                    } finally {
                        World.removeObject(stack);
                    }
                });

                assertThat(actual).containsExactly(10, 0);
                punishments.verifyNoInteractions();
            }
            verify(player).sendPacket(SystemMessageId.INCORRECT_ITEM_COUNT_2);
        }
    }

    private Item stored(long count) {
        final Item stack = new Item(registry.allocateTransient(), arrows);
        stack.setCount(count);
        World.addObject(stack);
        warehouse.addItem(ItemProcessType.NONE, stack, null, null);
        return stack;
    }

    private void withdraw(Item stack, long count) {
        final ByteBuf frame =
                Unpooled.buffer().writeIntLE(1).writeIntLE(stack.getObjectId()).writeLongLE(count);
        final SendWareHouseWithDrawList packet = new SendWareHouseWithDrawList();
        try {
            packet.decode(client, frame);
        } finally {
            frame.release();
        }
        packet.run();
    }
}
