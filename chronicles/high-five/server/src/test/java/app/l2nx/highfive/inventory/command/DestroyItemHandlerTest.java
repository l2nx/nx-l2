/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.enchant.EnchantWindows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.item.PlayerInventory;
import app.l2nx.highfive.managers.CursedWeaponsManager;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.skill.Casts;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DestroyItemHandlerTest {
    private static final int HANDLE = 7;
    private static final int ARROW_ID = 17;

    private final MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
    private final MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
    private final MockedStatic<EnchantWindows> windows = mockStatic(EnchantWindows.class);
    private final MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class);
    private final MockedStatic<CursedWeaponsManager> cursed = mockStatic(CursedWeaponsManager.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Player player = mock(Player.class);
    private final Item arrows = mock(Item.class);

    @BeforeEach
    void setUp() {
        cursed.when(CursedWeaponsManager::getInstance).thenReturn(mock(CursedWeaponsManager.class));
        final GameClient client = mock(GameClient.class);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(player.getClient()).thenReturn(client);
        when(player.getInventory()).thenReturn(inventory);
        when(arrows.getObjectId()).thenReturn(HANDLE);
        when(arrows.getId()).thenReturn(ARROW_ID);
        when(arrows.getCount()).thenReturn(10L);
        when(arrows.isStackable()).thenReturn(true);
        when(arrows.isDestroyable()).thenReturn(true);
        when(arrows.getTemplate()).thenReturn(mock(EtcItem.class));
        when(inventory.getItemByObjectId(HANDLE)).thenReturn(arrows);
        when(inventory.canManipulateWithItemId(ARROW_ID)).thenReturn(true);
        when(inventory.destroyItem(eq(ItemProcessType.DESTROY), eq(arrows), anyLong(), eq(player), isNull()))
                .thenReturn(arrows);
    }

    @AfterEach
    void releaseStatics() {
        List.of(exchanges, stores, windows, punishments, cursed).forEach(MockedStatic::close);
    }

    @ParameterizedTest(name = "{0} of 10")
    @CsvSource({"4, 4", "10, 10", "99, 10"})
    void handle_shouldDestroyNoMoreThanThereIs(long asked, long expected) {
        destroy(asked);

        verify(inventory).destroyItem(ItemProcessType.DESTROY, arrows, expected, player, null);
        verify(player)
                .tell(MessageShown.builder(MessageKey.S2_S1_HAS_DISAPPEARED)
                        .item(ARROW_ID)
                        .number(expected)
                        .build());
    }

    @Test
    void handle_shouldTakeTheItemOffFirst_whenItIsWorn() {
        when(arrows.isEquipped()).thenReturn(true);

        destroy(1);

        final InOrder order = inOrder(inventory);
        order.verify(inventory).takeOff(arrows);
        order.verify(inventory).destroyItem(ItemProcessType.DESTROY, arrows, 1, player, null);
    }

    @Test
    void handle_shouldKeepTheItem_whileItIsInAnEnchantWindow() {
        windows.when(() -> EnchantWindows.holds(player, HANDLE)).thenReturn(true);

        destroy(1);

        assertKept(MessageKey.ITEM_CANNOT_BE_DESTROYED);
    }

    @Test
    void handle_shouldKeepTheItem_whileACastUsesItUp() {
        final Skill skill = mock(Skill.class);
        when(skill.getItemConsumeId()).thenReturn(ARROW_ID);
        WorldLoopExtension.runInPass(() -> Casts.waitFor(player, skill, 1_000, () -> {}));

        destroy(1);

        assertKept(MessageKey.ITEM_CANNOT_BE_DESTROYED);
    }

    @Test
    void handle_shouldKeepTheItem_duringAnExchange() {
        exchanges.when(() -> Exchanges.isOpen(player)).thenReturn(true);

        destroy(1);

        assertKept(MessageKey.WHILE_OPERATING_A_PRIVATE_STORE_OR_WORKSHOP_YOU_CANNOT_DISCARD_DESTROY_OR_TRADE_AN_ITEM);
    }

    @ParameterizedTest(name = "{0}, stackable {1}")
    @CsvSource({"-1, true", "2, false"})
    void handle_shouldPunishACountTheClientNeverSends(long count, boolean stackable) {
        when(arrows.isStackable()).thenReturn(stackable);

        destroy(count);

        punishments.verify(() -> PunishmentManager.handleIllegalPlayerAction(eq(player), anyString(), any()));
        verify(inventory, never()).destroyItem(any(), any(Item.class), anyLong(), any(), any());
    }

    private void assertKept(MessageKey expected) {
        verify(player).tell(expected);
        verify(inventory, never()).destroyItem(any(), any(Item.class), anyLong(), any(), any());
    }

    private void destroy(long count) {
        WorldLoopExtension.runInPass(() -> new DestroyItemHandler().handle(player, new DestroyItem(HANDLE, count)));
    }
}
