/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.intThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.WaterZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.interfaces.ILocational;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.movement.Falls;
import app.l2nx.highfive.movement.Flights;
import app.l2nx.highfive.movement.KeyboardMovement;
import app.l2nx.highfive.movement.LastPlace;
import app.l2nx.highfive.movement.Perils;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.movement.WaysOnBoard;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import app.l2nx.highfive.replication.ReplicationLane;
import app.l2nx.highfive.session.GameContexts;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ReportPositionHandlerTest {
    private static final int REAL_X = 1_000;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final Player player = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final ReportedPlaces places = mock(ReportedPlaces.class);
    private final GeoEngine geo = mock(GeoEngine.class);
    private final ReportPositionHandler handler = new ReportPositionHandler(places);

    @BeforeEach
    void setUp() {
        Perils.neverFall(player);
        when(player.getPort()).thenReturn(port);
        when(player.getX()).thenReturn(REAL_X);
        final PlayerStat stat = mock(PlayerStat.class);
        when(stat.getMoveSpeed()).thenReturn(200.0);
        when(player.getStat()).thenReturn(stat);
        when(geo.covers(anyInt(), anyInt())).thenReturn(true);
        WorldLoopExtension.runInPass(() -> {
            Geo.bind(geo, null);
            LastPlace.keep(player, new GeoPoint(0, 0, 0));
        });
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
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
        void handle_shouldIgnoreAReport_whenTheServerTeleportsThePlayer() {
            when(player.isTeleporting()).thenReturn(true);

            WorldLoopExtension.runInPass(() -> handler.handle(
                    player, ReportPosition.builder().x(5).y(6).z(7).heading(8).build()));

            verifyNoInteractions(places, port);
        }

        @Test
        void handle_shouldIgnoreAZeroPosition_whenTheServerHasOne() {
            WorldLoopExtension.runInPass(() -> handler.handle(
                    player, ReportPosition.builder().x(0).y(0).z(7).heading(8).build()));

            verifyNoInteractions(places);
        }

        /** An honest client was pulled out of the water back on the pier. */
        @ParameterizedTest(name = "an open way: {0}")
        @ValueSource(booleans = {true, false})
        void handle_shouldTakeOverThePlaceBesideTheBoat_whenThePlayerHasNotGotOnBoard(boolean open) {
            when(places.followStraight(player, 233, REAL_X + 220, 0, 0)).thenReturn(open);
            when(player.changedState(ReplicationLane.MOVEMENT)).thenReturn(new ChangedState());
            try (MockedStatic<WaysOnBoard> ways = mockStatic(WaysOnBoard.class)) {
                ways.when(() -> WaysOnBoard.unitsToMissedDeck(player, REAL_X + 220, 0, 0))
                        .thenReturn(233.0);
                WorldLoopExtension.runInPass(
                        () -> handle(ReportPosition.builder().x(REAL_X + 220).build()));
            }

            verify(places, times(open ? 0 : 1))
                    .correct(eq(player), anyInt(), anyInt(), anyInt(), eq(ReportedPlaces.Reason.DRIFT));
        }

        /** The server took over any place farther away than a second of movement. */
        @ParameterizedTest(name = "{0} units away, corrected: {1}")
        @CsvSource({"0,false", "150,false", "201,true", "599,true", "5000,true", "1000000,true"})
        void handle_shouldNeverMoveThePlayerToTheReportedPlace_whenTheServerLeadsIt(int away, boolean corrected) {
            WorldLoopExtension.runInPass(() ->
                    handle(ReportPosition.builder().x(REAL_X + away).heading(8).build()));

            verify(player, never()).setXYZ(intThat(x -> x != REAL_X), anyInt(), anyInt());
            verify(player, never()).setSyncedXYZ(anyInt(), anyInt(), anyInt());
            verify(places, times(corrected ? 1 : 0))
                    .correct(eq(player), anyInt(), anyInt(), anyInt(), eq(ReportedPlaces.Reason.DRIFT));
            verify(places, times(corrected ? 0 : 1)).agree(player);
        }

        @Test
        void handle_shouldTakeTheHeightFromTheGround_whenAWalkOnASlopeHasLeftIt() {
            // Asked four times until the handler has put it on the ground.
            when(player.getZ()).thenReturn(1_000, 1_000, 1_000, 1_000, 1_300);
            when(geo.height(REAL_X, 0, 1_000)).thenReturn(1_300);
            // No way leads here from the last place.
            when(geo.reachable(0, 0, 0, REAL_X, 0, 1_310, 0)).thenReturn(new GeoPoint(0, 0, 0));

            WorldLoopExtension.runInPass(
                    () -> handle(ReportPosition.builder().x(REAL_X).z(1_310).build()));

            verify(player).setXYZ(REAL_X, 0, 1_300);
            verify(places, never()).correct(any(), anyInt(), anyInt(), anyInt(), any());
        }

        /** Halfway up a ramp under a bridge the straight line is nearer to the bridge than to the ramp. */
        @Test
        void handle_shouldTakeTheFloorTheGroundLeadsTo_notTheNearestOne() {
            when(player.getZ()).thenReturn(1_000, 1_000, 1_000, 1_000, 1_250);
            WorldLoopExtension.runInPass(() -> LastPlace.keep(player, new GeoPoint(REAL_X - 50, 0, 1_240)));
            when(geo.height(anyInt(), anyInt(), anyInt())).thenReturn(700);
            when(geo.reachable(REAL_X - 50, 0, 1_240, REAL_X, 0, 1_260, 0)).thenReturn(new GeoPoint(REAL_X, 0, 1_250));

            WorldLoopExtension.runInPass(
                    () -> handle(ReportPosition.builder().x(REAL_X).z(1_260).build()));

            verify(player).setXYZ(REAL_X, 0, 1_250);
        }

        /** It took the player back to its last reported place, out of a fight or a root. */
        @ParameterizedTest(name = "z {0}")
        @ValueSource(ints = {-20_001, 30_000})
        void handle_shouldOnlyCorrectTheClient_whenTheHeightIsImpossible(int z) {

            try (MockedStatic<Falls> falls = mockStatic(Falls.class)) {
                WorldLoopExtension.runInPass(
                        () -> handle(ReportPosition.builder().x(REAL_X).z(z).build()));

                falls.verifyNoInteractions();
            }
            verify(player, never()).teleToLocation(any(ILocational.class));
            verify(places).correct(player, REAL_X, 0, z, ReportedPlaces.Reason.DRIFT);
        }

        @ParameterizedTest(name = "in the zone of a castle: {0}")
        @ValueSource(booleans = {true, false})
        void handle_shouldLetTheClientChooseTheHeightInWater_butNotInACastle(boolean castle) {
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
            when(player.isInsideZone(ZoneId.CASTLE)).thenReturn(castle);
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getZones(player)).thenReturn(List.of(mock(WaterZone.class)));

            try (MockedStatic<ZoneManager> bound = mockStatic(ZoneManager.class)) {
                bound.when(ZoneManager::getInstance).thenReturn(zones);
                WorldLoopExtension.runInPass(
                        () -> handle(ReportPosition.builder().x(REAL_X).z(150).build()));
            }

            verify(places, times(castle ? 0 : 1)).followHeight(player, 150);
        }

        /** The server can have arrived while the client is still on the way. */
        @ParameterizedTest(name = "in the water: {0}")
        @ValueSource(booleans = {true, false})
        void handle_shouldFallBackToASwimmer_beforeItsHeightIsJudged(boolean swims) {
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(swims);
            final ZoneManager zones = mock(ZoneManager.class);
            when(zones.getZones(player)).thenReturn(List.of(mock(WaterZone.class)));

            try (MockedStatic<ZoneManager> bound = mockStatic(ZoneManager.class)) {
                bound.when(ZoneManager::getInstance).thenReturn(zones);
                WorldLoopExtension.runInPass(() ->
                        handle(ReportPosition.builder().x(REAL_X - 30).z(150).build()));
            }

            final InOrder order = inOrder(places);
            order.verify(places, times(swims ? 1 : 0)).fallBack(player, REAL_X - 30, 0, 150);
            order.verify(places, times(swims ? 1 : 0)).followHeight(player, 150);
        }

        @ParameterizedTest(name = "drift {0} corrected: {1}")
        @CsvSource({"0,false", "299,false", "301,true", "65536,true"})
        void handle_shouldCorrectAFlyingPlayer_whenPastTheFlyingDrift(int drift, boolean corrected) {
            when(player.isFlying()).thenReturn(true);

            WorldLoopExtension.runInPass(() ->
                    handle(ReportPosition.builder().x(REAL_X + drift).z(40).build()));

            verify(places, times(corrected ? 1 : 0))
                    .correct(eq(player), anyInt(), anyInt(), anyInt(), eq(ReportedPlaces.Reason.DRIFT));
        }

        @Test
        void handle_shouldWait_whileTheClientFliesToWhereASkillPutThePlayer() {
            try (MockedStatic<Flights> flights = mockStatic(Flights.class)) {
                flights.when(() -> Flights.isInFlight(player)).thenReturn(true);

                WorldLoopExtension.runInPass(
                        () -> handle(ReportPosition.builder().x(REAL_X - 600).build()));
            }

            verifyNoInteractions(places);
        }

        @ParameterizedTest(name = "taken over: {0}")
        @ValueSource(booleans = {true, false})
        void handle_shouldShowAKeyboardMove_onlyWhenItsPlaceIsTakenOver(boolean followed) {
            WorldLoopExtension.runInPass(() -> KeyboardMovement.begin(player));
            when(places.follow(player, REAL_X + 10, 20, 30)).thenReturn(followed);
            final RecordingPort own = new RecordingPort();
            when(player.getPort()).thenReturn(own);
            final ChangedState forViewers = new ChangedState();
            when(player.changedState(ReplicationLane.MOVEMENT)).thenReturn(forViewers);

            final boolean marked = WorldLoopExtension.callInPass(() -> {
                handle(ReportPosition.builder().x(REAL_X + 10).y(20).z(30).build());
                return !forViewers.isEmpty();
            });

            assertThat(own.events()).hasSize(followed ? 1 : 0);
            assertThat(marked).isEqualTo(followed);
        }
    }

    private void handle(ReportPosition command) {
        handler.handle(player, command);
    }
}
