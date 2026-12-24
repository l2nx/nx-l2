/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.world;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.gracia.GraciaSeed;
import app.l2nx.highfive.gracia.GraciaSeeds;
import app.l2nx.highfive.gracia.SeedState;
import app.l2nx.highfive.gracia.repository.GraciaSeedRepository;
import app.l2nx.highfive.gracia.repository.GraciaSeedsAggregate;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GraciaSeedsWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final SeedState INFINITY = new SeedState(2, 4, 1_798_099_200_000L, 1_798_106_400_000L);

    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private static void start() {
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));
        WorldLoopExtension.runInPass(
                () -> new GraciaSeeds(DATA.repository(GraciaSeedRepository.class), DATA.template()).load());
    }

    private void save() {
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                .save(AggregateIds.named(GraciaSeedsAggregate.TYPE), CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Test
    void seeds_shouldOutliveARestart_alsoAfterAKill() {
        JDBC.sql("DELETE FROM gracia_seeds").update();
        start();
        WorldLoopExtension.runInPass(() -> {
            assertThat(GraciaSeeds.of(GraciaSeed.DESTRUCTION)).isEqualTo(SeedState.FIRST);
            GraciaSeeds.set(GraciaSeed.INFINITY, INFINITY);
        });
        save();
        final SeedState killed = INFINITY.toBuilder().kills(5).build();
        WorldLoopExtension.runInPass(() -> GraciaSeeds.set(GraciaSeed.INFINITY, killed));
        save();

        start();

        assertThat(outcomes).containsExactly(new SaveOutcome.Committed(), new SaveOutcome.Committed());
        assertThat(WorldLoopExtension.callInPass(() -> GraciaSeeds.of(GraciaSeed.INFINITY)))
                .isEqualTo(killed);
        assertThat(WorldLoopExtension.callInPass(() -> GraciaSeeds.of(GraciaSeed.DESTRUCTION)))
                .isEqualTo(SeedState.FIRST);
    }
}
