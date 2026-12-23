/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.managers;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class DayNightSpawnManagerTest {
    @Nested
    class SpawnDayCreatures {
        @Test
        void spawnDayCreatures_shouldSpawnEveryDayCreature_whenASpawnAddsAnother() {
            final DayNightSpawnManager manager = new DayNightSpawnManager();
            final Spawn first = mock(Spawn.class);
            final Spawn second = mock(Spawn.class);
            final Spawn added = mock(Spawn.class);
            doAnswer(_ -> {
                        manager.addDayCreature(added);
                        return null;
                    })
                    .when(first)
                    .doSpawn();
            WorldLoopExtension.runInPass(() -> {
                manager.addDayCreature(first);
                manager.addDayCreature(second);
            });

            WorldLoopExtension.runInPass(manager::spawnDayCreatures);

            verify(second).doSpawn();
            verify(added, never()).doSpawn();
        }

        @Test
        void spawnDayCreatures_shouldTakeTheirTurnsAfterTheNight_whenOthersWorkToo() {
            final DayNightSpawnManager manager = new DayNightSpawnManager();
            final Spawn night = mock(Spawn.class);
            final Spawn day = mock(Spawn.class);
            final Npc bat = mock(Npc.class);
            when(night.getLastSpawn()).thenReturn(bat);
            WorldLoopExtension.runInPass(() -> {
                manager.addNightCreature(night);
                manager.addDayCreature(day);
            });

            try (BusyMassWork others = new BusyMassWork()) {
                WorldLoopExtension.runInPass(() -> {
                    // A game master changes it back at once.
                    manager.spawnDayCreatures();
                    manager.spawnNightCreatures();
                });
                verify(bat, never()).deleteMe();

                others.end();
            }

            final InOrder order = inOrder(night, bat, day);
            order.verify(night).stopRespawn();
            order.verify(bat).deleteMe();
            order.verify(day).doSpawn();
            order.verify(day).stopRespawn();
            order.verify(night).doSpawn();
        }
    }
}
