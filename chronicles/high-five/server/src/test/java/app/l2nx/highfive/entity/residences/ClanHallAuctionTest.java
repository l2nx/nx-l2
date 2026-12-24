/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.residences;

import static app.l2nx.highfive.item.Inventory.ADENA_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.clock.ManualGameClock;
import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.mail.NewItem;
import app.l2nx.engine.mail.SystemMail;
import app.l2nx.engine.mail.SystemMailOutcome;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.EtcItem;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.residences.ClanHallAuction.Bidder;
import app.l2nx.highfive.item.HeldItems;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.ClanHallAuctionAggregate;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.clanhalls.SiegableHall;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.message.TextKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.auction.ClanHallAuctionRepository;
import app.l2nx.highfive.repository.auction.model.ClanHallAuctionRow;
import app.l2nx.highfive.repository.auction.model.ClanHallBid;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

@ExtendWith(ClockBridgeExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallAuctionTest {
    private static final int HALL = 22;
    private static final int OTHER_HALL = 23;
    private static final int BIDDER_CLAN = 7;
    private static final long STARTING_BID = 100;
    private static final long BID = 500;
    private static final int LEADER = 268_439_301;
    private static final Duration WEEK = Duration.ofDays(7);

    // A sale schedules its end: a loop per test keeps the timers of one test out of the next.
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final ClanHallAuctionRepository repository = mock(ClanHallAuctionRepository.class);
    private final Player bidder = mock(Player.class);
    private final Clan bidderClan = mock(Clan.class);
    private final HeldItems items = new HeldItems();
    private final EtcItem adena = items.adena();
    private final ItemContainer warehouse = items.warehouse(bidderClan);

    private long maxAdena;
    private ClanHallAuctionManager auctions;
    private ClanHallAuction auction;

    @BeforeEach
    void createAuction() {
        maxAdena = PlayerConfig.MAX_ADENA;
        PlayerConfig.MAX_ADENA = 99_900_000_000L;
        auctions = new ClanHallAuctionManager(repository);
        mayBid(bidder, BIDDER_CLAN, bidderClan);
        WorldLoopExtension.runInPass(() -> items.hold(warehouse, adena, 1_000_000));
        final AuctionableHall hall = mock(AuctionableHall.class);
        when(hall.getId()).thenReturn(HALL);
        auction = new ClanHallAuction(hall, WEEK, STARTING_BID);
    }

    private void mayBid(Player player, int clanId, Clan clan) {
        when(player.getClan()).thenReturn(clan);
        when(player.getClanId()).thenReturn(clanId);
        when(player.hasAccess(ClanAccess.HALL_AUCTION)).thenReturn(true);
        when(clan.getLevel()).thenReturn(2);
        when(clan.getWarehouse()).thenReturn(warehouse);
    }

    @AfterEach
    void restoreConfig() {
        PlayerConfig.MAX_ADENA = maxAdena;
        items.close();
    }

    private static void empty(ItemContainer warehouse) {
        WorldLoopExtension.runInPass(() -> warehouse.destroyAllItems(ItemProcessType.NONE, null, null));
    }

    @Nested
    class OwnershipCheck {
        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<ClanHallAuction> call) {
            assertThatThrownBy(() -> call.accept(auction))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<ClanHallAuction>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getId (accessor)", ClanHallAuction::getId),
                    Named.of("getItemId", ClanHallAuction::getItemId),
                    Named.of("getEndDate", ClanHallAuction::getEndDate),
                    Named.of("getHighestBidderId", ClanHallAuction::getHighestBidderId),
                    Named.of("getHighestBidderMaxBid", ClanHallAuction::getHighestBidderMaxBid),
                    Named.of("getItemName", ClanHallAuction::getItemName),
                    Named.of("getSellerClanId", ClanHallAuction::getSellerClanId),
                    Named.of("getCurrentBid", ClanHallAuction::getCurrentBid),
                    Named.of("getStartingBid", ClanHallAuction::getStartingBid),
                    Named.of("getSellerName", ClanHallAuction::getSellerName),
                    Named.of("getSellerClanName", ClanHallAuction::getSellerClanName),
                    Named.of("getBidders", ClanHallAuction::getBidders),
                    Named.of("getBidder", a -> a.getBidder(BIDDER_CLAN)),
                    Named.of("getBidderCount", ClanHallAuction::getBidderCount),
                    Named.of("setBid (former synchronized)", a -> a.setBid(null, BID)),
                    Named.of("cancelWithFullRefunds", ClanHallAuction::cancelWithFullRefunds),
                    Named.of("endAuction (former synchronized)", ClanHallAuction::endAuction),
                    Named.of("cancelBid (former synchronized)", a -> a.cancelBid(BIDDER_CLAN)),
                    Named.of("cancelBid of a player", a -> a.cancelBid(null)),
                    Named.of("cancelAuction (former synchronized)", a -> a.cancelAuction(null)),
                    Named.of("prepare", _ -> ClanHallAuction.prepare(null, WEEK, STARTING_BID)),
                    Named.of("mayBid", a -> a.mayBid(null)),
                    Named.of("confirmAuction", a -> a.confirmAuction(null)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("bidderCalls")
        void bidderCall_shouldThrow_whenCalledOffTheLoop(Consumer<Bidder> call) {
            final Bidder actual = new Bidder(BIDDER_CLAN, BID, ClockBridgeExtension.WALL_START.toEpochMilli());

            assertThatThrownBy(() -> call.accept(actual))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<Bidder>>> bidderCalls() {
            return Stream.of(
                    Named.of("getClanId (accessor)", Bidder::getClanId),
                    Named.of("getBid", Bidder::getBid),
                    Named.of("setBid", b -> b.setBid(BID)),
                    Named.of("getTimeBid", Bidder::getTimeBid),
                    Named.of("setTimeBid", b -> b.setTimeBid(0)),
                    Named.of("getName", Bidder::getName),
                    Named.of("getClanName", Bidder::getClanName));
        }
    }

    @Nested
    class GetTimeBid {
        @Test
        void getTimeBid_shouldFollowSetTimeBid() {
            final long bidAt = ClockBridgeExtension.WALL_START.toEpochMilli();

            final List<Long> actual = WorldLoopExtension.callInPass(() -> {
                final Bidder bidder = new Bidder(BIDDER_CLAN, BID, bidAt);
                final long first = bidder.getTimeBid();
                bidder.setTimeBid(bidAt + 1_000);
                return List.of(first, bidder.getTimeBid());
            });

            assertThat(actual).containsExactly(bidAt, bidAt + 1_000);
        }
    }

    @Nested
    class SetBid {
        private MockedStatic<ClanTable> clanTable;
        private MockedStatic<ClanHallTable> hallTable;

        @BeforeEach
        void bindTables() {
            hallTable = mockStatic(ClanHallTable.class);
            hallTable.when(ClanHallTable::getInstance).thenReturn(mock(ClanHallTable.class));
            clanTable = mockStatic(ClanTable.class);
            clanTable.when(ClanTable::getInstance).thenReturn(mock(ClanTable.class));
        }

        @AfterEach
        void releaseTables() {
            clanTable.close();
            hallTable.close();
        }

        @Test
        void setBid_shouldTakeAdenaAndFlagClan_whenBidIsStored() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                auction.setBid(bidder, BID);
                return auction.getHighestBidderId();
            });

            verify(warehouse).destroyItemByItemId(ItemProcessType.BUY, ADENA_ID, BID, bidder, bidder);
            verify(warehouse, never()).addItem(any(), anyInt(), anyLong(), any(), any());
            verify(bidderClan).setAuctionBiddedAt(HALL);
            assertThat(actual).isEqualTo(BIDDER_CLAN);
        }

        @Test
        void setBid_shouldKeepBidOrderAndUpdateTheRepeatedBidder() {
            final Player other = mock(Player.class);
            final Clan otherClan = mock(Clan.class);
            mayBid(other, BIDDER_CLAN + 1, otherClan);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                auction.setBid(bidder, BID);
                auction.setBid(other, BID + 100);
                auction.setBid(bidder, BID + 200);
                return List.of(
                        auction.getBidders().stream().map(Bidder::getClanId).toList(),
                        auction.getBidderCount(),
                        auction.getBidder(BIDDER_CLAN).getBid(),
                        auction.getHighestBidderId());
            });

            assertThat(actual).containsExactly(List.of(BIDDER_CLAN, BIDDER_CLAN + 1), 2, BID + 200, BIDDER_CLAN);
        }

        @Test
        void setBid_shouldHoldTheBidThePaymentPays_inOneMove() {
            final List<Boolean> paidInMove = new ArrayList<>();
            doAnswer(call -> {
                        paidInMove.add(WorldPartition.writeBehind().isMoving());
                        return call.callRealMethod();
                    })
                    .when(warehouse)
                    .destroyItemByItemId(ItemProcessType.BUY, ADENA_ID, BID, bidder, bidder);

            final List<ClanHallBid> actual = WorldLoopExtension.callInPass(() -> {
                auctions.addAuction(auction);
                auction.setBid(bidder, BID);
                return auctions.bidRows(HALL);
            });

            assertThat(paidInMove).containsExactly(true);
            assertThat(actual)
                    .extracting(ClanHallBid::clanId, ClanHallBid::bid)
                    .containsExactly(tuple(BIDDER_CLAN, BID));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusedBidders")
        void setBid_shouldTakeNothingAndTellThePlayer_whenItMayNotBid(
                Consumer<ClanHallAuctionTest> state, MessageKey expected) {
            state.accept(ClanHallAuctionTest.this);

            final int actual = WorldLoopExtension.callInPass(() -> {
                auction.setBid(bidder, BID);
                return auction.getBidderCount();
            });

            assertThat(actual).isZero();
            verify(warehouse, never()).destroyItemByItemId(any(), anyInt(), anyLong(), any(), any());
            verify(bidder).tell(expected);
        }

        static Stream<Arguments> refusedBidders() {
            return Stream.of(
                    refused(
                            "no hall auction privilege",
                            t -> when(t.bidder.hasAccess(ClanAccess.HALL_AUCTION))
                                    .thenReturn(false),
                            MessageKey.YOU_DO_NOT_MEET_THE_REQUIREMENTS_TO_PARTICIPATE_IN_AN_AUCTION),
                    refused(
                            "clan level 1",
                            t -> when(t.bidderClan.getLevel()).thenReturn(1),
                            MessageKey
                                    .ONLY_A_CLAN_LEADER_WHOSE_CLAN_IS_OF_LEVEL_2_OR_HIGHER_IS_ALLOWED_TO_PARTICIPATE_IN_A_CLAN_HALL_AUCTION),
                    refused(
                            "the clan has won a hall in a siege",
                            t -> when(ClanHallTable.getInstance().getAbstractHallByOwner(t.bidderClan))
                                    .thenReturn(mock(SiegableHall.class)),
                            MessageKey
                                    .SINCE_YOU_HAVE_ALREADY_SUBMITTED_A_BID_YOU_ARE_NOT_ALLOWED_TO_PARTICIPATE_IN_ANOTHER_AUCTION_AT_THIS_TIME),
                    refused(
                            "the clan has bought a hall",
                            t -> when(ClanHallTable.getInstance().getAbstractHallByOwner(t.bidderClan))
                                    .thenReturn(mock(AuctionableHall.class)),
                            MessageKey
                                    .SINCE_YOU_HAVE_ALREADY_SUBMITTED_A_BID_YOU_ARE_NOT_ALLOWED_TO_PARTICIPATE_IN_ANOTHER_AUCTION_AT_THIS_TIME),
                    refused(
                            "the clan bids at another sale",
                            t -> when(t.bidderClan.getAuctionBiddedAt()).thenReturn(OTHER_HALL),
                            MessageKey
                                    .SINCE_YOU_HAVE_ALREADY_SUBMITTED_A_BID_YOU_ARE_NOT_ALLOWED_TO_PARTICIPATE_IN_ANOTHER_AUCTION_AT_THIS_TIME));
        }

        private static Arguments refused(String name, Consumer<ClanHallAuctionTest> state, MessageKey expected) {
            return Arguments.of(Named.of(name, state), expected);
        }

        @ParameterizedTest
        @ValueSource(longs = {-BID, 0, STARTING_BID - 1})
        void setBid_shouldTakeNothingAndTellThePlayer_whenTheBidIsBelowTheStartingPrice(long bid) {
            WorldLoopExtension.runInPass(() -> auction.setBid(bidder, bid));

            verify(warehouse, never()).destroyItemByItemId(any(), anyInt(), anyLong(), any(), any());
            verify(bidder).tell(MessageKey.YOUR_BID_PRICE_MUST_BE_HIGHER_THAN_THE_MINIMUM_PRICE_CURRENTLY_BEING_BID);
        }

        @Test
        void setBid_shouldTakeTheDifferenceToTheOwnBid_whenTheClanWasOutbid() {
            when(ClanTable.getInstance().getClan(BIDDER_CLAN)).thenReturn(bidderClan);
            when(bidderClan.getLeader()).thenReturn(mock(ClanMember.class));
            final Player other = mock(Player.class);
            mayBid(other, BIDDER_CLAN + 1, mock(Clan.class));

            WorldLoopExtension.runInPass(() -> {
                auction.setBid(bidder, BID);
                auction.setBid(other, BID + 100);
                auction.setBid(bidder, BID + 200);
                auction.cancelBid(bidder);
            });

            verify(warehouse).destroyItemByItemId(ItemProcessType.BUY, ADENA_ID, BID, bidder, bidder);
            verify(warehouse).destroyItemByItemId(ItemProcessType.BUY, ADENA_ID, 200, bidder, bidder);
            verify(warehouse).addItem(ItemProcessType.REFUND, ADENA_ID, (BID + 200) * 9 / 10, null, null);
        }

        @Test
        void setBid_shouldRecordNoBid_whenTheWarehouseDoesNotPay() {
            empty(warehouse);

            final int actual = WorldLoopExtension.callInPass(() -> {
                auction.setBid(bidder, BID);
                return auction.getBidderCount();
            });

            assertThat(actual).isZero();
            verify(bidderClan, never()).setAuctionBiddedAt(anyInt());
            verify(bidder).tell(MessageKey.THERE_IS_NOT_ENOUGH_ADENA_IN_THE_CLAN_HALL_WAREHOUSE);
        }

        @Test
        void cancelBid_shouldKeepTheBid_whenThePlayerLacksThePrivilege() {
            final int actual = WorldLoopExtension.callInPass(() -> {
                auction.setBid(bidder, BID);
                when(bidder.hasAccess(ClanAccess.HALL_AUCTION)).thenReturn(false);
                auction.cancelBid(bidder);
                return auction.getBidderCount();
            });

            assertThat(actual).isEqualTo(1);
            verify(warehouse, never()).addItem(any(), anyInt(), anyLong(), any(), any());
            verify(bidder).tell(MessageKey.YOU_DO_NOT_MEET_THE_REQUIREMENTS_TO_PARTICIPATE_IN_AN_AUCTION);
        }

        @Test
        void cancelBid_shouldMailTheRestToTheLeader_whenTheWarehouseCannotHoldTheRefund() {
            final UUID leader = UUID.randomUUID();
            final WorldMail mails = mock(WorldMail.class);

            // A crash before the commit would bring the bid back: no mail may be on its way.
            cancelTheBidWithRoomFor100(leader, mails, () -> verifyNoInteractions(mails));

            verify(warehouse).addItem(ItemProcessType.REFUND, ADENA_ID, 100, null, null);
            final ArgumentCaptor<SystemMail> actual = ArgumentCaptor.forClass(SystemMail.class);
            verify(mails).sendSystem(actual.capture(), any());
            assertThat(actual.getValue().receiverId()).isEqualTo(leader);
            assertThat(actual.getValue().items())
                    .containsExactly(NewItem.builder()
                            .itemTemplateId(ADENA_ID)
                            .count(350)
                            .build());
        }

        @Test
        void cancelBid_shouldSendTheSameMailAgain_whenItFailed() {
            final List<SystemMail> sent = new ArrayList<>();
            final WorldMail mails = mock(WorldMail.class);
            doAnswer(call -> {
                        sent.add(call.getArgument(0));
                        call.<Consumer<SystemMailOutcome>>getArgument(1)
                                .accept(sent.size() == 1 ? SystemMailOutcome.FAILED : SystemMailOutcome.SENT);
                        return null;
                    })
                    .when(mails)
                    .sendSystem(any(), any());

            cancelTheBidWithRoomFor100(UUID.randomUUID(), mails, () -> {});

            assertThat(sent).hasSize(2);
            assertThat(sent.getLast()).isEqualTo(sent.getFirst());
        }

        private void cancelTheBidWithRoomFor100(UUID leader, WorldMail mails, Runnable beforeTheCommit) {
            when(ClanTable.getInstance().getClan(BIDDER_CLAN)).thenReturn(bidderClan);
            when(bidderClan.getLeaderId()).thenReturn(LEADER);
            doReturn(100L).when(warehouse).adenaRoom();
            final IdManager ids = mock(IdManager.class);
            when(ids.findId(LEADER)).thenReturn(Optional.of(leader));
            try (MockedStatic<IdManager> idManager = mockStatic(IdManager.class);
                    MockedStatic<WorldMail> mail = mockStatic(WorldMail.class)) {
                idManager.when(IdManager::getInstance).thenReturn(ids);
                mail.when(WorldMail::getInstance).thenReturn(mails);
                WorldLoopExtension.runInPass(() -> {
                    WorldPartition.writeBehind()
                            .register(new ClanHallAuctionAggregate(
                                    AggregateIds.named(ClanHallAuctionAggregate.TYPE, HALL), List.of()));
                    auction.setBid(bidder, BID);
                    auction.cancelBid(BIDDER_CLAN);
                    beforeTheCommit.run();
                });
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                WorldLoopExtension.passAfter(Duration.ofSeconds(60));
                WorldLoopExtension.passAfter(Duration.ofSeconds(60));
            }
        }

        @Test
        void cancelBid_shouldKeepTheBid_whenTheWarehouseCannotTakeAllOfItBack() {
            when(ClanTable.getInstance().getClan(BIDDER_CLAN)).thenReturn(bidderClan);
            doReturn(false).when(warehouse).hasRoomForAdena(BID * 9 / 10);

            WorldLoopExtension.runInPass(() -> {
                auction.setBid(bidder, BID);
                auction.cancelBid(bidder);
            });

            verify(warehouse, never()).addItem(any(), anyInt(), anyLong(), any(), any());
        }

        @Test
        void cancelBid_shouldWithholdTenPercent_whenTheBidderCancelsItsOwnBid() {
            when(ClanTable.getInstance().getClan(BIDDER_CLAN)).thenReturn(bidderClan);

            WorldLoopExtension.runInPass(() -> {
                auction.setBid(bidder, BID);
                auction.cancelBid(BIDDER_CLAN);
            });

            verify(warehouse).addItem(ItemProcessType.REFUND, ADENA_ID, BID * 9 / 10, null, null);
        }

        @Test
        void cancelBid_shouldRefundInTheMoveThatDropsTheBid() {
            when(ClanTable.getInstance().getClan(BIDDER_CLAN)).thenReturn(bidderClan);
            final List<Boolean> refundedInMove = new ArrayList<>();
            doAnswer(_ -> {
                        refundedInMove.add(WorldPartition.writeBehind().isMoving());
                        return null;
                    })
                    .when(warehouse)
                    .addItem(eq(ItemProcessType.REFUND), eq(ADENA_ID), anyLong(), any(), any());

            final List<ClanHallBid> actual = WorldLoopExtension.callInPass(() -> {
                auctions.addAuction(auction);
                auction.setBid(bidder, BID);
                auction.cancelBid(BIDDER_CLAN);
                return auctions.bidRows(HALL);
            });

            assertThat(refundedInMove).containsExactly(true);
            assertThat(actual).isEmpty();
        }
    }

    @Nested
    class ConfirmAuction {
        private static final int SELLER = 268_435_458;
        private static final long LEASE = 300;

        private final Clan sellerClan = mock(Clan.class);
        private final ItemContainer sellerWarehouse = items.warehouse(sellerClan);
        private final Player seller = mock(Player.class);
        private final ClanHallTable halls = mock(ClanHallTable.class);
        private final AuctionableHall hall = mock(AuctionableHall.class);
        private final List<MockedStatic<?>> bridges = new ArrayList<>();
        private final List<Long> taken = new ArrayList<>();
        private final List<Long> given = new ArrayList<>();
        private ClanHallAuction sale;

        @BeforeEach
        void bindBridges() {
            final ClanTable clans = mock(ClanTable.class);
            bind(ClanTable.class, ClanTable::getInstance, clans);
            bind(ClanHallTable.class, ClanHallTable::getInstance, halls);
            when(sellerClan.getId()).thenReturn(SELLER);
            WorldLoopExtension.runInPass(() -> items.hold(sellerWarehouse, adena, 1_000_000));
            when(clans.getClan(SELLER)).thenReturn(sellerClan);
            when(clans.getClan(BIDDER_CLAN)).thenReturn(bidderClan);
            when(bidderClan.getLeader()).thenReturn(mock(ClanMember.class));
            when(seller.getClan()).thenReturn(sellerClan);
            when(seller.getClanId()).thenReturn(SELLER);
            when(seller.hasAccess(ClanAccess.HALL_AUCTION)).thenReturn(true);
            when(hall.getId()).thenReturn(HALL);
            when(hall.getOwnerId()).thenReturn(SELLER);
            when(hall.getLease()).thenReturn((int) LEASE);
            when(halls.getClanHallByOwner(sellerClan)).thenReturn(hall);
            when(halls.getAuctionableHallById(HALL)).thenReturn(hall);
            when(halls.loaded()).thenReturn(true);
            for (ItemContainer container : List.of(sellerWarehouse, warehouse)) {
                doAnswer(call -> {
                            taken.add(call.<Long>getArgument(2));
                            return call.callRealMethod();
                        })
                        .when(container)
                        .destroyItemByItemId(any(), eq(ADENA_ID), anyLong(), any(), any());
                doAnswer(call -> {
                            given.add(call.<Long>getArgument(2));
                            return call.callRealMethod();
                        })
                        .when(container)
                        .addItem(any(), eq(ADENA_ID), anyLong(), any(), any());
            }
            sale = new ClanHallAuction(hall, WEEK, STARTING_BID);
        }

        @AfterEach
        void releaseBridges() {
            bridges.forEach(MockedStatic::close);
        }

        private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
            final MockedStatic<T> bridge = mockStatic(type);
            bridge.when(getInstance).thenReturn(instance);
            bridges.add(bridge);
        }

        @Test
        void confirmAuction_shouldTakeTheDepositInTheMoveThatPutsTheHallOnSale() {
            final List<Boolean> takenInMove = new ArrayList<>();
            doAnswer(call -> {
                        takenInMove.add(WorldPartition.writeBehind().isMoving());
                        return call.callRealMethod();
                    })
                    .when(sellerWarehouse)
                    .destroyItemByItemId(ItemProcessType.FEE, ADENA_ID, LEASE, null, null);

            final ClanHallAuction actual = WorldLoopExtension.callInPass(() -> {
                sale.confirmAuction(seller);
                return auctions.getAuction(HALL);
            });

            assertThat(takenInMove).containsExactly(true);
            assertThat(actual).isSameAs(sale);
        }

        @Test
        void confirmAuction_shouldRefuseTheSale_whenTheDepositWasNotTaken() {
            empty(sellerWarehouse);

            final ClanHallAuction actual = WorldLoopExtension.callInPass(() -> {
                sale.confirmAuction(seller);
                return auctions.getAuction(HALL);
            });

            assertThat(actual).isNull();
            verify(seller).tell(MessageKey.THERE_IS_NOT_ENOUGH_ADENA_IN_THE_CLAN_HALL_WAREHOUSE);
        }

        @Test
        void confirmAuction_shouldTakeNoSecondDeposit_whenTheHallIsOnSaleAlready() {
            final ClanHallAuction second = new ClanHallAuction(hall, WEEK, STARTING_BID);

            WorldLoopExtension.runInPass(() -> {
                sale.confirmAuction(seller);
                second.confirmAuction(seller);
            });

            assertThat(taken).containsExactly(LEASE);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusedSellers")
        void confirmAuction_shouldTakeNoDepositAndTellThePlayer_whenItMayNotSell(
                Consumer<ConfirmAuction> state, MessageKey expected) {
            state.accept(this);

            final ClanHallAuction actual = WorldLoopExtension.callInPass(() -> {
                sale.confirmAuction(seller);
                return auctions.getAuction(HALL);
            });

            assertThat(actual).isNull();
            assertThat(taken).isEmpty();
            verify(seller).tell(expected);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("refusedSellers")
        void cancelAuction_shouldKeepTheSaleAndTellThePlayer_whenItMayNotSell(
                Consumer<ConfirmAuction> state, MessageKey expected) {
            final ClanHallAuction actual = WorldLoopExtension.callInPass(() -> {
                sale.confirmAuction(seller);
                state.accept(this);
                sale.cancelAuction(seller);
                return auctions.getAuction(HALL);
            });

            assertThat(actual).isSameAs(sale);
            verify(seller).tell(expected);
        }

        @Test
        void cancelAuction_shouldBanTheClanFromSellingForAWeek() {
            final long now = WorldLoopExtension.callInPass(() -> {
                sale.confirmAuction(seller);
                sale.cancelAuction(seller);
                return ClockBridge.wallMillis();
            });

            verify(sellerClan).banHallSalesUntil(now + WEEK.toMillis());
        }

        /** The page may have been opened before the ban. */
        @Test
        void sale_shouldBeRefused_whileTheClanIsBanned() {
            when(sellerClan.isBannedFromHallSales()).thenReturn(true);

            final List<Boolean> refused = WorldLoopExtension.callInPass(() -> {
                sale.confirmAuction(seller);
                return List.of(
                        ClanHallAuction.prepare(seller, WEEK, STARTING_BID) == null, auctions.getAuction(HALL) == null);
            });

            assertThat(refused).containsExactly(true, true);
            assertThat(taken).isEmpty();
            verify(seller, times(2)).tell(MessageKey.IT_HAS_NOT_YET_BEEN_SEVEN_DAYS_SINCE_CANCELING_AN_AUCTION);
        }

        static Stream<Arguments> refusedSellers() {
            return Stream.of(
                    refused(
                            "no hall auction privilege",
                            t -> when(t.seller.hasAccess(ClanAccess.HALL_AUCTION))
                                    .thenReturn(false),
                            MessageKey.YOU_DO_NOT_MEET_THE_REQUIREMENTS_TO_PARTICIPATE_IN_AN_AUCTION),
                    refused(
                            "the clan lost the hall",
                            t -> when(t.hall.getOwnerId()).thenReturn(0),
                            MessageKey.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL),
                    refused(
                            "the sale is another clan's",
                            t -> when(t.seller.getClanId()).thenReturn(BIDDER_CLAN),
                            MessageKey.THE_CLAN_DOES_NOT_OWN_A_CLAN_HALL));
        }

        private static Arguments refused(String name, Consumer<ConfirmAuction> state, MessageKey expected) {
            return Arguments.of(Named.of(name, state), expected);
        }

        @ParameterizedTest
        @ValueSource(ints = {1, 3, 7})
        void prepare_shouldOfferTheHallOfTheClan_forTheDaysOfTheDialog(int days) {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final ClanHallAuction prepared =
                        ClanHallAuction.prepare(seller, Duration.ofDays(days), PlayerConfig.MAX_ADENA);
                return List.of(
                        prepared.getId(), prepared.getSellerClanId(), prepared.getStartingBid(), prepared.getEndDate());
            });

            assertThat(actual)
                    .containsExactly(
                            HALL,
                            SELLER,
                            PlayerConfig.MAX_ADENA,
                            ClockBridge.wallMillis() + Duration.ofDays(days).toMillis());
        }

        @ParameterizedTest
        @ValueSource(ints = {0, 2, 25, -1})
        void prepare_shouldRefuseAndTellThePlayer_whenTheDialogOffersNoSuchDays(int days) {
            final ClanHallAuction actual = WorldLoopExtension.callInPass(
                    () -> ClanHallAuction.prepare(seller, Duration.ofDays(days), STARTING_BID));

            assertThat(actual).isNull();
            verify(seller).tell(ServerText.INVALID_AUCTION_DURATION);
        }

        @ParameterizedTest
        @ValueSource(longs = {-STARTING_BID, 0, Long.MAX_VALUE})
        void prepare_shouldRefuseAndTellThePlayer_whenTheStartingPriceIsWrong(long startingBid) {
            final ClanHallAuction actual =
                    WorldLoopExtension.callInPass(() -> ClanHallAuction.prepare(seller, WEEK, startingBid));

            assertThat(actual).isNull();
            verify(seller).tell(ServerText.INVALID_BID);
        }

        @Test
        void confirmAuction_shouldRunTheWholeTime_whenConfirmedLaterThanPrepared(ManualGameClock clock) {
            clock.advance(Duration.ofHours(2));

            final long actual = WorldLoopExtension.callInPass(() -> {
                sale.confirmAuction(seller);
                return sale.getEndDate();
            });

            assertThat(actual).isEqualTo(ClockBridge.wallMillis() + WEEK.toMillis());
        }

        @Test
        void confirmAuction_shouldEndTheSaleByItsTimer() {
            WorldLoopExtension.runInPass(() -> {
                sale.confirmAuction(seller);
                sale.setBid(bidder, BID);
            });

            WorldLoopExtension.passAfter(WEEK);

            verify(halls).setOwner(HALL, bidderClan);
            assertThat(WorldLoopExtension.callInPass(auctions::getAuctions)).isEmpty();
        }

        @Test
        void endAuction_shouldGiveBackNoMoreAdenaThanTheSaleTook_whenTheHallIsSold() {
            WorldLoopExtension.runInPass(() -> {
                sale.confirmAuction(seller);
                sale.setBid(bidder, BID);
                sale.endAuction();
            });

            assertThat(given.stream().mapToLong(Long::longValue).sum())
                    .isLessThanOrEqualTo(
                            taken.stream().mapToLong(Long::longValue).sum());
            assertThat(given).contains(LEASE);
        }
    }

    @Nested
    class CancelAuction {
        private static final int SELLER = 268_435_456;
        private static final int BIDDER = 268_435_457;
        private static final int WINNER = 268_435_459;
        private static final String HALL_NAME = "Moonstone Hall";

        private final ClanHallAuctionManager manager = mock(ClanHallAuctionManager.class);
        private final ClanHallTable halls = mock(ClanHallTable.class);
        private final List<ClanHallAuction> auctions = new ArrayList<>();
        private final List<MockedStatic<?>> bridges = new ArrayList<>();

        private final ClanTable clans = mock(ClanTable.class);
        private final ClanHallData hallData = mock(ClanHallData.class);
        private final RecordingPort memberPort = new RecordingPort();

        @BeforeEach
        void bindBridges() {
            bind(ClanHallAuctionManager.class, ClanHallAuctionManager::getInstance, manager);
            bind(ClanHallTable.class, ClanHallTable::getInstance, halls);
            bind(ClanTable.class, ClanTable::getInstance, clans);
            bind(ClanHallData.class, ClanHallData::getInstance, hallData);

            doAnswer(invocation -> auctions.add(invocation.getArgument(0)))
                    .when(manager)
                    .addAuction(any());
            doAnswer(invocation -> auctions.remove(invocation.<ClanHallAuction>getArgument(0)))
                    .when(manager)
                    .removeAuction(any());
            when(halls.loaded()).thenReturn(true);
            final AuctionableHall hall = mock(AuctionableHall.class);
            when(hall.getOwnerId()).thenReturn(SELLER);
            when(halls.getAuctionableHallById(HALL)).thenReturn(hall);
            when(clans.getClan(anyInt())).thenReturn(mock(Clan.class));
        }

        @AfterEach
        void releaseBridges() {
            bridges.forEach(MockedStatic::close);
        }

        private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
            final MockedStatic<T> bridge = mockStatic(type);
            bridge.when(getInstance).thenReturn(instance);
            bridges.add(bridge);
        }

        private static Player seller() {
            final Player seller = mock(Player.class);
            final Clan clan = mock(Clan.class);
            when(seller.getClan()).thenReturn(clan);
            when(seller.getClanId()).thenReturn(SELLER);
            when(seller.hasAccess(ClanAccess.HALL_AUCTION)).thenReturn(true);
            return seller;
        }

        private ClanHallAuction storedSale(List<ClanHallBid> bids) {
            final ClanHallAuction sale = new ClanHallAuction(
                    ClanHallAuctionRow.builder()
                            .clanHallId(HALL)
                            .sellerClanId(SELLER)
                            .startingBid(STARTING_BID)
                            .endDate(ClockBridgeExtension.WALL_START.plusSeconds(86_400))
                            .build(),
                    bids);
            auctions.add(sale);
            return sale;
        }

        private ClanHallAuction storedSale() {
            return storedSale(List.of());
        }

        @Test
        void cancelWithFullRefunds_shouldRefundEveryBidInFull_andTellTheBiddersTheAuctionEnded() {
            final Clan bidding = mock(Clan.class);
            final ItemContainer bidderWarehouse = mock(ItemContainer.class);
            when(bidding.getWarehouse()).thenReturn(bidderWarehouse);
            when(bidderWarehouse.adenaRoom()).thenReturn(Long.MAX_VALUE);
            when(bidding.getHideoutId()).thenReturn(OTHER_HALL);
            when(clans.getClan(BIDDER)).thenReturn(bidding);
            final Player member = mock(Player.class);
            when(member.getPort()).thenReturn(memberPort);
            when(bidding.getOnlineMembers(0)).thenReturn(List.of(member));
            when(hallData.getClanHall(HALL))
                    .thenReturn(
                            ClanHallTemplate.builder().id(HALL).name(HALL_NAME).build());

            WorldLoopExtension.runInPass(() -> storedSale(List.of(ClanHallBid.builder()
                            .clanId(BIDDER)
                            .bid(BID)
                            .timeBid(ClockBridgeExtension.WALL_START)
                            .build()))
                    .cancelWithFullRefunds());

            verify(bidderWarehouse).addItem(ItemProcessType.REFUND, ADENA_ID, BID, null, null);
            assertThat(memberPort.events())
                    .containsExactly(
                            MessageShown.of(MessageKey.CLAN_HALL_AUCTION_ENDED, new MessageParam.Text(HALL_NAME)));
            verify(bidding, never()).getLeader();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("sellerSideEnds")
        void sellerSideEnd_shouldWithholdTenPercentOfALosingBid(Consumer<ClanHallAuction> end) {
            final Clan winning = mock(Clan.class);
            when(winning.getLeader()).thenReturn(mock(ClanMember.class));
            when(clans.getClan(WINNER)).thenReturn(winning);
            final Clan bidding = mock(Clan.class);
            final ItemContainer bidderWarehouse = mock(ItemContainer.class);
            when(bidding.getWarehouse()).thenReturn(bidderWarehouse);
            when(bidderWarehouse.adenaRoom()).thenReturn(Long.MAX_VALUE);
            when(clans.getClan(BIDDER)).thenReturn(bidding);

            WorldLoopExtension.runInPass(() -> end.accept(storedSale(List.of(
                    ClanHallBid.builder()
                            .clanId(WINNER)
                            .bid(BID + 100)
                            .timeBid(ClockBridgeExtension.WALL_START)
                            .build(),
                    ClanHallBid.builder()
                            .clanId(BIDDER)
                            .bid(BID)
                            .timeBid(ClockBridgeExtension.WALL_START)
                            .build()))));

            verify(bidderWarehouse).addItem(ItemProcessType.REFUND, ADENA_ID, BID * 9 / 10, null, null);
        }

        static Stream<Named<Consumer<ClanHallAuction>>> sellerSideEnds() {
            return Stream.of(
                    Named.of("the seller cancels the sale", sale -> sale.cancelAuction(seller())),
                    Named.of("the sale ends with a bid", ClanHallAuction::endAuction));
        }

        @Test
        void endAuction_shouldRefundALoserThatOwnsAHall_andCongratulateTheWinnerOnly() {
            final Clan winning = mock(Clan.class);
            final Player winner = leaderOf(winning);
            when(clans.getClan(WINNER)).thenReturn(winning);
            final Clan losing = mock(Clan.class);
            final Player loser = leaderOf(losing);
            final ItemContainer losingWarehouse = mock(ItemContainer.class);
            when(losing.getWarehouse()).thenReturn(losingWarehouse);
            when(losingWarehouse.adenaRoom()).thenReturn(Long.MAX_VALUE);
            when(losing.getHideoutId()).thenReturn(OTHER_HALL);
            when(clans.getClan(BIDDER)).thenReturn(losing);

            WorldLoopExtension.runInPass(() -> storedSale(List.of(
                            ClanHallBid.builder()
                                    .clanId(WINNER)
                                    .bid(BID + 100)
                                    .timeBid(ClockBridgeExtension.WALL_START)
                                    .build(),
                            ClanHallBid.builder()
                                    .clanId(BIDDER)
                                    .bid(BID)
                                    .timeBid(ClockBridgeExtension.WALL_START)
                                    .build()))
                    .endAuction());

            verify(losingWarehouse).addItem(ItemProcessType.REFUND, ADENA_ID, BID * 9 / 10, null, null);
            verify(winner).tell(ServerText.CLAN_HALL_WON);
            verify(loser, never()).tell(any(TextKey.class));
        }

        @ParameterizedTest
        @ValueSource(classes = {AuctionableHall.class, SiegableHall.class})
        void endAuction_shouldSellToTheNextBidder_whenTheHighestOwnsAHallByThen(Class<? extends ClanHall> kind) {
            final Clan owning = clanWithAHall(WINNER, kind);
            final Clan next = mock(Clan.class);
            when(next.getLeader()).thenReturn(mock(ClanMember.class));
            when(clans.getClan(BIDDER)).thenReturn(next);

            WorldLoopExtension.runInPass(() -> storedSale(List.of(
                            ClanHallBid.builder()
                                    .clanId(WINNER)
                                    .bid(BID + 100)
                                    .timeBid(ClockBridgeExtension.WALL_START)
                                    .build(),
                            ClanHallBid.builder()
                                    .clanId(BIDDER)
                                    .bid(BID)
                                    .timeBid(ClockBridgeExtension.WALL_START)
                                    .build()))
                    .endAuction());

            verify(halls).setOwner(HALL, next);
            verify(halls, never()).setOwner(HALL, owning);
            verify(warehouse).addItem(ItemProcessType.REFUND, ADENA_ID, (BID + 100) * 9 / 10, null, null);
        }

        @ParameterizedTest
        @ValueSource(classes = {AuctionableHall.class, SiegableHall.class})
        void endAuction_shouldLeaveTheHallUnsold_whenTheOnlyBidderOwnsAHallByThen(Class<? extends ClanHall> kind) {
            clanWithAHall(BIDDER, kind);

            WorldLoopExtension.runInPass(() -> storedSale(List.of(ClanHallBid.builder()
                            .clanId(BIDDER)
                            .bid(BID)
                            .timeBid(ClockBridgeExtension.WALL_START)
                            .build()))
                    .endAuction());

            verify(halls, never()).setOwner(anyInt(), any());
            verify(warehouse).addItem(ItemProcessType.REFUND, ADENA_ID, BID * 9 / 10, null, null);
            assertThat(auctions).isEmpty();
        }

        @Test
        void endAuction_shouldGoOnForAnotherWeek_whenTheOnlyBidderAtAnNpcOwnsAHallByThen() {
            clanWithAHall(BIDDER, SiegableHall.class);

            final ClanHallAuction sale = WorldLoopExtension.callInPass(() -> {
                final ClanHallAuction ofTheNpc = new ClanHallAuction(
                        ClanHallAuctionRow.builder()
                                .clanHallId(HALL)
                                .startingBid(STARTING_BID)
                                .endDate(ClockBridgeExtension.WALL_START.plusSeconds(60))
                                .build(),
                        List.of(ClanHallBid.builder()
                                .clanId(BIDDER)
                                .bid(BID)
                                .timeBid(ClockBridgeExtension.WALL_START)
                                .build()));
                auctions.add(ofTheNpc);
                ofTheNpc.endAuction();
                return ofTheNpc;
            });

            verify(halls, never()).setOwner(anyInt(), any());
            verify(warehouse).addItem(ItemProcessType.REFUND, ADENA_ID, BID * 9 / 10, null, null);
            assertThat(auctions).containsExactly(sale);
            assertThat(WorldLoopExtension.callInPass(() -> List.of(sale.getBidderCount(), sale.getHighestBidderId())))
                    .containsOnly(0);
            assertThat(WorldLoopExtension.callInPass(sale::getEndDate))
                    .isEqualTo(
                            WorldLoopExtension.callInPass(ClockBridge::wallMillis) + ClanHallAuction.AUCTION_LENGTH_MS);
        }

        private Clan clanWithAHall(int clanId, Class<? extends ClanHall> kind) {
            final Clan clan = mock(Clan.class);
            when(clan.getWarehouse()).thenReturn(warehouse);
            when(clan.getLeader()).thenReturn(mock(ClanMember.class));
            when(clans.getClan(clanId)).thenReturn(clan);
            when(halls.getAbstractHallByOwner(clan)).thenAnswer(_ -> mock(kind));
            return clan;
        }

        private static Player leaderOf(Clan clan) {
            final Player leader = mock(Player.class);
            when(clan.getLeaderPlayer()).thenReturn(leader);
            return leader;
        }

        @Test
        void cancelAuction_shouldCancelScheduledEnd(Loop world) {
            final List<Integer> timers = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                timers.add(world.timers(TimeBase.GAME).size());
                final ClanHallAuction sale = storedSale();
                timers.add(world.timers(TimeBase.GAME).size());
                sale.cancelAuction(seller());
                timers.add(world.timers(TimeBase.GAME).size());
            });

            final int before = timers.getFirst();
            assertThat(timers).containsExactly(before, before + 1, before);
        }

        @Test
        void cancelAuction_shouldDeleteTheSaleInTheMoveThatRefundsItsBids() {
            final List<Boolean> deletedInMove = new ArrayList<>();
            doAnswer(_ -> deletedInMove.add(WorldPartition.writeBehind().isMoving()))
                    .when(manager)
                    .removeAuction(any());

            WorldLoopExtension.runInPass(() -> storedSale().cancelAuction(seller()));

            assertThat(deletedInMove).containsExactly(true);
        }

        @Test
        void endAuction_shouldKeepNextAuction_whenCancelledSaleHadNoBids() {
            final ClanHallAuction next = mock(ClanHallAuction.class);
            when(next.getId()).thenReturn(HALL);
            WorldLoopExtension.runInPass(() -> {
                final ClanHallAuction sale = storedSale();
                sale.cancelAuction(seller());
                auctions.add(next);
                sale.endAuction();
            });

            assertThat(auctions).containsExactly(next);
        }

        @Test
        void endAuction_shouldNotSellHall_whenCancelledSaleHadBids() {
            WorldLoopExtension.runInPass(() -> {
                final ClanHallAuction sale = storedSale(List.of(ClanHallBid.builder()
                        .clanId(BIDDER)
                        .bid(BID)
                        .timeBid(ClockBridgeExtension.WALL_START)
                        .build()));
                sale.cancelAuction(seller());
                sale.endAuction();
            });

            verify(halls, never()).setOwner(anyInt(), any());
            verify(manager).removeAuction(any());
        }

        @Test
        void endAuction_shouldDeleteTheStoredSale_whenItEndsWithoutBids() {
            final ClanHallAuction next = mock(ClanHallAuction.class);
            when(next.getId()).thenReturn(HALL);

            WorldLoopExtension.runInPass(() -> {
                final ClanHallAuction sale = storedSale();
                auctions.add(next);
                sale.endAuction();
            });

            assertThat(auctions).containsExactly(next);
            verify(manager).removeAuction(any());
            verify(halls, never()).setOwner(anyInt(), any());
        }
    }
}
