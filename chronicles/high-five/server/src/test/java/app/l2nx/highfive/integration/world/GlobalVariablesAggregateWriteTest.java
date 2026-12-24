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
import app.l2nx.highfive.managers.GlobalVariablesAggregate;
import app.l2nx.highfive.managers.GlobalVariablesManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.world.GlobalVariableRepository;
import app.l2nx.highfive.repository.world.model.GlobalVariable;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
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

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GlobalVariablesAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID GLOBAL_VARIABLES_ID = AggregateIds.named(GlobalVariablesAggregate.TYPE);

    private final GlobalVariableRepository variableRows = DATA.repository(GlobalVariableRepository.class);
    private final GlobalVariablesManager manager = new GlobalVariablesManager(variableRows, DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    @BeforeEach
    void storeVariables() {
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));
        JDBC.sql("DELETE FROM global_variables").update();
        JDBC.sql("INSERT INTO global_variables (name, content) VALUES ('HBLevel', '5'), ('HBTrust', '100')")
                .update();
        WorldLoopExtension.runInPass(manager::restoreMe);
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(GLOBAL_VARIABLES_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @Test
        void save_shouldWriteTheTableAsMemoryHoldsIt() {
            WorldLoopExtension.runInPass(() -> {
                manager.set("HBLevel", 6);
                manager.remove("HBTrust");
                manager.set("fishChampionshipEnd", 1_700_000_000_000L);
                manager.set("cleared", "");
                manager.set("blank", " ");
            });

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(variableRows.findAll())
                    .containsExactlyInAnyOrder(
                            GlobalVariable.builder()
                                    .name("HBLevel")
                                    .content("6")
                                    .build(),
                            GlobalVariable.builder()
                                    .name("fishChampionshipEnd")
                                    .content("1700000000000")
                                    .build());
        }

        @Test
        void hasUnsavedChanges_shouldBeFalse_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(GLOBAL_VARIABLES_ID));

            assertThat(actual).isFalse();
        }
    }
}
