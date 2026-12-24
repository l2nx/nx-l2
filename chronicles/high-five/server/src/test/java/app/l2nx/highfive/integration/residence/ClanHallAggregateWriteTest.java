/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.residence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.holders.ClanHallTemplate;
import app.l2nx.highfive.data.sql.ClanHallTable;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.ClanHallData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.entity.residences.AuctionableHall;
import app.l2nx.highfive.entity.residences.ClanHall;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.item.ItemContainer;
import app.l2nx.highfive.managers.ClanHallAuctionManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.ClanHallFunctionRepository;
import app.l2nx.highfive.repository.residence.ClanHallStateRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionDefinition;

/** Every table of a clan hall's aggregate: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClanHallAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final AtomicInteger HALL_IDS = new AtomicInteger(5000);
    private static final long RATE = 86_400_000L;

    private final ClanHallStateRepository stateRows = DATA.repository(ClanHallStateRepository.class);
    private final ClanHallFunctionRepository functionRows = DATA.repository(ClanHallFunctionRepository.class);
    private final ClanHallTable table = new ClanHallTable(stateRows, functionRows, DATA.template());
    private final ClanTable clans = mock(ClanTable.class);
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private final ClanHallData halls = mock(ClanHallData.class);
    private final Clan owner = mock(Clan.class);

    private int failures;
    private int hallId;
    private AuctionableHall hall;

    @BeforeEach
    void storeHall() {
        new IdManager(registry);
        hallId = HALL_IDS.incrementAndGet();
        final UUID ownerId = insertClan();
        final int ownerHandle = registry.handleOf(ownerId);
        when(owner.getId()).thenReturn(ownerHandle);
        when(owner.getPersistentId()).thenReturn(ownerId);
        when(owner.getWarehouse()).thenReturn(mock(ItemContainer.class));
        doCallRealMethod().when(owner).saveWithResidence(any());
        when(clans.getClan(ownerHandle)).thenReturn(owner);
        when(clans.findPersistentId(anyInt())).thenReturn(Optional.empty());
        when(clans.findPersistentId(ownerHandle)).thenReturn(Optional.of(ownerId));
        bind(ClanTable.class, ClanTable::getInstance, clans);
        when(halls.getClanHalls()).thenReturn(List.of(template(hallId)));
        bind(ClanHallData.class, ClanHallData::getInstance, halls);
        bind(ClanHallAuctionManager.class, ClanHallAuctionManager::getInstance, mock(ClanHallAuctionManager.class));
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
                new SimpleMeterRegistry()));

        // The lease and the paid periods end after the test clock: no fee falls due while the test runs.
        JDBC.sql("INSERT INTO clan_hall_states (clan_hall_id, owner_clan_id, paid_until, paid) VALUES (?, ?, ?, true)")
                .params(hallId, ownerId, JdbcTimes.utc(NOW))
                .update();
        JDBC.sql("""
            INSERT INTO clan_hall_functions (clan_hall_id, function_type, function_level, lease, rate_ms, ends_at)
            VALUES (?, 1, 1, 100, ?, ?), (?, 3, 1, 100, ?, ?)\
            """)
                .params(hallId, RATE, JdbcTimes.utc(NOW), hallId, RATE, JdbcTimes.utc(NOW))
                .update();
        WorldLoopExtension.runInPass(table::load);
        hall = WorldLoopExtension.callInPass(() -> table.getAuctionableHallById(hallId));
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
    }

    private static ClanHallTemplate template(int id) {
        return ClanHallTemplate.builder()
                .id(id)
                .name("Test Hall")
                .description("Auctionable hall")
                .location("Gludio")
                .lease(100_000)
                .grade(1)
                .build();
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(hall.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        WorldLoopExtension.runInPass(() -> {
            assertThat(stateRows.findById(hallId).stream().toList()).isEqualTo(hall.stateRows());
            assertThat(functionRows.findAllByClanHallId(hallId))
                    .containsExactlyInAnyOrderElementsOf(hall.functionRows());
        });
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteEveryTableAsMemoryHoldsIt() {
            WorldLoopExtension.runInPass(() -> {
                hall.getFunction(ClanHall.FUNC_TELEPORT).change(2, 200);
                hall.removeFunction(ClanHall.FUNC_RESTORE_HP);
                hall.updateFunctions(mock(Player.class), ClanHall.FUNC_RESTORE_MP, 1, 0, RATE, true);
            });
            // The new function takes its first renewal before the save, so the save sees its end time.
            WorldLoopExtension.passAfter(Duration.ZERO);

            save();

            assertStoredAsMemoryHolds();
        }

        @Test
        void save_shouldStoreAFreeHallWithoutItsFunctions() {
            WorldLoopExtension.runInPass(hall::free);

            save();

            assertStoredAsMemoryHolds();
            assertThat(stateRows.findById(hallId).orElseThrow().ownerClanId()).isNull();
            assertThat(functionRows.findAllByClanHallId(hallId)).isEmpty();
        }

        @Test
        void save_shouldInsertTheState_whenTheDatabaseHasNone() {
            JDBC.sql("DELETE FROM clan_hall_states WHERE clan_hall_id = ?")
                    .param(hallId)
                    .update();
            final ClanHallTable firstStart = new ClanHallTable(stateRows, functionRows, DATA.template());
            WorldLoopExtension.runInPass(firstStart::load);
            hall = WorldLoopExtension.callInPass(() -> firstStart.getAuctionableHallById(hallId));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(stateRows.findById(hallId).stream().toList())
                    .isEqualTo(WorldLoopExtension.callInPass(hall::stateRows));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(hall.getPersistentId()));

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class SetOwner {
        /** The owner column is unique: the hall that was lost has to be stored by then. */
        @Test
        void setOwner_shouldSaveTheHallThatIsTaken_whenTheClanLostAnotherBefore() {
            final AuctionableHall other = otherHall();

            WorldLoopExtension.runInPass(hall::free);
            WorldLoopExtension.runInPass(() -> {
                other.setOwner(owner);
                WorldPartition.writeBehind().save(other.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThatTheClanOwnsTheOther();
        }

        @Test
        void setOwner_shouldSaveBothHalls_whenTheOneThatIsTakenIsWrittenFirst() {
            final AuctionableHall other = otherHall();

            WorldLoopExtension.runInPass(() -> {
                WorldPartition.writeBehind().move(() -> {
                    // They are written in the order they join.
                    WorldPartition.writeBehind().join(other.getPersistentId());
                    hall.free();
                    other.setOwner(owner);
                });
                WorldPartition.writeBehind().save(other.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertThatTheClanOwnsTheOther();
        }

        @Test
        void setOwner_shouldSaveBothHallsInOneTransaction_whenTheLossOfTheFirstCouldNotBeSaved() {
            final AuctionableHall other = otherHall();

            failures = 1;
            WorldLoopExtension.runInPass(hall::free);
            assertThat(failures).as("the loss was tried").isZero();
            WorldLoopExtension.runInPass(() -> {
                other.setOwner(owner);
                WorldPartition.writeBehind().save(other.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add);
            });
            for (int pass = 0; pass < 60; pass++) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }

            assertThatTheClanOwnsTheOther();
            assertThat(transactionOf(HALL_IDS.get())).isEqualTo(transactionOf(hallId));
        }

        private static String transactionOf(int id) {
            return JDBC.sql("SELECT xmin::text FROM clan_hall_states WHERE clan_hall_id = ?")
                    .param(id)
                    .query(String.class)
                    .single();
        }

        private void assertThatTheClanOwnsTheOther() {
            assertStoredAsMemoryHolds();
            assertThat(stateRows.findById(HALL_IDS.get()).orElseThrow().ownerClanId())
                    .isEqualTo(owner.getPersistentId());
        }

        private AuctionableHall otherHall() {
            final int otherId = HALL_IDS.incrementAndGet();
            when(halls.getClanHalls()).thenReturn(List.of(template(otherId)));
            final ClanHallTable others = new ClanHallTable(stateRows, functionRows, DATA.template());
            WorldLoopExtension.runInPass(others::load);
            return WorldLoopExtension.callInPass(() -> others.getAuctionableHallById(otherId));
        }
    }
}
