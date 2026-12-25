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

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.data.holders.FortTemplate;
import app.l2nx.highfive.data.sql.ClanTable;
import app.l2nx.highfive.data.xml.FortData;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.FortManager;
import app.l2nx.highfive.managers.FortSiegeAggregate;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.mechanics.siege.Fort;
import app.l2nx.highfive.mechanics.siege.FortSiege;
import app.l2nx.highfive.mechanics.siege.InterruptedFortSiege;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.siege.FortSiegeCourseRepository;
import app.l2nx.highfive.repository.siege.FortSiegeHeadquartersRepository;
import app.l2nx.highfive.repository.siege.FortSiegeRuinRepository;
import app.l2nx.highfive.siege.FortSiegeManager;
import app.l2nx.highfive.siege.repository.FortSiegeClanRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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

/** The table of a fort siege's aggregate: what memory holds after a change is what the database holds after a save. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class FortSiegeAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final Instant BEGAN = Instant.parse("2026-01-05T10:00:00Z");
    private static final AtomicInteger FORT_IDS = new AtomicInteger(6000);

    private final FortSiegeClanRepository siegeClanRows = DATA.repository(FortSiegeClanRepository.class);
    private final FortSiegeCourseRepository courseRows = DATA.repository(FortSiegeCourseRepository.class);
    private final FortSiegeRuinRepository ruinRows = DATA.repository(FortSiegeRuinRepository.class);
    private final FortSiegeHeadquartersRepository headquartersRows =
            DATA.repository(FortSiegeHeadquartersRepository.class);
    private final FortSiegeManager manager =
            new FortSiegeManager(siegeClanRows, courseRows, ruinRows, headquartersRows, DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private int fortId;
    private UUID siegeId;
    private UUID registeredId;

    @BeforeEach
    void storeSiege() {
        new IdManager(registry);
        fortId = FORT_IDS.incrementAndGet();
        siegeId = AggregateIds.named(FortSiegeAggregate.TYPE, fortId);
        final ClanTable clans = mock(ClanTable.class);
        when(clans.findPersistentId(anyInt())).thenAnswer(call -> registry.findId(call.getArgument(0)));
        bind(ClanTable.class, ClanTable::getInstance, clans);
        final Fort fort = mock(Fort.class);
        when(fort.getResidenceId()).thenReturn(fortId);
        when(fort.getName()).thenReturn("Testfort");
        when(fort.getSiege()).thenReturn(mock(FortSiege.class));
        final FortManager forts = mock(FortManager.class);
        when(forts.getForts()).thenReturn(List.of(fort));
        bind(FortManager.class, FortManager::getInstance, forts);
        final FortData places = mock(FortData.class);
        when(places.getFort(fortId))
                .thenReturn(FortTemplate.builder().id(fortId).name("Testfort").build());
        bind(FortData.class, FortData::getInstance, places);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        registeredId = insertClan();
        JDBC.sql("INSERT INTO fort_siege_clans (fort_id, clan_id) VALUES (?, ?)")
                .params(fortId, registeredId)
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
                () -> WorldPartition.writeBehind().save(siegeId, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteTheRegistrationsAsMemoryHoldsThem() {
            final UUID newcomerId = insertClan();
            WorldLoopExtension.runInPass(() -> {
                manager.deleteSiegeClan(fortId, registry.handleOf(registeredId));
                manager.saveSiegeClan(fortId, registry.handleOf(newcomerId));
            });

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(siegeClanRows.findAllByFortId(fortId))
                    .containsExactlyInAnyOrderElementsOf(
                            WorldLoopExtension.callInPass(() -> manager.siegeClanRows(fortId)));
        }

        /** Until it stands again the fortress shows no siege, and that must not take it for ended. */
        @Test
        void save_shouldKeepTheSiegeTheServerWentDownIn_withoutTheClanDissolvedMeanwhile() {
            final UUID dissolvedId = insertClan();
            JDBC.sql("INSERT INTO fort_sieges VALUES (?, ?)")
                    .params(fortId, JdbcTimes.utc(BEGAN))
                    .update();
            JDBC.sql("INSERT INTO fort_siege_ruins VALUES (?, 7)").param(fortId).update();
            for (UUID clanId : List.of(registeredId, dissolvedId)) {
                JDBC.sql("INSERT INTO fort_siege_headquarters VALUES (?, ?, 1, 2, 3, 4, true)")
                        .params(fortId, clanId)
                        .update();
            }
            JDBC.sql("DELETE FROM clans WHERE id = ?").param(dissolvedId).update();
            final FortSiegeManager restarted =
                    new FortSiegeManager(siegeClanRows, courseRows, ruinRows, headquartersRows, DATA.template());
            WorldLoopExtension.installWriteBehind(new AggregateWriter(
                    JDBC_TEMPLATE,
                    new DataSourceTransactionManager(DATA_SOURCE),
                    Runnable::run,
                    new SimpleMeterRegistry()));
            WorldLoopExtension.runInPass(restarted::load);

            final InterruptedFortSiege interrupted =
                    WorldLoopExtension.callInPass(() -> restarted.getInterrupted(fortId));
            assertThat(interrupted.course().beganAt()).isEqualTo(BEGAN);
            assertThat(interrupted.ruins()).hasSize(1);
            assertThat(interrupted.headquarters())
                    .extracting(headquarters -> headquarters.id().clanId())
                    .containsExactly(registeredId);
            assertThat(WorldLoopExtension.<Boolean>callInPass(
                            () -> WorldPartition.writeBehind().hasUnsavedChanges(siegeId)))
                    .isFalse();

            WorldLoopExtension.runInPass(() -> restarted.takeUpInterrupted(fortId));
            save();

            assertThat(courseRows.findById(fortId)).isEmpty();
            assertThat(ruinRows.findAllByFortId(fortId)).isEmpty();
            assertThat(headquartersRows.findAllByFortId(fortId)).isEmpty();
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(siegeId));

            assertThat(actual).isFalse();
        }
    }
}
