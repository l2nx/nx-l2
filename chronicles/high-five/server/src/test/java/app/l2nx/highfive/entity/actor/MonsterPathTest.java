/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atMost;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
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
import app.l2nx.engine.geo.PathSearch;
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.combat.Attacks;
import app.l2nx.highfive.data.EmptyDatapackExtension;
import app.l2nx.highfive.data.xml.DoorData;
import app.l2nx.highfive.data.xml.FenceData;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.WorldObject;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.zone.ZoneId;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.IdManager;
import app.l2nx.highfive.movement.Destination;
import app.l2nx.highfive.movement.Movement;
import app.l2nx.highfive.movement.Routes;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.movement.view.MovementStarted;
import app.l2nx.highfive.movement.view.RunningChanged;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.taskmanagers.CreatureFollowTaskManager;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class, EmptyDatapackExtension.class})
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
    private final PathSearch search = mock(PathSearch.class);
    private int doorX = 700;
    private TestAttackable summoned;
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
            when(geo.pathSearch()).thenReturn(search);
            when(geo.straighten(any(), any(), anyInt(), anyBoolean())).thenAnswer(call -> call.getArgument(0));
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
        when(search.findPath(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(path);
    }

    /** All along the line {@link #doorX}: from west to east nobody passes. */
    private void door(boolean closed) {
        when(geo.obstructed(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> closed && passesTheDoor(call.getArgument(0), call.getArgument(3)));
    }

    private boolean passesTheDoor(int fromX, int toX) {
        return (fromX < doorX) && (toX >= doorX);
    }

    /** Before the door by the body of the creature, as exactly as it is looked for. */
    private void assertThatItGoesUpToTheDoor(TestAttackable creature) {
        assertThat(creature.getXdestination())
                .isBetween(doorX - creature.getTemplate().getCollisionRadius() - 8, doorX - 1);
    }

    private void verifySearches(int expected) {
        verify(search, times(expected)).findPath(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt());
    }

    private TestAttackable monster() {
        return creature(null, false);
    }

    private TestAttackable summon() {
        return playable(true);
    }

    /** Stands for a player, which cannot be built here. */
    private TestAttackable player() {
        return playable(false);
    }

    private TestAttackable playable(boolean isSummon) {
        final Player owner = mock(Player.class);
        final TestAttackable summon = creature(owner, isSummon);
        ReflectionTestUtils.setField(summon.getAI(), "intention", Intention.ATTACK);
        return summon;
    }

    private TestAttackable creature(Player owner, boolean isSummon) {
        final WorldRegion region = mock(WorldRegion.class);
        when(region.hasDoors()).thenReturn(true);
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
            public boolean isSummon() {
                return isSummon;
            }

            @Override
            public Summon asSummon() {
                return isSummon ? mock(Summon.class) : null;
            }

            @Override
            public boolean isPlayer() {
                return (owner != null) && !isSummon;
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
        when(search.findPath(anyInt(), anyInt(), anyInt(), eq(TARGET_X), eq(TARGET_Y), anyInt()))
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
            assertThat(monster.moveToNextRoutePoint()).isTrue();
            assertThatItGoesUpToTheDoor(monster);

            place(monster, monster.getXdestination(), monster.getYdestination(), 0);
            assertThat(monster.moveToNextRoutePoint()).isFalse();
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

    /** On the first part of its way too, where it stood still before; the client is sent the place, not the target. */
    @ParameterizedTest(name = "a body of {0}")
    @ValueSource(ints = {0, 9, 60})
    void moveToLocation_shouldGoUpToAClosedDoor_whenTheWayToItHasNoTurn(int body) {
        path(new GeoPath(List.of(new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        door(true);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            ReflectionTestUtils.setField(monster.getTemplate(), "collisionRadius", body);
            clearInvocations(geo);
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);

            assertThatItGoesUpToTheDoor(monster);
            assertThat(Routes.endsShort(monster)).isTrue();
        });

        verify(geo, atMost(10)).obstructed(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt());
    }

    /** Otherwise it would creep up to the door and ask for another way at every step. */
    @Test
    void moveToLocation_shouldStand_whenItWouldComeNearerToADoorByLessThanACell() {
        path(new GeoPath(List.of(new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        doorX = 10;
        door(true);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = pursuer();
            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);

            assertThat(monster.isMoving()).isFalse();
        });
    }

    @Test
    void moveToPawn_shouldLeadASummonToTheGateItAttacks_thoughTheGateIsClosed() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        final Door gate = mock(Door.class);

        withDoors((closed, attacked) -> attacked == gate ? null : NEAREST, () -> {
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
    void maybeMoveToPawn_shouldGiveUpTheAttackOfASummon_beforeAnotherClosedDoor() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        withDoors((from, attacked) -> from, () -> {
            final TestAttackable golem = summon();

            ReflectionTestUtils.invokeMethod(golem.getAI(), "maybeMoveToPawn", gate(), 80);

            assertThat(golem.isMoving()).isFalse();
            assertThat(golem.getAI().getIntention()).isEqualTo(Intention.ACTIVE);
        });
    }

    /** A golem in a siege is in the middle of a swing most of the time: its next order waits for the end of it. */
    @Test
    void maybeMoveToPawn_shouldKeepTheOrderAgainstTheNextGate_inTheMiddleOfASwing() {
        path(new GeoPath(List.of(new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        final Door next = gate();

        withDoors((from, attacked) -> attacked == next ? null : from, () -> {
            final TestAttackable golem = summon();
            ReflectionTestUtils.setField(golem.getAI(), "target", mock(Door.class));
            final Object timing = ReflectionTestUtils.invokeMethod(Attacks.class, "timingOf", golem);
            ReflectionTestUtils.setField(timing, "swingEndsAt", Long.MAX_VALUE);
            // As its order does, before the swing refuses the first step.
            assertThat(Routes.canReach(golem, next)).isTrue();

            ReflectionTestUtils.invokeMethod(golem.getAI(), "maybeMoveToPawn", next, 80);

            assertThat(golem.getAI().getIntention()).isEqualTo(Intention.ATTACK);
        });
    }

    private static Door gate() {
        final Door gate = mock(Door.class);
        when(gate.getX()).thenReturn(TARGET_X);
        when(gate.getY()).thenReturn(TARGET_Y);
        return gate;
    }

    @Test
    void moveToPawn_shouldStopASummonBeforeAnotherDoor_onTheWayToTheGateItAttacks() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        withDoors((closed, attacked) -> NEAREST, () -> {
            final Door gate = mock(Door.class);
            when(gate.getX()).thenReturn(TARGET_X);
            when(gate.getY()).thenReturn(TARGET_Y);
            final TestAttackable golem = summon();
            golem.getAI().moveToPawn(gate, 80);
            place(golem, NEAREST.x(), NEAREST.y(), 0);

            assertThat(golem.moveToNextRoutePoint()).isFalse();
        });
    }

    @Test
    void moveToLocation_shouldStopASummonBeforeAClosedDoor_andStandThere() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        withDoors((from, attacked) -> NEAREST, () -> {
            final TestAttackable summon = summon();
            summon.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            assertThat(summon.getXdestination()).isEqualTo(NEAREST.x());

            place(summon, NEAREST.x(), NEAREST.y(), 0);
            assertThat(summon.moveToNextRoutePoint()).isFalse();
            path(new GeoPath(List.of(new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
            sent.clear();
            final TestAttackable target = target();
            sent.clear();
            summon.getAI().moveToPawn(target, 40);
            assertThat(summon.isMoving()).isFalse();
        });

        assertThat(sent).as("the client is not sent through the door either").isEmpty();
    }

    @Test
    void updatePosition_shouldStopASummon_whenADoorClosesBeforeItOnTheWay() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));

        withDoors((from, attacked) -> null, () -> summoned = walkingSummon());
        WorldLoopExtension.passAfter(Duration.ofMillis(100));
        withDoors(
                (from, attacked) -> null,
                () -> assertThat(summoned.updatePosition())
                        .as("the door is open")
                        .isFalse());
        WorldLoopExtension.passAfter(Duration.ofMillis(100));

        withDoors((from, attacked) -> from, () -> {
            assertThat(summoned.updatePosition()).isTrue();
            assertThat(summoned.isMoving()).isFalse();
        });
    }

    /** The end of a way is reached in one jump over its last units, a gate that closes there included. */
    @Test
    void updatePosition_shouldAskAboutTheWholeStep_notOnlyABitOfIt() {
        final List<GeoPoint> asked = new ArrayList<>();
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        withDoors((from, attacked) -> null, () -> summoned = walkingSummon());
        place(summoned, NEAREST.x() - 10, NEAREST.y(), 0);
        WorldLoopExtension.passAfter(Duration.ofSeconds(1));

        final DoorData doorData = mock(DoorData.class);
        when(doorData.anyDoorBarsTheWay(any(GeoPoint.class), any(GeoPoint.class), anyInt(), any()))
                .thenAnswer(call -> {
                    asked.add(call.getArgument(1));
                    return true;
                });
        try (MockedStatic<DoorData> data = mockStatic(DoorData.class)) {
            data.when(DoorData::getInstance).thenReturn(doorData);
            WorldLoopExtension.runInPass(() -> summoned.updatePosition());
        }

        assertThat(asked).extracting(GeoPoint::x, GeoPoint::y).containsExactly(tuple(NEAREST.x(), NEAREST.y()));
    }

    private TestAttackable walkingSummon() {
        final TestAttackable walking = summon();
        walking.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
        return walking;
    }

    /** The way around knows no doors: this look ahead is all that keeps a player from walking through a gate. */
    @Test
    void updatePosition_shouldStopAPlayer_whenItsPathLeadsThroughAClosedDoor() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true));
        final TestAttackable player = WorldLoopExtension.callInPass(() -> {
            final TestAttackable walking = player();
            ReflectionTestUtils.setField(walking.getAI(), "intention", Intention.INTERACT);
            walking.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            return walking;
        });
        WorldLoopExtension.passAfter(Duration.ofMillis(100));

        when(geo.obstructed(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(true);
        WorldLoopExtension.runInPass(() -> {
            assertThat(player.updatePosition()).isTrue();
            assertThat(player.isMoving()).isFalse();
        });
    }

    /** @param doors where a closed door begins for a way from {@code closed}, {@code null} for an open way */
    private void withDoors(BiFunction<GeoPoint, Door, GeoPoint> doors, Runnable work) {
        final DoorData doorData = mock(DoorData.class);
        when(doorData.checkIfDoorsBetween(
                        anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyBoolean()))
                .thenAnswer(call -> isClosed(
                        doors, new GeoPoint(call.getArgument(0), call.getArgument(1), call.getArgument(2)), null));
        when(doorData.anyDoorBarsTheWay(any(GeoPoint.class), any(GeoPoint.class), anyInt(), any()))
                .thenAnswer(call -> isClosed(doors, call.getArgument(0), call.getArgument(3)));
        try (MockedStatic<DoorData> data = mockStatic(DoorData.class);
                MockedStatic<FenceData> fences = mockStatic(FenceData.class)) {
            data.when(DoorData::getInstance).thenReturn(doorData);
            fences.when(FenceData::getInstance).thenReturn(mock(FenceData.class));
            WorldLoopExtension.runInPass(work);
        }
    }

    private static boolean isClosed(BiFunction<GeoPoint, Door, GeoPoint> doors, GeoPoint from, Door attacked) {
        return from.equals(doors.apply(from, attacked));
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
            final TestAttackable player = player();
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
        doorX = -450;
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

        withDoors((from, attacked) -> null, () -> {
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
    void moveToLocation_shouldCheckTheTerrain_whenAMonsterThatHasBuffedItselfGoesDownASlope() {
        path(new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, -150)), true));
        when(geo.canSee(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(true);

        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = monster();
            monster.setTarget(monster);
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
    void describeStateTo_shouldSendTheMovement_whenTheCreatureIsOnItsWay() {
        WorldLoopExtension.runInPass(() -> {
            final TestAttackable monster = monster();
            monster.getAI().describeStateTo(List.of(viewer));
            assertThat(sent).isEmpty();

            monster.moveToLocation(TARGET_X, TARGET_Y, 0, 0);
            sent.clear();
            monster.getAI().describeStateTo(List.of(viewer));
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

    /** A pack behind a fence: each search takes a millisecond and a fifth, as one without a way does. */
    @Nested
    class Pack {
        private static final int MONSTERS = 40;
        private static final long SEARCH_NANOS = 1_200_000;
        /** Of {@link MassWork}. */
        private static final Duration INTERVAL = Duration.ofMillis(10);

        private static final long SHARE_NANOS = 5_000_000;

        private final List<TestAttackable> pack = new ArrayList<>();
        private TestAttackable enemy;
        private MassWork previous;
        private long nanos;
        private long mostInAPass;

        @BeforeEach
        void standAroundTheEnemy() {
            when(search.findPath(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                    .thenAnswer(_ -> {
                        nanos += SEARCH_NANOS;
                        return new GeoPath(List.of(NEAREST, new GeoPoint(TARGET_X, TARGET_Y, 0)), true);
                    });
            previous = MassWork.swap(new MassWork(() -> nanos));
            WorldLoopExtension.runInPass(() -> {
                enemy = target();
                World.addObject(enemy);
                for (int i = 0; i < MONSTERS; i++) {
                    final TestAttackable monster = pursuer();
                    ReflectionTestUtils.setField(monster, "spawned", true);
                    pack.add(monster);
                }
            });
        }

        @AfterEach
        void leave() {
            MassWork.swap(previous);
            WorldLoopExtension.runInPass(() -> {
                World.removeObject(enemy);
                pack.forEach(monster -> {
                    CreatureFollowTaskManager.getInstance().remove(monster);
                    monster.stopMove(null);
                });
            });
        }

        private void all(Consumer<TestAttackable> action) {
            pass(() -> pack.forEach(action));
        }

        private void pass(Runnable work) {
            final long before = nanos;
            WorldLoopExtension.runInPass(work);
            mostInAPass = Math.max(mostInAPass, nanos - before);
        }

        private long going() {
            return WorldLoopExtension.callInPass(
                    () -> pack.stream().filter(Creature::isOnGeodataPath).count());
        }

        /** @return the intervals until the last one has its way */
        private int waitForAll() {
            for (int interval = 1; interval <= 100; interval++) {
                final long before = nanos;
                WorldLoopExtension.passAfter(INTERVAL);
                mostInAPass = Math.max(mostInAPass, nanos - before);
                if (going() == MONSTERS) {
                    return interval;
                }
            }
            throw new AssertionError("only " + going() + " have a way");
        }

        @Test
        void moveToPawn_shouldSpreadTheSearchesOfAPack_andGiveEachOneItsWay() {
            all(monster -> monster.getAI().moveToPawn(enemy, 40));

            final int actual = waitForAll();

            assertThat(mostInAPass)
                    .as("the share, and the search that began within it")
                    .isLessThan(SHARE_NANOS + SEARCH_NANOS);
            assertThat(actual).as("intervals of 10 ms the last one has waited").isEqualTo(7);
            verifySearches(MONSTERS);
        }

        @Test
        void moveToPawn_shouldShowNothing_whileTheMonsterWaits() {
            all(monster -> monster.getAI().moveToPawn(enemy, 40));

            assertThat(destinations()).hasSize((int) going()).hasSizeLessThan(MONSTERS);
        }

        @Test
        void moveToPawn_shouldNotSearch_whenTheMonsterStopsMeanwhile() {
            all(monster -> {
                monster.getAI().moveToPawn(enemy, 40);
                monster.stopMove(null);
            });
            WorldLoopExtension.passAfter(Duration.ofSeconds(1));

            verifySearches(5);
        }

        @Test
        void moveToPawn_shouldKeepThePlaceInTheQueue_whenTheOrderIsRepeated() {
            all(monster -> monster.getAI().moveToPawn(enemy, 40));
            WorldLoopExtension.runInPass(() -> place(enemy, TARGET_X + 50, TARGET_Y, 0));
            all(monster -> monster.getAI().moveToPawn(enemy, 60));

            assertThat(waitForAll()).isEqualTo(7);
            verify(search, times(MONSTERS - 5))
                    .findPath(anyInt(), anyInt(), anyInt(), eq(TARGET_X + 50), anyInt(), anyInt());
        }

        /** It went on along the way before and gets to its end first. */
        @Test
        void notifyActionArrived_shouldNotForgetTheOrderThatWaits() {
            all(monster -> {
                ReflectionTestUtils.setField(monster.getAI(), "intention", Intention.MOVE_TO);
                monster.getAI().moveTo(new Location(TARGET_X, TARGET_Y, 0));
            });
            final List<TestAttackable> waiting = WorldLoopExtension.callInPass(
                    () -> pack.stream().filter(Routes::isAwaited).toList());

            WorldLoopExtension.runInPass(
                    () -> waiting.forEach(monster -> monster.getAI().notifyActionArrived()));

            assertThat(waiting).hasSize(MONSTERS - 5);
            assertThat(waitForAll()).isEqualTo(7);
        }

        /** Who only waits for its way has neither arrived nor got stuck. */
        @Test
        void follow_shouldNotCountAsArrival_whileTheMonsterWaits() {
            all(monster -> {
                ReflectionTestUtils.setField(monster.getAI(), "followTarget", enemy);
                CreatureFollowTaskManager.getInstance().addAttackFollow(monster, 40);
            });
            WorldLoopExtension.passAfter(Duration.ofMillis(500));
            assertThat(going()).isLessThan(MONSTERS);
            assertThat(waitForAll()).isLessThanOrEqualTo(7);
        }
    }
}
