/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.residence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.mail.SystemMailOutcome;
import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.clan.ClanAccess;
import app.l2nx.highfive.entity.clan.ClanMember;
import app.l2nx.highfive.entity.residences.ClanHallAuction;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.mail.WorldMail;
import app.l2nx.highfive.managers.ClanHallAuctionAggregate;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.auction.ClanHallAuctionRepository;
import app.l2nx.highfive.repository.auction.model.ClanHallAuctionRow;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionDefinition;

/** The sale of one clan hall: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallAuctionAggregateWriteTest extends RepositoryTest {
    private static final AtomicInteger HALL_IDS = new AtomicInteger(6100);
    private static final Instant WALL = WorldLoopExtension.WALL_START;

    private final ClanHallAuctionRepository repository = new ClanHallAuctionRepository(JDBC, registry);
    private final ClanTable clans = mock(ClanTable.class);
    private final ClanHallData halls = mock(ClanHallData.class);
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final int hallId = HALL_IDS.incrementAndGet();
    private final int freeHallId = HALL_IDS.incrementAndGet();
    private final UUID firstId = insertClan();
    private final Player first = bidder(firstId);
    private final Player second = bidder(insertClan());

    private final SimpleMeterRegistry meters = new SimpleMeterRegistry();

    private ClanHallAuctionManager manager;
    private int failures;

    @BeforeEach
    void storeSale() {
        for (int id : List.of(hallId, freeHallId)) {
            when(halls.getClanHall(id))
                    .thenReturn(ClanHallTemplate.builder()
                            .id(id)
                            .name("Test Hall")
                            .description("Auctionable hall")
                            .location("Gludio")
                            .lease(100_000)
                            .grade(1)
                            .auctionStartingBid(1_000L)
                            .build());
        }
        final MockedStatic<ClanHallData> hallData = mockStatic(ClanHallData.class);
        hallData.when(ClanHallData::getInstance).thenReturn(halls);
        bridges.add(hallData);
        final MockedStatic<ClanTable> clanTable = mockStatic(ClanTable.class);
        clanTable.when(ClanTable::getInstance).thenReturn(clans);
        bridges.add(clanTable);
        final ClanHallTable hallTable = mock(ClanHallTable.class);
        when(hallTable.loaded()).thenReturn(true);
        final MockedStatic<ClanHallTable> hallTables = mockStatic(ClanHallTable.class);
        hallTables.when(ClanHallTable::getInstance).thenReturn(hallTable);
        bridges.add(hallTables);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE) {
                    @Override
                    protected void doBegin(Object transaction, TransactionDefinition definition) {
                        if (failures > 0) {
                            failures--;
                            throw new CannotCreateTransactionException("The database is away");
                        }
                        super.doBegin(transaction, definition);
                    }
                },
                Runnable::run,
                meters));

        insertSale(hallId, WALL.plus(Duration.ofDays(7)));
        JDBC.sql("""
            INSERT INTO clan_hall_auction_bids (clan_hall_id, clan_id, bid_amount, bid_at)
            VALUES (?, ?, 2000, ?)\
            """)
                .params(hallId, firstId, JdbcTimes.utc(WALL.minusSeconds(3600)))
                .update();
        load();
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
    }

    private Player bidder(UUID clanId) {
        final int handle = registry.handleOf(clanId);
        final ItemContainer warehouse = mock(ItemContainer.class);
        when(warehouse.adenaRoom()).thenReturn(Long.MAX_VALUE);
        final Clan clan = mock(Clan.class);
        when(clan.getLevel()).thenReturn(2);
        when(clan.getId()).thenReturn(handle);
        when(clan.getWarehouse()).thenReturn(warehouse);
        when(clan.getLeader()).thenReturn(mock(ClanMember.class));
        when(clans.getClan(handle)).thenReturn(clan);
        final Player player = mock(Player.class);
        when(player.getClanId()).thenReturn(handle);
        when(player.getClan()).thenReturn(clan);
        when(player.hasAccess(ClanAccess.HALL_AUCTION)).thenReturn(true);
        return player;
    }

    private static void insertSale(int id, Instant endsAt) {
        JDBC.sql("INSERT INTO clan_hall_auctions (clan_hall_id, starting_bid, ends_at) VALUES (?, 1000, ?)")
                .params(id, JdbcTimes.utc(endsAt))
                .update();
    }

    private void load() {
        manager = new ClanHallAuctionManager(repository);
        WorldLoopExtension.runInPass(manager::load);
    }

    private void inPass(Consumer<ClanHallAuctionManager> change) {
        WorldLoopExtension.runInPass(() -> change.accept(manager));
    }

    private boolean unsaved(int id) {
        return WorldLoopExtension.callInPass(() ->
                WorldPartition.writeBehind().hasUnsavedChanges(AggregateIds.named(ClanHallAuctionAggregate.TYPE, id)));
    }

    // A hall never on sale has no aggregate.
    private void save(int id) {
        final UUID aggregateId = AggregateIds.named(ClanHallAuctionAggregate.TYPE, id);
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                .find(aggregateId)
                .ifPresent(_ -> WorldPartition.writeBehind().save(aggregateId, CommitMode.SYNCHRONOUS, outcomes::add)));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds(int id) {
        assertThat(outcomes).containsOnly(new SaveOutcome.Committed());
        assertThat(repository.find(id).stream().toList())
                .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(() -> manager.auctionRows(id)));
        assertThat(repository.findBids(id))
                .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(() -> manager.bidRows(id)));
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheSaleAsMemoryHoldsIt(Consumer<ClanHallAuctionAggregateWriteTest> change) {
            change.accept(ClanHallAuctionAggregateWriteTest.this);

            save(hallId);
            save(freeHallId);

            assertStoredAsMemoryHolds(hallId);
            assertStoredAsMemoryHolds(freeHallId);
        }

        static Stream<Named<Consumer<ClanHallAuctionAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of(
                            "insert: a bid placed",
                            t -> t.inPass(m -> m.getAuction(t.hallId).setBid(t.second, 3_000))),
                    Named.of(
                            "update: a bid raised",
                            t -> t.inPass(m -> m.getAuction(t.hallId).setBid(t.first, 2_500))),
                    Named.of(
                            "delete: a bid cancelled",
                            t -> t.inPass(m -> m.getAuction(t.hallId).cancelBid(t.first.getClanId()))),
                    Named.of(
                            "delete: the sale cancelled",
                            t -> t.inPass(m -> m.getAuction(t.hallId).cancelWithFullRefunds())),
                    Named.of(
                            "update: a new NPC sale replaces the running one", t -> t.inPass(m -> m.initNPC(t.hallId))),
                    Named.of("insert: the NPC sale of a free hall", t -> t.inPass(m -> m.initNPC(t.freeHallId))));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            assertThat(unsaved(hallId)).isFalse();
        }

        @Test
        void save_shouldCommitTheMovedBid_whenAClanBidsOnAnotherHallInTheMoveThatCancelsItsBid() {
            inPass(m -> m.initNPC(freeHallId));
            save(freeHallId);

            inPass(m -> WorldPartition.writeBehind().move(() -> {
                m.getAuction(hallId).cancelBid(first.getClanId());
                m.getAuction(freeHallId).setBid(first, 1_500);
            }));
            save(hallId);

            assertStoredAsMemoryHolds(hallId);
            assertStoredAsMemoryHolds(freeHallId);
            assertThat(repository.findBids(freeHallId)).hasSize(1);
        }

        /** A clan that has sold its hall wins another one and sells it too before the end of the first sale is stored. */
        @ParameterizedTest
        @CsvSource({"true, false", "false, false", "true, true", "false, true"})
        void save_shouldTakeBothSales_whenTheSellerOfAnEndedOneSellsAnotherHall(
                boolean endedIsWrittenFirst, boolean afterAFailure) {
            JDBC.sql("UPDATE clan_hall_auctions SET seller_clan_id = ? WHERE clan_hall_id = ?")
                    .params(firstId, hallId)
                    .update();
            load();
            final UUID ended = AggregateIds.named(ClanHallAuctionAggregate.TYPE, hallId);
            final UUID begun = AggregateIds.named(ClanHallAuctionAggregate.TYPE, freeHallId);
            failures = afterAFailure ? 1 : 0;

            inPass(m -> {
                WorldPartition.writeBehind().move(() -> {
                    // They are written in the order they join.
                    WorldPartition.writeBehind().join(endedIsWrittenFirst ? ended : begun);
                    m.addAuction(saleOfFirst(freeHallId));
                    m.getAuction(hallId).cancelWithFullRefunds();
                });
            });
            aMinutePasses();

            assertThat(failures).as("one try failed").isZero();
            assertThat(refusals()).isZero();
            assertThat(repository.find(hallId)).isEmpty();
            assertThat(repository.find(freeHallId))
                    .get()
                    .extracting(ClanHallAuctionRow::sellerClanId)
                    .isEqualTo(first.getClanId());
        }

        /** The rule is broken in memory: the database speaks at the commit only, and names no row there. */
        @Test
        void save_shouldHoldBackOneSaleAlone_whenAClanHasTwo() {
            final int otherHallId = HALL_IDS.incrementAndGet();
            inPass(m -> WorldPartition.writeBehind().move(() -> {
                m.addAuction(saleOfFirst(freeHallId));
                m.addAuction(saleOfFirst(otherHallId));
                m.getAuction(hallId).setBid(second, 3_000);
            }));
            aMinutePasses();

            assertThat(refusals()).isPositive();
            assertThat(repository.findBids(hallId)).as("the rest of the group").hasSize(2);
            assertThat(repository.find(freeHallId)).isPresent();
            assertThat(repository.find(otherHallId)).isEmpty();

            inPass(m -> m.getAuction(freeHallId).cancelWithFullRefunds());
            save(freeHallId);
            save(otherHallId);

            assertThat(repository.find(freeHallId)).isEmpty();
            assertThat(repository.find(otherHallId)).as("tried again").isPresent();
        }

        private ClanHallAuction saleOfFirst(int id) {
            return new ClanHallAuction(
                    ClanHallAuctionRow.builder()
                            .clanHallId(id)
                            .sellerClanId(first.getClanId())
                            .startingBid(1_000)
                            .endDate(WALL.plus(Duration.ofDays(1)))
                            .build(),
                    List.of());
        }

        private void aMinutePasses() {
            for (int pass = 0; pass < 60; pass++) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }
        }

        private double refusals() {
            return meters
                    .find(AggregateWriter.REFUSED)
                    .tag("constraint", "clan_hall_auctions_seller_clan_id_key")
                    .counters()
                    .stream()
                    .mapToDouble(Counter::count)
                    .sum();
        }

        @Test
        void endAuction_shouldMailTheRestOfALosingBidOnce_afterTheSaleHasLeftTheDatabase() {
            when(first.getClan().getWarehouse().adenaRoom()).thenReturn(0L);
            final IdManager ids = mock(IdManager.class);
            when(ids.findId(anyInt())).thenReturn(Optional.of(UUID.randomUUID()));
            final List<Boolean> storedWhenMailed = new ArrayList<>();
            final WorldMail mails = mock(WorldMail.class);
            doAnswer(call -> {
                        storedWhenMailed.add(repository.find(hallId).isPresent());
                        call.<Consumer<SystemMailOutcome>>getArgument(1).accept(SystemMailOutcome.SENT);
                        return null;
                    })
                    .when(mails)
                    .sendSystem(any(), any());

            try (MockedStatic<IdManager> idManager = mockStatic(IdManager.class);
                    MockedStatic<WorldMail> mail = mockStatic(WorldMail.class)) {
                idManager.when(IdManager::getInstance).thenReturn(ids);
                mail.when(WorldMail::getInstance).thenReturn(mails);
                inPass(m -> {
                    m.getAuction(hallId).setBid(second, 3_000);
                    m.getAuction(hallId).endAuction();
                });
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                WorldLoopExtension.passAfter(Duration.ofSeconds(60));
                WorldLoopExtension.passAfter(Duration.ofSeconds(60));
            }

            assertThat(storedWhenMailed).containsExactly(false);
        }

        @Test
        void save_shouldStoreTheNewEndDate_whenTheLoadedSaleHadEnded() {
            insertSale(freeHallId, WALL.minusSeconds(60));
            final long now = WorldLoopExtension.callInPass(ClockBridge::wallMillis);
            load();

            save(freeHallId);

            assertStoredAsMemoryHolds(freeHallId);
            assertThat(repository.find(freeHallId))
                    .get()
                    .extracting(row -> row.endDate())
                    .isEqualTo(Instant.ofEpochMilli(now + ClanHallAuction.AUCTION_LENGTH_MS));
        }
    }
}
