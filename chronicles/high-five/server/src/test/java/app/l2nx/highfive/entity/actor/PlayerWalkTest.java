/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalMatchers.gt;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.entity.zone.type.WaterZone;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.movement.Falls;
import app.l2nx.highfive.movement.KeyboardMovement;
import app.l2nx.highfive.movement.LastPlace;
import app.l2nx.highfive.movement.Movement;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.movement.model.WalkAllowance;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerWalkTest {
    private static final int SPEED = 200;

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final PlayerStat stat = mock(PlayerStat.class);
    private final MockedStatic<Vehicle> ships = mockStatic(Vehicle.class, CALLS_REAL_METHODS);
    private int passMillis = 100;

    private void putOn(Vehicle ship) {
        ships.when(() -> Vehicle.isAboard(player)).thenReturn(true);
        ships.when(() -> Vehicle.of(player)).thenReturn(ship);
    }

    @BeforeEach
    void standingPlayer() {
        when(stat.getMoveSpeed()).thenReturn((double) SPEED);
        ReflectionTestUtils.setField(player, "stat", stat);
        ReflectionTestUtils.setField(player, "location", new Location(100, 0, 0));
        doReturn(mock(WorldRegion.class)).when(player).getWorldRegion();
        doReturn(false).when(player).isMovementDisabled();
        doReturn(false).when(player).isControlBlocked();
        doReturn(false).when(player).isInsideZone(any());
        doNothing().when(player).broadcastMoveToLocation(anyBoolean());
        WorldLoopExtension.runInPass(() -> Movement.bind(mock(MovementSystems.class)));
    }

    @AfterEach
    void unbind() {
        ships.close();
        WorldLoopExtension.runInPass(() -> {
            Movement.bind(null);
            // A step may have brought it into the world, where other tests would meet it.
            player.setWorldRegion(null);
        });
    }

    /** Every way starts with what the player may claim there, not with what it had saved up standing. */
    @Test
    void moveToLocation_shouldSettleTheAllowance_beforeThePlayerWalks() {
        WorldLoopExtension.runInPass(() -> WalkAllowance.KEY.attach(
                player, WalkAllowance.builder().place(new GeoPoint(100, 0, 0)).build()));
        WorldLoopExtension.passAfter(Duration.ofMinutes(1));

        WorldLoopExtension.runInPass(() -> player.moveToLocation(500, 0, 0, 0));

        final WalkAllowance allowance = WorldLoopExtension.callInPass(() -> WalkAllowance.KEY.get(player));
        assertThat(allowance.units()).isEqualTo(SPEED * 1.25);
        assertThat(allowance.place()).isEqualTo(new GeoPoint(100, 0, 0));
    }

    /** Or a way back would cut the corner, through what the path leads around. */
    @Test
    void moveToNextRoutePoint_shouldBeginAWay_atEveryCorner() {
        final Creature.MoveData leg = new Creature.MoveData();
        leg.onGeodataPathIndex = 0;
        leg.geoPath = List.of(new GeoPoint(100, 0, 0), new GeoPoint(100, 300, 0));
        ReflectionTestUtils.setField(player, "move", leg);
        WorldLoopExtension.runInPass(() -> WalkAllowance.KEY.attach(
                player,
                WalkAllowance.builder().place(new GeoPoint(0, 0, 0)).units(400).build()));

        final WalkAllowance allowance = WorldLoopExtension.callInPass(() -> {
            assertThat(player.moveToNextRoutePoint()).isTrue();
            return WalkAllowance.KEY.get(player);
        });

        assertThat(allowance.place()).isEqualTo(new GeoPoint(100, 0, 0));
        assertThat(WorldLoopExtension.callInPass(() -> LastPlace.of(player))).isEqualTo(new GeoPoint(100, 0, 0));
    }

    static Stream<Named<Consumer<Player>>> uncheckedWalks() {
        return Stream.of(
                Named.of("farther than a way is looked for", player -> player.moveToLocation(3_150, 0, 0, 0)),
                Named.of("as far as no way is looked for any more", player -> player.moveToLocation(3_100, 0, 0, 0)),
                Named.of("with the keys, let go on the way", player -> {
                    KeyboardMovement.begin(player);
                    player.moveToLocation(1_100, 0, 0, 0);
                    KeyboardMovement.end(player);
                }));
    }

    /** Where no way was looked for at the start, the step is asked about: the step it takes, wherever it looks. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("uncheckedWalks")
    void updatePosition_shouldStopBeforeAWall_whereNoWayWasLookedFor(Consumer<Player> walk) {
        final AtomicBoolean open = new AtomicBoolean(true);
        final GeoEngine geo = mock(GeoEngine.class);
        when(geo.groundAfterStep(anyDouble(), anyDouble(), anyInt(), gt(200.0), eq(0.0), anyInt()))
                .thenAnswer(_ -> open.get() ? 0 : GeoEngine.NO_WAY);
        ReflectionTestUtils.setField(player, "spawned", true);
        doNothing().when(player).revalidateZone(anyBoolean());
        doNothing().when(player).setXYZ(anyInt(), anyInt(), anyInt());
        WorldLoopExtension.runInPass(() -> {
            Geo.bind(geo, null);
            walk.accept(player);
            // A client turns its player at will.
            player.setHeading(32_768);
        });
        doReturn(200).when(player).getX();

        assertThat(finishes()).as("the way is open").isFalse();
        open.set(false);
        assertThat(finishes()).as("a wall is ahead").isTrue();

        WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
    }

    private boolean finishes() {
        WorldLoopExtension.passAfter(Duration.ofMillis(passMillis));
        return WorldLoopExtension.callInPass(player::updatePosition);
    }

    /** Each question works the speed out anew, twenty times a second for everybody who walks. */
    @Test
    void updatePosition_shouldAskForTheSpeedOnce() {
        final GeoEngine geo = mock(GeoEngine.class);
        ReflectionTestUtils.setField(player, "spawned", true);
        doNothing().when(player).revalidateZone(anyBoolean());
        doNothing().when(player).setXYZ(anyInt(), anyInt(), anyInt());
        WorldLoopExtension.runInPass(() -> {
            Geo.bind(geo, null);
            player.moveToLocation(3_150, 0, 0, 0);
        });
        clearInvocations(stat);

        assertThat(finishes()).as("on its way").isFalse();

        verify(stat).getMoveSpeed();
        WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
    }

    /** The goal is on the floor above by the word of the client, near enough to count as reached. */
    @Test
    void updatePosition_shouldStayOnTheGround_whateverHeightTheKeysAreSentTo() {
        final GeoEngine geo = mock(GeoEngine.class);
        when(geo.covers(anyInt(), anyInt())).thenReturn(true);
        when(geo.groundAfterStep(anyDouble(), anyDouble(), anyInt(), anyDouble(), anyDouble(), anyInt()))
                .thenAnswer(call -> call.<Integer>getArgument(2) > 200 ? 400 : 8);
        ReflectionTestUtils.setField(player, "spawned", true);
        doNothing().when(player).revalidateZone(anyBoolean());
        doNothing().when(player).setXYZ(anyInt(), anyInt(), anyInt());
        WorldLoopExtension.runInPass(() -> {
            Geo.bind(geo, null);
            KeyboardMovement.begin(player);
            player.moveToLocation(110, 0, 400, 0);
        });

        assertThat(finishes()).isTrue();

        assertThat(((Location) ReflectionTestUtils.getField(player, "location")).getZ())
                .isEqualTo(8);
        WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
    }

    /** The ground is 900 lower: the bottom of the sea before a pier, or the foot of a cliff. */
    @ParameterizedTest(name = "surface at {0}, swims {1}, inside the zone {2}: floats {3}")
    @CsvSource({
        "-20, false, false, true",
        "50, true, false, true",
        "50, false, true, true",
        "50, false, false, false",
        "-950, false, false, false"
    })
    void comeDown_shouldFloatOnWater_andFallOntoTheGround(int surface, boolean swims, boolean inside, boolean floats) {
        final GeoEngine geo = mock(GeoEngine.class);
        final WaterZone sea = mock(WaterZone.class);
        when(sea.getWaterZ()).thenReturn(surface);
        when(sea.isInsideZone(100, 0, 0)).thenReturn(inside);
        doReturn(swims).when(player).isInsideZone(ZoneId.WATER);
        final ZoneManager zones = mock(ZoneManager.class);
        when(zones.getZones(110, 0)).thenReturn(List.of(sea));

        final int height = WorldLoopExtension.callInPass(() -> {
            Geo.bind(geo, null);
            try (MockedStatic<ZoneManager> bound = mockStatic(ZoneManager.class);
                    MockedStatic<Falls> falls = mockStatic(Falls.class)) {
                bound.when(ZoneManager::getInstance).thenReturn(zones);
                final int comesTo = Routes.comeDown(player, 110, 0, -900);
                falls.verify(() -> Falls.isFalling(player, -900), times(floats ? 0 : 1));
                return comesTo;
            } finally {
                Geo.bind(null, null);
            }
        });

        assertThat(height).isEqualTo(floats ? Math.min(0, surface) : -900);
    }

    /** It passed for a fall, which nothing asked about, so it led through the wall at the edge as well. */
    @Test
    void moveToLocation_shouldAskAboutAWayDown() {
        final GeoEngine geo = mock(GeoEngine.class);
        when(geo.pathfinding()).thenReturn(true);
        final PathSearch search = mock(PathSearch.class);
        when(geo.pathSearch()).thenReturn(search);
        when(geo.straighten(any(), any(), anyInt(), anyBoolean())).thenReturn(GeoPath.NONE);
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(new GeoPoint(120, 0, 0));
        final WorldRegion region = mock(WorldRegion.class);
        when(region.areNeighborsActive()).thenReturn(true);
        doReturn(region).when(player).getWorldRegion();

        final int goal = WorldLoopExtension.callInPass(() -> {
            Geo.bind(geo, null);
            try (MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class)) {
                zones.when(ZoneManager::getInstance).thenReturn(mock(ZoneManager.class));
                player.moveToLocation(300, 0, -400, 0);
                return player.getXdestination();
            } finally {
                Geo.bind(null, null);
            }
        });

        assertThat(goal).as("the edge, not the ground behind it").isEqualTo(120);
    }

    /** On its way from the deck to the shore the geodata would hold it back, however far away it is sent. */
    @ParameterizedTest(name = "the vehicle is near: {0}")
    @ValueSource(booleans = {true, false})
    void moveToLocation_shouldLeaveTheGeodataOut_onlyNextToItsVehicle(boolean near) {
        final Vehicle boat = mock(Vehicle.class);
        when(boat.isNear(100, 0, 0)).thenReturn(near);
        putOn(boat);
        final WorldRegion region = mock(WorldRegion.class);
        when(region.areNeighborsActive()).thenReturn(true);
        doReturn(region).when(player).getWorldRegion();
        final GeoEngine geo = mock(GeoEngine.class);

        WorldLoopExtension.runInPass(() -> {
            Geo.bind(geo, null);
            try {
                player.moveToLocation(1_500, 0, 0, 0);
            } finally {
                Geo.bind(null, null);
            }
        });

        final Creature.MoveData move = (Creature.MoveData) ReflectionTestUtils.getField(player, "move");
        assertThat(move.disregardingGeodata).isEqualTo(near);
        assertThat(move.xDestination).isEqualTo(1_500);
    }

    @Test
    void updatePosition_shouldEndTheWalk_whereThePlayerLeavesItsVehicleBehind() {
        final Vehicle boat = mock(Vehicle.class);
        putOn(boat);
        ReflectionTestUtils.setField(player, "spawned", true);
        doNothing().when(player).revalidateZone(anyBoolean());
        doNothing().when(player).setXYZ(anyInt(), anyInt(), anyInt());
        doNothing().when(player).stopMove(any());
        WorldLoopExtension.runInPass(() -> player.moveToLocation(1_500, 0, 0, 0));
        WorldLoopExtension.passAfter(Duration.ofMillis(100));

        assertThat(WorldLoopExtension.callInPass(player::updatePosition)).isTrue();

        verify(player).stopMove(null);
    }

    @Test
    void updatePosition_shouldEndTheWalk_onceTheVehicleCarriesThePlayer() {
        final Vehicle boat = mock(Vehicle.class);
        putOn(boat);
        ReflectionTestUtils.setField(player, "spawned", true);
        WorldLoopExtension.runInPass(() -> player.moveToLocation(1_500, 0, 0, 0));
        when(boat.isMoving()).thenReturn(true);

        assertThat(finishes()).isTrue();

        assertThat(WorldLoopExtension.callInPass(player::isMoving)).isFalse();
        verify(player, never()).setXYZ(anyInt(), anyInt(), anyInt());
    }

    @Test
    void moveToLocation_shouldLeadNobodyOffAnAirship() {
        final Vehicle ship = mock(Vehicle.class);
        when(ship.isAirShip()).thenReturn(true);
        putOn(ship);
        doNothing().when(player).tell(ActionCancelled.INSTANCE);

        WorldLoopExtension.runInPass(() -> player.moveToLocation(500, 0, 0, 0));

        assertThat(WorldLoopExtension.callInPass(player::isMoving)).isFalse();
        verify(player).tell(ActionCancelled.INSTANCE);
    }

    /** The swim ends at the bottom under the goal, which the client had put below it. */
    @Test
    void updatePosition_shouldEndADive_whereTheBottomHoldsIt() {
        assertThat(swimTo(
                        200,
                        -500,
                        call -> new GeoPoint(
                                whole(call, 3), whole(call, 4), Math.max(-60, call.<Integer>getArgument(5)))))
                .isEqualTo(new GeoPoint(200, 0, -60));
    }

    @Test
    void updatePosition_shouldReachThePlaceUnderItsGoal_whenTheGoalIsAboveTheWater() {
        assertThat(swimTo(700, 300, call -> new GeoPoint(whole(call, 3), whole(call, 4), call.getArgument(5))))
                .isEqualTo(new GeoPoint(700, 0, 0));
    }

    /** A pass that is late, and a step of 3.9 units that was asked about as one of 3, led into the wall. */
    @ParameterizedTest(name = "wall at {0}, speed {1}, a pass every {2} ms")
    @CsvSource({"250,200,100", "200,200,400", "150,200,1000", "138,39,100", "142,39,100", "146,39,100", "150,39,100"})
    void updatePosition_shouldEndASwim_beforeAWall(int wall, double speed, int passMillis) {
        when(stat.getMoveSpeed()).thenReturn(speed);
        this.passMillis = passMillis;

        final GeoPoint actual = swimTo(400, 0, call -> new GeoPoint(Math.min(wall, whole(call, 3)), 0, 0));

        assertThat(actual.x()).isLessThanOrEqualTo(wall);
    }

    @Test
    void updatePosition_shouldRiseAlongTheBed_whereItIsSteeperThanTheWay() {
        ReflectionTestUtils.setField(player, "location", new Location(100, 0, -200));

        final GeoPoint actual = swimTo(200, -100, steepBedUnder(0));

        assertThat(actual).isEqualTo(new GeoPoint(200, 0, -100));
    }

    /** At the speed of a swim and not at once, though the goal lies below the bed on the way. */
    @Test
    void updatePosition_shouldRiseAboveItsGoal_asFastAsItSwims() {
        ReflectionTestUtils.setField(player, "location", new Location(140, 0, -200));

        inTheSea(steepBedUnder(0), () -> {
            WorldLoopExtension.runInPass(() -> player.moveToLocation(200, 0, -180, 0));

            assertThat(finishes()).isFalse();
        });

        assertThat(place()).isEqualTo(new GeoPoint(140, 0, -180));
    }

    /** The bed ahead lies above the deck, and is reached from below it. */
    @Test
    void updatePosition_shouldRiseNoHigherThanADeck() {
        ReflectionTestUtils.setField(player, "location", new Location(140, 0, -200));

        inTheSea(steepBedUnder(-130), () -> {
            WorldLoopExtension.runInPass(() -> player.moveToLocation(200, 0, -100, 0));

            while (place().x() < 150) {
                assertThat(place().z()).isLessThan(-130);
                finishes();
            }
        });
    }

    /** From 150 on the bed lies at -100, and a deck above the lower bed before it. */
    private static Answer<GeoPoint> steepBedUnder(int deck) {
        return call -> {
            final int x = whole(call, 3);
            final int z = call.getArgument(5);
            return new GeoPoint(x, 0, x < 150 ? Math.min(z, deck - 1) : Math.max(z, -100));
        };
    }

    /** A cell begins at a multiple of 16 on both sides of zero. */
    @Test
    void updatePosition_shouldRoundDown_westOfZeroToo() {
        ReflectionTestUtils.setField(player, "location", new Location(-100, 0, 0));
        when(stat.getMoveSpeed()).thenReturn(39.0);

        inTheSea(call -> new GeoPoint(whole(call, 3), whole(call, 4), call.getArgument(5)), () -> {
            WorldLoopExtension.runInPass(() -> player.moveToLocation(-400, 0, 0, 0));

            assertThat(finishes()).isFalse();
        });

        assertThat(place()).isEqualTo(new GeoPoint(-104, 0, 0));
    }

    /** It was told of 700 units and stopped at the first step, however often it was clicked. */
    @ParameterizedTest(name = "wall at {0}: told of {1}, on its way {2}")
    @CsvSource({"250,250,true", "100,100,false"})
    void moveToLocation_shouldTellOfASwim_asFarAsItLeads(int wall, int told, boolean moves) {
        doNothing().when(player).tell(any(ActionCancelled.class));
        final PlayerAI ai = mock(PlayerAI.class);
        doReturn(ai).when(player).getAI();

        inTheSea(
                call -> new GeoPoint(Math.min(wall, whole(call, 3)), 0, 0),
                () -> WorldLoopExtension.runInPass(() -> {
                    player.moveToLocation(400, 0, 0, 0);

                    assertThat(player.isMoving()).isEqualTo(moves);
                    assertThat(player.getXdestination()).isEqualTo(told);
                }));
    }

    private GeoPoint swimTo(int goalX, int goalZ, Answer<GeoPoint> swim) {
        inTheSea(swim, () -> {
            WorldLoopExtension.runInPass(() -> player.moveToLocation(goalX, 0, goalZ, 0));
            boolean ended = false;
            // 700 units take 3.5 s: a goal out of reach in height must not slow the swim down.
            for (int tick = 0; (tick < 40) && !ended; tick++) {
                ended = finishes();
            }
            assertThat(ended).as("the swim ends").isTrue();
        });
        return place();
    }

    private GeoPoint place() {
        final Location place = (Location) ReflectionTestUtils.getField(player, "location");
        return new GeoPoint(place.getX(), place.getY(), place.getZ());
    }

    private void inTheSea(Answer<GeoPoint> swim, Runnable story) {
        final GeoEngine geo = mock(GeoEngine.class);
        when(geo.covers(anyInt(), anyInt())).thenReturn(true);
        when(geo.swim(anyDouble(), anyDouble(), anyInt(), anyDouble(), anyDouble(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(swim);
        doReturn(true).when(player).isInsideZone(ZoneId.WATER);
        doNothing().when(player).stopMove(any());
        ReflectionTestUtils.setField(player, "spawned", true);
        doNothing().when(player).revalidateZone(anyBoolean());
        try (MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class)) {
            final ZoneManager waters = mock(ZoneManager.class);
            final WaterZone sea = mock(WaterZone.class);
            zones.when(ZoneManager::getInstance).thenReturn(waters);
            when(waters.getZones(player)).thenReturn(List.of(sea));
            WorldLoopExtension.runInPass(() -> Geo.bind(geo, null));
            story.run();
        } finally {
            WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
        }
    }

    /** Places on a way are exact. */
    private static int whole(InvocationOnMock call, int argument) {
        return (int) Math.floor(call.<Double>getArgument(argument));
    }
}
