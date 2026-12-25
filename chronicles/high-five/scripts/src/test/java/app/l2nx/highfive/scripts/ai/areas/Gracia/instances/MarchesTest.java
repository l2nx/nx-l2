/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.ai.areas.Gracia.instances;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.AttackableAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Attackable;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.Spawn;
import app.l2nx.highfive.managers.WalkingManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class MarchesTest {
    private final Marches marches = new Marches();
    private final Attackable undead = mock(Attackable.class);
    private final AttackableAI ai = mock(AttackableAI.class);
    private final Npc seed = mock(Npc.class);
    private final Npc tumor = mock(Npc.class);
    private final WalkingManager routes = mock(WalkingManager.class);
    private MockedStatic<WalkingManager> walking;

    @BeforeEach
    void send() {
        when(undead.getAI()).thenReturn(ai);
        when(undead.isSpawned()).thenReturn(true);
        when(seed.getLocation()).thenReturn(new Location(1, 2, 3));
        walking = mockStatic(WalkingManager.class);
        walking.when(WalkingManager::getInstance).thenReturn(routes);
        WorldLoopExtension.runInPass(() -> marches.send(undead, seed, tumor, "to the seed"));
    }

    @AfterEach
    void close() {
        walking.close();
    }

    @Test
    void send_shouldLeadItToTheSeed_alsoWhereNoPlayerIsNear() {
        verify(undead).setSleepless(true);
        verify(routes).startMoving(undead, "to the seed");
    }

    @Test
    void goOn_shouldGoToTheSeed_fromTheEndOfTheRoute() {
        WorldLoopExtension.runInPass(marches::goOn);

        verify(ai).setIntentionMoveTo(any());
    }

    @Test
    void goOn_shouldAttackTheSeed_whenItIsNear() {
        when(undead.isInsideRadius3D(eq(seed), anyInt())).thenReturn(true);

        WorldLoopExtension.runInPass(marches::goOn);

        verify(undead).addDamageHate(seed, 0, 1);
        verify(ai).setIntentionAttack(seed);
    }

    @Test
    void goOn_shouldWaitForTheEndOfAFight() {
        when(routes.getRouteName(undead)).thenReturn("to the seed");
        when(undead.getMostHated()).thenReturn(mock(Player.class));
        WorldLoopExtension.runInPass(marches::goOn);
        verify(routes).startMoving(undead, "to the seed");

        when(undead.getMostHated()).thenReturn(null);
        WorldLoopExtension.runInPass(marches::goOn);
        verify(routes, times(2)).startMoving(undead, "to the seed");
    }

    @Test
    void goOn_shouldForgetWhoIsDead() {
        when(undead.isDead()).thenReturn(true);

        WorldLoopExtension.runInPass(marches::goOn);

        verify(undead).setSleepless(false);
        assertThat(WorldLoopExtension.<Boolean>callInPass(() -> marches.includes(undead)))
                .isFalse();
    }

    @Test
    void callBack_shouldPutItBackToItsPlace() {
        final Spawn spawn = mock(Spawn.class);
        final Location home = new Location(4, 5, 6);
        when(spawn.getLocation()).thenReturn(home);
        when(undead.getSpawn()).thenReturn(spawn);

        WorldLoopExtension.runInPass(() -> marches.callBack(tumor));

        verify(undead).stopHating(seed);
        verify(routes).cancelMoving(undead);
        verify(undead).clearAggroList();
        verify(undead).teleToLocation(home);
    }
}
