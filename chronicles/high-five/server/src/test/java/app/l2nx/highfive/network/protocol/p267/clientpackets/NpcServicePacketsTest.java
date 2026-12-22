/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldTestObjects;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.itemcontainer.PlayerInventory;
import app.l2nx.highfive.henna.Hennas;
import app.l2nx.highfive.managers.ItemAuctionManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
    private static final int NPC = 268_439_100;

    // The handle the frames name, so a premium item is asked for by its owner.
    private final Player player = WorldTestObjects.player(1);
    private final PlayerInventory inventory = mock(PlayerInventory.class);
    private final Hennas hennas = mock(Hennas.class);
    private final ItemAuctionManager auctions = mock(ItemAuctionManager.class);
    private final TerritoryWarManager territories = mock(TerritoryWarManager.class);
    private final Npc npc = mock(Npc.class);
    private final Castle castle = mock(Castle.class);
    private final GameClient client = mock(GameClient.class);
    private final int maxItemsInPacket = PlayerConfig.MAX_ITEM_IN_PACKET;
    private final long maxAdena = PlayerConfig.MAX_ADENA;

    @BeforeEach
    void playerHoldsWhatTheServicesTake() {
        PlayerConfig.MAX_ITEM_IN_PACKET = 10;
        PlayerConfig.MAX_ADENA = Long.MAX_VALUE;
        final FloodProtectors floodProtectors = mock(FloodProtectors.class);
        when(floodProtectors.canPerformTransaction()).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(floodProtectors);
        when(client.getPlayer()).thenReturn(player);
        when(player.getInventory()).thenReturn(inventory);
        when(player.getAccountChars()).thenReturn(Map.of(1, "Alice"));
        when(player.hasPremiumItems()).thenReturn(true);
        when(territories.isRegistrationOver()).thenReturn(true);
        when(npc.getObjectId()).thenReturn(NPC);
        when(npc.getId()).thenReturn(1);
        when(npc.canInteract(player)).thenReturn(true);
        when(npc.getCastle()).thenReturn(castle);
    }

    @AfterEach
    void restore() {
        PlayerConfig.MAX_ITEM_IN_PACKET = maxItemsInPacket;
        PlayerConfig.MAX_ADENA = maxAdena;
    }

    /** A packet of a service and how many ints it takes, all of them 1. */
    static Stream<Arguments> packets() {
        return Stream.of(
                Arguments.of(NpcService.HENNA_DRAW, new RequestHennaEquip(), 1),
                Arguments.of(NpcService.HENNA_ERASE, new RequestHennaRemove(), 1),
                Arguments.of(NpcService.AUGMENT, new RequestRefine(), 5),
                Arguments.of(NpcService.AUGMENT_CANCEL, new RequestRefineCancel(), 1),
                Arguments.of(NpcService.ATTRIBUTE_RELEASE, new RequestExRemoveItemAttribute(), 2),
                Arguments.of(NpcService.FREIGHT_SEND, new RequestPackageSend(), 5),
                Arguments.of(NpcService.ITEM_AUCTION, new RequestBidItemAuction(), 3),
                Arguments.of(NpcService.PREMIUM_ITEMS, new RequestWithDrawPremiumItem(), 4),
                Arguments.of(NpcService.SIEGE_REGISTRATION, new RequestConfirmSiegeWaitingList(), 3),
                Arguments.of(NpcService.TERRITORY_WAR_REGISTRATION, new RequestJoinDominionWar(), 3));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("packets")
    void run_shouldGoOn_onlyWhenAnNpcOpenedTheService(NpcService service, ClientPacket packet, int ints) {
        // The frames name castle 1; the number of a territory is that of its castle plus 80.
        when(castle.getResidenceId()).thenReturn(service == NpcService.TERRITORY_WAR_REGISTRATION ? 1 - 80 : 1);

        run(packet, ints);
        assertThat(touched()).as("nobody opened it").isEmpty();

        WorldLoopExtension.runInPass(() -> NpcServices.open(player, service, npc));
        run(packet, ints);
        assertThat(touched()).as("the NPC opened it").isNotEmpty();
    }

    private void run(ClientPacket packet, int ints) {
        final ByteBuf frame = Unpooled.buffer();
        for (int i = 0; i < ints; i++) {
            frame.writeIntLE(1);
        }

        try (MockedStatic<Hennas> bound = mockStatic(Hennas.class);
                MockedStatic<ItemAuctionManager> auctioneers = mockStatic(ItemAuctionManager.class);
                MockedStatic<TerritoryWarManager> wars = mockStatic(TerritoryWarManager.class);
                MockedStatic<World> world = mockStatic(World.class, CALLS_REAL_METHODS)) {
            bound.when(Hennas::getInstance).thenReturn(hennas);
            auctioneers.when(ItemAuctionManager::getInstance).thenReturn(auctions);
            wars.when(TerritoryWarManager::getInstance).thenReturn(territories);
            world.when(() -> World.findObject(NPC)).thenReturn(npc);
            packet.decode(client, frame);
            WorldLoopExtension.runInPass(packet::run);
        } finally {
            frame.release();
        }
    }

    /** What a packet does first once it is admitted. */
    private List<String> touched() {
        final Stream<String> ofThePlayer = mockingDetails(player).getInvocations().stream()
                .map(call -> call.getMethod().getName())
                .filter(Set.of("checkItemManipulation", "hasPremiumItems", "getClan")::contains);
        final Stream<String> ofTheServices = Stream.of(inventory, hennas, auctions, territories)
                .flatMap(mock -> mockingDetails(mock).getInvocations().stream())
                .map(call -> call.getMethod().getName());
        return Stream.concat(ofThePlayer, ofTheServices).toList();
    }
}
