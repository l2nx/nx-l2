/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.inventory.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.GeneralConfig;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.exchange.Exchanges;
import app.l2nx.highfive.fishing.Angling;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.trade.PrivateStores;
import app.l2nx.highfive.util.FloodProtectors;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("GeneralConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class DropItemHandlerTest {
    private static final int HANDLE = 7;
    private static final int ARROW_ID = 17;

    private final MockedStatic<Exchanges> exchanges = mockStatic(Exchanges.class);
    private final MockedStatic<PrivateStores> stores = mockStatic(PrivateStores.class);
    private final MockedStatic<Angling> angling = mockStatic(Angling.class);
    private final MockedStatic<PunishmentManager> punishments = mockStatic(PunishmentManager.class);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Player player = mock(Player.class);
    private final Item arrows = mock(Item.class);
    private final boolean discarding = GeneralConfig.ALLOW_DISCARDITEM;

    @BeforeEach
    void setUp() {
        GeneralConfig.ALLOW_DISCARDITEM = true;
        final GameClient client = mock(GameClient.class);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.canDropItem()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        final AccessLevel access = mock(AccessLevel.class);
        when(access.allowTransaction()).thenReturn(true);
        when(player.getAccessLevel()).thenReturn(access);
        when(player.getClient()).thenReturn(client);
        when(player.getInventory()).thenReturn(inventory);
        when(player.validateItemManipulation(HANDLE, ItemProcessType.DROP)).thenReturn(true);
        when(player.isInsideRadius2D(anyInt(), anyInt(), anyInt(), anyInt())).thenReturn(true);
        when(arrows.getId()).thenReturn(ARROW_ID);
        when(arrows.getCount()).thenReturn(10L);
        when(arrows.isStackable()).thenReturn(true);
        when(arrows.isDropable()).thenReturn(true);
        when(arrows.getTemplate()).thenReturn(mock(EtcItem.class));
        when(inventory.getItemByObjectId(HANDLE)).thenReturn(arrows);
        when(inventory.getInventoryItemCount(ARROW_ID, -1)).thenReturn(10L);
        when(inventory.canManipulateWithItemId(ARROW_ID)).thenReturn(true);
    }

    @AfterEach
    void releaseStatics() {
        GeneralConfig.ALLOW_DISCARDITEM = discarding;
        List.of(exchanges, stores, angling, punishments).forEach(MockedStatic::close);
    }

    @Test
    void handle_shouldDropTheItemWhereThePlayerPutsIt() {
        drop(4);

        verify(player).dropItem(ItemProcessType.DROP, HANDLE, 4, 1, 2, 3, null, false, false);
    }

    @Test
    void handle_shouldRefuse_whenThePlaceIsTooFar() {
        when(player.isInsideRadius2D(anyInt(), anyInt(), anyInt(), anyInt())).thenReturn(false);

        drop(4);

        assertKept(MessageKey.YOU_CANNOT_DISCARD_SOMETHING_THAT_FAR_AWAY_FROM_YOU);
    }

    @Test
    void handle_shouldRefuse_whenThereIsLess() {
        drop(11);

        assertKept(MessageKey.THIS_ITEM_CANNOT_BE_DISCARDED);
    }

    @Test
    void handle_shouldRefuse_whenACastNeedsThem() {
        final Skill skill = mock(Skill.class);
        when(skill.getItemConsumeId()).thenReturn(ARROW_ID);
        when(skill.getItemConsumeCount()).thenReturn(7);
        when(player.isCastingSimultaneouslyNow()).thenReturn(true);
        when(player.getLastSimultaneousSkillCast()).thenReturn(skill);

        drop(4);

        assertKept(MessageKey.THIS_ITEM_CANNOT_BE_DISCARDED);
    }

    @Test
    void handle_shouldPunishACountTheClientNeverSends() {
        drop(-1);

        punishments.verify(() -> PunishmentManager.handleIllegalPlayerAction(eq(player), anyString(), any()));
        assertNothingDropped();
    }

    private void assertKept(MessageKey expected) {
        verify(player).tell(expected);
        assertNothingDropped();
    }

    private void assertNothingDropped() {
        verify(player, never())
                .dropItem(any(), anyInt(), anyLong(), anyInt(), anyInt(), anyInt(), any(), anyBoolean(), anyBoolean());
    }

    private void drop(long count) {
        final DropItem command = DropItem.builder()
                .itemHandle(HANDLE)
                .count(count)
                .x(1)
                .y(2)
                .z(3)
                .build();
        WorldLoopExtension.runInPass(() -> new DropItemHandler().handle(player, command));
    }
}
