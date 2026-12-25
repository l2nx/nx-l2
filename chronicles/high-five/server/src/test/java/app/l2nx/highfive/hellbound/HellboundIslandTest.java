/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.hellbound;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.combat.Health;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.door.Doors;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.hellbound.HellboundSpawns.Inhabitant;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.ServerValuesFixture;
import java.util.ArrayList;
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
class HellboundIslandTest {
    private final HellboundIsland island = new HellboundIsland(new Hellbound());
    private final Spawn upToFour = mock(Spawn.class);
    private final Spawn fromFive = mock(Spawn.class);
    private final Npc standing = mock(Npc.class);
    private final List<Npc> healed = new ArrayList<>();

    @BeforeEach
    void setUp() {
        ServerValuesFixture.startEmpty();
        ReflectionTestUtils.setField(
                island, "inhabitants", List.of(new Inhabitant(upToFour, 1, 4), new Inhabitant(fromFive, 5, 100)));
        when(upToFour.getLastSpawn()).thenReturn(standing);
        when(standing.isSpawned()).thenReturn(true);
        when(standing.deleteMe()).thenAnswer(_ -> {
            when(standing.isSpawned()).thenReturn(false);
            when(upToFour.getLastSpawn()).thenReturn(null);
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
    void level_shouldLeaveThoseAlone_whoLiveAtItToo() {
        change(3);

        verify(upToFour, never()).doSpawn();
        verify(standing, never()).deleteMe();
        assertThat(healed).isEmpty();
    }

    @Test
    void level_shouldBringBackThoseOfTheFirstLevel_whenItChangesTwiceBeforeTheirTurn() {
        change(5, 4);

        verify(standing).deleteMe();
        verify(upToFour).startRespawn();
        verify(upToFour).doSpawn();
        verify(fromFive, never()).doSpawn();
    }

    private void change(int... levels) {
        try (MockedStatic<DoorData> doors = mockStatic(DoorData.class);
                MockedStatic<Doors> _ = mockStatic(Doors.class);
                MockedStatic<Health> health = mockStatic(Health.class);
                BusyMassWork work = new BusyMassWork()) {
            doors.when(DoorData::getInstance).thenReturn(mock(DoorData.class));
            health.when(() -> Health.fillHpMp(any())).thenAnswer(call -> healed.add(call.getArgument(0)));
            WorldLoopExtension.runInPass(() -> {
                for (int level : levels) {
                    new Hellbound().setLevel(level);
                    island.onLevel(new HellboundLevelChanged(level, level));
                }
            });
            work.end();
        }
    }
}
