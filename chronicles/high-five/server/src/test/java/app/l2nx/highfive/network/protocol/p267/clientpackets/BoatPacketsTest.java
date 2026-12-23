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
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Boat;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.BoatManager;
import app.l2nx.highfive.movement.view.WentAshore;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.time.Duration;
import java.util.ArrayList;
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
    private final PlayerStat stat = mock(PlayerStat.class);

    @BeforeEach
    void playerStandsNextToAWaitingBoat() {
        when(client.getPlayer()).thenReturn(player);
        when(player.isOnline()).thenReturn(true);
        when(stat.getMoveSpeed()).thenReturn(100.0);
        when(player.getStat()).thenReturn(stat);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.DECK)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        doAnswer(_ -> {
                    when(player.isInBoat()).thenReturn(true);
                    return when(player.getBoat()).thenReturn(boat);
                })
                .when(player)
                .setVehicle(boat);
        when(boat.getObjectId()).thenReturn(BOAT);
        when(boat.getPassengers()).thenReturn(List.of());
        doCallRealMethod().when(boat).admits(any());
        doCallRealMethod().when(boat).isWith(any());
        doCallRealMethod().when(boat).expect(any(), anyDouble());
        doCallRealMethod().when(boat).takeOnBoard(any(), any());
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

    /** The side of the boat drops the client into the water, and it says so only after it has been told that it is ashore. */
    @Test
    void unitsToMissedDeck_shouldLetTheClientSayOnce_whereItCameTo() {
        run(new RequestMoveToLocationInVehicle(), 6);
        assertThat(unitsToMissedDeck()).as("still on its way").isZero();

        toldAshoreAfter(Duration.ofMillis(2_200));

        assertThat(unitsToMissedDeck()).isPositive();
        assertThat(unitsToMissedDeck()).as("a second time").isZero();
    }

    @ParameterizedTest(name = "by the boat: {0}, {1} ms after it was told")
    @CsvSource({"false,0", "true,2100"})
    void unitsToMissedDeck_shouldBeZero_whenThePlaceIsNotByTheBoat_orTheWordIsLate(boolean near, int late) {
        run(new RequestMoveToLocationInVehicle(), 6);
        toldAshoreAfter(Duration.ofMillis(2_200));
        when(boat.isNear(anyInt(), anyInt(), anyInt())).thenReturn(near);
        WorldLoopExtension.passAfter(Duration.ofMillis(late));

        assertThat(unitsToMissedDeck()).isZero();
    }

    private double unitsToMissedDeck() {
        final BoatManager boats = mock(BoatManager.class);
        when(boats.getBoat(BOAT)).thenReturn(boat);
        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<BoatManager> manager = mockStatic(BoatManager.class)) {
                manager.when(BoatManager::getInstance).thenReturn(boats);
                return Boat.unitsToMissedDeck(player, 1, 2, 3);
            }
        });
    }

    @Test
    void step_shouldBeRefused_whenThePlayerHasNoSpeed() {
        when(stat.getMoveSpeed()).thenReturn(0.0);

        run(new RequestMoveToLocationInVehicle(), 6);

        verify(boat, never()).expect(any(), anyDouble());
        verify(player, never()).broadcastPacket(any());
        verify(player).tell(ActionCancelled.INSTANCE);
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

    static Stream<Named<ClientPacket>> boarding() {
        return Stream.of(
                Named.of("a step on the deck", new RequestMoveToLocationInVehicle()),
                Named.of("boarding", new RequestGetOnVehicle()));
    }

    @Test
    void getOn_shouldPutThePlayerOnDeck_whenItStandsNextToTheWaitingBoat() {
        run(new RequestGetOnVehicle(), 3);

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

        /** Told the way again, or a stop, the real client steps back on board and off again without an end. */
        @Test
        void getOff_shouldEndTheWalkInSilence() {
            when(player.isMoving()).thenReturn(true);

            run(new RequestGetOffVehicle(), 3);

            final InOrder order = inOrder(player, ai);
            order.verify(ai).setIntentionIdle();
            order.verify(player).setXYZ(0, 1, 2);
            verify(player, never()).stopMove(any());
            verifyNoMoreInteractions(ai);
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
