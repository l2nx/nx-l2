/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.residence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.EntityIds;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.CastleManager;
import app.l2nx.highfive.managers.CastleMercenariesAggregate;
import app.l2nx.highfive.managers.MercTicketManager;
import app.l2nx.highfive.mechanics.siege.Castle;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.residence.CastleMercenaryRepository;
import app.l2nx.highfive.repository.residence.model.CastleMercenary;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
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

/** The table of a castle's mercenaries: what memory holds after a change is what the database holds after a save. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class CastleMercenariesAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final int CASTLE_ID = 7;
    private static final UUID MERCENARIES_ID = AggregateIds.named(CastleMercenariesAggregate.TYPE, CASTLE_ID);
    // No mercenary ticket hires this npc: the load drops no ticket for it.
    private static final int NPC_ID = 1;

    private final CastleMercenaryRepository mercenaryRows = DATA.repository(CastleMercenaryRepository.class);
    private final MercTicketManager manager = new MercTicketManager(mercenaryRows, DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    @BeforeEach
    void storeMercenaries() {
        final Castle castle = mock(Castle.class);
        when(castle.getResidenceId()).thenReturn(CASTLE_ID);
        final CastleManager castles = mock(CastleManager.class);
        when(castles.getCastles()).thenReturn(List.of(castle));
        when(castles.getCastle(anyInt(), anyInt(), anyInt())).thenReturn(castle);
        final MockedStatic<CastleManager> bridge = mockStatic(CastleManager.class);
        bridge.when(CastleManager::getInstance).thenReturn(castles);
        bridges.add(bridge);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM castle_mercenaries WHERE castle_id = ?")
                .param(CASTLE_ID)
                .update();
        JDBC.sql("""
            INSERT INTO castle_mercenaries (id, castle_id, npc_id, x, y, z, heading)
            VALUES (?, ?, ?, 100, 200, -10, 0), (?, ?, ?, 300, 200, -10, 0)\
            """)
                .params(EntityIds.next(), CASTLE_ID, NPC_ID, EntityIds.next(), CASTLE_ID, NPC_ID)
                .update();
        WorldLoopExtension.runInPass(manager::load);
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(MERCENARIES_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        assertThat(mercenaryRows.findAllByCastleId(CASTLE_ID))
                .containsExactlyInAnyOrderElementsOf(
                        WorldLoopExtension.callInPass(() -> manager.findMercenaries(CASTLE_ID)));
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteTheMercenariesAsMemoryHoldsThem() {
            WorldLoopExtension.runInPass(() -> {
                manager.deleteMercenary(NPC_ID, 100, 200, -10);
                manager.saveMercenary(CastleMercenary.builder()
                        .id(EntityIds.next())
                        .castleId(CASTLE_ID)
                        .npcId(NPC_ID)
                        .x(500)
                        .y(200)
                        .z(-10)
                        .heading(90)
                        .build());
            });

            save();

            assertStoredAsMemoryHolds();
        }

        @Test
        void save_shouldDeleteTheMercenariesMemoryDropped() {
            WorldLoopExtension.runInPass(() -> manager.deleteMercenaries(CASTLE_ID));

            save();

            assertStoredAsMemoryHolds();
            assertThat(mercenaryRows.findAllByCastleId(CASTLE_ID)).isEmpty();
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(MERCENARIES_ID));

            assertThat(actual).isFalse();
        }
    }
}
