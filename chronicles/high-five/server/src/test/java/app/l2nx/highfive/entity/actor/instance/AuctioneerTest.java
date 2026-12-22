/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.html.view.HtmlDialogShown;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Clock;
import java.time.Duration;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class AuctioneerTest {
    private static final int CLAN_ID = 7;
    private static final int HALL = 22;
    private static final long MAX_ADENA = 1_000_000;

    private final Player member = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final Clan clan = mock(Clan.class);
    private final ItemContainer warehouse = mock(ItemContainer.class);
    private final AuctionableHall hall = mock(AuctionableHall.class);
    private final ClanHallTable halls = mock(ClanHallTable.class);
    private final ClanHallAuctionManager auctions = mock(ClanHallAuctionManager.class);
    private final ClanHallAuction sale = mock(ClanHallAuction.class);
    private Auctioneer auctioneer;
    private MockedStatic<HtmCache> pages;
    private MockedStatic<ClanHallTable> hallTable;
    private MockedStatic<ClanHallAuctionManager> auctionManager;
    private long maxAdena;

    @BeforeEach
    void memberFacesTheAuctioneer() {
        when(member.getPort()).thenReturn(port);
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        auctioneer = spy(TestNpcs.builtOnTheLoop(() -> new Auctioneer(TestNpcs.template())));
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(1);
        when(castle.getSiege()).thenReturn(mock(Siege.class));
        doReturn(castle).when(auctioneer).getCastle();

        when(member.getClan()).thenReturn(clan);
        when(member.getClanId()).thenReturn(CLAN_ID);
        when(member.hasAccess(ClanAccess.HALL_AUCTION)).thenReturn(true);
        when(clan.getWarehouse()).thenReturn(warehouse);
        when(warehouse.destroyItemByItemId(any(), anyInt(), anyLong(), any(), any()))
                .thenReturn(mock(Item.class));
        when(hall.getId()).thenReturn(HALL);
        when(hall.getOwnerId()).thenReturn(CLAN_ID);

        // The text of a page is its path, so a test sees which page was shown.
        final HtmCache cache = mock(HtmCache.class);
        when(cache.getHtm(any(), anyString())).thenAnswer(call -> call.getArgument(1));
        pages = mockStatic(HtmCache.class);
        pages.when(HtmCache::getInstance).thenReturn(cache);
        hallTable = mockStatic(ClanHallTable.class);
        hallTable.when(ClanHallTable::getInstance).thenReturn(halls);
        auctionManager = mockStatic(ClanHallAuctionManager.class);
        auctionManager.when(ClanHallAuctionManager::getInstance).thenReturn(auctions);

        maxAdena = PlayerConfig.MAX_ADENA;
        PlayerConfig.MAX_ADENA = MAX_ADENA;
    }

    @AfterEach
    void tearDown() {
        pages.close();
        hallTable.close();
        auctionManager.close();
        PlayerConfig.MAX_ADENA = maxAdena;
    }

    @Nested
    class OnBypassFeedback {
        @ParameterizedTest
        @MethodSource("clanCommands")
        void onBypassFeedback_shouldShowNotAuthorized_whenTheMemberLacksThePrivilege(String command) {
            ownHallOnSaleWithABid();
            when(member.hasAccess(ClanAccess.HALL_AUCTION)).thenReturn(false);

            say(command);

            assertThat(shownPage()).contains("not_authorized.htm");
            verifyNoInteractions(sale, warehouse);
        }

        @ParameterizedTest
        @MethodSource("clanCommands")
        void onBypassFeedback_shouldShowNotAuthorized_whenThePlayerHasNoClan(String command) {
            when(member.getClan()).thenReturn(null);
            when(member.hasAccess(ClanAccess.HALL_AUCTION)).thenReturn(false);

            say(command);

            assertThat(shownPage()).contains("not_authorized.htm");
        }

        static Stream<String> clanCommands() {
            return Stream.of(
                    "auction 7 100",
                    "confirmAuction",
                    "bid 22 500",
                    "bid1 22",
                    "cancelBid",
                    "doCancelBid",
                    "rebid",
                    "sale",
                    "sale2",
                    "cancelAuction",
                    "doCancelAuction");
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("commandsWithoutASubject")
        void onBypassFeedback_shouldTellThePlayer_whenThereIsNoHallOrSale(String command, SystemMessageId expected) {
            say(command);

            verify(member).sendPacket(expected);
        }

        static Stream<Arguments> commandsWithoutASubject() {
            return Stream.of(
                    Arguments.of("auction 7 100", SystemMessageId.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL),
                    Arguments.of("sale", SystemMessageId.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL),
                    Arguments.of("sale2", SystemMessageId.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL),
                    Arguments.of("cancelBid", SystemMessageId.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("doCancelBid", SystemMessageId.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("rebid", SystemMessageId.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("cancelAuction", SystemMessageId.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("bidlist", SystemMessageId.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("bidlist 22", SystemMessageId.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("doCancelAuction", SystemMessageId.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR));
        }

        @Test
        void bidlist_shouldTellThePlayer_whenItHasNoClan() {
            when(member.getClan()).thenReturn(null);

            say("bidlist");

            verify(member).sendPacket(SystemMessageId.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR);
        }

        @Test
        void list_shouldShowTheFirstPage_whenThePageIsNoNumber() {
            say("list abc");

            assertThat(shownPage()).contains("AgitAuctionList.htm");
        }

        @ParameterizedTest
        @ValueSource(strings = {"bid 22 500", "bid abc 500", "bid1 22", "bid1"})
        void onBypassFeedback_shouldTellThePlayer_whenTheHallToBidOnIsNotOnSale(String command) {
            say(command);

            verify(member).sendMessage("Invalid auction!");
        }

        @ParameterizedTest(name = "\"{0}\" is {1}")
        @MethodSource("typedBids")
        void bid_shouldPassTheTypedAmountToTheSale(String typed, long expected) {
            when(auctions.getAuction(HALL)).thenReturn(sale);

            say("bid 22 " + typed);

            verify(sale).setBid(member, expected);
        }

        static Stream<Arguments> typedBids() {
            return Stream.of(
                    Arguments.of("500", 500L),
                    Arguments.of("-500", -500L),
                    Arguments.of("", 0L),
                    Arguments.of("abc", 0L),
                    Arguments.of("99999999999999999999", 0L),
                    Arguments.of("2000000", MAX_ADENA));
        }

        @Test
        void bid1_shouldShowNoPage_whenTheClanMayNotBid() {
            when(auctions.getAuction(HALL)).thenReturn(sale);
            when(sale.mayBid(member)).thenReturn(false);

            say("bid1 22");

            verify(port, never()).emit(any());
        }

        @Test
        void confirmAuction_shouldStoreTheSaleTheMemberPrepared() {
            ownHall();
            say("auction 7 100");
            assertThat(shownPage()).contains("AgitSale3.htm");

            say("confirmAuction");

            final ArgumentCaptor<ClanHallAuction> actual = ArgumentCaptor.forClass(ClanHallAuction.class);
            verify(auctions).addAuction(actual.capture());
            assertThat(WorldLoopExtension.callInPass(() -> actual.getValue().getStartingBid()))
                    .isEqualTo(100);
        }

        @Test
        void confirmAuction_shouldTellThePlayer_whenNothingWasPrepared() {
            ownHall();

            say("confirmAuction");

            verify(member).sendMessage("Invalid auction");
            verify(auctions, never()).addAuction(any());
        }

        private void ownHall() {
            when(clan.getHideoutId()).thenReturn(HALL);
            when(halls.getClanHallByOwner(clan)).thenReturn(hall);
            when(halls.getAuctionableHallById(HALL)).thenReturn(hall);
        }

        private void ownHallOnSaleWithABid() {
            ownHall();
            when(clan.getAuctionBiddedAt()).thenReturn(HALL);
            when(auctions.getAuction(HALL)).thenReturn(sale);
        }
    }

    private void say(String command) {
        WorldLoopExtension.runInPass(() -> auctioneer.onBypassFeedback(member, command));
    }

    private String shownPage() {
        final ArgumentCaptor<HtmlDialogShown> page = ArgumentCaptor.forClass(HtmlDialogShown.class);
        verify(port).emit(page.capture());
        return page.getValue().html();
    }
}
