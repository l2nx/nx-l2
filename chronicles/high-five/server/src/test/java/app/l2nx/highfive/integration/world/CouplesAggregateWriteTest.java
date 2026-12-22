/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.database.JdbcTimes;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.couple.CoupleManager;
import app.l2nx.highfive.couple.repository.CoupleRepository;
import app.l2nx.highfive.couple.repository.CoupleRow;
import app.l2nx.highfive.couple.repository.CouplesAggregate;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.scheduling.TaskScheduler;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class CouplesAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID COUPLES_ID = AggregateIds.named(CouplesAggregate.TYPE);

    private final CoupleRepository coupleRows = DATA.repository(CoupleRepository.class);
    private final CoupleManager manager = new CoupleManager(
            coupleRows, DATA.template(), new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)));
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private long engaged;
    private long married;

    @BeforeEach
    void storeCouples() {
        new IdManager(registry);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM couples").update();
        engaged = storedCouple(null);
        married = storedCouple(NOW);
        WorldLoopExtension.runInPass(manager::load);
    }

    private long storedCouple(Instant marriedAt) {
        return JDBC.sql("""
            INSERT INTO couples (first_character_id, second_character_id, engaged_at, married_at)
            VALUES (?, ?, ?, ?)
            RETURNING id\
            """)
                .param(insertCharacter())
                .param(insertCharacter())
                .param(JdbcTimes.utc(NOW.minus(Duration.ofDays(7))))
                .param(JdbcTimes.utc(marriedAt))
                .query(Long.class)
                .single();
    }

    private Player single() {
        final UUID id = insertCharacter();
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(registry.handleOf(id));
        when(player.getCharacterId()).thenReturn(id);
        return player;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(COUPLES_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteTheTableAsMemoryHoldsIt() {
            WorldLoopExtension.runInPass(() -> {
                manager.getCouple(engaged).marry();
                manager.deleteCouple(married);
            });

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            WorldLoopExtension.runInPass(() -> assertThat(coupleRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(manager.rows())
                    .singleElement()
                    .satisfies(row -> assertThat(row.marriedAt()).isNotNull()));
        }

        @Test
        void hasUnsavedChanges_shouldBeFalse_whenACreatedCoupleIsStored() {
            final Player first = single();
            final Player second = single();
            WorldLoopExtension.runInPass(() -> manager.createCouple(first, second));

            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(COUPLES_ID));

            assertThat(actual).isFalse();
            assertThat(coupleRows.findAll()).hasSize(3);
            assertThat(WorldLoopExtension.callInPass(manager::getCouples)).hasSize(3);
        }

        @Test
        void createCouple_shouldStoreTheCouple_whenAPartnerDivorcedBeforeTheWindow() {
            final CoupleRow divorced = WorldLoopExtension.callInPass(
                    () -> manager.getCouple(married).row());
            final Player divorcee = mock(Player.class);
            when(divorcee.getObjectId()).thenReturn(registry.handleOf(divorced.firstCharacterId()));
            when(divorcee.getCharacterId()).thenReturn(divorced.firstCharacterId());
            final Player newcomer = single();

            WorldLoopExtension.runInPass(() -> {
                manager.deleteCouple(married);
                manager.createCouple(divorcee, newcomer);
            });
            WorldLoopExtension.passAfter(Duration.ZERO);
            WorldLoopExtension.passAfter(Duration.ZERO);

            WorldLoopExtension.runInPass(() -> assertThat(coupleRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(manager.rows())
                    .hasSize(2)
                    .anySatisfy(row -> assertThat(row)
                            .extracting(CoupleRow::firstCharacterId, CoupleRow::secondCharacterId)
                            .containsExactly(divorced.firstCharacterId(), newcomer.getCharacterId())));
        }

        @Test
        void hasUnsavedChanges_shouldBeFalse_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(COUPLES_ID));

            assertThat(actual).isFalse();
        }
    }

    @Nested
    class Cascades {
        @Test
        void forgetCharacter_shouldDropTheCoupleTheCharacterDeletionCascades() {
            final UUID deleted = WorldLoopExtension.callInPass(
                    () -> manager.getCouple(married).row().secondCharacterId());
            final int handle = registry.handleOf(deleted);
            JDBC.sql("DELETE FROM characters WHERE id = ?").param(deleted).update();

            WorldLoopExtension.runInPass(() -> manager.forgetCharacter(handle, deleted));
            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            WorldLoopExtension.runInPass(() -> assertThat(coupleRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(manager.rows())
                    .singleElement()
                    .extracting(CoupleRow::id)
                    .isEqualTo(engaged));
        }
    }
}
