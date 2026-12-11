/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.data.SpawnTable;
import app.l2nx.highfive.data.xml.RaidBossSpawnData;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.repository.boss.RaidBossStateRepository;
import java.util.List;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RaidBossSpawnManagerTest {
    @Nested
    class Load {
        @Test
        void load_shouldDeleteEveryEarlierSpawn_whenReloaded() {
            final SpawnTable spawnTable = mock(SpawnTable.class);
            final RaidBossSpawnData spawnData = mock(RaidBossSpawnData.class);
            when(spawnData.getSpawns()).thenReturn(List.of());
            final List<Spawn> spawns = List.of(spawn(25_001), spawn(25_002), spawn(25_003));

            final List<Boolean> actual;
            try (MockedStatic<SpawnTable> table = mockStatic(SpawnTable.class);
                    MockedStatic<RaidBossSpawnData> data = mockStatic(RaidBossSpawnData.class)) {
                table.when(SpawnTable::getInstance).thenReturn(spawnTable);
                data.when(RaidBossSpawnData::getInstance).thenReturn(spawnData);
                actual = WorldLoopExtension.callInPass(() -> {
                    final RaidBossSpawnManager manager = new RaidBossSpawnManager(mock(RaidBossStateRepository.class));
                    final long later = ClockBridge.wallMillis() + 3_600_000;
                    spawns.forEach(spawn -> manager.addNewSpawn(spawn, later, 1, 1));

                    manager.load();

                    return spawns.stream()
                            .map(spawn -> manager.isDefined(spawn.getId()))
                            .toList();
                });
            }

            assertThat(actual).containsExactly(false, false, false);
            spawns.forEach(spawn -> verify(spawnTable).removeSpawn(spawn));
        }
    }

    private static Spawn spawn(int bossId) {
        final Spawn spawn = mock(Spawn.class);
        when(spawn.getId()).thenReturn(bossId);
        return spawn;
    }
}
