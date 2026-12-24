/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.world.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.geo.Geo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

class MovementsTest {
    private final Movements movements = new Movements();
    private final Npc npc = mock(Npc.class);
    private final CreatureAI ai = mock(CreatureAI.class);

    @ParameterizedTest(name = "danger at {0} {1}")
    @CsvSource({"0, 100, 600, 100", "200, 100, -400, 100", "100, 0, 100, 600"})
    void fleeFrom_shouldRunStraightAway_asFarAsTheGroundLets(int dangerX, int dangerY, int x, int y) {
        final Location reached = new Location(1, 2, 3);
        when(npc.getX()).thenReturn(100);
        when(npc.getY()).thenReturn(100);
        when(npc.getAI()).thenReturn(ai);
        final int[] wanted = new int[2];

        try (MockedStatic<Geo> ground = mockStatic(Geo.class)) {
            ground.when(() -> Geo.reachable(any(), anyInt(), anyInt(), anyInt()))
                    .thenAnswer(call -> {
                        wanted[0] = call.getArgument(1);
                        wanted[1] = call.getArgument(2);
                        return reached;
                    });
            movements.fleeFrom(npc, new Location(dangerX, dangerY, 0), 500);
        }

        assertThat(wanted).containsExactly(x, y);
        final InOrder order = inOrder(npc, ai);
        order.verify(npc).setRunning();
        order.verify(ai).setIntentionMoveTo(reached);
    }

    @Test
    void teleportNear_shouldLeaveRoomForTheNextOne() {
        final Player player = mock(Player.class);
        final Location gate = new Location(1, 2, 3);

        movements.teleportNear(player, gate);

        verify(player).teleToLocation(gate, true);
    }

    @Test
    void immobilize_shouldKeepItInItsPlace() {
        movements.immobilize(npc);

        verify(npc).setImmobilized(true);
    }
}
