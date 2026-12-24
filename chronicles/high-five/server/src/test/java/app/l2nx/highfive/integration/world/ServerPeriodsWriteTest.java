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
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.period.Period;
import app.l2nx.highfive.period.PeriodKind;
import app.l2nx.highfive.period.ServerPeriods;
import app.l2nx.highfive.period.repository.ServerPeriodRepository;
import app.l2nx.highfive.period.repository.ServerPeriodsAggregate;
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
class ServerPeriodsWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final Period COLISEUM = new Period(1_798_099_200_000L, 1_798_106_400_000L);

    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private static ServerPeriods start() {
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));
        final ServerPeriods periods = new ServerPeriods(DATA.repository(ServerPeriodRepository.class), DATA.template());
        WorldLoopExtension.runInPass(periods::load);
        return periods;
    }

    private void save() {
        WorldLoopExtension.runInPass(() -> WorldPartition.writeBehind()
                .save(AggregateIds.named(ServerPeriodsAggregate.TYPE), CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Test
    void periods_shouldOutliveARestart_alsoOnesThatWereMoved() {
        JDBC.sql("DELETE FROM server_periods").update();
        final ServerPeriods periods = start();
        assertThat(WorldLoopExtension.callInPass(() -> periods.of(PeriodKind.UNDERGROUND_COLISEUM)))
                .isEqualTo(Period.NONE);
        WorldLoopExtension.runInPass(() -> {
            periods.set(PeriodKind.UNDERGROUND_COLISEUM, new Period(1, 2));
            periods.set(PeriodKind.FISHING_CHAMPIONSHIP, new Period(0, 1_798_099_200_000L));
        });
        save();
        WorldLoopExtension.runInPass(() -> periods.set(PeriodKind.UNDERGROUND_COLISEUM, COLISEUM));
        save();

        final ServerPeriods after = start();

        assertThat(outcomes).containsExactly(new SaveOutcome.Committed(), new SaveOutcome.Committed());
        assertThat(WorldLoopExtension.callInPass(() -> after.of(PeriodKind.UNDERGROUND_COLISEUM)))
                .isEqualTo(COLISEUM);
        assertThat(WorldLoopExtension.callInPass(() -> after.of(PeriodKind.FISHING_CHAMPIONSHIP)))
                .isEqualTo(new Period(0, 1_798_099_200_000L));
        assertThat(WorldLoopExtension.callInPass(() -> after.of(PeriodKind.DAILY_RESET)))
                .isEqualTo(Period.NONE);
    }
}
