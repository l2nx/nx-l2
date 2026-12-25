/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.world;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.fishing.FishingChampionshipAggregate;
import app.l2nx.highfive.fishing.FishingChampionshipManager;
import app.l2nx.highfive.fishing.FishingSettings;
import app.l2nx.highfive.fishing.repository.FishingChampionshipRepository;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.period.Period;
import app.l2nx.highfive.period.PeriodKind;
import app.l2nx.highfive.period.ServerPeriods;
import app.l2nx.highfive.period.repository.ServerPeriodRepository;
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
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/** The fishing championship entries: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.FISHING")
class FishingChampionshipAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID CHAMPIONSHIP_ID = AggregateIds.named(FishingChampionshipAggregate.TYPE);
    private static final Duration PERIOD_LEFT = Duration.ofHours(1);

    private final FishingChampionshipRepository entryRows = DATA.repository(FishingChampionshipRepository.class);
    private final ServerPeriods periods =
            new ServerPeriods(mock(ServerPeriodRepository.class), mock(JdbcAggregateOperations.class));
    private final FishingChampionshipManager manager =
            new FishingChampionshipManager(entryRows, DATA.template(), periods);
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    private int entrant;
    private int winner;

    /** The row is what counts here; a prize would need a bag to go into. */
    private final ChangedSetting<FishingSettings> settings =
            ChangedSetting.of(GameSettings.FISHING, "championship.prizes=0,0,0,0,0");

    @BeforeEach
    void storeEntries() {
        new IdManager(registry);
        final CharInfoTable names = mock(CharInfoTable.class);
        when(names.getNameById(anyInt())).thenAnswer(call -> "fisher" + call.getArgument(0));
        bind(CharInfoTable.class, CharInfoTable::getInstance, names);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM fishing_championship_entries").update();
        final UUID entrantId = insertCharacter();
        final UUID winnerId = insertCharacter();
        entrant = registry.handleOf(entrantId);
        winner = registry.handleOf(winnerId);
        JDBC.sql("""
            INSERT INTO fishing_championship_entries (character_id, winner, fish_length, rewarded)
            VALUES (?, false, 50.5, false), (?, true, 81.25, false)\
            """).params(entrantId, winnerId).update();
        WorldLoopExtension.runInPass(() -> {
            periods.set(
                    PeriodKind.FISHING_CHAMPIONSHIP,
                    new Period(
                            0, WorldLoopExtension.WALL_START.plus(PERIOD_LEFT).toEpochMilli()));
            manager.load();
        });
    }

    @AfterEach
    void restore() {
        settings.close();
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    private Player player(int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getName()).thenReturn("fisher" + objectId);
        return player;
    }

    private void inPass(Consumer<FishingChampionshipManager> change) {
        WorldLoopExtension.runInPass(() -> change.accept(manager));
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(CHAMPIONSHIP_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheEntriesAsMemoryHoldsThem(Consumer<FishingChampionshipAggregateWriteTest> change) {
            change.accept(FishingChampionshipAggregateWriteTest.this);

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(entryRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(manager::entryRows));
        }

        static Stream<Named<Consumer<FishingChampionshipAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of(
                            "insert: a first catch",
                            t -> t.inPass(m -> m.newFish(t.player(t.registry.handleOf(insertCharacter())), 0))),
                    Named.of("update: a longer catch", t -> t.inPass(m -> m.newFish(t.player(t.entrant), 0))),
                    Named.of("update: the reward taken", t -> t.inPass(m -> m.getReward(t.player(t.winner)))),
                    Named.of("insert and delete: the period end", t -> WorldLoopExtension.passAfter(PERIOD_LEFT)),
                    Named.of(
                            "delete: a deleted character",
                            t -> t.inPass(m -> m.forgetCharacter(t.entrant, t.registry.assignId(t.entrant)))));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(CHAMPIONSHIP_ID));

            assertThat(actual).isFalse();
        }
    }
}
