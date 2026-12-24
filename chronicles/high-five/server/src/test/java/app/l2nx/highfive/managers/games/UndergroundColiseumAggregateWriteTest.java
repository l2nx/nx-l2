/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers.games;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.period.ServerPeriods;
import app.l2nx.highfive.repository.world.UndergroundColiseumBestTeamRepository;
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
import org.springframework.jdbc.datasource.DataSourceTransactionManager;

/**
 * The best teams of the coliseum arenas: what memory holds after a change is what the database holds after a save. It
 * sits in the manager's package, since the arena datapack is not part of what it pins.
 */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class UndergroundColiseumAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID COLISEUM_ID = AggregateIds.named(UndergroundColiseumAggregate.TYPE);
    private static final int STORED_ARENA = 1;
    private static final int NEW_ARENA = 2;

    private final UndergroundColiseumBestTeamRepository teamRows =
            DATA.repository(UndergroundColiseumBestTeamRepository.class);
    private final UndergroundColiseumManager manager =
            new UndergroundColiseumManager(teamRows, DATA.template(), mock(ServerPeriods.class));
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private MockedStatic<CharInfoTable> names;
    private int leader;

    @BeforeEach
    void storeTeams() {
        new IdManager(registry);
        final CharInfoTable table = mock(CharInfoTable.class);
        when(table.getNameById(anyInt())).thenAnswer(call -> "leader" + call.getArgument(0));
        names = mockStatic(CharInfoTable.class);
        names.when(CharInfoTable::getInstance).thenReturn(table);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM underground_coliseum_best_teams").update();
        final UUID leaderId = insertCharacter();
        leader = registry.handleOf(leaderId);
        JDBC.sql("INSERT INTO underground_coliseum_best_teams (arena_id, leader_character_id, wins) VALUES (?, ?, 3)")
                .params(STORED_ARENA, leaderId)
                .update();
        WorldLoopExtension.runInPass(manager::restoreBestTeams);
    }

    @AfterEach
    void releaseNames() {
        names.close();
    }

    private Player player(int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        when(player.getName()).thenReturn("leader" + objectId);
        return player;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(COLISEUM_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheBestTeamsAsMemoryHoldsThem(Consumer<UndergroundColiseumAggregateWriteTest> change) {
            WorldLoopExtension.runInPass(() -> change.accept(UndergroundColiseumAggregateWriteTest.this));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(teamRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(manager::bestTeamRows));
        }

        static Stream<Named<Consumer<UndergroundColiseumAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of(
                            "insert: the first best team of an arena",
                            t -> t.manager.updateBestTeam(
                                    NEW_ARENA, t.player(t.registry.handleOf(insertCharacter())), 2)),
                    Named.of(
                            "update: a better team",
                            t -> t.manager.updateBestTeam(
                                    STORED_ARENA, t.player(t.registry.handleOf(insertCharacter())), 5)),
                    Named.of(
                            "delete: the leader deleted",
                            t -> t.manager.forgetCharacter(t.leader, t.registry.assignId(t.leader))));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(COLISEUM_ID));

            assertThat(actual).isFalse();
        }
    }
}
