/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.henna.Hennas;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.ItemAuctionManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class NpcServicePacketsTest {
    // The handle the frames name, so a premium item is asked for by its owner.
    private final Player player = WorldTestObjects.player(1);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Hennas hennas = mock(Hennas.class);
    private final ItemAuctionManager auctions = mock(ItemAuctionManager.class);
    private final CastleManager castles = mock(CastleManager.class);
    private final TerritoryWarManager territories = mock(TerritoryWarManager.class);
    private final GameClient client = mock(GameClient.class);
    private final int maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
    private final long maxAdena = PlayerConfig.MAX_ADENA;

    @BeforeEach
    void playerHoldsWhatTheServicesTake() {
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
        PlayerConfig.MAX_ADENA = Long.MAX_VALUE;
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        when(floodProtectors.canPerformPlayerAction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getAccountChars()).thenReturn(Map.of(1, "Alice"));
    }

    @AfterEach
    void restore() {
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
        PlayerConfig.MAX_ADENA = maxAdena;
    }

    /** A packet of a service and how many ints it takes, all of them 1. */
    static Stream<Arguments> packets() {
        return Stream.of(
                Arguments.of(Named.of("draw a symbol", new RequestHennaEquip()), 1),
                Arguments.of(Named.of("erase a symbol", new RequestHennaRemove()), 1),
                Arguments.of(Named.of("augment", new RequestRefine()), 5),
                Arguments.of(Named.of("cancel an augmentation", new RequestRefineCancel()), 1),
                Arguments.of(Named.of("release an attribute", new RequestExRemoveItemAttribute()), 2),
                Arguments.of(Named.of("send freight", new RequestPackageSend()), 5),
                Arguments.of(Named.of("bid for an item", new RequestBidItemAuction()), 3),
                Arguments.of(Named.of("take a premium item", new RequestWithDrawPremiumItem()), 4),
                Arguments.of(Named.of("register for a siege", new RequestJoinSiege()), 3),
                Arguments.of(Named.of("approve a defender", new RequestConfirmSiegeWaitingList()), 3),
                Arguments.of(Named.of("register for a territory war", new RequestJoinDominionWar()), 3),
                Arguments.of(Named.of("learn a skill", new RequestAcquireSkill()), 3));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("packets")
    void run_shouldTouchNothing_whenNoNpcOpenedTheService(ClientPacket packet, int ints) {
        final ByteBuf frame = Unpooled.buffer();
        for (int i = 0; i < ints; i++) {
            frame.writeIntLE(1);
        }

        try (MockedStatic<Hennas> bound = mockStatic(Hennas.class);
                MockedStatic<ItemAuctionManager> auctioneers = mockStatic(ItemAuctionManager.class);
                MockedStatic<CastleManager> residences = mockStatic(CastleManager.class);
                MockedStatic<TerritoryWarManager> wars = mockStatic(TerritoryWarManager.class)) {
            bound.when(Hennas::getInstance).thenReturn(hennas);
            auctioneers.when(ItemAuctionManager::getInstance).thenReturn(auctions);
            residences.when(CastleManager::getInstance).thenReturn(castles);
            wars.when(TerritoryWarManager::getInstance).thenReturn(territories);
            packet.decode(client, frame);
            WorldLoopExtension.runInPass(packet::run);
        } finally {
            frame.release();
        }

        verify(player, never()).checkItemManipulation(anyInt(), anyLong(), any());
        verify(inventory, never()).getItemByObjectId(anyInt());
        verify(hennas, never()).drawnOn(any());
        verify(hennas, never()).freeSlots(any());
        verify(player, never()).hasPremiumItems();
        verify(player, never()).getSkillLevel(anyInt());
        verify(player, never()).hasAccess(any());
        verify(player, never()).getClan();
        verify(territories, never()).isRegistrationOver();
        verify(auctions, never()).getManagerInstance(anyInt());
    }
}
