/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.identity.IdentityRegistry;
import app.l2nx.engine.core.identity.WireHandleAllocator;
import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.core.session.outbound.ViewEvent;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPath;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.instance.Door;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.geo.PathSearchLimit;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.movement.Destination;
import app.l2nx.highfive.movement.Movement;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.movement.view.RunningChanged;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.CreatureFollowTaskManager;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class MonsterPathTest {
    private static final int TARGET_X = 1_000;
    private static final int TARGET_Y = 1_000;
    private static final GeoPoint NEAREST = new GeoPoint(400, 300, 0);
    private static final Destination TARGET =
            Destination.Point.builder().x(TARGET_X).y(TARGET_Y).z(0).build();

    private final GeoEngine geo = mock(GeoEngine.class);
    private final List<ViewEvent> sent = new ArrayList<>();
    private final Player viewer = mock(Player.class);

    @BeforeEach
    void recordWhatAViewerGets() {
        final ClientPort port = mock(ClientPort.class);
        when(viewer.getPort()).thenReturn(port);
        doCallRealMethod().when(port).emitShared(any());
        doAnswer(call -> sent.add(call.getArgument(0))).when(port).emit(any());
    }

    private List<Destination> destinations() {
        return sent.stream()
                .filter(MovementStarted.class::isInstance)
                .map(event -> ((MovementStarted) event).destination())
                .toList();
    }

    @BeforeEach
    void wallAroundTheStart() {
        new IdManager(new IdentityRegistry(new WireHandleAllocator(Clock.systemUTC(), Duration.ofMinutes(5))));
        when(geo.pathfinding()).thenReturn(true);
        when(geo.longestPath()).thenReturn(3_000);
        when(geo.height(anyInt(), anyInt(), anyInt())).thenAnswer(call -> call.getArgument(2));
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
        WorldLoopExtension.runInPass(() -> {
            Geo.bind(geo, null);
            Movement.bind(mock(MovementSystems.class));
        });
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> {
            Geo.bind(null, null);
            Movement.bind(null);
        });
    }

    private void path(GeoPath path) {
        when(geo.findPath(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean()))
                .thenReturn(path);
    }

    private void door(boolean closed) {
        when(geo.obstructed(anyInt(), anyInt(), anyInt(), eq(TARGET_X), eq(TARGET_Y), anyInt(), anyInt()))
                .thenReturn(closed);
    }

    private void verifySearches(int expected) {
        verify(geo, times(expected))
                .findPath(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean());
    }

    private TestAttackable monster() {
        return creature(null);
    }

    /** No monster: it stands for a summon of the player, or for the player. */
    private TestAttackable summon() {
        final Player owner = mock(Player.class);
        when(owner.getPathSearches()).thenReturn(PathSearchLimit.newBucket());
        final TestAttackable summon = creature(owner);
        ReflectionTestUtils.setField(summon.getAI(), "intention", Intention.ATTACK);
        return summon;
    }

    private TestAttackable creature(Player owner) {
        final WorldRegion region = mock(WorldRegion.class);
        when(region.areNeighborsActive()).thenReturn(true);
        when(region.isActive()).thenReturn(true);
        final TestAttackable monster = new TestAttackable() {
            @Override
            public WorldRegion getWorldRegion() {
                return region;
            }

            @Override
            public boolean isMonster() {
                return owner == null;
            }

            @Override
            public boolean isAttackable() {
                return owner == null;
            }

            @Override
            public boolean isPlayable() {
                return owner != null;
            }

            @Override
            public Player controller() {
                return owner;
            }

            @Override
            public boolean isInsideZone(ZoneId zone) {
                return false;
            }

            @Override
            public void forEachViewerPort(Consumer<ClientPort> action) {
                action.accept(viewer.getPort());
            }
        };
        place(monster, 0, 0, 0);
        monster.setRunning();
        monster.setSpawned(true);
        sent.clear();
        return monster;
    }

    // Creature.setXYZ needs the zones and refuses the point 0, 0.
    private static void place(TestAttackable monster, int x, int y, int z) {
        ((Location) ReflectionTestUtils.getField(monster, WorldObject.class, "location")).setXYZ(x, y, z);
    }

    private TestAttackable target() {
        final TestAttackable target = monster();
        place(target, TARGET_X, TARGET_Y, 0);
        return target;
    }

    private TestAttackable pursuer() {
        final TestAttackable monster = monster();
        ReflectionTestUtils.setField(monster.getAI(), "intention", Intention.ATTACK);
        return monster;
    }

    @Test
    void moveToLocation_shouldGoToTheNearestReachablePlace_withOneSearch() {
        path(new GeoPath(List.of(new GeoPoint(200, 0, 0), NEAREST), false));

        final TestAttackable actual = WorldLoopExtension.callInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            return monster;
        });

        verifySearches(1);
        assertThat(WorldLoopExtension.callInPass(actual::getXdestination)).isEqualTo(200);
        WorldLoopExtension.runInPass(actual::moveToNextRoutePoint);
        assertThat(WorldLoopExtension.callInPass(actual::getXdestination)).isEqualTo(NEAREST.x());
        assertThat(WorldLoopExtension.callInPass(actual::getYdestination)).isEqualTo(NEAREST.y());
    }

    @Test
    void moveToLocation_shouldStandAndSearchOnce_whileNowhereNearerCanBeReached() {
        path(GeoPath.NONE);

        final TestAttackable actual = WorldLoopExtension.callInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            return monster;
        });

        assertThat(WorldLoopExtension.callInPass(actual::isMoving)).isFalse();
        assertThat(WorldLoopExtension.callInPass(() -> Routes.cannotGetNearer(actual, target())))
                .isTrue();
        verifySearches(1);

        WorldLoopExtension.runInPass(() -> actual.moveToLocation(TARGET_X + 100, TARGET_Y, 0, 0));
        verifySearches(2);
    }

    @Test
    void moveToLocation_shouldNotSearchAgain_whileItWalksToTheNearestPlace() {
        path(new GeoPath(List.of(NEAREST), false));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            place(monster, 100, 100, 0);
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);

            assertThat(Routes.endsShort(monster)).isTrue();
        });

        verifySearches(1);
    }

    @Test
    void moveToLocation_shouldKeepItsPath_whenOnlyThePointBeforeTheTargetMoves() {
        path(new GeoPath(List.of(new GeoPoint(200, 0, 0), NEAREST), false));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 200);
            place(monster, 300, 0, 0);
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 200);

            assertThat(monster.moveToNextRoutePoint()).isTrue();
            assertThat(monster.getXdestination()).isEqualTo(NEAREST.x());
        });

        verifySearches(1);
    }

    @Test
    void moveToLocation_shouldKeepAPathThatEndsShort_whileTheTargetMovesWithinItsCell() {
        path(new GeoPath(List.of(new GeoPoint(200, 0, 0), NEAREST), false));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            place(monster, 100, 0, 0);
            monster.moveToLocation(TARGET_X + 1, TARGET_Y, 0, 0);

            assertThat(monster.isOnGeodataPath()).isTrue();
        });

        verifySearches(1);
    }

    @Test
    void moveToLocation_shouldSearchTheWayToTheTarget_notToThePointTheOffsetLeavesBeforeIt() {
        path(GeoPath.NONE);
        when(geo.findPath(anyInt(), anyInt(), anyInt(), eq(TARGET_X), eq(TARGET_Y), anyInt(), anyInt(), anyBoolean()))
                .thenReturn(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 200);

            assertThat(monster.getXdestination()).isEqualTo(NEAREST.x());
        });

        verifySearches(1);
    }

    @Test
    void moveToLocation_shouldEndAtTheFirstTurnInRange_whenThePathGoesOnPastIt() {
        final GeoPoint inRange = new GeoPoint(TARGET_X, TARGET_Y - 150, 0);
        path(new GeoPath(List.of(NEAREST, inRange, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 200);
            monster.moveToNextRoutePoint();

            assertThat(monster.getYdestination()).isEqualTo(inRange.y());
            assertThat(monster.isOnGeodataPath()).isFalse();
            assertThat(Routes.endsShort(monster)).isTrue();
        });
    }

    @Test
    void moveToLocation_shouldNotEndOnTheFloorBelow_whenATurnIsUnderTheTarget() {
        path(new GeoPath(
                List.of(new GeoPoint(TARGET_X, TARGET_Y, -400), NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 200);

            assertThat(monster.isOnGeodataPath()).isTrue();
        });
    }

    @Test
    void moveToLocation_shouldGoAsFarAsTheStraightWayLeads_whenTheTargetIsTooFarForASearch() {
        when(geo.longestPath()).thenReturn(TARGET_X - 1);
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(new GeoPoint(500, 500, 0));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);

            assertThat(monster.getXdestination()).isEqualTo(500);
            assertThat(Routes.endsShort(monster)).isTrue();
        });

        verifySearches(0);
    }

    @Test
    void moveToLocation_shouldSearch_whenOnlyTheDiagonalIsLongerThanASearch() {
        path(new GeoPath(List.of(NEAREST), false));
        when(geo.longestPath()).thenReturn(TARGET_X);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);

            assertThat(monster.getXdestination()).isEqualTo(NEAREST.x());
        });
    }

    @Test
    void moveToLocation_shouldSearchAgainOnItsWay_whenTheTargetChangesTheFloor() {
        path(new GeoPath(List.of(NEAREST), false));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            monster.moveToLocation(TARGET_X, TARGET_Y, 80, 0);
        });

        verifySearches(2);
    }

    @Test
    void moveToPawn_shouldLeaveNoStopToSend_whenItCannotGetNearer() {
        path(GeoPath.NONE);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable pawn = monster();
            place(pawn, TARGET_X, TARGET_Y, 0);
            final TestAttackable monster = pursuer();
            sent.clear();
            monster.getAI().moveToPawn(pawn, 40);
            ReflectionTestUtils.invokeMethod(monster.getAI(), "clientStoppedMoving");
        });

        assertThat(sent).isEmpty();
    }

    @Test
    void moveToLocation_shouldSearchAgain_whenTheTargetChangesTheFloor() {
        path(GeoPath.NONE);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            monster.moveToLocation(TARGET_X, TARGET_Y, 80, 0);
        });

        verifySearches(2);
    }

    @Test
    void canReach_shouldLeaveAPathThatEndsAtTheDistanceOfTheOrder() {
        path(new GeoPath(List.of(new GeoPoint(TARGET_X, 0, 0), new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable target = monster();
            place(target, TARGET_X, TARGET_Y, 0);
            final TestAttackable monster = monster();
            Routes.canReach(monster, target);
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 205);
            monster.moveToNextRoutePoint();

            assertThat(monster.getXdestination()).isEqualTo(TARGET_X);
            assertThat(monster.getYdestination()).isEqualTo(TARGET_Y - 200);
        });
    }

    @Test
    void broadcastMoveToLocation_shouldSendThePlace_whenThePathEndsBeforeTheTargetItHasSelected() {
        path(new GeoPath(List.of(NEAREST), false));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable pawn = monster();
            place(pawn, TARGET_X, TARGET_Y, 0);
            final TestAttackable monster = pursuer();
            ReflectionTestUtils.setField(monster, "target", pawn);
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            monster.moveToNextRoutePoint();
            sent.clear();
            monster.moveToLocation(TARGET_X, TARGET_Y, 1, 0);
            monster.broadcastMoveToLocation(true);
        });

        assertThat(destinations())
                .hasOnlyElementsOfType(Destination.Point.class)
                .isNotEmpty();
    }

    @Test
    void moveToLocation_shouldStopBeforeAClosedDoorOnItsPath_andGoOnOnceItOpens() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        door(true);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            assertThat(monster.getXdestination()).isEqualTo(NEAREST.x());
            assertThat(Routes.endsShort(monster)).isTrue();

            place(monster, NEAREST.x(), NEAREST.y(), NEAREST.z());
            monster.moveToNextRoutePoint();
            path(new GeoPath(List.of(new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            assertThat(monster.isMoving()).isFalse();
            assertThat(Routes.cannotGetNearer(monster, target())).isTrue();

            door(false);
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            assertThat(monster.getXdestination()).isEqualTo(TARGET_X);
        });

        verifySearches(2);
    }

    @Test
    void moveToPawn_shouldLeadASummonToTheGateItAttacks_thoughTheGateIsClosed() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        when(geo.obstructed(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> call.getArgument(0).equals(NEAREST.x()));

        WorldLoopExtension.runInPass(() -> {
            final Door gate = mock(Door.class);
            when(gate.getX()).thenReturn(TARGET_X);
            when(gate.getY()).thenReturn(TARGET_Y);
            final TestAttackable golem = summon();
            golem.getAI().moveToPawn(gate, 80);
            assertThat(golem.getXdestination()).isEqualTo(NEAREST.x());

            place(golem, NEAREST.x(), NEAREST.y(), 0);
            assertThat(golem.moveToNextRoutePoint()).isTrue();
            assertThat(golem.getXdestination()).isBetween(TARGET_X - 80, TARGET_X);
        });
    }

    @Test
    void moveToLocation_shouldNotAskASummonAboutDoors() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        door(true);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable summon = summon();
            summon.moveToLocation(TARGET_X, TARGET_Y, 0, 0);

            assertThat(summon.moveToNextRoutePoint()).isTrue();
            assertThat(summon.getXdestination()).isEqualTo(TARGET_X);
        });
    }

    /** Within its own radius of the goal it was put there, so short clicks in a row doubled the speed of a player. */
    @Test
    void updatePosition_shouldNotStepFartherThanItWalked() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        final TestAttackable walker = WorldLoopExtension.callInPass(() -> {
            final TestAttackable monster = monster();
            ReflectionTestUtils.setField(monster.getTemplate(), "collisionRadius", 50);
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            place(monster, NEAREST.x() - 40, NEAREST.y(), 0);
            return monster;
        });
        WorldLoopExtension.passAfter(Duration.ofMillis(10));

        WorldLoopExtension.runInPass(() -> {
            assertThat(walker.updatePosition()).isFalse();
            assertThat(walker.getX()).isLessThan(NEAREST.x() - 30);
        });
    }

    /** The tick after it walked the same time once more, so forty reports a second doubled the speed of a player. */
    @Test
    void setSyncedXYZ_shouldSpendTheTimeUntilNow() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        final TestAttackable walker = WorldLoopExtension.callInPass(() -> {
            final TestAttackable monster = monster();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            monster.updatePosition();
            return monster;
        });
        WorldLoopExtension.passAfter(Duration.ofMillis(500));

        WorldLoopExtension.runInPass(() -> {
            walker.setSyncedXYZ(20, 15, 0);
            assertThat(walker.updatePosition()).isFalse();

            assertThat(walker.getX()).isEqualTo(20);
            assertThat(walker.getY()).isEqualTo(15);
        });
    }

    @Test
    void moveToNextRoutePoint_shouldLeadHomeThroughADoorThatHasClosed() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = monster();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            door(true);

            assertThat(monster.moveToNextRoutePoint()).isTrue();
        });
    }

    @Test
    void moveToPawn_shouldTellTheClientToWalk_whenAPlayerCannotMoveToAGateOnTheServer() {
        path(GeoPath.NONE);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable gate = monster();
            place(gate, TARGET_X, TARGET_Y, 0);
            final TestAttackable player = summon();
            sent.clear();
            player.getAI().moveToPawn(gate, 40);
        });

        assertThat(destinations())
                .hasOnlyElementsOfType(Destination.Target.class)
                .isNotEmpty();
    }

    @Test
    void moveToNextRoutePoint_shouldEndTheMove_whenADoorHasClosedOnTheWay() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            door(true);

            assertThat(monster.moveToNextRoutePoint()).isFalse();
            assertThat(monster.isMoving()).isFalse();
        });
    }

    @Test
    void moveToLocation_shouldStand_whenADoorLeavesOnlyAPlaceFartherAway() {
        path(new GeoPath(List.of(new GeoPoint(-500, 0, 0), new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        door(true);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);

            assertThat(monster.isMoving()).isFalse();
            assertThat(Routes.cannotGetNearer(monster, target())).isTrue();
        });
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({"ATTACK, 2", "INTERACT, 2", "FOLLOW, 1"})
    void moveToLocation_shouldTakeTheNewDistanceOfAnOrder_unlessItOnlyFollows(Intention intention, int searches) {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable summon = summon();
            ReflectionTestUtils.setField(summon.getAI(), "intention", intention);
            summon.moveToLocation(TARGET_X, TARGET_Y, 0, 605);
            place(summon, 10, 0, 0);
            summon.moveToLocation(TARGET_X, TARGET_Y, 0, 55);
        });

        verifySearches(searches);
    }

    @Test
    void moveToLocation_shouldCheckTheTerrain_whenAMonsterWithoutATargetGoesHomeDownACliff() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, -150)), true));
        when(geo.canSee(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = monster();
            monster.moveToLocation(TARGET_X, TARGET_Y, -150, 0);

            assertThat(monster.getXdestination()).isEqualTo(NEAREST.x());
        });
    }

    @Test
    void moveToLocation_shouldSearch_whenTheLastFewStepsIntoRangeAreBlocked() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(80, 0, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(80, 0, 0, 59);

            assertThat(monster.getXdestination()).isEqualTo(NEAREST.x());
        });
    }

    @Test
    void moveToLocation_shouldNotClimbStraightToATargetItSees() {
        path(new GeoPath(List.of(NEAREST), false));
        when(geo.canSee(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 160, 0);

            assertThat(monster.getXdestination()).isEqualTo(NEAREST.x());
        });
    }

    @Test
    void moveToLocation_shouldEndOnTheGround_whenItsPathClimbsToTheTarget() {
        path(new GeoPath(List.of(new GeoPoint(TARGET_X, 0, 0), new GeoPoint(TARGET_X, TARGET_Y, 200)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 200, 515);
            monster.moveToNextRoutePoint();

            assertThat(monster.getZdestination()).isBetween(90, 110);
        });
    }

    @Test
    void moveToLocation_shouldSearchAgainOnALongPath_whenTheTargetChangesTheFloor() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            monster.moveToLocation(TARGET_X, TARGET_Y, 80, 0);
        });

        verifySearches(2);
    }

    @Test
    void moveToNextRoutePoint_shouldSendThePlaceItGoesTo_onTheLastTurnBeforeTheTarget() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable pawn = monster();
            place(pawn, TARGET_X, TARGET_Y, 0);
            final TestAttackable monster = pursuer();
            ReflectionTestUtils.setField(monster, "target", pawn);
            sent.clear();
            monster.getAI().moveToPawn(pawn, 200);
            monster.moveToNextRoutePoint();
        });

        assertThat(sent).hasSize(2);
        assertThat(destinations()).hasSize(2).hasOnlyElementsOfType(Destination.Point.class);
    }

    @Test
    void follow_shouldEndACast_whenTheMonsterCannotGetNearer() {
        path(GeoPath.NONE);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable pawn = monster();
            place(pawn, TARGET_X, TARGET_Y, 0);
            final TestAttackable monster = pursuer();
            ReflectionTestUtils.setField(monster.getAI(), "intention", Intention.CAST);
            ReflectionTestUtils.setField(monster.getAI(), "followTarget", pawn);

            CreatureFollowTaskManager.getInstance().addAttackFollow(monster, 40);

            assertThat(monster.getAI().getIntention()).isNotEqualTo(Intention.CAST);
        });
    }

    @Test
    void moveToLocation_shouldGoAllTheWay_whenTheMonsterPursuesNobody() {
        path(new GeoPath(List.of(NEAREST), false));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = monster();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);

            assertThat(monster.getXdestination()).isEqualTo(TARGET_X);
            assertThat(monster.getYdestination()).isEqualTo(TARGET_Y);
        });
    }

    @Test
    void canReach_shouldLeaveItsPathToTheMoveThatFollows() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable target = monster();
            place(target, TARGET_X, TARGET_Y, 0);
            final TestAttackable monster = pursuer();

            assertThat(Routes.canReach(monster, target)).isTrue();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);

            assertThat(monster.getXdestination()).isEqualTo(NEAREST.x());
        });

        verifySearches(1);
    }

    @Test
    void moveToPawn_shouldSendThePlaceWhereThePathEnds_whenItEndsBeforeThePawn() {
        path(new GeoPath(List.of(NEAREST), false));

        moveToPawn();

        assertThat(destinations())
                .hasOnlyElementsOfType(Destination.Point.class)
                .isNotEmpty();
    }

    @Test
    void moveToPawn_shouldSendTheFirstTurn_whenThePathReachesThePawn() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        moveToPawn();

        assertThat(destinations())
                .hasOnlyElementsOfType(Destination.Point.class)
                .isNotEmpty();
    }

    @Test
    void moveToPawn_shouldSendThePawn_whenTheWayIsStraight() {
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), call.getArgument(5)));

        moveToPawn();

        assertThat(destinations()).hasAtLeastOneElementOfType(Destination.Target.class);
        verifySearches(0);
    }

    @Test
    void setRunning_shouldReachTheViewersBeforeTheMovementThatDependsOnIt() {
        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = monster();
            monster.setWalking();
            sent.clear();

            monster.setRunning();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            monster.broadcastMoveToLocation(true);

            assertThat(sent.getFirst()).isEqualTo(new RunningChanged(monster.getObjectId(), true));
        });

        assertThat(sent).hasSize(2);
        assertThat(destinations()).containsExactly(TARGET);
    }

    @Test
    void describeStateToPlayer_shouldSendTheMovement_whenTheCreatureIsOnItsWay() {
        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = monster();
            monster.getAI().describeStateToPlayer(viewer);
            assertThat(sent).isEmpty();

            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            sent.clear();
            monster.getAI().describeStateToPlayer(viewer);
        });

        assertThat(destinations()).containsExactly(TARGET);
    }

    private void moveToPawn() {
        WorldLoopExtension.runInPass(() -> {
            final TestAttackable pawn = monster();
            place(pawn, TARGET_X, TARGET_Y, 0);
            final TestAttackable monster = pursuer();
            monster.getAI().moveToPawn(pawn, 40);
        });
    }
}
