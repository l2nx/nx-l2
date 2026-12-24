/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.ai.CreatureAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.session.GameContexts;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

class MoveBlockedHandlerTest {
    private final Player player = mock(Player.class);
    private final ReportedPlaces places = mock(ReportedPlaces.class);
    private final MoveBlockedHandler handler = new MoveBlockedHandler(places);
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class);

    @AfterEach
    void closeVehicle() {
        ships.close();
    }

    @Nested
    class Context {
        @Test
        void context_shouldBeThePlayerInTheWorld() {
            assertThat(handler.context()).isSameAs(GameContexts.WORLD);
        }
    }

    @Nested
    class Handle {
        @Test
        void handle_shouldStopThePlayerWhereTheServerHasIt_onceTheClaimedPlaceWasJudged() {
            final CreatureAI ai = mock(CreatureAI.class);
            when(player.getAI()).thenReturn(ai);
            when(player.isMoving()).thenReturn(true);
            when(player.getX()).thenReturn(5);
            when(player.getY()).thenReturn(6);
            when(player.getZ()).thenReturn(7);

            handler.handle(
                    player,
                    MoveBlocked.builder().x(90_000).y(60).z(70).heading(8).build());

            final InOrder order = inOrder(places, ai);
            order.verify(places).fallBack(player, 90_000, 60, 70);
            order.verify(ai).notifyActionArrivedBlocked(new Location(5, 6, 7, 8));
        }

        @Test
        void handle_shouldMoveNobodyThatStands() {
            when(player.getAI()).thenReturn(mock(CreatureAI.class));

            handler.handle(player, MoveBlocked.builder().x(20).heading(8).build());

            verifyNoInteractions(places);
        }
    }
}
