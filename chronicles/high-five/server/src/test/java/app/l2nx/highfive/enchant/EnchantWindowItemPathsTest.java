/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.enchant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.holders.TradeList;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.network.protocol.p267.clientpackets.RequestDestroyItem;
import app.l2nx.highfive.network.protocol.p267.clientpackets.SetPrivateStoreListSell;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.taskmanagers.AttackStanceTaskManager;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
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
@ResourceLock(WorldLoopExtension.LOCK)
class EnchantWindowItemPathsTest {
    private static final int OWNER = 268_435_501;
    private static final int ARROW_ID = 20_000_051;

    private final IdentityRegistry registry =
            new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5)));
    private final EtcItem arrows =
            new EtcItem(new StatSet(Map.of("item_id", ARROW_ID, "name", "Arrow", "is_stackable", true)));
    private final Player player = mock(Player.class);
    private final PlayerInventory inventory = new PlayerInventory(player);
    private final GameClient client = mock(GameClient.class);
    private MockedStatic<ItemData> itemData;
    private MockedStatic<CursedWeaponsManager> cursedWeapons;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        new IdManager(registry);
        new ItemManager(mock(ItemRepository.class), registry, mock(WorldMail.class), mock(BackgroundQueries.class));

        final Field field = Player.class.getDeclaredField("inventory");
        field.setAccessible(true);
        field.set(player, inventory);
        when(player.getObjectId()).thenReturn(OWNER);
        when(player.getInventory()).thenReturn(inventory);
        when(player.isGM()).thenReturn(true);
        when(player.checkItemManipulation(anyInt(), anyLong(), anyString())).thenCallRealMethod();
        when(player.validateItemManipulation(anyInt(), any())).thenCallRealMethod();
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);

        final ItemData data = mock(ItemData.class);
        when(data.getTemplate(ARROW_ID)).thenReturn(arrows);
        itemData = mockStatic(ItemData.class);
        itemData.when(ItemData::getInstance).thenReturn(data);
        cursedWeapons = mockStatic(CursedWeaponsManager.class);
        cursedWeapons.when(CursedWeaponsManager::getInstance).thenReturn(mock(CursedWeaponsManager.class));
    }

    @AfterEach
    void tearDown() {
        itemData.close();
        cursedWeapons.close();
    }

    /** Every packet that gives an item away asks one of these three, or the window itself. */
    @Nested
    class Gates {
        @Test
        void gates_shouldRefuseTheItemOnlyWhileItIsInTheWindow() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = held(10);
                try {
                    assertThat(answers(stack)).containsExactly(true, true, true);
                    EnchantWindows.openWithStone(player, stack);
                    assertThat(answers(stack)).containsExactly(false, false, false);
                    EnchantWindows.closeStone(player);
                    assertThat(answers(stack)).containsExactly(true, true, true);
                } finally {
                    World.removeObject(stack);
                }
            });
        }

        private List<Boolean> answers(Item stack) {
            return List.of(
                    player.checkItemManipulation(stack.getObjectId(), 1, "test") != null,
                    player.validateItemManipulation(stack.getObjectId(), ItemProcessType.TRANSFER),
                    stack.isAvailable(player, true, true));
        }
    }

    @Nested
    class Destroy {
        @Test
        void destroy_shouldKeepTheItem_whileItIsInTheWindow() {
            final long actual = WorldLoopExtension.callInPass(() -> {
                final Item stack = held(10);
                EnchantWindows.openWithStone(player, stack);
                try {
                    run(
                            new RequestDestroyItem(),
                            Unpooled.buffer().writeIntLE(stack.getObjectId()).writeLongLE(10));
                    return inventory.getInventoryItemCount(ARROW_ID, -1);
                } finally {
                    World.removeObject(stack);
                }
            });

            assertThat(actual).isEqualTo(10);
        }
    }

    @Nested
    @ResourceLock("PlayerConfig")
    class PrivateStore {
        private final TradeList listed = mock(TradeList.class);
        private final int maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;

        @BeforeEach
        void setUp() {
            final AccessLevel access = mock(AccessLevel.class);
            when(access.allowTransaction()).thenReturn(true);
            when(player.getAccessLevel()).thenReturn(access);
            when(player.canOpenPrivateStore()).thenReturn(true);
            when(player.getPrivateSellStoreLimit()).thenReturn(5);
            when(player.getSellList()).thenReturn(listed);
            PlayerConfig.MAX_ITEM_IN_PACKET = 10;
        }

        @AfterEach
        void tearDown() {
            PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
        }

        @Test
        void list_shouldRefuseTheItemOnlyWhileItIsInTheWindow() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = held(10);
                EnchantWindows.openWithStone(player, stack);
                list(stack);
                // The refusal shows the list again.
                verify(listed).updateItems();
                verify(listed, never()).addItem(anyInt(), anyLong(), anyLong());

                EnchantWindows.closeStone(player);
                list(stack);
                verify(listed).addItem(stack.getObjectId(), 1, 0);
            });
        }

        private void list(Item stack) {
            final AttackStanceTaskManager stances = mock(AttackStanceTaskManager.class);
            try (MockedStatic<AttackStanceTaskManager> stance = mockStatic(AttackStanceTaskManager.class)) {
                stance.when(AttackStanceTaskManager::getInstance).thenReturn(stances);
                run(
                        new SetPrivateStoreListSell(),
                        Unpooled.buffer()
                                .writeIntLE(0)
                                .writeIntLE(1)
                                .writeIntLE(stack.getObjectId())
                                .writeLongLE(1)
                                .writeLongLE(0));
            }
        }
    }

    @Nested
    class LeaveTheInventory {
        @Test
        void removeItem_shouldEmptyTheWindow_onlyWithTheLastOfTheStack() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = held(10);
                EnchantWindows.openWithStone(player, stack);

                inventory.destroyItem(ItemProcessType.DESTROY, stack.getObjectId(), 4, player, null);
                assertThat(EnchantWindows.isAnyOpen(player)).isTrue();
                inventory.destroyItem(ItemProcessType.DESTROY, stack.getObjectId(), 6, player, null);
                assertThat(EnchantWindows.isAnyOpen(player)).isFalse();
            });
        }
    }

    private Item held(long count) {
        final Item stack = new Item(registry.allocateTransient(), arrows);
        stack.setCount(count);
        World.addObject(stack);
        inventory.addItem(ItemProcessType.NONE, stack, null, null);
        return stack;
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
