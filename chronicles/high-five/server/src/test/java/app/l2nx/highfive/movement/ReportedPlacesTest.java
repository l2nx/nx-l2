/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.WaterZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.movement.ReportedPlaces.Reason;
import app.l2nx.highfive.movement.model.WalkAllowance;
import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.highfive.observer.Observers;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.Level;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class ReportedPlacesTest {
    private static final int SPEED = 200;
    private static final int START = 1_000;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final ReportedPlaces places = new ReportedPlaces(registry);
    private final GeoEngine geo = mock(GeoEngine.class);
    private final RecordingPort port = new RecordingPort();
    private final ZoneManager zones = mock(ZoneManager.class);
    private final MockedStatic<ZoneManager> zoneManager = mockStatic(ZoneManager.class);
    private final WaterZone sea = mock(WaterZone.class);
    private final Player player = mock(Player.class);
    private int x = START;
    private int y;
    private int z;
    private boolean moving = true;

    @BeforeEach
    void openWater() {
        zoneManager.when(ZoneManager::getInstance).thenReturn(zones);
        when(zones.getZones(player)).thenReturn(List.of(sea));
        when(sea.getWaterZ()).thenReturn(10_000);
        when(geo.swim(anyDouble(), anyDouble(), anyInt(), anyDouble(), anyDouble(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(
                        whole(call, 3),
                        whole(call, 4),
                        Math.max(
                                call.<Integer>getArgument(5),
                                geo.height(whole(call, 3), whole(call, 4), call.getArgument(2)))));
    }

    @AfterEach
    void closeZones() {
        zoneManager.close();
    }

    @BeforeEach
    void openGround() {
        when(geo.covers(anyInt(), anyInt())).thenReturn(true);
        reachable(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), call.getArgument(5)));
        WorldLoopExtension.runInPass(() -> Geo.bind(geo, null));

        final PlayerStat stat = mock(PlayerStat.class);
        when(stat.getMoveSpeed()).thenReturn((double) SPEED);
        when(player.getStat()).thenReturn(stat);
        when(player.isMoving()).thenAnswer(_ -> moving);
        when(player.getPort()).thenReturn(port);
        when(player.getX()).thenAnswer(_ -> x);
        when(player.getY()).thenAnswer(_ -> y);
        when(player.getZ()).thenAnswer(_ -> z);
        final Answer<?> moved = call -> {
            serverMovesTo(call.getArgument(0), call.getArgument(1), call.getArgument(2));
            return null;
        };
        doAnswer(moved).when(player).setSyncedXYZ(anyInt(), anyInt(), anyInt());
        doAnswer(moved).when(player).setXYZ(anyInt(), anyInt(), anyInt());
        doAnswer(_ -> {
                    moving = false;
                    port.emit(MovementStopped.of(player));
                    return null;
                })
                .when(player)
                .stopMove(null);
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
    }

    private void reachable(Answer<GeoPoint> answer) {
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(answer);
    }

    private void serverMovesTo(int toX, int toY, int toZ) {
        x = toX;
        y = toY;
        z = toZ;
    }

    private void setOff() {
        WorldLoopExtension.runInPass(() -> ReportedPlaces.setOff(player));
    }

    private boolean reports(int atX, int atY, int atZ) {
        return WorldLoopExtension.callInPass(() -> places.follow(player, atX, atY, atZ));
    }

    private double refused(Reason reason) {
        return registry.get("l2nx.movement.corrections")
                .tag("reason", reason.name().toLowerCase(Locale.ROOT))
                .counter()
                .count();
    }

    @Nested
    class FollowStraight {
        private boolean fallsShort(int toX) {
            return WorldLoopExtension.callInPass(() -> places.followStraight(player, 170, toX, 0, -164));
        }

        @Test
        void followStraight_shouldLeaveThePlayerInTheWater_whereItsClientHasFallenIn() {
            reachable(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), -900));
            when(zones.getZones(anyInt(), anyInt())).thenReturn(List.of(sea));
            when(sea.getWaterZ()).thenReturn(-150);
            when(player.isMoving()).thenReturn(false);

            assertThat(fallsShort(START + 165)).isTrue();

            assertThat(x).isEqualTo(START + 165);
            assertThat(z).as("afloat, not on the bottom").isEqualTo(-164);
            assertThat(refused(Reason.TOO_FAR)).isZero();
        }

        @Test
        void followStraight_shouldMoveNobody_farther_orThroughAWall() {
            assertThat(fallsShort(START + 410)).as("farther than the deck was").isFalse();

            reachable(_ -> new GeoPoint(START, 0, 0));
            assertThat(fallsShort(START + 165)).as("a wall between").isFalse();

            assertThat(x).isEqualTo(START);
        }

        @Test
        void followStraight_shouldLeaveNothingToWalkOn() {
            assertThat(fallsShort(START + 165)).isTrue();

            assertThat(reports(START + 165 + 100, 0, 0)).isFalse();
        }
    }

    @Nested
    class Follow {
        static Stream<Named<Consumer<ReportedPlacesTest>>> honestWalks() {
            return Stream.of(
                    Named.of("a second between the reports", test -> test.walk(20, 1_000, 200)),
                    Named.of("five reports a second", test -> test.walk(50, 200, 40)),
                    Named.of("a lag of a second, then the five reports it held back", test -> {
                        test.walk(5, 200, 40);
                        WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                        test.walk(5, 0, 40);
                        test.walk(10, 200, 40);
                    }),
                    Named.of("up a slope or stairs, the ground a third as high as the way is long", test -> {
                        test.reachable(call -> {
                            final int toX = call.getArgument(3);
                            return new GeoPoint(toX, call.getArgument(4), (toX - START) / 3);
                        });
                        test.walk(20, 1_000, 200);
                        assertThat(test.z).isPositive();
                    }),
                    Named.of("down a slope as steep as it is long, for a minute", test -> {
                        test.reachable(call -> {
                            final int toX = call.getArgument(3);
                            return new GeoPoint(toX, call.getArgument(4), START - toX);
                        });
                        test.walk(60, 1_000, 200);
                    }),
                    Named.of("off a ledge higher than two seconds of walking", test -> {
                        test.reachable(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), -700));
                        WorldLoopExtension.passAfter(Duration.ofMillis(200));
                        assertThat(test.reports(START + 40, 0, -700)).isTrue();
                        assertThat(test.z).isEqualTo(-700);
                    }),
                    Named.of("next to the server's own walk", test -> {
                        for (int step = 0; step < 100; step++) {
                            WorldLoopExtension.passAfter(Duration.ofMillis(50));
                            test.serverMovesTo(test.x + 10, 0, 0);
                            assertThat(test.reports(test.x + 5, 0, 0)).isTrue();
                            test.serverMovesTo(test.x - 5, 0, 0);
                        }
                    }),
                    Named.of("in water, down to the bottom", test -> {
                        when(test.player.isInsideZone(ZoneId.WATER)).thenReturn(true);
                        when(test.geo.height(anyInt(), anyInt(), anyInt())).thenReturn(-1_400);
                        for (int step = 1; step <= 10; step++) {
                            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                            assertThat(test.reports(START + (step * 140), 0, step * -140))
                                    .isTrue();
                        }
                        assertThat(test.z).isEqualTo(-1_400);
                    }),
                    Named.of("on after a teleport", test -> {
                        test.walk(5, 200, 40);
                        test.serverMovesTo(90_000, 0, 0);
                        assertThat(test.reports(90_000, 0, 0)).isTrue();
                        test.walk(10, 200, 40);
                    }),
                    Named.of("along a wall the server puts a cell elsewhere", test -> {
                        test.reachable(call -> new GeoPoint(
                                call.<Integer>getArgument(3) - 20, call.getArgument(4), call.getArgument(5)));
                        WorldLoopExtension.passAfter(Duration.ofMillis(200));
                        assertThat(test.reports(START + 40, 0, 0)).isTrue();
                        assertThat(test.x).isEqualTo(START + 20);
                    }));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("honestWalks")
        void follow_shouldTakeOverEveryPlace_ofAnHonestWalk(Consumer<ReportedPlacesTest> walk) {
            walk.accept(ReportedPlacesTest.this);

            assertThat(port.events()).as("corrections").isEmpty();
        }

        @ParameterizedTest(name = "{0} units away")
        @CsvSource({"401", "999", "5000", "1000000"})
        void follow_shouldLeaveThePlayer_whenItCannotHaveWalkedThatFar(int away) {
            assertThat(reports(START + away, 0, 0)).isFalse();

            assertThat(x).isEqualTo(START);
            assertThat(refused(Reason.TOO_FAR)).isEqualTo(1);
            assertThat(port.events()).hasSize(1);
        }

        /** Each step is one an honest client could take after a lag. */
        @Test
        void follow_shouldNotLetAClientRunFasterThanItsPlayer_inManySmallSteps() {
            for (int step = 0; step < 100; step++) {
                WorldLoopExtension.passAfter(Duration.ofMillis(100));
                reports(x + 100, 0, 0);
            }

            assertThat(x - START)
                    .as("10 s of running at %s a second, 1,000 a second asked", SPEED)
                    .isLessThanOrEqualTo((int) (SPEED * ((10 * 1.15) + 2)));
        }

        /** What the server walks counts as walked, also when a report nobody can believe comes in between. */
        @Test
        void follow_shouldNotGrow_whenTheServerWalksThePlayerAfterTheAllowanceIsSpent() {
            for (int step = 0; step < 100; step++) {
                WorldLoopExtension.passAfter(Duration.ofMillis(50));
                reports(x + 5_000, 0, 0);
                reports(x + 11, 0, 0);
                reports(x + 400, 0, 0);
                serverMovesTo(x + 10, 0, 0);
            }

            assertThat(x - START)
                    .as("5 s of running, the server walks the player at its speed all the time")
                    .isLessThanOrEqualTo((int) (SPEED * ((5 * 1.15) + 2)));
        }

        @Test
        void follow_shouldLetASmallDifferencePass_afterTheServerHasLedThePlayer() {
            reports(START, 0, 0);
            WorldLoopExtension.passAfter(Duration.ofSeconds(4));
            serverMovesTo(START + 800, 0, 0);

            assertThat(reports(START + 775, 0, 0))
                    .as("the client is 25 units behind")
                    .isFalse();

            assertThat(port.events()).isEmpty();
            assertThat(x).as("nobody is moved for it").isEqualTo(START + 800);
        }

        /** Each report found an empty allowance again, so the client never came to lead. */
        @Test
        void follow_shouldLetTheClientLeadSoon_afterTheServerHasLedThePlayer() {
            reports(START, 0, 0);
            WorldLoopExtension.passAfter(Duration.ofSeconds(4));
            serverMovesTo(START + 800, 0, 0);

            for (int step = 0; step < 10; step++) {
                reports(START + 775 + (step * 40), 0, 0);
                WorldLoopExtension.passAfter(Duration.ofMillis(200));
            }

            assertThat(port.events()).isEmpty();
            assertThat(x).isEqualTo(START + 775 + (9 * 40));
        }

        @Test
        void follow_shouldCorrectOnce_afterALagLongerThanTheAllowance() {
            walk(5, 200, 40);
            WorldLoopExtension.passAfter(Duration.ofSeconds(3));
            serverMovesTo(x + 600, 0, 0);
            final int here = x;

            for (int late = 1; late <= 15; late++) {
                reports(here - 600 + (late * 40), 0, 0);
            }
            assertThat(port.events()).hasSize(1);
            assertThat(x).isEqualTo(here);
            walk(10, 200, 40);
        }

        @Test
        void follow_shouldFloat_whenThePlayerWalksOffAPier() {
            reachable(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), -600));
            when(sea.getWaterZ()).thenReturn(-40);
            when(zones.getZones(START + 40, 0)).thenReturn(List.of(sea));

            assertThat(reports(START + 40, 0, -50)).isTrue();

            assertThat(z).isEqualTo(-50);
        }

        /** Its client falls for a moment before it is in the water, and must not walk over it in the air. */
        @Test
        void follow_shouldPutThePlayerOnTheSurface_whileItsClientIsStillInTheAir() {
            reachable(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), -600));
            when(sea.getWaterZ()).thenReturn(-40);
            when(zones.getZones(START + 40, 0)).thenReturn(List.of(sea));

            assertThat(reports(START + 40, 0, -10)).isTrue();

            assertThat(z).isEqualTo(-40);
        }

        /** The client of a swimmer goes to the bottom at once when it gets a corrected position. */
        @ParameterizedTest(name = "in the water {0}")
        @CsvSource({"true, MovementStopped", "false, PositionCorrected"})
        void follow_shouldStopASwimmer_insteadOfCorrectingIt(boolean swims, String told) {
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(swims);

            assertThat(reports(START + 5_000, 0, 0)).isFalse();

            assertThat(port.events())
                    .singleElement()
                    .extracting(event -> event.getClass().getSimpleName())
                    .isEqualTo(told);
        }

        @Test
        void follow_shouldLetASwimmerFall_butNotRiseFasterThanItSwims() {
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
            when(geo.height(anyInt(), anyInt(), anyInt())).thenReturn(-1_500);

            assertThat(reports(START + 40, 0, -1_200)).isTrue();
            assertThat(z).isEqualTo(-1_200);
            assertThat(reports(START + 40, 0, -5_000)).isTrue();
            assertThat(z).as("the bottom").isEqualTo(-1_500);
            assertThat(reports(START + 40, 0, -500)).isFalse();
            assertThat(z).isEqualTo(-1_500);
            assertThat(port.events()).as("the client is told").hasSize(1);
        }

        @ParameterizedTest(name = "{0} above the place of the server, corrected: {1}")
        @CsvSource({"-150, false", "-900, true", "900, true"})
        void follow_shouldTellAHeldPlayer_thatItIsOnAnotherHeight(int height, boolean corrected) {
            WorldLoopExtension.runInPass(() -> Seats.take(player));

            assertThat(reports(START, 0, height)).isFalse();

            assertThat(port.events()).hasSize(corrected ? 1 : 0);
        }

        /** Saved up by standing, casting or being rooted, it was a jump at the end. */
        @Test
        void follow_shouldNotSaveUpAWalk_whileThePlayerStands() {
            when(player.isMoving()).thenReturn(false);
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));

            assertThat(reports(START + 300, 0, 0)).isFalse();
            assertThat(reports(START + 240, 0, 0)).isTrue();
        }

        /** One click with the mouse made a walker of who had stood, before its claim was judged. */
        @Test
        void follow_shouldNotCreditTheTimeStood_onceThePlayerWalks() {
            when(player.isMoving()).thenReturn(false);
            WorldLoopExtension.passAfter(Duration.ofMinutes(1));
            setOff();
            when(player.isMoving()).thenReturn(true);

            assertThat(reports(START + 300, 0, 0)).isFalse();
        }

        @Test
        void follow_shouldNotGrow_whenThePlayerSlowsDownToAWalk() {
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            assertThat(reports(START + 400, 0, 0)).isTrue();
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            serverMovesTo(x + SPEED, 0, 0);
            when(player.getStat().getMoveSpeed()).thenReturn(SPEED / 2.0);

            assertThat(reports(x + 100, 0, 0)).isFalse();
        }

        @ParameterizedTest(name = "{0} units away")
        @CsvSource({"433", "65536", "1000000", "2147480000"})
        void follow_shouldNotAskTheGeodata_aboutAPlaceTooFarAway(int away) {
            reports(START + away, 0, 0);

            verify(geo, never()).reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt());
            verify(geo, never()).obstructed(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt());
        }

        /** Water, peace and siege zones decide what the player may do next, the next report included. */
        @Test
        void follow_shouldLetTheZonesFollow() {
            reports(START + 40, 0, 0);

            verify(player).revalidateZone(false);
        }

        /** Its flag goes up to 100 units after the shore; till then it could climb the air. */
        @Test
        void follow_shouldAskTheGround_onceThePlayerIsAshore() {
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
            when(zones.getZones(player)).thenReturn(List.of());

            assertThat(reports(START + 40, 0, 190)).isTrue();

            assertThat(z).isZero();
        }

        @Test
        void follow_shouldAskTheGround_inTheWaterOfACastle() {
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
            when(player.isInsideZone(ZoneId.CASTLE)).thenReturn(true);
            reachable(call -> new GeoPoint(call.getArgument(0), call.getArgument(1), call.getArgument(2)));

            assertThat(reports(START + 100, 0, 0)).isFalse();
        }

        @ParameterizedTest(name = "{0} units, moves its view: {1}")
        @CsvSource({"900,true", "1100,false"})
        void follow_shouldLetAnObserverLookAround_thoughItIsHeld(int away, boolean moves) {
            WorldLoopExtension.runInPass(() -> Observers.begin(player));
            when(player.isMovementDisabled()).thenReturn(true);

            assertThat(reports(START + away, 0, 500)).isEqualTo(moves);

            assertThat(x).isEqualTo(START + (moves ? away : 0));
            assertThat(port.events()).isEmpty();
        }

        static Stream<Arguments> whoeverChoosesItsHeight() {
            final Consumer<ReportedPlacesTest> observer =
                    test -> WorldLoopExtension.runInPass(() -> Observers.begin(test.player));
            final Consumer<ReportedPlacesTest> flyer = test -> {
                when(test.player.isFlying()).thenReturn(true);
                when(test.geo.covers(anyInt(), anyInt())).thenReturn(false);
            };
            final Consumer<ReportedPlacesTest> wader = test -> {
                test.reachable(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), 100));
                when(test.zones.getZones(START + 40, 0)).thenReturn(List.of(test.sea));
            };
            return Stream.of(
                            Named.of("an observer", observer),
                            Named.of("a flyer without geodata", flyer),
                            Named.of("one who steps into water above the sea level", wader))
                    .flatMap(who -> IntStream.of(Integer.MIN_VALUE, -2_000_000_000, -20_001, 20_001, 2_000_000_000)
                            .mapToObj(height -> Arguments.of(who, height)));
        }

        @ParameterizedTest(name = "{0}, z {1}")
        @MethodSource("whoeverChoosesItsHeight")
        void follow_shouldLeaveThePlayer_whenTheHeightIsOutsideTheWorld(Consumer<ReportedPlacesTest> who, int height) {
            who.accept(ReportedPlacesTest.this);

            assertThat(reports(START + 40, 0, height)).isFalse();

            assertThat(List.of(x, z)).containsExactly(START, 0);
            assertThat(port.events()).as("its client is told where it is").hasSize(1);
        }

        @Test
        void follow_shouldPutAnObserverBack_thatLeavesTheWorld() {
            WorldLoopExtension.runInPass(() -> Observers.begin(player));
            serverMovesTo(World.WORLD_X_MAX - 1, 0, 0);

            assertThat(reports(World.WORLD_X_MAX, 0, 0)).isFalse();

            assertThat(x).isEqualTo(World.WORLD_X_MAX - 1);
            assertThat(port.events()).containsExactly(PositionCorrected.of(player));
        }

        static Stream<Arguments> cornersOfTheWorld() {
            return Stream.of(
                    Arguments.of(World.WORLD_X_MIN, World.WORLD_Y_MIN, 1, 1),
                    Arguments.of(World.WORLD_X_MAX - 1, World.WORLD_Y_MAX - 1, -1, -1));
        }

        /** Into the last place there is, and back out of it. */
        @ParameterizedTest(name = "{0}, {1}")
        @MethodSource("cornersOfTheWorld")
        void follow_shouldLetAPlayerWalk_atTheVeryEdgeOfTheWorld(int edgeX, int edgeY, int inwardX, int inwardY) {
            serverMovesTo(edgeX + (40 * inwardX), edgeY + (40 * inwardY), 0);

            assertThat(reports(edgeX, edgeY, 0)).isTrue();
            assertThat(List.of(x, y)).containsExactly(edgeX, edgeY);

            assertThat(reports(edgeX + (40 * inwardX), edgeY, 0)).isTrue();
            assertThat(x).isEqualTo(edgeX + (40 * inwardX));
            assertThat(port.events()).isEmpty();
        }

        @Test
        void follow_shouldLeaveThePlayer_whenAWallOrAClosedDoorLiesBetween() {
            reachable(call -> new GeoPoint(call.getArgument(0), call.getArgument(1), call.getArgument(2)));

            assertThat(reports(START + 100, 0, 0)).isFalse();

            assertThat(x).isEqualTo(START);
            assertThat(refused(Reason.BLOCKED)).isEqualTo(1);
        }

        /** A door, or the wall of a flooded room: with the keys a swimmer passed any wall. */
        @Test
        void follow_shouldLeaveASwimmer_whereTheSwimEndsEarlier() {
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
            doReturn(new GeoPoint(START, 0, 0))
                    .when(geo)
                    .swim(
                            anyDouble(),
                            anyDouble(),
                            anyInt(),
                            eq((double) START + 100),
                            anyDouble(),
                            anyInt(),
                            anyInt(),
                            anyInt());

            assertThat(reports(START + 100, 0, 0)).isFalse();

            assertThat(x).isEqualTo(START);
        }

        @Test
        void follow_shouldNotLiftASwimmerOutOfTheWater() {
            when(sea.getWaterZ()).thenReturn(20);
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);

            assertThat(reports(START + 40, 0, 140)).isTrue();

            assertThat(z).isEqualTo(20);
        }

        @Test
        void follow_shouldTakeTheHeightFromTheGround_notFromTheClient() {
            assertThat(reports(START + 40, 0, 390)).isTrue();

            assertThat(z).isZero();
        }

        static Stream<Named<Consumer<Player>>> holds() {
            return Stream.of(
                    Named.of(
                            "stunned, rooted, overloaded or dead",
                            held -> when(held.isMovementDisabled()).thenReturn(true)),
                    Named.of(
                            "out of control",
                            held -> when(held.isOutOfControl()).thenReturn(true)),
                    Named.of("sitting", held -> WorldLoopExtension.runInPass(() -> Seats.take(held))),
                    Named.of("casting", held -> when(held.isCastingNow()).thenReturn(true)),
                    Named.of("attacking", held -> when(held.isAttackingNow()).thenReturn(true)));
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("holds")
        void follow_shouldLeaveThePlayer_whenItCannotWalk(Consumer<Player> hold) {
            hold.accept(player);

            assertThat(reports(START + 10, 0, 0)).as("standing").isFalse();
            assertThat(port.events()).isEmpty();
            assertThat(reports(START + 100, 0, 0)).isFalse();

            assertThat(x).isEqualTo(START);
            assertThat(refused(Reason.HELD)).isEqualTo(1);
        }
    }

    @Nested
    class FollowHeight {
        @Test
        void followHeight_shouldSinkToTheBottomAtOnce_andNoFarther() {
            when(geo.height(anyInt(), anyInt(), anyInt())).thenReturn(-1_000);

            height(-600);
            assertThat(z).as("a jump from a bridge").isEqualTo(-600);
            height(-5_000);
            assertThat(z).isEqualTo(-1_000);
        }

        @Test
        void followHeight_shouldSinkToTheBottom_underABridgeThatIsNearer() {
            when(geo.height(anyInt(), anyInt(), anyInt()))
                    .thenAnswer(call -> call.<Integer>getArgument(2) > -100 ? 100 : -250);

            height(-90);
            assertThat(z).isEqualTo(-90);
            height(-300);
            assertThat(z).as("not through the bottom").isEqualTo(-250);
        }

        /** Between two reports the server swims on; a height nobody can believe must not make that free. */
        @Test
        void followHeight_shouldNotGiveTheKeysMoreThanThePlayerCanSwim() {
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
            for (int step = 0; step < 100; step++) {
                WorldLoopExtension.passAfter(Duration.ofMillis(50));
                height(0);
                reports(x + 11, 0, 0);
                serverMovesTo(x + 10, 0, 0);
            }

            assertThat(x - START).isLessThanOrEqualTo((int) (SPEED * ((5 * 1.15) + 2)));
        }

        @Test
        void followHeight_shouldRise_onlyAsFarAsThePlayerCanHaveSwum() {
            height(300);
            height(600);

            assertThat(z).as("two seconds of a swim").isEqualTo(2 * SPEED);
            assertThat(port.events()).as("the next reports bring it nearer").isEmpty();
        }

        @Test
        void followHeight_shouldTellTheClient_onlyWhenItIsFarAbove() {
            height(5_000);

            assertThat(z).isEqualTo(2 * SPEED);
            assertThat(port.events()).hasSize(1);
            assertThat(refused(Reason.TOO_FAR)).isEqualTo(1);
        }

        /** A stop does not move the client, so the gap must close by itself or every click would end in a stop. */
        @Test
        void followHeight_shouldReachTheClient_whoseServerHasDivedAlone() {
            moving = false;
            serverMovesTo(x, 0, -400);

            for (int second = 0; second < 2; second++) {
                height(0);
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
            }

            assertThat(z).isZero();
            assertThat(port.events()).isEmpty();
        }

        private void height(int atZ) {
            WorldLoopExtension.runInPass(() -> places.followHeight(player, atZ));
        }
    }

    @Nested
    class Correct {
        @Test
        void correct_shouldTellTheClientAtMostOnceASecond() {
            IntStream.range(0, 10).forEach(_ -> {
                WorldLoopExtension.passAfter(Duration.ofMillis(200));
                WorldLoopExtension.runInPass(() -> places.correct(player, x + 300, y, z, Reason.DRIFT));
            });

            assertThat(port.events()).hasSize(2);
            assertThat(refused(Reason.DRIFT)).isEqualTo(10);
        }
    }

    @Nested
    class Agree {
        /** Two lines a second of one client, and a hundred such clients filled the log. */
        @Test
        void follow_shouldWarnOnceAMinute_howManyPlacesItHasRefused() {
            try (RecordedLogs logs = RecordedLogs.of(ReportedPlaces.class)) {
                for (int i = 0; i < 1_230; i++) {
                    reports(START + 100_000, 0, 0);
                    WorldLoopExtension.passAfter(Duration.ofMillis(100));
                }

                assertThat(logs.events())
                        .filteredOn(line -> line.getLevel() == Level.WARN)
                        .extracting(line -> line.getArgumentArray()[1])
                        .containsExactly(20, 600, 600);
            }
        }

        @Test
        void agree_shouldEndTheRowOfRefusals() {
            WorldLoopExtension.runInPass(() -> {
                places.correct(player, x + 300, y, z, Reason.DRIFT);
                places.agree(player);

                assertThat(WalkAllowance.KEY.get(player).refusals()).isZero();
            });
        }

        private void serverLeads(int seconds) {
            for (int second = 0; second < seconds; second++) {
                WorldLoopExtension.passAfter(Duration.ofSeconds(1));
                serverMovesTo(x + SPEED, 0, 0);
                WorldLoopExtension.runInPass(() -> places.agree(player));
            }
        }

        @Test
        void agree_shouldCountTheWalkOfTheServer_soNoClaimMakesAPlayerFaster() {
            for (int second = 0; second < 20; second++) {
                serverLeads(1);
                reports(x + 400, 0, 0);
                reports(x + 60, 0, 0);
                reports(x + 30, 0, 0);
            }

            assertThat(x - START).isLessThanOrEqualTo((int) (SPEED * ((20 * 1.15) + 2)));
        }

        /** A tree or a corner stops the client, the geodata of the server knows neither. */
        @ParameterizedTest(name = "{0}, {1} from the place of the server")
        @CsvSource({"-120,0", "-120,30", "-5,0", "0,0"})
        void fallBack_shouldStopThePlayer_onTheWayTheServerHasLedIt(int behind, int aside) {
            serverLeads(10);
            walkOn();
            final int led = x;

            WorldLoopExtension.runInPass(() -> places.fallBack(player, led + behind, aside, 9_000));

            assertThat(x).isEqualTo(led + behind);
            assertThat(y).as("on the way, not beside it").isZero();
        }

        @ParameterizedTest(name = "{0}, {1} from the place of the server")
        @CsvSource({"40,0", "-120,60", "90000,0", "2147480000,2147480000"})
        void fallBack_shouldLeaveThePlayer_whereverItWasNotLed(int behind, int aside) {
            serverLeads(10);
            walkOn();
            final int led = x;

            WorldLoopExtension.runInPass(() -> places.fallBack(player, led + behind, aside, 9_000));

            assertThat(x).isEqualTo(led);
            assertThat(y).isZero();
        }

        /** Every claim is as far beside the way as one may be. */
        @Test
        void fallBack_shouldGainNothing_howeverOftenItIsClaimed() {
            for (int tick = 0; tick < 200; tick++) {
                WorldLoopExtension.passAfter(Duration.ofMillis(50));
                serverMovesTo(x + 10, y, 0);
                for (int claim = 0; claim < 5; claim++) {
                    WorldLoopExtension.runInPass(() -> places.fallBack(player, x + 20, y + 25, 9_000));
                    WorldLoopExtension.runInPass(() -> places.fallBack(player, x, y + 32, 9_000));
                }
            }

            assertThat(y).isZero();
            assertThat(x).isLessThanOrEqualTo(START + (200 * 10));
        }

        /** The line from the last report to the server's place cuts the corner of the wall it walked around. */
        @Test
        void fallBack_shouldNotCutACorner() {
            serverLeads(1);
            serverMovesTo(x + 100, 0, 0);
            setOff();
            serverMovesTo(x, 100, 0);
            final int corner = x;

            WorldLoopExtension.runInPass(() -> places.fallBack(player, corner - 50, 50, 9_000));

            assertThat(x).isEqualTo(corner);
            assertThat(y).isEqualTo(100);
        }

        /** As far as a client can be behind, and not back out of a fight. */
        @Test
        void fallBack_shouldLeadBackOneSecondAtMost() {
            serverLeads(1);
            WorldLoopExtension.passAfter(Duration.ofMillis(1_500));
            serverMovesTo(x + 300, 0, 0);
            final int led = x;

            WorldLoopExtension.runInPass(() -> places.fallBack(player, led - 250, 0, 9_000));
            WorldLoopExtension.runInPass(() -> places.fallBack(player, led - 290, 0, 9_000));

            assertThat(x).isEqualTo(led - 200);
        }

        /** It swims at half the speed of the server, and once its reports were held back for seconds. */
        @Test
        void fallBack_shouldCatchUpWithASlowClient_alsoAfterALag() {
            serverLeads(1);
            int client = x;
            for (int report = 0; report < 12; report++) {
                final int millis = report == 3 ? 4_000 : 1_200;
                WorldLoopExtension.passAfter(Duration.ofMillis(millis));
                serverMovesTo(x + (SPEED * millis / 1_000), 0, 0);
                client += SPEED * millis / 2_000;
                final int reported = client;
                WorldLoopExtension.runInPass(() -> {
                    places.fallBack(player, reported, 0, 9_000);
                    places.followHeight(player, z);
                });
            }

            assertThat(x).isEqualTo(client);
        }

        @Test
        void fallBack_shouldNotUndoAThrow() {
            serverLeads(1);
            serverMovesTo(x + 100, 0, 0);
            setOff();
            serverMovesTo(x + 10, 0, 0);
            final int led = x;

            WorldLoopExtension.runInPass(() -> places.fallBack(player, led - 80, 0, 9_000));

            assertThat(x).as("what it has walked since, not the throw").isEqualTo(led - 10);
        }

        @Test
        void fallBack_shouldStayOnTheFloorItWalkedOn_underABalcony() {
            when(geo.height(anyInt(), anyInt(), anyInt()))
                    .thenAnswer(call -> call.<Integer>getArgument(2) > 60 ? 120 : 0);
            serverLeads(1);
            WorldLoopExtension.passAfter(Duration.ofMillis(900));
            serverMovesTo(x + 180, 0, 100);
            final int led = x;

            WorldLoopExtension.runInPass(() -> places.fallBack(player, led - 170, 0, 9_000));

            assertThat(x).isEqualTo(led - 170);
            assertThat(z).isZero();
        }

        @Test
        void fallBack_shouldLeaveASwimmerAtItsDepth() {
            when(geo.height(anyInt(), anyInt(), anyInt())).thenReturn(-900);
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
            serverLeads(1);
            walkOn();
            final int led = x;

            WorldLoopExtension.runInPass(() -> places.fallBack(player, led - 50, 0, 9_000));

            assertThat(x).isEqualTo(led - 50);
            assertThat(z).isZero();
        }

        /** Sixty along and eighty down in half a second. */
        private void dive() {
            when(geo.height(anyInt(), anyInt(), anyInt())).thenReturn(-9_000);
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
            serverLeads(1);
            WorldLoopExtension.passAfter(Duration.ofMillis(500));
            serverMovesTo(x + 60, 0, z - 80);
        }

        private void fallsBack(int toX, int toY, int toZ) {
            WorldLoopExtension.runInPass(() -> places.fallBack(player, toX, toY, toZ));
        }

        /** Under the surface a client dives later than the server, and can be behind in its height alone. */
        @ParameterizedTest(name = "{0} behind and {1} above, on its way {2}: {3} and {4}")
        @CsvSource({
            "40,50,true,40,50",
            "0,80,true,0,80",
            "0,80,false,0,80",
            "40,50,false,40,50",
            "900,500,true,60,80",
            "0,-500,true,0,0"
        })
        void fallBack_shouldTakeASwimmerBack_alsoToTheHeightOfItsClient(
                int behind, int above, boolean onItsWay, int back, int up) {
            dive();
            moving = onItsWay;
            final int led = x;

            fallsBack(led - behind, 0, z + above);

            assertThat(x).isEqualTo(led - back);
            assertThat(z).isEqualTo(-80 + up);
            verify(player, times((back + up) == 0 ? 0 : 1)).revalidateZone(false);
        }

        @Test
        void fallBack_shouldLeaveASwimmer_thatIsHeld() {
            dive();
            when(player.isMovementDisabled()).thenReturn(true);

            fallsBack(x - 60, 0, 0);

            assertThat(z).isEqualTo(-80);
        }

        @Test
        void fallBack_shouldLeaveASwimmer_whenItsClientIsBesideTheWay() {
            dive();

            fallsBack(x, 40, 0);

            assertThat(z).isEqualTo(-80);
        }

        @Test
        void fallBack_shouldLeaveASwimmer_behindAWall() {
            dive();
            final int led = x;
            doReturn(new GeoPoint(led, 0, -80))
                    .when(geo)
                    .swim(anyDouble(), anyDouble(), anyInt(), anyDouble(), anyDouble(), anyInt(), anyInt(), anyInt());

            fallsBack(led - 60, 0, 0);

            assertThat(x).isEqualTo(led);
            assertThat(z).isEqualTo(-80);
        }

        @Test
        void fallBack_shouldTakeASwimmerBackOneSecondAtMost() {
            when(geo.height(anyInt(), anyInt(), anyInt())).thenReturn(-9_000);
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
            serverLeads(1);
            WorldLoopExtension.passAfter(Duration.ofMillis(1_500));
            serverMovesTo(x, 0, -300);

            fallsBack(x, 0, 0);

            assertThat(z).isEqualTo(-300 + SPEED);
        }

        @Test
        void fallBack_shouldNotLiftASwimmer_thatWasPutDeepAtOnce() {
            when(player.isInsideZone(ZoneId.WATER)).thenReturn(true);
            serverLeads(1);
            serverMovesTo(x, 0, -3_000);

            fallsBack(x, 0, 0);

            assertThat(z).isEqualTo(-3_000);
        }

        /** Behind, back, on again, and in between a try with the keys; and up as well, where it has not swum. */
        @Test
        void fallBack_shouldNotMakeASwimmerFaster_whenItClaimsToBeBehindAHundredTimes() {
            dive();
            final int from = x;
            final int height = z;
            for (int claim = 0; claim < 100; claim++) {
                WorldLoopExtension.passAfter(Duration.ofMillis(100));
                serverMovesTo(x + 12, 0, z - 16);
                fallsBack(x - 12, 0, z + 500);
                WorldLoopExtension.runInPass(() -> places.followHeight(player, z));
                reports(x + 30, 0, z);
            }

            final double far = Math.hypot(x - from, (double) z - height);
            // Ten seconds, and what may be saved up on the way.
            assertThat(far).isLessThanOrEqualTo(((10 * 1.15) + 2) * SPEED);
        }

        @Test
        void fallBack_shouldNotLeadBackBeforeATeleport() {
            serverLeads(10);
            serverMovesTo(90_000, 0, 0);

            WorldLoopExtension.runInPass(() -> places.fallBack(player, 89_900, 0, 9_000));

            assertThat(x).isEqualTo(90_000);
        }

        private void walkOn() {
            WorldLoopExtension.passAfter(Duration.ofMillis(900));
            serverMovesTo(x + 180, 0, 0);
        }
    }

    private void walk(int steps, int millis, int units) {
        for (int step = 0; step < steps; step++) {
            WorldLoopExtension.passAfter(Duration.ofMillis(millis));
            final int to = x + units;
            assertThat(reports(to, 0, z)).as("step %s to %s", step, to).isTrue();
            assertThat(x).isEqualTo(to);
        }
    }

    /** Places on a way are exact. */
    private static int whole(InvocationOnMock call, int argument) {
        return (int) Math.floor(call.<Double>getArgument(argument));
    }
}
