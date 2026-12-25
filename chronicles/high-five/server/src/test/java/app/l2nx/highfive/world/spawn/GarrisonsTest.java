/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.spawn;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.script.Lives;
import app.l2nx.highfive.world.spawn.Garrisons.Post;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GarrisonsTest {
    private static final int GUARD = 22_342;
    private static final int REFLECTION = 5;
    private static final Location PLACE = new Location(1, 2, 3);

    private final Npc leader = mock(Npc.class);
    private final Npc guard = mock(Npc.class);
    private final Spawn spawn = mock(Spawn.class);
    private final Spawns spawns = mock(Spawns.class);
    private final Garrisons garrisons = new Garrisons(spawns);

    @BeforeEach
    void setUp() {
        when(leader.getInstanceId()).thenReturn(REFLECTION);
        when(guard.getSpawn()).thenReturn(spawn);
        when(spawn.getLastSpawn()).thenReturn(guard);
        when(spawns.spawn(GUARD, PLACE, REFLECTION)).thenReturn(guard);
        WorldLoopExtension.runInPass(() -> {
            Lives.begin(leader);
            garrisons.post(
                    leader,
                    List.of(Post.builder()
                            .npcId(GUARD)
                            .place(PLACE)
                            .returnsAfter(Duration.ofSeconds(60))
                            .build()));
        });
    }

    @Test
    void post_shouldBringOneWhoReturnsAfterItsTime() {
        verify(spawn).setRespawnDelay(60);
        verify(spawn).setAmount(1);
        verify(spawn).startRespawn();
        verify(guard, never()).deleteMe();
    }

    @Test
    void dismiss_shouldSendTheLivingAwayForGood() {
        WorldLoopExtension.runInPass(() -> garrisons.dismiss(leader));

        verify(spawn).stopRespawn();
        verify(guard).deleteMe();
    }

    @Test
    void dismiss_shouldLeaveACorpseToItsTime_andNotLetItReturn() {
        when(guard.isDead()).thenReturn(true);

        WorldLoopExtension.runInPass(() -> garrisons.dismiss(leader));

        verify(spawn).stopRespawn();
        verify(guard, never()).deleteMe();
    }

    @Test
    void garrison_shouldGo_whenTheLeaderVanishesWithoutADeath() {
        WorldLoopExtension.runInPass(() -> Lives.end(leader));

        verify(guard).deleteMe();
    }

    @Test
    void garrison_shouldGoOnce_whenItWasDismissedBefore() {
        WorldLoopExtension.runInPass(() -> {
            garrisons.dismiss(leader);
            Lives.end(leader);
        });

        verify(guard).deleteMe();
    }
}
