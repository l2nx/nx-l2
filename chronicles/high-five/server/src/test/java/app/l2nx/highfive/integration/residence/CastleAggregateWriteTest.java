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
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.data.holders.CastleTemplate;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.CastleData;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.SkillTreeData;
import app.l2nx.highfive.entity.actor.Door;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.clan.Clan;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.PlayerPersistenceManager;
import app.l2nx.highfive.managers.TerritoryWarManager;
import app.l2nx.highfive.manor.CastleManorManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.item.ItemRepository;
import app.l2nx.highfive.repository.residence.CastleDoorUpgradeRepository;
import app.l2nx.highfive.repository.residence.CastleFunctionRepository;
import app.l2nx.highfive.repository.residence.CastleStateRepository;
import app.l2nx.highfive.repository.residence.model.CastleFunctionRow;
import app.l2nx.highfive.siege.SiegeManager;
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

/** Every table of a castle's aggregate: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CastleAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final AtomicInteger CASTLE_IDS = new AtomicInteger(2000);
    private static final long RATE = 86_400_000L;

    private final CastleStateRepository stateRows = DATA.repository(CastleStateRepository.class);
    private final CastleFunctionRepository functionRows = DATA.repository(CastleFunctionRepository.class);
    private final CastleDoorUpgradeRepository doorUpgradeRows = DATA.repository(CastleDoorUpgradeRepository.class);
    private final CastleManager manager = new CastleManager(
            stateRows,
            functionRows,
            doorUpgradeRows,
            mock(ItemRepository.class),
            DATA.template(),
            mock(PlayerPersistenceManager.class));
    private final ClanTable clans = mock(ClanTable.class);
    private final CastleData castleData = mock(CastleData.class);
    private final Clan holder = mock(Clan.class);
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private int castleId;
    private int firstDoor;
    private int secondDoor;
    private Castle castle;

    @BeforeEach
    void storeCastle() {
        new IdManager(registry);
        castleId = CASTLE_IDS.incrementAndGet();
        firstDoor = castleId * 10;
        secondDoor = firstDoor + 1;
        final UUID ownerId = insertClan();
        final int owner = registry.handleOf(ownerId);
        when(holder.getId()).thenReturn(owner);
        when(holder.getPersistentId()).thenReturn(ownerId);
        doCallRealMethod().when(holder).saveWithResidence(any());
        when(clans.getClan(owner)).thenReturn(holder);
        when(clans.findPersistentId(anyInt())).thenReturn(Optional.empty());
        when(clans.findPersistentId(owner)).thenReturn(Optional.of(ownerId));
        bind(ClanTable.class, ClanTable::getInstance, clans);
        final CastleTemplate template =
                CastleTemplate.builder().id(castleId).name("Test").build();
        when(castleData.getCastles()).thenReturn(List.of(template));
        when(castleData.getCastle(castleId)).thenReturn(template);
        bind(CastleData.class, CastleData::getInstance, castleData);
        final SkillTreeData skillTree = mock(SkillTreeData.class);
        when(skillTree.getAvailableResidentialSkills(anyInt())).thenReturn(List.of());
        bind(SkillTreeData.class, SkillTreeData::getInstance, skillTree);
        final DoorData doors = mock(DoorData.class);
        when(doors.getDoor(anyInt())).thenAnswer(call -> StandIns.withVitals(mock(Door.class)));
        bind(DoorData.class, DoorData::getInstance, doors);
        final SiegeManager sieges = mock(SiegeManager.class);
        when(sieges.getFlameTowers(castleId)).thenReturn(List.of());
        bind(SiegeManager.class, SiegeManager::getInstance, sieges);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("""
            INSERT INTO castle_states (
                castle_id, owner_clan_id, tax_percent, treasury, siege_at, registration_ends_at, registration_over,
                manor_period_started_at)
            VALUES (?, ?, 10, 1000, ?, ?, false, ?)\
            """)
                .params(
                        castleId,
                        ownerId,
                        JdbcTimes.utc(NOW.plus(Duration.ofDays(7))),
                        JdbcTimes.utc(NOW.plus(Duration.ofDays(6))),
                        JdbcTimes.utc(NOW.minus(Duration.ofDays(1))))
                .update();
        // The paid periods end after the test clock: no fee falls due while the test runs.
        JDBC.sql("""
            INSERT INTO castle_functions (castle_id, function_type, function_level, lease, rate_ms, ends_at)
            VALUES (?, 1, 1, 100, ?, ?), (?, 2, 1, 100, ?, ?)\
            """)
                .params(castleId, RATE, JdbcTimes.utc(NOW), castleId, RATE, JdbcTimes.utc(NOW))
                .update();
        JDBC.sql("INSERT INTO castle_door_upgrades (door_id, castle_id, hp_ratio) VALUES (?, ?, 2)")
                .params(firstDoor, castleId)
                .update();
        WorldLoopExtension.runInPass(manager::loadInstances);
        castle = WorldLoopExtension.callInPass(() -> manager.getCastleById(castleId));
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

    private void save() {
        WorldLoopExtension.runInPass(() ->
                WorldPartition.writeBehind().save(castle.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        WorldLoopExtension.runInPass(() -> {
            assertThat(stateRows.findById(castleId).stream().toList()).isEqualTo(castle.stateRows());
            assertThat(functionRows.findAllByCastleId(castleId))
                    .containsExactlyInAnyOrderElementsOf(castle.functionRows());
            assertThat(doorUpgradeRows.findAllByCastleId(castleId))
                    .containsExactlyInAnyOrderElementsOf(castle.doorUpgradeRows());
        });
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteEveryTableAsMemoryHoldsIt() {
            WorldLoopExtension.runInPass(() -> {
                castle.setTaxPercent(20);
                castle.setManorPeriodStartedAt(NOW);
                castle.getFunction(Castle.FUNC_TELEPORT).change(2, 200);
                castle.removeFunction(Castle.FUNC_RESTORE_HP);
                castle.updateFunctions(mock(Player.class), Castle.FUNC_RESTORE_MP, 1, 0, RATE, true);
                castle.setDoorUpgrade(firstDoor, 3);
                castle.setDoorUpgrade(secondDoor, 2);
            });

            save();

            assertStoredAsMemoryHolds();
        }

        /** The window of the castle ends in the pass of the payment, ahead of every timer the payment has set. */
        @Test
        void save_shouldStoreTheEndOfThePaidPeriod_whenItComesRightAfterThePayment() {
            WorldLoopExtension.runInPass(() -> {
                castle.updateFunctions(mock(Player.class), Castle.FUNC_RESTORE_MP, 1, 0, RATE, true);
                WorldPartition.writeBehind().save(castle.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add);
            });

            assertThat(functionRows.findAllByCastleId(castleId))
                    .filteredOn(row -> row.id().functionType() == Castle.FUNC_RESTORE_MP)
                    .singleElement()
                    .extracting(CastleFunctionRow::endsAt)
                    .isNotNull();
        }

        @Test
        void save_shouldDeleteTheRowsMemoryDropped() {
            WorldLoopExtension.runInPass(castle::removeUpgrade);

            save();

            assertStoredAsMemoryHolds();
            assertThat(functionRows.findAllByCastleId(castleId)).isEmpty();
            assertThat(doorUpgradeRows.findAllByCastleId(castleId)).isEmpty();
        }

        @Test
        void save_shouldInsertTheState_whenTheDatabaseHasNone() {
            JDBC.sql("DELETE FROM castle_states WHERE castle_id = ?")
                    .param(castleId)
                    .update();
            final CastleManager firstStart = new CastleManager(
                    stateRows,
                    functionRows,
                    doorUpgradeRows,
                    mock(ItemRepository.class),
                    DATA.template(),
                    mock(PlayerPersistenceManager.class));
            WorldLoopExtension.runInPass(firstStart::loadInstances);
            castle = WorldLoopExtension.callInPass(() -> firstStart.getCastleById(castleId));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(stateRows.findById(castleId).stream().toList())
                    .isEqualTo(WorldLoopExtension.callInPass(castle::stateRows));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(castle.getPersistentId()));

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class SetOwner {
        /** The owner column is unique, and nobody saves the castle that was lost before the one that is taken. */
        @Test
        void setOwner_shouldSaveTheCastleTheClanLostBeforeWithTheOneItTakes() {
            bind(CastleManager.class, CastleManager::getInstance, mock(CastleManager.class));
            bind(CastleManorManager.class, CastleManorManager::getInstance, mock(CastleManorManager.class));
            final TerritoryWarManager territories = mock(TerritoryWarManager.class);
            when(territories.getTerritory(anyInt())).thenReturn(mock(TerritoryWarManager.Territory.class));
            bind(TerritoryWarManager.class, TerritoryWarManager::getInstance, territories);
            final Castle other = otherCastle();

            WorldLoopExtension.runInPass(() -> castle.removeOwner(holder));
            WorldLoopExtension.runInPass(() -> other.setOwner(holder));
            WorldLoopExtension.runInPass(() ->
                    WorldPartition.writeBehind().save(other.getPersistentId(), CommitMode.SYNCHRONOUS, outcomes::add));
            WorldLoopExtension.passAfter(Duration.ZERO);

            assertStoredAsMemoryHolds();
            assertThat(stateRows.findById(CASTLE_IDS.get()).orElseThrow().ownerClanId())
                    .isEqualTo(holder.getPersistentId());
        }

        private Castle otherCastle() {
            final int otherId = CASTLE_IDS.incrementAndGet();
            final CastleTemplate template =
                    CastleTemplate.builder().id(otherId).name("Other").build();
            when(castleData.getCastles()).thenReturn(List.of(template));
            when(castleData.getCastle(otherId)).thenReturn(template);
            WorldLoopExtension.runInPass(manager::loadInstances);
            return WorldLoopExtension.callInPass(() -> manager.getCastleById(otherId));
        }
    }
}
