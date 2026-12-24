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
import app.l2nx.highfive.script.ServerValue;
import app.l2nx.highfive.script.ServerValues;
import app.l2nx.highfive.script.repository.ServerScriptValueRepository;
import app.l2nx.highfive.script.repository.ServerScriptValuesAggregate;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ServerScriptValuesWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID ID = AggregateIds.named(ServerScriptValuesAggregate.TYPE);
    private static final ServerValue STATUS = ServerValue.named("Dragon", "status");
    private static final ServerValue AGAIN_AT = ServerValue.named("Dragon", "againAt");
    private static final ServerValue OF_ANOTHER = ServerValue.named("Fair", "status");

    private final ServerScriptValueRepository rows = DATA.repository(ServerScriptValueRepository.class);
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    @BeforeEach
    void setUp() {
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));
        JDBC.sql("DELETE FROM server_script_values").update();
        JDBC.sql(
                        "INSERT INTO server_script_values (script, name, value) VALUES ('Dragon', 'status', 1), ('Fair', 'status', 7)")
                .update();
        restart();
    }

    private void restart() {
        WorldLoopExtension.runInPass(() -> new ServerValues(rows, DATA.template()).load());
    }

    @Test
    void values_shouldOutliveARestart() {
        WorldLoopExtension.runInPass(() -> {
            STATUS.set(0);
            AGAIN_AT.set(1_798_099_200_000L);
            WorldPartition.writeBehind().save(ID, CommitMode.SYNCHRONOUS, outcomes::add);
        });
        WorldLoopExtension.passAfter(Duration.ZERO);
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        assertThat(JDBC.sql("SELECT count(*) FROM server_script_values WHERE script = 'Dragon' AND name = 'status'")
                        .query(Long.class)
                        .single())
                .as("a value of 0 has no row")
                .isZero();

        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));
        restart();

        assertThat(WorldLoopExtension.<List<Long>>callInPass(
                        () -> List.of(STATUS.get(), AGAIN_AT.get(), OF_ANOTHER.get())))
                .containsExactly(0L, 1_798_099_200_000L, 7L);
    }

    @Test
    void hasUnsavedChanges_shouldBeFalse_whenMemoryIsAsLoaded() {
        assertThat(WorldLoopExtension.<Boolean>callInPass(
                        () -> WorldPartition.writeBehind().hasUnsavedChanges(ID)))
                .isFalse();
    }
}
