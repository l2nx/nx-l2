/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.boss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.managers.RaidBossPointsManager;
import app.l2nx.highfive.managers.RaidPointsAggregate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.character.CharacterRaidPointRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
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

/** The raid points of every character: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RaidPointsAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID RAID_POINTS_ID = AggregateIds.named(RaidPointsAggregate.TYPE);
    private static final int BOSS_ID = 25_001;
    private static final int OTHER_BOSS_ID = 25_002;
    private static final int NEW_BOSS_ID = 25_003;

    private final CharacterRaidPointRepository pointRows = DATA.repository(CharacterRaidPointRepository.class);
    private final RaidBossPointsManager manager = new RaidBossPointsManager(pointRows, DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();

    private int hunter;

    @BeforeEach
    void storePoints() {
        new IdManager(registry);
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM character_raid_points").update();
        final UUID hunterId = insertCharacter();
        hunter = registry.handleOf(hunterId);
        JDBC.sql("INSERT INTO character_raid_points (character_id, npc_id, points) VALUES (?, ?, 10), (?, ?, 4)")
                .params(hunterId, BOSS_ID, hunterId, OTHER_BOSS_ID)
                .update();
        WorldLoopExtension.runInPass(manager::load);
    }

    private Player player(int objectId) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(objectId);
        return player;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(RAID_POINTS_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteThePointsAsMemoryHoldsThem(
                BiConsumer<RaidPointsAggregateWriteTest, RaidBossPointsManager> change) {
            WorldLoopExtension.runInPass(() -> change.accept(RaidPointsAggregateWriteTest.this, manager));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(pointRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(manager::pointRows));
        }

        static Stream<Named<BiConsumer<RaidPointsAggregateWriteTest, RaidBossPointsManager>>> changes() {
            return Stream.of(
                    Named.of("insert: a first kill", (t, m) -> m.addPoints(t.player(t.hunter), NEW_BOSS_ID, 7)),
                    Named.of("update: another kill", (t, m) -> m.addPoints(t.player(t.hunter), BOSS_ID, 3)),
                    Named.of("delete: the weekly reset", (t, m) -> m.cleanUp()),
                    Named.of(
                            "delete: a deleted character",
                            (t, m) -> m.forgetCharacter(t.hunter, t.registry.assignId(t.hunter))));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(RAID_POINTS_ID));

            assertThat(actual).isFalse();
        }
    }
}
