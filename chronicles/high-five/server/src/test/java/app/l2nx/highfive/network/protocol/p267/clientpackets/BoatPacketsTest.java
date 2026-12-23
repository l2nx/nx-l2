/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.managers.BoatManager;
import app.l2nx.highfive.movement.view.WentAshore;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.FloodProtectors;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** A step from the pier to the deck, and the word of the client that it is there. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BoatPacketsTest {
    private static final int BOAT = 268_439_200;

    private final Player player = mock(Player.class);
    private final Boat boat = mock(Boat.class);
    private final GameClient client = mock(GameClient.class);
    private final PlayerStat stat = mock(PlayerStat.class);

    @BeforeEach
    void playerStandsNextToAWaitingBoat() {
        when(client.getPlayer()).thenReturn(player);
        when(player.isOnline()).thenReturn(true);
        when(stat.getMoveSpeed()).thenReturn(100.0);
        when(player.getStat()).thenReturn(stat);
        when(client.getFloodProtectors()).thenReturn(mock(FloodProtectors.class));
        doAnswer(_ -> {
                    when(player.isInBoat()).thenReturn(true);
                    return when(player.getBoat()).thenReturn(boat);
                })
                .when(player)
                .setVehicle(boat);
        when(boat.getObjectId()).thenReturn(BOAT);
        when(boat.getPassengers()).thenReturn(List.of());
        doCallRealMethod().when(boat).isWith(any());
        doCallRealMethod().when(boat).expect(any(), anyDouble());
        doCallRealMethod().when(boat).takeOnBoard(any(), any());
        when(boat.isNear(anyInt(), anyInt(), anyInt())).thenReturn(true);
        when(player.isInsideRadius3D(boat, 1000)).thenReturn(true);
    }

    /** A click at the side of the boat counted as boarding, and the client said nothing any more. */
    @Test
    void step_shouldLeaveThePlayerAshore_andTellItSo_whenItDoesNotGetOn() {
        run(new RequestMoveToLocationInVehicle(), 6);
        verify(player, never()).setVehicle(any());

        assertThat(toldAshoreAfter(Duration.ofMillis(1_900))).isZero();
        assertThat(toldAshoreAfter(Duration.ofMillis(300))).isEqualTo(1);
    }

    @Test
    void getOn_shouldKeepThePlayerOnDeck_afterItsStep() {
        run(new RequestMoveToLocationInVehicle(), 6);
        run(new RequestGetOnVehicle(), 3);

        assertThat(toldAshoreAfter(Duration.ofSeconds(3))).isZero();
        verify(player).setVehicle(boat);
    }

    private long toldAshoreAfter(Duration time) {
        final List<ViewEvent> told = new ArrayList<>();
        try (MockedStatic<Replication> replication = mockStatic(Replication.class)) {
            replication
                    .when(() -> Replication.emit(eq(player), any()))
                    .thenAnswer(call -> told.add(call.getArgument(1)));
            WorldLoopExtension.passAfter(time);
        }
        return told.stream().filter(WentAshore.class::isInstance).count();
    }

    @Test
    void getOn_shouldPutThePlayerOnDeck_whenItStandsNextToTheWaitingBoat() {
        run(new RequestGetOnVehicle(), 3);

        verify(player).setVehicle(boat);
    }

    @Test
    void step_shouldBeRefused_whenThePlayerHasNoSpeed() {
        when(stat.getMoveSpeed()).thenReturn(0.0);

        run(new RequestMoveToLocationInVehicle(), 6);

        verify(boat, never()).expect(any(), anyDouble());
        verify(player, never()).broadcastPacket(any());
        verify(player).tell(ActionCancelled.INSTANCE);
    }

    @Test
    void step_shouldBeRefused_whenItIsNotOnTheDeck() {
        run(new RequestMoveToLocationInVehicle(), 6, 5_000);

        verify(boat, never()).expect(any(), anyDouble());
        verify(player, never()).setInVehiclePosition(any());
    }

    private void run(ClientPacket packet, int places) {
        run(packet, places, 0);
    }

    /** @param places the coordinates after the id of the boat, all different */
    private void run(ClientPacket packet, int places, int offset) {
        final ByteBuf frame = Unpooled.buffer().writeIntLE(BOAT);
        for (int i = 0; i < places; i++) {
            frame.writeIntLE(offset + i);
        }

        final BoatManager boats = mock(BoatManager.class);
        when(boats.getBoat(BOAT)).thenReturn(boat);
        try (MockedStatic<BoatManager> bound = mockStatic(BoatManager.class)) {
            bound.when(BoatManager::getInstance).thenReturn(boats);
            packet.decode(client, frame);
            WorldLoopExtension.runInPass(packet::run);
        } finally {
            frame.release();
        }
    }
}
