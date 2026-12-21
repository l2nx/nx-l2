/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.residences;

import static app.l2nx.highfive.entity.itemcontainer.Inventory.ADENA_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.loop.Loop;
import app.l2nx.engine.core.loop.timer.TimeBase;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.entity.residences.ClanHallAuction.Bidder;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.network.SystemMessageId;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.auction.ClanHallAuctionRepository;
import app.l2nx.highfive.repository.auction.model.ClanHallAuctionRow;
import app.l2nx.highfive.repository.auction.model.ClanHallBid;
import java.lang.invoke.MethodHandles;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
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

    private final ClanHallAuctionRepository repository = mock(ClanHallAuctionRepository.class);
    private final Player bidder = mock(Player.class);
    private final Clan bidderClan = mock(Clan.class);
    private final ItemContainer warehouse = mock(ItemContainer.class);

    private long maxAdena;
    private ClanHallAuctionManager auctions;
    private ClanHallAuction auction;

    @BeforeEach
    void createAuction() throws IllegalAccessException {
        // Class init before the config is set: the order that froze the adena cap at 0 in production.
        MethodHandles.lookup().ensureInitialized(Inventory.class);
        maxAdena = PlayerConfig.MAX_ADENA;
        PlayerConfig.MAX_ADENA = 99_900_000_000L;
        auctions = new ClanHallAuctionManager(repository);
        when(bidder.getClan()).thenReturn(bidderClan);
        when(bidder.getClanId()).thenReturn(BIDDER_CLAN);
        when(bidderClan.getWarehouse()).thenReturn(warehouse);
        when(warehouse.getAdena()).thenReturn(1_000L);
        auction = new ClanHallAuction(HALL, mock(Clan.class), ClanHallAuction.AUCTION_LENGTH_MS, STARTING_BID, "Hall");
    }

    @AfterEach
    void restoreConfig() {
        PlayerConfig.MAX_ADENA = maxAdena;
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
                    Named.of("deleteAuctionFromDB", ClanHallAuction::deleteAuctionFromDB),
                    Named.of("endAuction (former synchronized)", ClanHallAuction::endAuction),
                    Named.of("cancelBid (former synchronized)", a -> a.cancelBid(BIDDER_CLAN)),
                    Named.of("cancelAuction (former synchronized)", ClanHallAuction::cancelAuction),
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

        @BeforeEach
        void bindClanTable() {
            clanTable = mockStatic(ClanTable.class);
            clanTable.when(ClanTable::getInstance).thenReturn(mock(ClanTable.class));
        }

        @AfterEach
        void releaseClanTable() {
            clanTable.close();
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
            when(other.getClan()).thenReturn(otherClan);
            when(other.getClanId()).thenReturn(BIDDER_CLAN + 1);
            when(otherClan.getWarehouse()).thenReturn(warehouse);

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
            when(warehouse.destroyItemByItemId(ItemProcessType.BUY, ADENA_ID, BID, bidder, bidder))
                    .thenAnswer(_ -> {
                        paidInMove.add(WorldPartition.writeBehind().isMoving());
                        return null;
                    });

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
        private final ItemContainer sellerWarehouse = mock(ItemContainer.class);
        private final Player seller = mock(Player.class);
        private final ClanHallTable halls = mock(ClanHallTable.class);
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
            when(sellerClan.getWarehouse()).thenReturn(sellerWarehouse);
            when(clans.getClan(SELLER)).thenReturn(sellerClan);
            when(clans.getClan(BIDDER_CLAN)).thenReturn(bidderClan);
            when(bidderClan.getLeader()).thenReturn(mock(ClanMember.class));
            final AuctionableHall hall = mock(AuctionableHall.class);
            when(hall.getLease()).thenReturn((int) LEASE);
            when(halls.getAuctionableHallById(HALL)).thenReturn(hall);
            when(halls.loaded()).thenReturn(true);
            for (ItemContainer container : List.of(sellerWarehouse, warehouse)) {
                when(container.destroyItemByItemId(any(), eq(ADENA_ID), anyLong(), any(), any()))
                        .thenAnswer(call -> {
                            taken.add(call.<Long>getArgument(2));
                            return null;
                        });
                when(container.addItem(any(), eq(ADENA_ID), anyLong(), any(), any()))
                        .thenAnswer(call -> {
                            given.add(call.<Long>getArgument(2));
                            return null;
                        });
            }
            sale = new ClanHallAuction(HALL, sellerClan, ClanHallAuction.AUCTION_LENGTH_MS, STARTING_BID, "Hall");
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
            when(sellerWarehouse.getAdena()).thenReturn(LEASE);
            final List<Boolean> takenInMove = new ArrayList<>();
            when(sellerWarehouse.destroyItemByItemId(ItemProcessType.FEE, ADENA_ID, LEASE, null, null))
                    .thenAnswer(_ -> {
                        takenInMove.add(WorldPartition.writeBehind().isMoving());
                        return null;
                    });

            final ClanHallAuction actual = WorldLoopExtension.callInPass(() -> {
                sale.confirmAuction(seller);
                return auctions.getAuction(HALL);
            });

            assertThat(takenInMove).containsExactly(true);
            assertThat(actual).isSameAs(sale);
        }

        @Test
        void confirmAuction_shouldRefuseTheSale_whenTheWarehouseLacksTheDeposit() {
            when(sellerWarehouse.getAdena()).thenReturn(LEASE - 1);

            final ClanHallAuction actual = WorldLoopExtension.callInPass(() -> {
                sale.confirmAuction(seller);
                return auctions.getAuction(HALL);
            });

            assertThat(actual).isNull();
            assertThat(taken).isEmpty();
            verify(seller).sendPacket(SystemMessageId.THERE_IS_NOT_ENOUGH_ADENA_IN_THE_CLAN_HALL_WAREHOUSE);
        }

        @Test
        void confirmAuction_shouldTakeNoSecondDeposit_whenTheHallIsOnSaleAlready() {
            when(sellerWarehouse.getAdena()).thenReturn(2 * LEASE);
            final ClanHallAuction second =
                    new ClanHallAuction(HALL, sellerClan, ClanHallAuction.AUCTION_LENGTH_MS, STARTING_BID, "Hall");

            WorldLoopExtension.runInPass(() -> {
                sale.confirmAuction(seller);
                second.confirmAuction(seller);
            });

            assertThat(taken).containsExactly(LEASE);
        }

        @Test
        void endAuction_shouldGiveBackNoMoreAdenaThanTheSaleTook_whenTheHallIsSold() {
            when(sellerWarehouse.getAdena()).thenReturn(LEASE);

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
        private final ClientPort memberPort = mock(ClientPort.class);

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
            when(halls.getAuctionableHallById(HALL)).thenReturn(mock(AuctionableHall.class));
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
        void cancelForDissolvedSeller_shouldRefundEveryBidInFull_andTellTheBiddersTheAuctionEnded() {
            final Clan bidding = mock(Clan.class);
            final ItemContainer bidderWarehouse = mock(ItemContainer.class);
            when(bidding.getWarehouse()).thenReturn(bidderWarehouse);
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
                    .cancelForDissolvedSeller());

            verify(bidderWarehouse).addItem(ItemProcessType.REFUND, ADENA_ID, BID, null, null);
            verify(memberPort)
                    .emit(MessageShown.of(MessageKey.CLAN_HALL_AUCTION_ENDED, new MessageParam.Text(HALL_NAME)));
            verify(bidding, never()).getLeader();
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("sellerSideEnds")
        void sellerSideEnd_shouldWithholdTenPercentOfALosingBid(Consumer<ClanHallAuction> end) {
            final Clan winning = mock(Clan.class);
            when(clans.getClan(WINNER)).thenReturn(winning);
            final Clan bidding = mock(Clan.class);
            final ItemContainer bidderWarehouse = mock(ItemContainer.class);
            when(bidding.getWarehouse()).thenReturn(bidderWarehouse);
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
                    Named.of("the seller cancels the sale", ClanHallAuction::cancelAuction),
                    Named.of("the sale ends with a bid", ClanHallAuction::endAuction));
        }

        @Test
        void cancelAuction_shouldCancelScheduledEnd(Loop world) {
            final List<Integer> timers = new ArrayList<>();

            WorldLoopExtension.runInPass(() -> {
                timers.add(world.timers(TimeBase.GAME).size());
                final ClanHallAuction sale = storedSale();
                timers.add(world.timers(TimeBase.GAME).size());
                sale.cancelAuction();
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

            WorldLoopExtension.runInPass(() -> storedSale().cancelAuction());

            assertThat(deletedInMove).containsExactly(true);
        }

        @Test
        void endAuction_shouldKeepNextAuction_whenCancelledSaleHadNoBids() {
            final ClanHallAuction next = mock(ClanHallAuction.class);
            when(next.getId()).thenReturn(HALL);
            WorldLoopExtension.runInPass(() -> {
                final ClanHallAuction sale = storedSale();
                sale.cancelAuction();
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
                sale.cancelAuction();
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
