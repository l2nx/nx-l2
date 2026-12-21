/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.holders.RaidBossSpawn;
import app.l2nx.highfive.data.holders.SpawnPoint;
import app.l2nx.highfive.data.xml.NpcData;
import app.l2nx.highfive.data.xml.RaidBossSpawnData;
import app.l2nx.highfive.entity.actor.enums.npc.RaidBossStatus;
import app.l2nx.highfive.entity.actor.templates.NpcTemplate;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.boss.RaidBossStateRepository;
import app.l2nx.highfive.repository.boss.model.RaidBossState;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RaidBossSpawnManagerTest {
    private static final int BOSS_ID = 25_001;

    private final SpawnTable spawnTable = mock(SpawnTable.class);
    private final RaidBossSpawnData spawnData = mock(RaidBossSpawnData.class);
    private final RaidBossStateRepository repository = mock(RaidBossStateRepository.class);
    private final List<MockedStatic<?>> bridges = new ArrayList<>();
    private MockedConstruction<Spawn> datapackSpawns;
    private RaidBossSpawnManager manager;

    @BeforeEach
    void bindStaticData() {
        bind(SpawnTable.class, SpawnTable::getInstance, spawnTable);
        bind(RaidBossSpawnData.class, RaidBossSpawnData::getInstance, spawnData);
        final NpcData npcs = mock(NpcData.class);
        when(npcs.getTemplate(anyInt())).thenReturn(mock(NpcTemplate.class));
        bind(NpcData.class, NpcData::getInstance, npcs);
        datapackSpawns = mockConstruction(
                Spawn.class, (spawn, context) -> when(spawn.getId()).thenReturn(BOSS_ID));
        manager = new RaidBossSpawnManager(repository, mock(JdbcAggregateOperations.class));
    }

    @AfterEach
    void releaseStatics() {
        datapackSpawns.close();
        bridges.forEach(MockedStatic::close);
    }

    private <T> void bind(Class<T> type, MockedStatic.Verification getInstance, T instance) {
        final MockedStatic<T> bridge = mockStatic(type);
        bridge.when(getInstance).thenReturn(instance);
        bridges.add(bridge);
    }

    /** The boss of the datapack, killed and stored with a respawn an hour from now. */
    private RaidBossState storeKilledBoss() {
        when(spawnData.getSpawns())
                .thenReturn(List.of(RaidBossSpawn.builder()
                        .npcId(BOSS_ID)
                        .spawnPoint(SpawnPoint.builder().build())
                        .build()));
        final RaidBossState killed = RaidBossState.builder()
                .npcId(BOSS_ID)
                .respawnAt(Instant.ofEpochMilli(ClockBridge.wallMillis() + 3_600_000))
                .currentHp(10)
                .currentMp(10)
                .build();
        when(repository.findAll()).thenReturn(List.of(killed));
        return killed;
    }

    @Nested
    class Respawn {
        @Test
        void respawn_shouldDeleteEveryEarlierSpawn() {
            when(spawnData.getSpawns()).thenReturn(List.of());
            when(repository.findAll()).thenReturn(List.of());
            final List<Spawn> spawns = List.of(spawn(25_101), spawn(25_102), spawn(25_103));

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                manager.load();
                final long later = ClockBridge.wallMillis() + 3_600_000;
                spawns.forEach(spawn -> manager.addNewSpawn(spawn, later, 1, 1));

                manager.respawn();

                return spawns.stream()
                        .map(spawn -> manager.isDefined(spawn.getId()))
                        .toList();
            });

            assertThat(actual).containsExactly(false, false, false);
            spawns.forEach(spawn -> verify(spawnTable).removeSpawn(spawn));
        }

        @Test
        void respawn_shouldScheduleTheBossByTheStateInMemory_withoutReadingTheDatabaseAgain() {
            storeKilledBoss();

            final RaidBossStatus actual = WorldLoopExtension.callInPass(() -> {
                manager.load();
                manager.respawn();
                return manager.getRaidBossStatusId(BOSS_ID);
            });

            assertThat(actual).isEqualTo(RaidBossStatus.DEAD);
            verify(repository, times(1)).findAll();
        }
    }

    @Nested
    class CleanUp {
        @Test
        void cleanUp_shouldKeepTheStatesTheSaveWrites() {
            final RaidBossState killed = storeKilledBoss();

            final List<RaidBossState> actual = WorldLoopExtension.callInPass(() -> {
                manager.load();
                manager.cleanUp();
                return manager.stateRows();
            });

            assertThat(actual).containsExactly(killed);
        }
    }

    private static Spawn spawn(int bossId) {
        final Spawn spawn = mock(Spawn.class);
        when(spawn.getId()).thenReturn(bossId);
        return spawn;
    }
}
