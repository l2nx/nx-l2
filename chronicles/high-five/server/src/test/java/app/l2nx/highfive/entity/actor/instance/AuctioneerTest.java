/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor.instance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.highfive.cache.HtmCache;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.entity.residences.ClanHallAuction.Bidder;
import app.l2nx.highfive.html.HtmlDialog;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.item.ItemSettings;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.ServerText;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ITEM")
class AuctioneerTest {
    private static final int CLAN_ID = 7;
    private static final int HALL = 22;
    private static final int WON_HALL = 34;
    private static final long MAX_ADENA = 1_000_000;

    private final Player member = mock(Player.class);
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
    private final ChangedSetting<ItemSettings> maxAdena =
            ChangedSetting.of(GameSettings.ITEM, "max-adena=" + MAX_ADENA);

    @BeforeEach
    void memberFacesTheAuctioneer() {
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
    }

    @AfterEach
    void tearDown() {
        pages.close();
        hallTable.close();
        auctionManager.close();
        maxAdena.close();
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
        void onBypassFeedback_shouldTellThePlayer_whenThereIsNoHallOrSale(String command, MessageKey expected) {
            say(command);

            verify(member).tell(expected);
        }

        static Stream<Arguments> commandsWithoutASubject() {
            return Stream.of(
                    Arguments.of("auction 7 100", MessageKey.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL),
                    Arguments.of("sale", MessageKey.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL),
                    Arguments.of("sale2", MessageKey.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL),
                    Arguments.of("cancelBid", MessageKey.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("doCancelBid", MessageKey.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("rebid", MessageKey.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("cancelAuction", MessageKey.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("bidlist", MessageKey.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("bidlist 22", MessageKey.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR),
                    Arguments.of("doCancelAuction", MessageKey.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR));
        }

        @Test
        void bidlist_shouldTellThePlayer_whenItHasNoClan() {
            when(member.getClan()).thenReturn(null);

            say("bidlist");

            verify(member).tell(MessageKey.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR);
        }

        @Test
        void list_shouldShowTheFirstPage_whenThePageIsNoNumber() {
            say("list abc");

            assertThat(shownPage()).contains("AgitAuctionList.htm");
        }

        @ParameterizedTest
        @ValueSource(strings = {"bidding 22", "bidding abc", "bid 22 500", "bid abc 500", "bid1 22", "bid1"})
        void onBypassFeedback_shouldOnlyTellThePlayer_whenTheHallToBidOnIsNotOnSale(String command) {
            say(command);

            verify(member).tell(ServerText.INVALID_AUCTION);
            verify(member, never()).showHtml(any());
        }

        @Test
        void bidding_shouldShowTheSale() {
            when(auctions.getAuction(HALL)).thenReturn(sale);
            when(sale.getItemId()).thenReturn(HALL);
            when(halls.getAuctionableHallById(HALL)).thenReturn(hall);

            say("bidding 22");

            assertThat(shownPage()).contains("AgitAuctionInfo.htm");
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

            verify(member, never()).showHtml(any());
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

            verify(member).tell(ServerText.INVALID_AUCTION);
            verify(auctions, never()).addAuction(any());
        }

        @Test
        void selectedItems_shouldShowTheBid_whenTheClanHasWonAHallInASiegeSince() {
            when(clan.getHideoutId()).thenReturn(WON_HALL);
            when(clan.getAuctionBiddedAt()).thenReturn(HALL);
            when(auctions.getAuction(HALL)).thenReturn(sale);
            when(sale.getItemId()).thenReturn(HALL);
            when(sale.getBidder(CLAN_ID)).thenReturn(mock(Bidder.class));
            when(halls.getAuctionableHallById(HALL)).thenReturn(hall);

            say("selectedItems");

            assertThat(shownPage()).contains("AgitBidInfo.htm");
        }

        @Test
        void selectedItems_shouldTellThePlayer_whenTheOnlyHallOfTheClanIsWonInASiege() {
            when(clan.getHideoutId()).thenReturn(WON_HALL);

            say("selectedItems");

            verify(member).tell(MessageKey.THERE_ARE_NO_OFFERINGS_I_OWN_OR_I_MADE_A_BID_FOR);
            verify(member, never()).showHtml(any());
        }

        @ParameterizedTest
        @CsvSource({"true, AgitSaleInfo.htm", "false, AgitInfo.htm"})
        void selectedItems_shouldShowTheHallTheClanHasBought(boolean onSale, String page) {
            ownHall();
            when(auctions.getAuction(HALL)).thenReturn(onSale ? sale : null);
            when(sale.getItemId()).thenReturn(HALL);

            say("selectedItems");

            assertThat(shownPage()).contains(page);
        }

        @Test
        void cancelAuction_shouldAskAboutTheHallTheClanHasBought() {
            ownHallOnSaleWithABid();
            when(sale.getItemId()).thenReturn(HALL);

            say("cancelAuction");

            assertThat(shownPage()).contains("AgitSaleCancel.htm");
        }

        @Test
        void doCancelAuction_shouldCancelTheSaleOfTheHallTheClanHasBought() {
            ownHallOnSaleWithABid();

            say("doCancelAuction");

            verify(sale).cancelAuction(member);
        }

        /** Its hideout is another hall, which it has won: the auctioneer has to ask for the one it has bought. */
        private void ownHall() {
            when(clan.getHideoutId()).thenReturn(WON_HALL);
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
        final ArgumentCaptor<HtmlDialog> page = ArgumentCaptor.forClass(HtmlDialog.class);
        verify(member).showHtml(page.capture());
        return page.getValue().getHtml();
    }
}
