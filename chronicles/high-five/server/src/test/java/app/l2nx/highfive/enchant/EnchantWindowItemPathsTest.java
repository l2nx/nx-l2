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
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.data.xml.ItemData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.item.instance.LiveItems;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.ItemManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.clientpackets.ClientPacket;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.trade.StoreLists;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.util.StatSet;
import io.netty.buffer.ByteBuf;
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
        when(floodProtectors.admits(PacketLimit.TRANSACTION)).thenReturn(true);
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
                    LiveItems.remove(stack);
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
    class PrivateStore {
        @Test
        void row_shouldBeRefusedOnlyWhileTheItemIsInTheWindow() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = held(10);
                EnchantWindows.openWithStone(player, stack);
                assertThat(StoreLists.rowToSell(player, stack.getObjectId(), 1, 0))
                        .isNull();

                EnchantWindows.closeStone(player);
                assertThat(StoreLists.rowToSell(player, stack.getObjectId(), 1, 0))
                        .isNotNull();
            });
        }
    }

    @Nested
    class LeaveTheInventory {
        @Test
        void removeItem_shouldEmptyTheWindow_onlyWithTheLastOfTheStack() {
            WorldLoopExtension.runInPass(() -> {
                final Item stack = held(10);
                EnchantWindows.openWithStone(player, stack);

                inventory.destroyItem(ItemProcessType.DESTROY, stack, 4, player, null);
                assertThat(EnchantWindows.stoneOf(player)).isSameAs(stack);
                inventory.destroyItem(ItemProcessType.DESTROY, stack, 6, player, null);
                assertThat(EnchantWindows.stoneOf(player)).isNull();
            });
        }
    }

    private Item held(long count) {
        final Item stack = new Item(registry.allocateTransient(), arrows);
        stack.setCount(count);
        LiveItems.add(stack);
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
