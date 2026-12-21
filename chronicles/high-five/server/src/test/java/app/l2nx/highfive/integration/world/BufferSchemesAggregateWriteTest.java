/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.world;

import static org.assertj.core.api.Assertions.assertThat;

import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.config.custom.SchemeBufferConfig;
import app.l2nx.highfive.data.BufferSchemesAggregate;
import app.l2nx.highfive.data.SchemeBufferTable;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.BufferSchemeRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/** The buffer schemes: what memory holds after a change is what the database holds after a save. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("SchemeBufferConfig")
@ResourceLock("buffer_schemes")
class BufferSchemesAggregateWriteTest extends RepositoryTest {
    private static final UUID SCHEMES_ID = AggregateIds.named(BufferSchemesAggregate.TYPE);

    private final BufferSchemeRepository repository = new BufferSchemeRepository(JDBC, registry);
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final UUID firstId = insertCharacter();
    private final UUID secondId = insertCharacter();
    private final int first = registry.handleOf(firstId);
    private final int second = registry.handleOf(secondId);

    private int maxSchemes;
    private SchemeBufferTable table;

    @BeforeEach
    void storeSchemes() {
        maxSchemes = SchemeBufferConfig.BUFFER_MAX_SCHEMES;
        SchemeBufferConfig.BUFFER_MAX_SCHEMES = 4;
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM buffer_schemes").update();
        insertScheme(firstId, "Buffs", "{}");
        insertScheme(firstId, "Farm", "{}");
        insertScheme(secondId, "Raid", "{}");
        load();
    }

    @AfterEach
    void restoreConfig() {
        SchemeBufferConfig.BUFFER_MAX_SCHEMES = maxSchemes;
    }

    private static void insertScheme(UUID characterId, String name, String skillIds) {
        JDBC.sql("INSERT INTO buffer_schemes (character_id, name, skill_ids) VALUES (?, ?, ?::integer[])")
                .params(characterId, name, skillIds)
                .update();
    }

    private void load() {
        table = new SchemeBufferTable(repository);
        WorldLoopExtension.runInPass(table::load);
    }

    private void inPass(Consumer<SchemeBufferTable> change) {
        WorldLoopExtension.runInPass(() -> change.accept(table));
    }

    private boolean unsaved() {
        return WorldLoopExtension.callInPass(() -> WorldPartition.writeBehind().hasUnsavedChanges(SCHEMES_ID));
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(SCHEMES_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    private void assertStoredAsMemoryHolds() {
        assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
        assertThat(repository.findAll())
                .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(table::schemeRows));
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheSchemesAsMemoryHoldsThem(Consumer<BufferSchemesAggregateWriteTest> change) {
            change.accept(BufferSchemesAggregateWriteTest.this);

            save();

            assertStoredAsMemoryHolds();
        }

        static Stream<Named<Consumer<BufferSchemesAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of(
                            "insert: a scheme created",
                            t -> t.inPass(m -> m.setScheme(t.first, "Siege", List.of(1204, 1040)))),
                    Named.of("update: a skill added", t -> t.inPass(m -> m.addSkillToScheme(t.first, "Buffs", 1204))),
                    Named.of(
                            "update: a skill removed",
                            t -> t.inPass(m -> {
                                m.setScheme(t.first, "Buffs", List.of(1204, 1040));
                                m.removeSkillFromScheme(t.first, "Buffs", 1204);
                            })),
                    Named.of(
                            "update: a scheme replaced under another case",
                            t -> t.inPass(m -> m.setScheme(t.first, "BUFFS", List.of(1068)))),
                    Named.of(
                            "update: a scheme deleted and created again under another case",
                            t -> t.inPass(m -> {
                                m.deleteScheme(t.first, "Farm");
                                m.setScheme(t.first, "FARM", List.of(1068));
                            })),
                    Named.of("delete: a scheme deleted", t -> t.inPass(m -> m.deleteScheme(t.second, "Raid"))));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            assertThat(unsaved()).isFalse();
        }

        @Test
        void save_shouldDropTheStoredSkills_whenTheSkillListNoLongerOffersThem() {
            insertScheme(secondId, "Old", "{1204,999999}");
            load();

            save();

            assertStoredAsMemoryHolds();
        }

        @Test
        void save_shouldInsertTheFirstScheme_whenTheDatabaseHasNone() {
            JDBC.sql("DELETE FROM buffer_schemes").update();
            load();
            inPass(m -> m.setScheme(first, "Buffs", List.of(1204)));

            save();

            assertStoredAsMemoryHolds();
            assertThat(repository.findAll()).hasSize(1);
        }

        @Test
        void save_shouldWriteNothing_whenADeletedCharacterIsForgotten() {
            JDBC.sql("DELETE FROM characters WHERE id = ?").param(secondId).update();
            inPass(m -> m.forgetCharacter(second, secondId));

            final boolean actual = unsaved();

            assertThat(actual).isFalse();
            assertThat(WorldLoopExtension.callInPass(() -> table.getPlayerSchemes(second)))
                    .isNull();
        }
    }
}
