/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.vehicle.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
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

import app.l2nx.engine.core.session.command.Command;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.Vehicle;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.movement.WaysOnBoard;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.olympiad.OlympiadMatches;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.Replication;
import app.l2nx.highfive.util.FloodProtectors;
import app.l2nx.highfive.util.PacketLimit;
import app.l2nx.highfive.vehicle.BoatManager;
import app.l2nx.highfive.vehicle.VehicleKind;
import app.l2nx.highfive.vehicle.view.WentAshore;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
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
class BoatCommandsTest {
    private static final int BOAT = 268_439_200;
    private static final BoardBoat BOARD = new BoardBoat(BOAT, 0, 1, 2);
    private static final LeaveBoat LEAVE = new LeaveBoat(BOAT, 0, 1, 2);
    private static final WalkOnBoat STEP = WalkOnBoat.builder()
            .boatHandle(BOAT)
            .x(0)
            .y(1)
            .z(2)
            .originX(3)
            .originY(4)
            .originZ(5)
            .build();

    private final Player player = mock(Player.class);
    private final Vehicle boat = mock(Vehicle.class);
    private final GameClient client = mock(GameClient.class);
    private final PlayerStat stat = mock(PlayerStat.class);
    private final List<Location> onDeck = new ArrayList<>();
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class, CALLS_REAL_METHODS);

    @AfterEach
    void closeStatics() {
        ships.close();
    }

    @BeforeEach
    void playerStandsNextToAWaitingBoat() {
        when(player.getClient()).thenReturn(client);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.isOnline()).thenReturn(true);
        when(stat.getMoveSpeed()).thenReturn(100.0);
        when(player.getStat()).thenReturn(stat);
        final FloodProtectors limits = mock(FloodProtectors.class);
        when(limits.admits(PacketLimit.DECK)).thenReturn(true);
        when(client.getFloodProtectors()).thenReturn(limits);
        doAnswer(call -> {
                    ships.when(() -> Vehicle.of(player)).thenReturn(boat);
                    ships.when(() -> Vehicle.deckOf(player)).thenReturn(call.getArgument(1));
                    onDeck.add(call.getArgument(1));
                    return null;
                })
                .when(boat)
                .setOnDeck(eq(player), any());
        when(boat.getObjectId()).thenReturn(BOAT);
        when(boat.kind()).thenReturn(VehicleKind.BOAT);
        doCallRealMethod().when(boat).isWith(any());
        when(boat.isNear(anyInt(), anyInt(), anyInt())).thenReturn(true);
    }

    private void sails() {
        ships.when(() -> Vehicle.of(player)).thenReturn(boat);
        ships.when(() -> Vehicle.deckOf(player)).thenReturn(new Location(0, 0, 0));
        when(boat.isBoat()).thenReturn(true);
        when(boat.carries(player)).thenReturn(true);
    }

    static Stream<Named<BiConsumer<Player, Vehicle>>> strangers() {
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
                        (player, boat) ->
                                WorldLoopExtension.runInPass(() -> OlympiadMatches.enterArena(player, 1, 1, 0))),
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
    void run_shouldLeaveThePlayerAshore_whenItCannotBoard(BiConsumer<Player, Vehicle> stranger) {
        stranger.accept(player, boat);

        run(STEP);
        run(BOARD);

        assertThat(onDeck).isEmpty();
        verify(player, never()).setXYZ(anyInt(), anyInt(), anyInt());
    }

    /** A click at the side of the boat counted as boarding, and the client said nothing any more. */
    @Test
    void step_shouldLeaveThePlayerAshore_andTellItSo_whenItDoesNotGetOn() {
        run(STEP);
        assertThat(onDeck).isEmpty();

        assertThat(toldAshoreAfter(Duration.ofMillis(1_900))).isZero();
        assertThat(toldAshoreAfter(Duration.ofMillis(300))).isEqualTo(1);
    }

    @Test
    void getOn_shouldKeepThePlayerOnDeck_afterItsStep() {
        run(STEP);
        run(BOARD);

        assertThat(toldAshoreAfter(Duration.ofSeconds(3))).isZero();
        assertThat(onDeck).isNotEmpty();
    }

    /** The side of the boat drops the client into the water, and it says so only after it has been told that it is ashore. */
    @Test
    void unitsToMissedDeck_shouldLetTheClientSayOnce_whereItCameTo() {
        run(STEP);
        toldAshoreAfter(Duration.ofMillis(2_200));

        assertThat(unitsToMissedDeck()).isPositive();
        assertThat(unitsToMissedDeck()).as("a second time").isZero();
    }

    @ParameterizedTest(name = "by the boat: {0}, {1} ms after it was told")
    @CsvSource({"false,0", "true,2100"})
    void unitsToMissedDeck_shouldBeZero_whenThePlaceIsNotByTheBoat_orTheWordIsLate(boolean near, int late) {
        run(STEP);
        toldAshoreAfter(Duration.ofMillis(2_200));
        when(boat.isNear(anyInt(), anyInt(), anyInt())).thenReturn(near);
        WorldLoopExtension.passAfter(Duration.ofMillis(late));

        assertThat(unitsToMissedDeck()).isZero();
    }

    private double unitsToMissedDeck() {
        return WorldLoopExtension.callInPass(() -> {
            try (MockedStatic<World> world = mockStatic(World.class)) {
                world.when(() -> World.findObject(BOAT)).thenReturn(boat);
                return WaysOnBoard.unitsToMissedDeck(player, 1, 2, 3);
            }
        });
    }

    @Test
    void step_shouldBeRefused_whenThePlayerHasNoSpeed() {
        when(stat.getMoveSpeed()).thenReturn(0.0);

        run(STEP);

        verify(player, never()).forEachViewerPort(any());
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

    static Stream<Named<Command>> boarding() {
        return Stream.of(Named.of("a step on the deck", STEP), Named.of("boarding", BOARD));
    }

    @Test
    void getOn_shouldPutThePlayerOnDeck_whenItStandsNextToTheWaitingBoat() {
        run(BOARD);

        assertThat(onDeck).isNotEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("boarding")
    void run_shouldLetAPassengerWalkOnDeck_whileTheBoatIsAtSea(Command command) {
        when(boat.isMoving()).thenReturn(true);
        when(boat.carries(player)).thenReturn(true);
        sails();

        run(command);

        assertThat(onDeck).hasSize(1);
    }

    static Stream<Named<Command>> besideTheDeck() {
        return Stream.of(
                Named.of("a step", STEP.toBuilder().x(5_000).build()),
                Named.of("a step from there", STEP.toBuilder().originX(5_000).build()),
                Named.of("boarding", new BoardBoat(BOAT, 5_000, 1, 2)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("besideTheDeck")
    void run_shouldRefuseAPlaceThatIsNotOnTheDeck(Command command) {
        run(command);

        assertThat(onDeck).isEmpty();
    }

    /** Whoever had ridden once was fetched from anywhere, and taken along without a ticket. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("strangers")
    void getOn_shouldAskAPassengerOfTheLastRideToo(BiConsumer<Player, Vehicle> stranger) {
        when(boat.carries(player)).thenReturn(true);
        sails();
        stranger.accept(player, boat);
        final boolean atSea = boat.isMoving();

        run(BOARD);

        verify(player, times(atSea ? 1 : 0)).setXYZ(anyInt(), anyInt(), anyInt());
    }

    @Nested
    class GetOff {
        private final PlayerAI ai = mock(PlayerAI.class);
        private final GeoEngine geo = mock(GeoEngine.class);

        @BeforeEach
        void onBoard() {
            sails();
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

            run(LEAVE);

            verify(player).setXYZ(0, y, 2);
        }

        @Test
        void getOff_shouldPutThePlayerAshore() {
            run(LEAVE);

            verify(boat).takeOff(player);
            verify(player).setXYZ(0, 1, 2);
            verifyNoInteractions(ai);
        }

        /** Its own place was the only measure, and it could have walked away from the boat before. */
        @Test
        void getOff_shouldRefuseAPlaceFarFromTheBoat() {
            when(boat.isNear(anyInt(), anyInt(), anyInt())).thenReturn(false);

            run(LEAVE);

            assertThat(onDeck).isEmpty();
            verify(player, never()).setXYZ(anyInt(), anyInt(), anyInt());
        }

        /** Told a way from the rim, or a stop, the real client steps back on board and off again without an end. */
        @Test
        void getOff_shouldPutTheClientOnThePier_beforeItTellsTheRestOfTheWay() {
            when(player.isMoving()).thenReturn(true);
            when(player.getXdestination()).thenReturn(300);
            when(player.getYdestination()).thenReturn(400);
            when(player.getZdestination()).thenReturn(5);
            when(geo.height(anyInt(), anyInt(), anyInt())).thenAnswer(call -> call.getArgument(2));

            run(LEAVE);

            final InOrder order = inOrder(player, ai);
            order.verify(ai).setIntentionIdle();
            order.verify(player).setXYZ(0, 1, 2);
            order.verify(player).tell(any(PositionCorrected.class));
            order.verify(ai).setIntentionMoveTo(new Location(300, 400, 5));
            verify(player, never()).stopMove(any());
        }

        @Test
        void getOff_shouldEndTheWalkInSilence_whenItLeadsIntoTheWater() {
            when(player.isMoving()).thenReturn(true);
            when(geo.height(anyInt(), anyInt(), anyInt())).thenReturn(-900);

            run(LEAVE);

            verify(ai).setIntentionIdle();
            verify(player).setXYZ(0, 1, 2);
            verify(player, never()).tell(any(PositionCorrected.class));
            verify(player, never()).stopMove(any());
            verifyNoMoreInteractions(ai);
        }
    }

    private void run(Command command) {
        final BoatManager boats = mock(BoatManager.class);
        when(boats.getBoat(BOAT)).thenReturn(boat);
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<BoatManager> bound = mockStatic(BoatManager.class)) {
                bound.when(BoatManager::getInstance).thenReturn(boats);
                switch (command) {
                    case BoardBoat board -> new BoardBoatHandler().handle(player, board);
                    case LeaveBoat leave -> new LeaveBoatHandler().handle(player, leave);
                    case WalkOnBoat step -> new WalkOnBoatHandler().handle(player, step);
                    default -> throw new IllegalArgumentException(command.toString());
                }
            }
        });
    }
}
