/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.integration.boss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.persistence.SpringDataJdbc;
import app.l2nx.engine.core.persistence.aggregate.AggregateIds;
import app.l2nx.engine.core.persistence.aggregate.AggregateWriter;
import app.l2nx.engine.core.persistence.aggregate.CommitMode;
import app.l2nx.engine.core.persistence.aggregate.SaveOutcome;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.StandIns;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.holders.RaidBossSpawn;
import app.l2nx.highfive.data.xml.RaidBossSpawnData;
import app.l2nx.highfive.entity.actor.enums.npc.RaidBossStatus;
import app.l2nx.highfive.entity.actor.instance.RaidBoss;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.integration.repository.RepositoryTest;
import app.l2nx.highfive.managers.RaidBossSpawnManager;
import app.l2nx.highfive.managers.RaidBossesAggregate;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import app.l2nx.highfive.repository.boss.RaidBossStateRepository;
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

/** The raid boss states: what memory holds after a change is what the database holds after a save. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RaidBossesAggregateWriteTest extends RepositoryTest {
    private static final SpringDataJdbc DATA = SpringDataJdbc.over(DATA_SOURCE);
    private static final UUID RAID_BOSSES_ID = AggregateIds.named(RaidBossesAggregate.TYPE);
    private static final int STORED_BOSS_ID = 25_001;
    private static final int NEW_BOSS_ID = 25_002;

    private final RaidBossStateRepository stateRows = DATA.repository(RaidBossStateRepository.class);
    private final RaidBossSpawnManager manager = new RaidBossSpawnManager(stateRows, DATA.template());
    private final List<SaveOutcome> outcomes = new ArrayList<>();
    private final List<MockedStatic<?>> bridges = new ArrayList<>();

    @BeforeEach
    void storeBosses() {
        final RaidBossSpawnData spawns = mock(RaidBossSpawnData.class);
        when(spawns.getSpawns()).thenReturn(List.of());
        when(spawns.getSpawn(anyInt())).thenReturn(RaidBossSpawn.builder().build());
        bind(RaidBossSpawnData.class, RaidBossSpawnData::getInstance, spawns);
        bind(SpawnTable.class, SpawnTable::getInstance, mock(SpawnTable.class));
        WorldLoopExtension.installWriteBehind(new AggregateWriter(
                JDBC_TEMPLATE,
                new DataSourceTransactionManager(DATA_SOURCE),
                Runnable::run,
                new SimpleMeterRegistry()));

        JDBC.sql("DELETE FROM raid_boss_states").update();
        JDBC.sql("""
            INSERT INTO raid_boss_states (npc_id, respawn_at, current_hp, current_mp)
            VALUES (?, '2025-12-31T00:00:00Z', 1000, 400)\
            """).param(STORED_BOSS_ID).update();
        WorldLoopExtension.runInPass(manager::load);
    }

    @AfterEach
    void releaseBridges() {
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    /** A boss that keeps the status the manager gives it, as a real one does. */
    private RaidBoss spawnAlive(int bossId) {
        final Spawn spawn = mock(Spawn.class);
        final RaidBoss boss = StandIns.withVitals(mock(RaidBoss.class));
        final RaidBossStatus[] status = {RaidBossStatus.UNDEFINED};
        doAnswer(call -> status[0] = call.getArgument(0)).when(boss).setRaidStatus(any());
        when(boss.getRaidStatus()).thenAnswer(call -> status[0]);
        when(boss.getId()).thenReturn(bossId);
        when(boss.getSpawn()).thenReturn(spawn);
        when(boss.getCurrentHp()).thenReturn(700.0);
        when(boss.getCurrentMp()).thenReturn(200.0);
        when(boss.getMaxHp()).thenReturn(1500);
        when(boss.getMaxMp()).thenReturn(600);
        when(spawn.getId()).thenReturn(bossId);
        when(spawn.doSpawn()).thenReturn(boss);
        manager.addNewSpawn(spawn, 0, 700, 200);
        return boss;
    }

    private void save() {
        WorldLoopExtension.runInPass(
                () -> WorldPartition.writeBehind().save(RAID_BOSSES_ID, CommitMode.SYNCHRONOUS, outcomes::add));
        WorldLoopExtension.passAfter(Duration.ZERO);
    }

    @Nested
    class Save {
        @ParameterizedTest(name = "{0}")
        @MethodSource("changes")
        void save_shouldWriteTheStatesAsMemoryHoldsThem(Consumer<RaidBossesAggregateWriteTest> change) {
            WorldLoopExtension.runInPass(() -> change.accept(RaidBossesAggregateWriteTest.this));

            save();

            assertThat(outcomes).containsExactly(new SaveOutcome.Committed());
            assertThat(stateRows.findAll())
                    .containsExactlyInAnyOrderElementsOf(WorldLoopExtension.callInPass(manager::stateRows));
        }

        static Stream<Named<Consumer<RaidBossesAggregateWriteTest>>> changes() {
            return Stream.of(
                    Named.of("raid_boss_states: insert of a boss never killed", t -> t.spawnAlive(NEW_BOSS_ID)),
                    Named.of("raid_boss_states: update of a respawned boss", t -> t.spawnAlive(STORED_BOSS_ID)),
                    Named.of(
                            "raid_boss_states: update of a killed boss",
                            t -> t.manager.updateStatus(t.spawnAlive(STORED_BOSS_ID), true)));
        }

        @Test
        void save_shouldWriteNothing_whenMemoryIsAsLoaded() {
            final boolean actual = WorldLoopExtension.callInPass(
                    () -> WorldPartition.writeBehind().hasUnsavedChanges(RAID_BOSSES_ID));

            assertThat(actual).isFalse();
        }
    }
}
