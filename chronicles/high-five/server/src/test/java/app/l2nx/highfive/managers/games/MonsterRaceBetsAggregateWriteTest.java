/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.engine.core.persistence.query.BackgroundQueries;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.minigame.MonsterRaceBetRepository;
import app.l2nx.highfive.repository.minigame.MonsterRaceRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;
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
import org.springframework.scheduling.TaskScheduler;

/**
 * The monster race bets: what memory holds after a change is what the database holds after a save. It sits in the
 * manager's package, since the race timers are not part of what it pins.
 */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MonsterRaceBetsAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID MONSTER_RACE_ID = AggregateIds.named(MonsterRaceAggregate.TYPE);

    private final MonsterRaceBetRepository betRows = DATA.repository(MonsterRaceBetRepository.class);
    private final MonsterRaceManager manager = new MonsterRaceManager(
            new MonsterRaceRepository(JDBC),
            betRows,
            new BackgroundQueries(Runnable::run, mock(TaskScheduler.class)),
            DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    @BeforeEach
    void storeBets() {
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM monster_race_bets").update();
        JDBC.sql("INSERT INTO monster_race_bets (lane, bet_total) VALUES (1, 300), (4, 50)")
                .update();
        WorldLoopExtension.runInPass(manager::loadBets);
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(MONSTER_RACE_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheBetsAsMemoryHoldsThem(Consumer<MonsterRaceManager> change) {
            WorldLoopExtension.runInPass(() -> change.accept(manager));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(betRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(manager::betRows));
        }

        static Stream<Named<Consumer<MonsterRaceManager>>> changes() {
            return Stream.of(
                    Named.of("insert: a first bet on a lane", m -> m.setBetOnLane(2, 100)),
                    Named.of("update: another bet", m -> m.setBetOnLane(1, 100)),
                    Named.of("delete: the bets cleared after a race", MonsterRaceManager::clearBets));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(MONSTER_RACE_ID));

            assertThat(actual).isFalse();
        }
    }
}
