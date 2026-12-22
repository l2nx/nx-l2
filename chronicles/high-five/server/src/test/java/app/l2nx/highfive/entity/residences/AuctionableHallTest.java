/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.residences;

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
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregatePart;
import app.l2nx.engine.core.persistence.aggregate.PartWriter;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.item.enums.ItemProcessType;
import app.l2nx.highfive.entity.item.instance.Item;
import app.l2nx.highfive.entity.itemcontainer.Inventory;
import app.l2nx.highfive.entity.itemcontainer.ItemContainer;
import app.l2nx.highfive.managers.ClanHallAuctionAggregate;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.auction.ClanHallAuctionRepository;
import app.l2nx.highfive.repository.auction.model.ClanHallAuctionRow;
import app.l2nx.highfive.repository.auction.model.ClanHallBid;
import app.l2nx.highfive.repository.residence.ClanHallFunctionRepository;
import app.l2nx.highfive.repository.residence.ClanHallStateRepository;
import app.l2nx.highfive.repository.residence.model.ClanHallFunctionRow;
import app.l2nx.highfive.repository.residence.model.ClanHallState;
import app.l2nx.highfive.util.StatSet;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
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
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock("PlayerConfig")
@ResourceLock(WorldLoopExtension.LOCK)
class AuctionableHallTest {
    private static final int HALL = 22;
    private static final int UNLOADED_CLAN = 268_435_456;
    private static final long PAID_UNTIL = ClockBridgeExtension.WALL_START.toEpochMilli() + 86_400_000L;

    private MockedStatic<ClanTable> clanTable;

    @BeforeEach
    void bindBridges() {
        final ClanTable clans = mock(ClanTable.class);
        when(clans.getClan(anyInt())).thenReturn(null);
        clanTable = mockStatic(ClanTable.class);
        clanTable.when(ClanTable::getInstance).thenReturn(clans);
        new ClanHallTable(
                mock(ClanHallStateRepository.class),
                mock(ClanHallFunctionRepository.class),
                mock(JdbcAggregateOperations.class));
    }

    @AfterEach
    void releaseClanTable() {
        clanTable.close();
    }

    private static StatSet hallOwnedBy(int ownerId) {
        final StatSet set = new StatSet();
        set.set("id", HALL);
        set.set("name", "Moonstone Hall");
        set.set("ownerId", ownerId);
        set.set("lease", 100_000);
        set.set("desc", "Auctionable hall");
        set.set("location", "Gludio");
        set.set("paidUntil", PAID_UNTIL);
        set.set("grade", 1);
        set.set("paid", true);
        return set;
    }

    @Nested
    class OwnershipCheck {
        private final AuctionableHall hall =
                WorldLoopExtension.callInPass(() -> new AuctionableHall(hallOwnedBy(0), List.of()));

        @ParameterizedTest(name = "{0}")
        @MethodSource("ownerCheckedCalls")
        void ownerCheckedCall_shouldThrow_whenCalledOffTheLoop(Consumer<AuctionableHall> call) {
            assertThatThrownBy(() -> call.accept(hall))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("touched from thread");
        }

        static Stream<Named<Consumer<AuctionableHall>>> ownerCheckedCalls() {
            return Stream.of(
                    Named.of("getPaidUntil (accessor)", AuctionableHall::getPaidUntil),
                    Named.of("getGrade", AuctionableHall::getGrade),
                    Named.of("getLease", AuctionableHall::getLease),
                    Named.of("getPaid", AuctionableHall::getPaid),
                    Named.of("free", AuctionableHall::free),
                    Named.of("setOwner", h -> h.setOwner(null)),
                    Named.of("stateRows", AuctionableHall::stateRows));
        }
    }

    @Nested
    class SetOwner {
        @Test
        void setOwner_shouldKeepOnePendingFee_whenTheHallChangesOwner(Loop world) {
            final Clan first = mock(Clan.class);
            when(first.getId()).thenReturn(268_435_457);
            final Clan second = mock(Clan.class);
            when(second.getId()).thenReturn(268_435_458);

            final List<Integer> actual = WorldLoopExtension.callInPass(() -> {
                final AuctionableHall hall = new AuctionableHall(hallOwnedBy(0), List.of());
                final int base = world.timers(TimeBase.GAME).size();
                hall.setOwner(first);
                final int firstOwner = world.timers(TimeBase.GAME).size() - base;
                hall.free();
                hall.setOwner(second);
                return List.of(firstOwner, world.timers(TimeBase.GAME).size() - base, hall.getOwnerId());
            });

            assertThat(actual).containsExactly(1, 1, 268_435_458);
        }
    }

    @Nested
    class ReleaseUnloadedOwner {
        @Test
        void releaseUnloadedOwner_shouldFreeHallAndStoreNoOwner_whenOwnerClanIsNotLoaded() {
            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                final AuctionableHall hall = new AuctionableHall(hallOwnedBy(UNLOADED_CLAN), List.of());
                hall.releaseUnloadedOwner();
                return List.of(hall.getOwnerId(), hall.isFree(), hall.getPaidUntil(), hall.getPaid(), hall.stateRows());
            });

            assertThat(actual)
                    .containsExactly(
                            0,
                            true,
                            0L,
                            false,
                            List.of(ClanHallState.builder().clanHallId(HALL).build()));
        }

        @Test
        void releaseUnloadedOwner_shouldDropTheStoredFunctions_whenOwnerClanIsNotLoaded() {
            final ClanHallFunctionRow teleport = ClanHallFunctionRow.builder()
                    .id(new ClanHallFunctionRow.Key(HALL, ClanHall.FUNC_TELEPORT))
                    .functionLevel(1)
                    .rateMs(1)
                    .build();

            final List<ClanHallFunctionRow> actual = WorldLoopExtension.callInPass(() -> {
                final AuctionableHall hall = new AuctionableHall(hallOwnedBy(UNLOADED_CLAN), List.of(teleport));
                hall.releaseUnloadedOwner();
                return hall.functionRows();
            });

            assertThat(actual).isEmpty();
        }

        @Test
        void releaseUnloadedOwner_shouldDoNothing_whenHallHasNoOwner() {
            final long actual = WorldLoopExtension.callInPass(() -> {
                final AuctionableHall hall = new AuctionableHall(hallOwnedBy(0), List.of());
                hall.releaseUnloadedOwner();
                return hall.getPaidUntil();
            });

            assertThat(actual).isEqualTo(PAID_UNTIL);
        }
    }

    @Nested
    class ChargeFee {
        @Test
        void chargeFee_shouldCommitThePaidHallWithTheLease_inOneLinkedSave() {
            final int clanId = 268_435_459;
            final Clan clan = mock(Clan.class);
            final ItemContainer warehouse = mock(ItemContainer.class);
            when(clan.getId()).thenReturn(clanId);
            when(clan.getWarehouse()).thenReturn(warehouse);
            when(warehouse.getAdena()).thenReturn(200_000L);
            when(ClanTable.getInstance().getClan(clanId)).thenReturn(clan);
            // The clan warehouse's side of the move: its rows commit with the hall.
            when(warehouse.destroyItemByItemId(
                            eq(ItemProcessType.FEE), eq(Inventory.ADENA_ID), eq(100_000L), any(), any()))
                    .thenAnswer(_ -> {
                        WorldPartition.writeBehind().link(List.of(UUID.randomUUID()), List.of());
                        return mock(Item.class);
                    });
            final List<ClanHallState> actual = new ArrayList<>();
            final StatSet due = hallOwnedBy(clanId);
            due.set("paidUntil", ClockBridgeExtension.WALL_START.toEpochMilli());

            WorldLoopExtension.runInPass(() -> {
                final AuctionableHall hall = new AuctionableHall(due, List.of());
                WorldPartition.writeBehind()
                        .register(new ClanHallAggregate(
                                hall.getPersistentId(),
                                List.of(AggregatePart.keyed(
                                        "clan_hall_states",
                                        hall.stateRows(),
                                        hall::stateRows,
                                        ClanHallState::clanHallId,
                                        recording(actual),
                                        List::of))));
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThat(actual)
                    .extracting(ClanHallState::paid, ClanHallState::paidUntil)
                    .containsExactly(tuple(true, ClockBridgeExtension.WALL_START.plus(Duration.ofDays(7))));
        }

        @Test
        void chargeFee_shouldLeaveTheHallUnpaid_whenTheWarehouseDoesNotPay() {
            final int clanId = 268_435_460;
            final Clan clan = mock(Clan.class);
            final ItemContainer warehouse = mock(ItemContainer.class);
            when(clan.getWarehouse()).thenReturn(warehouse);
            when(warehouse.getAdena()).thenReturn(200_000L);
            when(ClanTable.getInstance().getClan(clanId)).thenReturn(clan);
            final long dueAt = ClockBridgeExtension.WALL_START.toEpochMilli();
            final StatSet due = hallOwnedBy(clanId);
            due.set("paidUntil", dueAt);

            final AuctionableHall hall = WorldLoopExtension.callInPass(() -> new AuctionableHall(due, List.of()));

            assertThat(WorldLoopExtension.callInPass(() -> List.of(hall.getPaid(), hall.getPaidUntil())))
                    .containsExactly(false, dueAt);
        }

        @Test
        void chargeFee_shouldReplaceTheSaleOfTheFormerOwnerByOneNpcSale_whenTheHallIsRevoked() {
            final int ownerId = 268_435_461;
            final int bidderId = 268_435_462;
            final Clan owner = mock(Clan.class);
            final ItemContainer ownerWarehouse = mock(ItemContainer.class);
            when(owner.getWarehouse()).thenReturn(ownerWarehouse);
            when(ClanTable.getInstance().getClan(ownerId)).thenReturn(owner);
            final Clan bidder = mock(Clan.class);
            final ItemContainer bidderWarehouse = mock(ItemContainer.class);
            when(bidder.getWarehouse()).thenReturn(bidderWarehouse);
            when(bidderWarehouse.adenaRoom()).thenReturn(Long.MAX_VALUE);
            when(ClanTable.getInstance().getClan(bidderId)).thenReturn(bidder);
            final ClanHallAuctionRepository repository = mock(ClanHallAuctionRepository.class);
            when(repository.findAllIds()).thenReturn(List.of(HALL));
            when(repository.find(HALL))
                    .thenReturn(Optional.of(ClanHallAuctionRow.builder()
                            .clanHallId(HALL)
                            .sellerClanId(ownerId)
                            .startingBid(100)
                            .endDate(ClockBridgeExtension.WALL_START.plus(Duration.ofDays(1)))
                            .build()));
            when(repository.findBids(HALL))
                    .thenReturn(List.of(ClanHallBid.builder()
                            .clanId(bidderId)
                            .bid(500)
                            .timeBid(ClockBridgeExtension.WALL_START)
                            .build()));
            final ClanHallData hallData = mock(ClanHallData.class);
            when(hallData.getClanHall(HALL))
                    .thenReturn(ClanHallTemplate.builder()
                            .id(HALL)
                            .name("Moonstone Hall")
                            .auctionStartingBid(1_000L)
                            .build());
            final ClanHallTable halls = mock(ClanHallTable.class);
            when(halls.loaded()).thenReturn(true);
            final StatSet overdue = hallOwnedBy(ownerId);
            overdue.set("paid", false);
            overdue.set(
                    "paidUntil",
                    ClockBridgeExtension.WALL_START.minus(Duration.ofDays(8)).toEpochMilli());
            // The members are told right after the move, while its aggregates still wait for their common write.
            final List<Boolean> linked = new ArrayList<>();
            doAnswer(_ -> {
                        for (String type : List.of(ClanHallAggregate.TYPE, ClanHallAuctionAggregate.TYPE)) {
                            linked.add(WorldPartition.writeBehind().isLinked(AggregateIds.named(type, HALL)));
                        }
                        return null;
                    })
                    .when(owner)
                    .broadcastToOnlineMembers(any(ViewEvent.class));
            final long maxAdena = PlayerConfig.MAX_ADENA;
            PlayerConfig.MAX_ADENA = 1_000_000;

            try (MockedStatic<ClanHallTable> hallTable = mockStatic(ClanHallTable.class);
                    MockedStatic<ClanHallData> data = mockStatic(ClanHallData.class)) {
                hallTable.when(ClanHallTable::getInstance).thenReturn(halls);
                data.when(ClanHallData::getInstance).thenReturn(hallData);
                final ClanHallAuctionManager auctions = WorldLoopExtension.callInPass(() -> {
                    final ClanHallAuctionManager manager = new ClanHallAuctionManager(repository);
                    manager.load();
                    final AuctionableHall hall = new AuctionableHall(overdue, List.of());
                    doAnswer(_ -> {
                                hall.free();
                                return null;
                            })
                            .when(halls)
                            .setFree(HALL);
                    return manager;
                });
                // Past the end of the sale of the former owner.
                WorldLoopExtension.passAfter(Duration.ofDays(1));

                final List<Integer> sellers = WorldLoopExtension.callInPass(() -> auctions.getAuctions().stream()
                        .map(ClanHallAuction::getSellerClanId)
                        .toList());
                assertThat(sellers).as("sellers, 0 for the NPC").containsExactly(0);
            } finally {
                PlayerConfig.MAX_ADENA = maxAdena;
            }

            assertThat(linked).as("hall and sale in one move").containsExactly(true, true);
            verify(bidderWarehouse).addItem(ItemProcessType.REFUND, Inventory.ADENA_ID, 500, null, null);
            verify(ownerWarehouse, never()).addItem(any(), anyInt(), anyLong(), any(), any());
        }

        private static PartWriter<ClanHallState> recording(List<ClanHallState> written) {
            return new PartWriter<>() {
                @Override
                public List<ClanHallState> insert(List<ClanHallState> rows) {
                    written.addAll(rows);
                    return rows;
                }

                @Override
                public List<ClanHallState> update(List<ClanHallState> rows) {
                    written.addAll(rows);
                    return rows;
                }

                @Override
                public void delete(Collection<ClanHallState> rows) {}
            };
        }
    }
}
