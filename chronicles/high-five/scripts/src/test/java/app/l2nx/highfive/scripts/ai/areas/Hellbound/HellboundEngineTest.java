/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Hellbound;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.hellbound.Hellbound;
import app.l2nx.highfive.hellbound.HellboundSpawns;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.InTurns;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ServerValuesFixture;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class HellboundEngineTest {
    private final HellboundEngine engine = mock(HellboundEngine.class, CALLS_REAL_METHODS);
    private final HellboundSpawns spawns = mock(HellboundSpawns.class);
    private final Spawn upToFour = mock(Spawn.class);
    private final Spawn fromFive = mock(Spawn.class);
    private final Npc standing = mock(Npc.class);

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        ReflectionTestUtils.setField(engine, "turns", new InTurns());
        when(spawns.getSpawns()).thenReturn(List.of(upToFour, fromFive));
        when(spawns.getSpawnMinLevel(upToFour)).thenReturn(1);
        when(spawns.getSpawnMaxLevel(upToFour)).thenReturn(4);
        when(spawns.getSpawnMinLevel(fromFive)).thenReturn(5);
        when(spawns.getSpawnMaxLevel(fromFive)).thenReturn(100);
        when(upToFour.getLastSpawn()).thenReturn(standing);
        when(standing.isSpawned()).thenReturn(true);
        when(standing.deleteMe()).thenAnswer(_ -> {
            when(standing.isSpawned()).thenReturn(false);
            return true;
        });
    }

    @Test
    void level_shouldSendAwayThoseOfTheOldLevel_andBringThoseOfTheNew() {
        change(5);

        verify(standing).deleteMe();
        verify(upToFour).stopRespawn();
        verify(fromFive).startRespawn();
        verify(fromFive).doSpawn();
    }

    @Test
    void level_shouldLeaveTheBodyOfItsBossToTheHunters() {
        when(standing.isDead()).thenReturn(true);

        change(5);

        verify(standing, never()).deleteMe();
        verify(upToFour).stopRespawn();
    }

    @Test
    void level_shouldNotSpawnASecondOne_whenTheFirstComesBackByItself() {
        when(fromFive.isRespawnScheduled()).thenReturn(true);

        change(5);

        verify(fromFive).startRespawn();
        verify(fromFive, never()).doSpawn();
    }

    @Test
    void level_shouldNotRaiseTheDead_whoLiveAtItToo() {
        when(standing.isDead()).thenReturn(true);

        change(4);

        verify(upToFour).startRespawn();
        verify(upToFour, never()).doSpawn();
        verify(standing, never()).doRevive();
    }

    @Test
    void level_shouldBringBackThoseOfTheFirstLevel_whenItChangesTwiceBeforeTheirTurn() {
        change(5, 4);

        verify(standing).deleteMe();
        verify(standing).spawnMe();
        verify(upToFour).startRespawn();
        verify(fromFive, never()).doSpawn();
    }

    private void change(int... levels) {
        try (MockedStatic<HellboundSpawns> bridge = mockStatic(HellboundSpawns.class);
                MockedStatic<Health> health = mockStatic(Health.class);
                BusyMassWork work = new BusyMassWork()) {
            bridge.when(HellboundSpawns::getInstance).thenReturn(spawns);
            health.when(() -> Health.fillHpMp(any())).thenAnswer(_ -> null);
            WorldLoopExtension.runInPass(() -> {
                for (int level : levels) {
                    new Hellbound().setLevel(level);
                    ReflectionTestUtils.invokeMethod(engine, "moveInhabitants");
                }
            });
            work.end();
        }
    }
}
