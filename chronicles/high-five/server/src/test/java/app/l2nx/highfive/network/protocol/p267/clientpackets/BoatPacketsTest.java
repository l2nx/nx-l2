/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.BoatManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

/** The two packets that put a player on a boat, in whichever order a client sends them. */
@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class BoatPacketsTest {
    private static final int BOAT = 268_439_200;

    private final Player player = mock(Player.class);
    private final Boat boat = mock(Boat.class);
    private final GameClient client = mock(GameClient.class);

    @BeforeEach
    void playerStandsNextToAWaitingBoat() {
        when(client.getPlayer()).thenReturn(player);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.DECK)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        doAnswer(_ -> when(player.getBoat()).thenReturn(boat)).when(player).setVehicle(boat);
        when(boat.getObjectId()).thenReturn(BOAT);
        when(boat.getPassengers()).thenReturn(List.of());
        doCallRealMethod().when(boat).admits(any());
        doCallRealMethod().when(boat).isWith(any());
        when(boat.isNear(anyInt(), anyInt(), anyInt())).thenReturn(true);
    }

    static Stream<Named<BiConsumer<Player, Boat>>> strangers() {
        return Stream.of(
                Named.of(
                        "far away",
                        (player, boat) ->
                                when(boat.isNear(anyInt(), anyInt(), anyInt())).thenReturn(false)),
                Named.of("in jail", (player, boat) -> when(player.isJailed()).thenReturn(true)),
                Named.of("dead", (player, boat) -> when(player.isAlikeDead()).thenReturn(true)),
                Named.of(
                        "casting", (player, boat) -> when(player.isCastingNow()).thenReturn(true)),
                Named.of(
                        "in the olympiad",
                        (player, boat) -> when(player.isInOlympiadMode()).thenReturn(true)),
                Named.of(
                        "in a siege",
                        (player, boat) ->
                                when(player.isInsideZone(ZoneId.SIEGE)).thenReturn(true)),
                Named.of(
                        "in an instance",
                        (player, boat) -> when(player.getInstanceId()).thenReturn(7)),
                Named.of(
                        "the boat has left",
                        (player, boat) -> when(boat.isMoving()).thenReturn(true)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("strangers")
    void run_shouldLeaveThePlayerAshore_whenItCannotBoard(BiConsumer<Player, Boat> stranger) {
        stranger.accept(player, boat);

        run(new RequestMoveToLocationInVehicle(), 6);
        run(new RequestGetOnVehicle(), 3);

        verify(player, never()).setVehicle(any());
        verify(player, never()).setXYZ(anyInt(), anyInt(), anyInt());
    }

    /** Marked as on board from far away, it was put next to the boat by the second packet. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("strangers")
    void getOn_shouldAskAgain_whenThePlayerCountsAsOnBoardAlready(BiConsumer<Player, Boat> stranger) {
        stranger.accept(player, boat);
        when(player.isInBoat()).thenReturn(true);
        when(player.getBoat()).thenReturn(boat);

        run(new RequestGetOnVehicle(), 3);

        verify(player, never()).setXYZ(anyInt(), anyInt(), anyInt());
    }

    static Stream<Named<ClientPacket>> boarding() {
        return Stream.of(
                Named.of("a step on the deck", new RequestMoveToLocationInVehicle()),
                Named.of("boarding", new RequestGetOnVehicle()));
    }

    @ParameterizedTest(name = "{0} first")
    @MethodSource("boarding")
    void run_shouldPutThePlayerOnDeck_whenItStandsNextToTheWaitingBoat(ClientPacket packet) {
        run(packet, packet instanceof RequestGetOnVehicle ? 3 : 6);

        verify(player).setVehicle(boat);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("boarding")
    void run_shouldLetAPassengerWalkOnDeck_whileTheBoatIsAtSea(ClientPacket packet) {
        when(boat.isMoving()).thenReturn(true);
        when(boat.getPassengers()).thenReturn(Set.of(player));
        when(player.isInBoat()).thenReturn(true);
        when(player.getBoat()).thenReturn(boat);

        run(packet, packet instanceof RequestGetOnVehicle ? 3 : 6);

        verify(player, times(1)).setInVehiclePosition(any());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("boarding")
    void run_shouldRefuseAPlaceThatIsNotOnTheDeck(ClientPacket packet) {
        run(packet, packet instanceof RequestGetOnVehicle ? 3 : 6, 5_000);

        verify(player, never()).setInVehiclePosition(any());
    }

    /** Whoever had ridden once was fetched from anywhere, and taken along without a ticket. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("strangers")
    void getOn_shouldAskAPassengerOfTheLastRideToo(BiConsumer<Player, Boat> stranger) {
        when(boat.getPassengers()).thenReturn(Set.of(player));
        when(player.isInBoat()).thenReturn(true);
        when(player.getBoat()).thenReturn(boat);
        stranger.accept(player, boat);
        final boolean atSea = boat.isMoving();

        run(new RequestGetOnVehicle(), 3);

        verify(player, times(atSea ? 1 : 0)).setXYZ(anyInt(), anyInt(), anyInt());
    }

    @Nested
    class GetOff {
        private final PlayerAI ai = mock(PlayerAI.class);
        private final GeoEngine geo = mock(GeoEngine.class);

        @BeforeEach
        void onBoard() {
            when(player.isInBoat()).thenReturn(true);
            when(player.getBoat()).thenReturn(boat);
            when(player.getAI()).thenReturn(ai);
            when(player.isInsideRadius3D(anyInt(), anyInt(), anyInt(), anyInt()))
                    .thenReturn(true);
            WorldLoopExtension.runInPass(() -> Geo.bind(geo, null));
        }

        @AfterEach
        void forgetTheGround() {
            WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
        }

        /** The pier ends at y = -10, the bottom of the sea lies 900 below it. */
        @ParameterizedTest(name = "a pier {0}: y {1}")
        @CsvSource({"true, -15", "false, 1"})
        void getOff_shouldPutThePlayerOnThePier_whenItStepsOnTheRim(boolean pier, int y) {
            when(geo.covers(anyInt(), anyInt())).thenReturn(true);
            when(geo.height(anyInt(), anyInt(), anyInt()))
                    .thenAnswer(call -> pier && (call.<Integer>getArgument(1) <= -10) ? 2 : -900);

            run(new RequestGetOffVehicle(), 3);

            verify(player).setXYZ(0, y, 2);
        }

        @Test
        void getOff_shouldPutThePlayerAshore() {
            run(new RequestGetOffVehicle(), 3);

            verify(player).setVehicle(null);
            verify(player).setXYZ(0, 1, 2);
            verifyNoInteractions(ai);
        }

        /** Its own place was the only measure, and it could have walked away from the boat before. */
        @Test
        void getOff_shouldRefuseAPlaceFarFromTheBoat() {
            when(boat.isNear(anyInt(), anyInt(), anyInt())).thenReturn(false);

            run(new RequestGetOffVehicle(), 3);

            verify(player, never()).setVehicle(any());
            verify(player, never()).setXYZ(anyInt(), anyInt(), anyInt());
        }

        /** The way begun on deck asks no geodata, so it would go on through the walls of the harbour. */
        @Test
        void getOff_shouldBeginTheWayAnew_whenThePlayerWalksAshore() {
            when(player.isMoving()).thenReturn(true);
            when(player.getXdestination()).thenReturn(700);
            when(ai.getIntention()).thenReturn(Intention.MOVE_TO);

            run(new RequestGetOffVehicle(), 3);

            final InOrder order = inOrder(player, ai);
            order.verify(player).stopMove(null);
            order.verify(player).setXYZ(0, 1, 2);
            order.verify(ai).setIntentionMoveTo(argThat(goal -> goal.getX() == 700));
        }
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
