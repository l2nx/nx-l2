/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.taskmanagers;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridge;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@Execution(ExecutionMode.SAME_THREAD)
@ExtendWith(ClockBridgeExtension.class)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RespawnTaskManagerTest {
    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    @Nested
    class Run {
        @Test
        void run_shouldRespawnEveryDueNpc_whenARespawnSchedulesAnother() {
            final RespawnTaskManager manager = WorldLoopExtension.callInPass(RespawnTaskManager::new);
            final Npc first = npc();
            final Npc second = npc();
            final Npc later = npc();
            final Spawn firstSpawn = first.getSpawn();
            doAnswer(_ -> {
                        manager.add(later, ClockBridge.gameMillis() + 60_000);
                        return null;
                    })
                    .when(firstSpawn)
                    .respawnNpc(first);
            WorldLoopExtension.runInPass(() -> {
                manager.add(first, 0);
                manager.add(second, 0);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(firstSpawn).respawnNpc(first);
            verify(second.getSpawn()).respawnNpc(second);
            verify(later.getSpawn(), never()).respawnNpc(later);
        }

        @Test
        void run_shouldSkipAnNpc_whenAnEarlierRespawnPostponesIt() {
            final RespawnTaskManager manager = WorldLoopExtension.callInPass(RespawnTaskManager::new);
            final Npc first = npc();
            final Npc second = npc();
            final Spawn firstSpawn = first.getSpawn();
            doAnswer(_ -> {
                        manager.add(second, ClockBridge.gameMillis() + 60_000);
                        return null;
                    })
                    .when(firstSpawn)
                    .respawnNpc(first);
            WorldLoopExtension.runInPass(() -> {
                manager.add(first, 0);
                manager.add(second, 0);
            });

            WorldLoopExtension.runInPass(manager::run);

            verify(second.getSpawn(), never()).respawnNpc(second);
        }
    }

    private static Npc npc() {
        final Npc npc = mock(Npc.class);
        final Spawn spawn = mock(Spawn.class);
        when(npc.getSpawn()).thenReturn(spawn);
        return npc;
    }
}
