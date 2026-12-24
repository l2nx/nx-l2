/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.itemauction.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.auction.ItemAuction;
import app.l2nx.highfive.entity.item.auction.ItemAuctionInstance;
import app.l2nx.highfive.itemauction.AuctionNews;
import app.l2nx.highfive.itemauction.view.ItemAuctionShown;
import app.l2nx.highfive.managers.ItemAuctionManager;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.NpcService;
import app.l2nx.highfive.npcservice.NpcServices;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import java.util.function.Predicate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class ItemAuctionHandlersTest {
    private static final int AUCTIONEER = 32_320;

    private final Player player = mock(Player.class);
    private final FloodProtectors limits = mock(FloodProtectors.class);
    private final ItemAuctionManager manager = mock(ItemAuctionManager.class);
    private final ItemAuctionInstance auctions = mock(ItemAuctionInstance.class);
    private final ItemAuction auction = mock(ItemAuction.class);
    private final Npc auctioneer = mock(Npc.class);
    private final long mostAdena = PlayerConfig.MAX_ADENA;

    @BeforeEach
    void anAuctionGoesOn() {
        PlayerConfig.MAX_ADENA = 1_000;
        final GameClient client = mock(GameClient.class);
        when(client.getFloodProtectors()).thenReturn(limits);
        when(limits.admits(any())).thenReturn(true);
        when(player.getClient()).thenReturn(client);
        when(auctioneer.getId()).thenReturn(AUCTIONEER);
        when(manager.getManagerInstance(anyInt())).thenReturn(auctions);
        when(auctions.getCurrentAuction()).thenReturn(auction);
    }

    @AfterEach
    void restore() {
        PlayerConfig.MAX_ADENA = mostAdena;
    }

    private void withTheAuctions(Runnable handled) {
        try (MockedStatic<ItemAuctionManager> managers = mockStatic(ItemAuctionManager.class);
                MockedStatic<NpcServices> services = mockStatic(NpcServices.class)) {
            managers.when(ItemAuctionManager::getInstance).thenReturn(manager);
            services.when(() -> NpcServices.admits(eq(player), eq(NpcService.ITEM_AUCTION), any()))
                    .thenAnswer(call -> call.<Predicate<Npc>>getArgument(2).test(auctioneer));
            WorldLoopExtension.runInPass(handled);
        }
    }

    private boolean isFollowed() {
        return WorldLoopExtension.callInPass(() -> AuctionNews.isFollowedBy(player));
    }

    private void bid(int auctioneerId, long bid) {
        withTheAuctions(() -> new BidInItemAuctionHandler().handle(player, new BidInItemAuction(auctioneerId, bid)));
    }

    @ParameterizedTest(name = "a bid of {1} at {0}: {2}")
    @CsvSource({"32320, 0, true", "32320, 1000, true", "32320, -1, false", "32320, 1001, false", "32321, 100, false"})
    void bid_shouldGoToTheAuctioneerThatWasOpened(int auctioneerId, long bid, boolean taken) {
        bid(auctioneerId, bid);

        verify(auction, times(taken ? 1 : 0)).registerBid(player, bid);
    }

    @Test
    void bid_shouldBeRefused_whenItComesTooFast() {
        when(limits.admits(PacketLimit.TRANSACTION)).thenReturn(false);

        bid(AUCTIONEER, 100);

        verify(player).tell(ServerText.BIDDING_TOO_FAST);
        verify(auction, never()).registerBid(any(), anyLong());
    }

    @Test
    void show_shouldFollowTheAuction_atTheRateOfItsWindow() {
        final ItemAuctionShown shown = mock(ItemAuctionShown.class);
        try (MockedStatic<ItemAuctionShown> views = mockStatic(ItemAuctionShown.class)) {
            views.when(() -> ItemAuctionShown.of(auctions, true)).thenReturn(shown);
            withTheAuctions(() -> new ShowItemAuctionHandler().handle(player, new ShowItemAuction(AUCTIONEER)));
            when(limits.admits(PacketLimit.ITEM_AUCTION)).thenReturn(false);
            withTheAuctions(() -> new ShowItemAuctionHandler().handle(player, new ShowItemAuction(AUCTIONEER)));
        }

        assertThat(isFollowed()).isTrue();
        verify(player, times(1)).tell(shown);
    }

    @Test
    void show_shouldAnswerNothing_withoutAnAuction() {
        when(auctions.getCurrentAuction()).thenReturn(null);
        when(manager.getManagerInstance(AUCTIONEER + 1)).thenReturn(null);

        withTheAuctions(() -> {
            new ShowItemAuctionHandler().handle(player, new ShowItemAuction(AUCTIONEER));
            new ShowItemAuctionHandler().handle(player, new ShowItemAuction(AUCTIONEER + 1));
        });

        assertThat(isFollowed()).isFalse();
    }
}
