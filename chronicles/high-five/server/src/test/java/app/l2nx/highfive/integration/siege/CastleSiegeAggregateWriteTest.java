/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.siege;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.Setting;
import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleSiegeAggregate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.mechanics.siege.InterruptedSiege;
import app.l2nx.highfive.mechanics.siege.Siege;
import app.l2nx.highfive.mechanics.siege.SiegeClanType;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.CastleSiegeHeadquartersRepository;
import app.l2nx.highfive.repository.siege.CastleSiegeRepository;
import app.l2nx.highfive.repository.siege.CastleSiegeRuinRepository;
import app.l2nx.highfive.siege.MercTicketManager;
import app.l2nx.highfive.siege.SiegeManager;
import app.l2nx.highfive.siege.SiegeSettings;
import app.l2nx.highfive.siege.repository.CastleSiegeClanRepository;
import app.l2nx.highfive.siege.repository.CastleTrapUpgradeRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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

/** Every table of a castle siege's aggregate: what memory holds after a change is what the database holds after a save. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CastleSiegeAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    // Giran: the siege settings give it two flame towers.
    private static final int CASTLE_ID = 3;
    private static final Instant BEGAN = Instant.parse("2026-01-05T10:00:00Z");
    private static final UUID SIEGE_ID = AggregateIds.named(CastleSiegeAggregate.TYPE, CASTLE_ID);

    private final CastleSiegeClanRepository siegeClanRows = DATA.repository(CastleSiegeClanRepository.class);
    private final CastleTrapUpgradeRepository trapUpgradeRows = DATA.repository(CastleTrapUpgradeRepository.class);
    private final CastleSiegeRepository courseRows = DATA.repository(CastleSiegeRepository.class);
    private final CastleSiegeRuinRepository ruinRows = DATA.repository(CastleSiegeRuinRepository.class);
    private final CastleSiegeHeadquartersRepository headquartersRows =
            DATA.repository(CastleSiegeHeadquartersRepository.class);
    private final Siege siege = mock(Siege.class);
    private final Castle castle = mock(Castle.class);
    private final SiegeManager manager = new SiegeManager(
            siegeClanRows,
            trapUpgradeRows,
            courseRows,
            ruinRows,
            headquartersRows,
            DATA.template(),
            Setting.of(SiegeSettings.class).get());
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private UUID attackerId;
    private UUID pendingId;

    @BeforeEach
    void storeSiege() {
        new IdManager(registry);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.findPersistentId(anyInt())).thenAnswer(call -> registry.findId(call.getArgument(0)));
        bind(ClanTable.class, ClanTable::getInstance, clans);
        when(castle.getResidenceId()).thenReturn(CASTLE_ID);
        when(castle.getName()).thenReturn("Giran");
        when(castle.getSiege()).thenReturn(siege);
        when(castle.getOwnerId()).thenReturn(registry.handleOf(insertClan()));
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastles()).thenReturn(List.of(castle));
        bind(CastleManager.class, CastleManager::getInstance, castles);
        bind(MercTicketManager.class, MercTicketManager::getInstance, mock(MercTicketManager.class));
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        attackerId = insertClan();
        pendingId = insertClan();
        JDBC.sql("DELETE FROM castle_siege_clans WHERE castle_id = ?")
                .param(CASTLE_ID)
                .update();
        JDBC.sql("DELETE FROM castle_trap_upgrades WHERE castle_id = ?")
                .param(CASTLE_ID)
                .update();
        JDBC.sql("INSERT INTO castle_siege_clans (castle_id, clan_id, side) VALUES (?, ?, 'ATTACKER'), (?, ?, ?)")
                .params(CASTLE_ID, attackerId, CASTLE_ID, pendingId, "DEFENDER_PENDING")
                .update();
        JDBC.sql("INSERT INTO castle_trap_upgrades (castle_id, tower_index, trap_level) VALUES (?, 0, 1)")
                .param(CASTLE_ID)
                .update();
        WorldLoopExtension.runInPass(manager::load);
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
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(SIEGE_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        WorldLoopExtension.runInPass(() -> {
            assertThat(siegeClanRows.findAllByCastleId(CASTLE_ID))
                    .containsExactlyInAnyOrderElementsOf(manager.siegeClanRows(CASTLE_ID));
            assertThat(trapUpgradeRows.findAllByCastleId(CASTLE_ID))
                    .containsExactlyInAnyOrderElementsOf(manager.trapUpgradeRows(CASTLE_ID));
        });
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteEveryTableAsMemoryHoldsIt() {
            final UUID newcomerId = insertClan();
            WorldLoopExtension.runInPass(() -> {
                manager.deleteSiegeClan(CASTLE_ID, registry.handleOf(attackerId));
                manager.updateSiegeClanSide(CASTLE_ID, registry.handleOf(pendingId), SiegeClanType.DEFENDER);
                manager.saveSiegeClan(CASTLE_ID, registry.handleOf(newcomerId), SiegeClanType.ATTACKER);
                manager.getFlameTowers(CASTLE_ID).get(0).setUpgradeLevel(2);
                manager.getFlameTowers(CASTLE_ID).get(1).setUpgradeLevel(1);
            });

            save();

            assertStoredAsMemoryHolds();
        }

        @Test
        void save_shouldDeleteTheRowsMemoryDropped() {
            WorldLoopExtension.runInPass(() -> {
                manager.deleteSiegeClans(CASTLE_ID, 0);
                manager.getFlameTowers(CASTLE_ID).forEach(tower -> tower.setUpgradeLevel(0));
            });

            save();

            assertStoredAsMemoryHolds();
            assertThat(siegeClanRows.findAllByCastleId(CASTLE_ID)).isEmpty();
            assertThat(trapUpgradeRows.findAllByCastleId(CASTLE_ID)).isEmpty();
        }

        /** Until it stands again the castle shows no siege, and that must not take it for ended. */
        @Test
        void save_shouldKeepTheSiegeTheServerWentDownIn_untilItIsTakenUp() {
            JDBC.sql("INSERT INTO castle_sieges (castle_id, began_at) VALUES (?, ?)")
                    .params(CASTLE_ID, JdbcTimes.utc(BEGAN))
                    .update();
            JDBC.sql("INSERT INTO castle_siege_ruins (castle_id, structure, structure_id) VALUES (?, 'DOOR', 7)")
                    .param(CASTLE_ID)
                    .update();
            JDBC.sql("INSERT INTO castle_siege_headquarters VALUES (?, ?, 1, 2, 3, 4, true)")
                    .params(CASTLE_ID, attackerId)
                    .update();
            final SiegeManager restarted = new SiegeManager(
                    siegeClanRows,
                    trapUpgradeRows,
                    courseRows,
                    ruinRows,
                    headquartersRows,
                    DATA.template(),
                    Setting.of(SiegeSettings.class).get());
            WorldLoopExtension.installWriteBehind(new AggregateWriter(
                    JDBC_TEMPLATE,
                    new DataSourceTransactionManager(DATA_SOURCE),
                    Runnable::run,
                    new SimpleMeterRegistry()));
            WorldLoopExtension.runInPass(restarted::load);

            final InterruptedSiege interrupted =
                    WorldLoopExtension.callInPass(() -> restarted.getInterrupted(CASTLE_ID));
            assertThat(interrupted.course().beganAt()).isEqualTo(BEGAN);
            assertThat(interrupted.ruins()).hasSize(1);
            assertThat(interrupted.headquarters())
                    .extracting(headquarters -> headquarters.id().clanId())
                    .containsExactly(attackerId);
            assertThat(WorldLoopExtension.<Boolean>callInPass(
                            () -> WorldPartition.writeBehind().hasUnsavedChanges(SIEGE_ID)))
                    .isFalse();

            WorldLoopExtension.runInPass(() -> restarted.takeUpInterrupted(CASTLE_ID));
            save();

            assertThat(courseRows.findById(CASTLE_ID)).isEmpty();
            assertThat(ruinRows.findAllByCastleId(CASTLE_ID)).isEmpty();
            assertThat(headquartersRows.findAllByCastleId(CASTLE_ID)).isEmpty();
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(SIEGE_ID));

            assertThat(actual).isFalse();
        }
    }
}
