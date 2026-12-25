/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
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
import app.l2nx.highfive.ai.Intention;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.partition.MassWork;
import app.l2nx.highfive.partition.MassWork.Kind;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.partition.WorldPartition;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

/** A wall stands before everybody. The threads that look for a way around it run by hand. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class ClickBehindAWallTest {
    private static final GeoPoint FIRST = new GeoPoint(1_000, 0, 0);
    private static final GeoPoint SECOND = new GeoPoint(0, 1_000, 0);
    private static final Duration INTERVAL = Duration.ofMillis(10);

    private final GeoEngine geo = mock(GeoEngine.class);
    private final PathSearch search = mock(PathSearch.class);
    private final Deque<Runnable> handedOut = new ArrayDeque<>();
    private final MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class);
    private MassWork previous;
    private long nanos;

    @BeforeEach
    void wallBeforeEverybody() {
        zones.when(ZoneManager::getInstance).thenReturn(mock(ZoneManager.class));
        when(geo.pathfinding()).thenReturn(true);
        when(geo.longestPath()).thenReturn(3_000);
        when(geo.height(anyInt(), anyInt(), anyInt())).thenAnswer(call -> call.getArgument(2));
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
        when(geo.pathSearch()).thenReturn(search);
        when(geo.straighten(any(), any(), anyInt(), anyBoolean())).thenAnswer(call -> call.getArgument(0));
        when(search.findPath(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> around(call.getArgument(3), call.getArgument(4)));
        previous = MassWork.swap(new MassWork(() -> nanos));
        WorldLoopExtension.runInPass(() -> {
            Geo.bind(geo, null);
            Movement.bind(mock(MovementSystems.class));
            Movement.swapSearches(new PathSearches(handedOut::add, WorldPartition.loop()));
        });
    }

    @AfterEach
    void unbind() {
        MassWork.swap(previous);
        zones.close();
        WorldLoopExtension.runInPass(() -> {
            Movement.swapSearches(null);
            Movement.bind(null);
            Geo.bind(null, null);
        });
    }

    private static GeoPath around(int x, int y) {
        return new GeoPath(List.of(corner(x, y), new GeoPoint(x, y, 0)), true);
    }

    /** Another one for each goal. */
    private static GeoPoint corner(int x, int y) {
        return new GeoPoint(x / 2, y / 2 + 300, 0);
    }

    private static Player player() {
        final Player player = mock(Player.class, CALLS_REAL_METHODS);
        final PlayerStat stat = mock(PlayerStat.class);
        when(stat.getMoveSpeed()).thenReturn(200d);
        ReflectionTestUtils.setField(player, "stat", stat);
        ReflectionTestUtils.setField(player, "location", new Location(100, 0, 0));
        final WorldRegion region = mock(WorldRegion.class);
        when(region.areNeighborsActive()).thenReturn(true);
        doReturn(region).when(player).getWorldRegion();
        doReturn(true).when(player).isSpawned();
        doReturn(false).when(player).isDead();
        doReturn(false).when(player).isMovementDisabled();
        doReturn(false).when(player).isControlBlocked();
        doReturn(false).when(player).isAllSkillsDisabled();
        doReturn(false).when(player).isCastingNow();
        doReturn(false).when(player).isAttackingNow();
        doReturn(false).when(player).isInsideZone(any());
        doNothing().when(player).abortAttack();
        doNothing().when(player).revalidateZone(anyBoolean());
        doNothing().when(player).broadcastMoveToLocation(anyBoolean());
        doNothing().when(player).broadcastMoveToLocation();
        final PlayerAI ai = new PlayerAI(player);
        doReturn(true).when(player).hasAI();
        doReturn(ai).when(player).getAI();
        return player;
    }

    private static void click(Player player, GeoPoint place) {
        WorldLoopExtension.runInPass(() -> order(player, place));
    }

    private static void order(Player player, GeoPoint place) {
        player.getAI().setIntentionMoveTo(new Location(place.x(), place.y(), place.z()));
    }

    /** Everything handed out by now is searched, and the loop has its passes. */
    private void answer() {
        while (!handedOut.isEmpty()) {
            handedOut.remove().run();
        }
        WorldLoopExtension.passAfter(INTERVAL);
    }

    private void verifySearches(int expected) {
        verify(search, times(expected)).findPath(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt());
    }

    private static GeoPoint goalOf(Player player) {
        return WorldLoopExtension.callInPass(() -> player.isMoving()
                ? new GeoPoint(player.getXdestination(), player.getYdestination(), player.getZdestination())
                : null);
    }

    @Test
    void setIntentionMoveTo_shouldSearchBesideTheLoop_andSetOffWithTheAnswer() {
        final Player player = player();

        click(player, FIRST);

        verifySearches(0);
        assertThat(goalOf(player)).isNull();
        answer();
        assertThat(goalOf(player)).isEqualTo(corner(FIRST.x(), FIRST.y()));
        verifySearches(1);
    }

    @Test
    void setIntentionMoveTo_shouldSearchNothing_whenTheStraightWayIsOpen() {
        when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenAnswer(call -> new GeoPoint(call.getArgument(3), call.getArgument(4), call.getArgument(5)));
        final Player player = player();

        click(player, FIRST);

        assertThat(goalOf(player)).isEqualTo(FIRST);
        assertThat(handedOut).isEmpty();
    }

    @Test
    void setIntentionMoveTo_shouldTakeTheNewestClick_andSearchNothingForTheOneItReplaces() {
        final Player player = player();

        click(player, FIRST);
        click(player, SECOND);
        answer();

        assertThat(goalOf(player)).isEqualTo(corner(SECOND.x(), SECOND.y()));
        verifySearches(1);
    }

    @Test
    void setIntentionMoveTo_shouldDropTheAnswerToAnOlderClick_thatIsSearchedAlready() {
        final Player player = player();
        when(search.findPath(anyInt(), anyInt(), anyInt(), eq(FIRST.x()), eq(FIRST.y()), anyInt()))
                .thenAnswer(_ -> {
                    click(player, SECOND);
                    return around(FIRST.x(), FIRST.y());
                });
        click(player, FIRST);

        handedOut.remove().run();
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(goalOf(player)).isNull();
        answer();
        assertThat(goalOf(player)).isEqualTo(corner(SECOND.x(), SECOND.y()));
        verifySearches(2);
    }

    /** A teleport, a stun, a death and a logout all stop the player. */
    @Test
    void stopMove_shouldTakeTheOrderAway() {
        final Player player = player();
        click(player, FIRST);

        WorldLoopExtension.runInPass(() -> player.stopMove(null));
        answer();

        assertThat(goalOf(player)).isNull();
        verifySearches(0);
    }

    @Test
    void answer_shouldBeginNoWalk_whenThePlayerDoesSomethingElseByNow() {
        for (Intention other : List.of(Intention.ATTACK, Intention.REST, Intention.IDLE)) {
            final Player player = player();
            click(player, FIRST);

            ReflectionTestUtils.setField(player.getAI(), "intention", other);
            answer();

            assertThat(goalOf(player)).as("%s", other).isNull();
        }
    }

    @Test
    void answer_shouldBeginNoWalk_duringACast() {
        final Player player = player();
        click(player, FIRST);

        ReflectionTestUtils.setField(player.getAI(), "intention", Intention.CAST);
        doReturn(true).when(player).isCastingNow();
        answer();

        assertThat(goalOf(player)).isNull();
    }

    /** The paralysis has stopped it, as it stops a walk under way: being let go before the answer brings back neither. */
    @Test
    void answer_shouldBeginNoWalk_whenThePlayerWasParalysedMeanwhile() {
        final Player player = player();
        doNothing().when(player).abortCast();
        click(player, FIRST);

        doReturn(true).when(player).isMovementDisabled();
        WorldLoopExtension.runInPass(player::startParalyze);
        doReturn(false).when(player).isMovementDisabled();
        answer();
        assertThat(goalOf(player)).isNull();

        click(player, SECOND);
        answer();
        assertThat(goalOf(player)).as("the next click").isEqualTo(corner(SECOND.x(), SECOND.y()));
    }

    /** A toggle changes what the player is about, but a walk goes on beside it. */
    @Test
    void answer_shouldBeginTheWalk_afterASkillWithoutATimeToCast() {
        final Player player = player();
        click(player, FIRST);

        ReflectionTestUtils.setField(player.getAI(), "intention", Intention.CAST);
        answer();

        assertThat(goalOf(player)).isEqualTo(corner(FIRST.x(), FIRST.y()));
    }

    /** The walk before the click goes on meanwhile and may end at a door. */
    @Test
    void updatePosition_shouldNotForgetTheClick_whenTheWalkBeforeItMeetsADoor() {
        final Player player = player();
        click(player, FIRST);
        answer();
        click(player, SECOND);
        final WorldRegion region = player.getWorldRegion();
        when(region.hasDoors()).thenReturn(true);
        when(geo.obstructed(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(true);

        WorldLoopExtension.passAfter(Duration.ofMillis(100));
        assertThat(WorldLoopExtension.callInPass(player::updatePosition)).isTrue();
        WorldLoopExtension.runInPass(() -> player.getAI().notifyActionArrived());
        assertThat(goalOf(player)).isNull();
        answer();

        assertThat(goalOf(player)).isEqualTo(corner(SECOND.x(), SECOND.y()));
    }

    @Test
    void answer_shouldBeginNoWalk_whenThePlayerIsRootedByNow() {
        final Player player = player();
        click(player, FIRST);

        doReturn(true).when(player).isMovementDisabled();
        answer();

        assertThat(goalOf(player)).isNull();
    }

    /** The way is straightened with the doors as they are when the answer comes, and from where the player is by then. */
    @Test
    void answer_shouldBeStraightenedOnTheLoop_fromWhereThePlayerStandsByNow() {
        final Player player = player();
        click(player, FIRST);
        handedOut.forEach(Runnable::run);
        verify(geo, never()).straighten(any(), any(), anyInt(), anyBoolean());

        ReflectionTestUtils.setField(player, "location", new Location(104, 3, 0));
        handedOut.clear();
        WorldLoopExtension.passAfter(INTERVAL);

        verify(geo).straighten(any(), eq(new GeoPoint(104, 3, 0)), eq(0), eq(true));
        assertThat(goalOf(player)).isEqualTo(corner(FIRST.x(), FIRST.y()));
    }

    @Test
    void answer_shouldServeAPlayerThatHasWalkedOn_whenItsWayStillBeginsThere() {
        final Player player = player();
        when(geo.canMove(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(true);
        click(player, FIRST);

        ReflectionTestUtils.setField(player, "location", new Location(180, 40, 0));
        answer();

        assertThat(goalOf(player)).isEqualTo(corner(FIRST.x(), FIRST.y()));
        verifySearches(1);
    }

    /** It would lead back to where the player stood, or through a wall. */
    @Test
    void answer_shouldBeAskedForOnceMore_whenAPlayerThatHasWalkedOnCannotTakeIt() {
        final Player player = player();
        click(player, FIRST);
        ReflectionTestUtils.setField(player, "location", new Location(180, 40, 0));

        answer();
        assertThat(goalOf(player)).isNull();
        answer();

        assertThat(goalOf(player)).isEqualTo(corner(FIRST.x(), FIRST.y()));
        verify(search).findPath(180, 40, 0, FIRST.x(), FIRST.y(), 0);
    }

    @Test
    void setIntentionMoveTo_shouldWalkUpToTheWallAtOnce_whenTooManyWait() {
        final List<Player> crowd = new ArrayList<>();
        for (int i = 0; i < PathSearches.MOST_WAITING; i++) {
            crowd.add(player());
        }
        WorldLoopExtension.runInPass(() -> crowd.forEach(player -> order(player, FIRST)));
        assertThat(handedOut).hasSize(PathSearches.MOST_WAITING);

        final Player late = player();
        click(late, FIRST);
        assertThat(handedOut).as("nothing is handed out for it").hasSize(PathSearches.MOST_WAITING);
        assertThat(WorldLoopExtension.callInPass(() -> Routes.isAwaited(late))).isFalse();
        click(crowd.getLast(), SECOND);
        assertThat(WorldLoopExtension.callInPass(() -> Routes.isAwaited(crowd.getLast())))
                .as("a click takes the place of the one before it")
                .isTrue();

        handedOut.remove().run();
        WorldLoopExtension.passAfter(INTERVAL);
        final Player next = player();
        click(next, FIRST);
        assertThat(WorldLoopExtension.callInPass(() -> Routes.isAwaited(next)))
                .as("one has its answer")
                .isTrue();
    }

    @Test
    void setIntentionMoveTo_shouldLeaveRoom_whenAnOrderIsTakenAwayOrReplaced() {
        final Player player = player();
        final Player other = player();
        WorldLoopExtension.runInPass(() -> {
            order(player, FIRST);
            order(player, SECOND);
            Routes.stopAwaiting(player);
            Routes.stopAwaiting(player);
            order(other, FIRST);
        });
        answer();

        final Object waiting = ReflectionTestUtils.getField(Movement.searches(), "waiting");
        assertThat(waiting).isEqualTo(0);
        assertThat(goalOf(other)).isNotNull();
    }

    /** The place of the click is given back once, whatever fails, and the click gets its answer. */
    @Test
    void answer_shouldComeAfterAll_whenTheLoopFailsToTakeIt() {
        when(geo.straighten(any(), any(), anyInt(), anyBoolean()))
                .thenThrow(new IllegalStateException("on purpose"))
                .thenAnswer(call -> call.getArgument(0));
        final Player player = player();
        click(player, FIRST);

        answer();
        answer();
        assertThat(goalOf(player)).isEqualTo(corner(FIRST.x(), FIRST.y()));

        click(player, SECOND);
        assertThat(ReflectionTestUtils.getField(Movement.searches(), "waiting")).isEqualTo(1);
    }

    /** As where no way leads: it was a click, and an order may not wait for ever. */
    @Test
    void answer_shouldBeNoWay_whenTheSearchFails() {
        doAnswer(_ -> {
                    throw new IllegalStateException("on purpose");
                })
                .doAnswer(call -> around(call.getArgument(3), call.getArgument(4)))
                .when(search)
                .findPath(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt());
        final Player player = player();
        final Player next = player();
        click(player, FIRST);
        click(next, FIRST);

        answer();

        assertThat(goalOf(player)).isNull();
        assertThat(WorldLoopExtension.callInPass(() -> Routes.isAwaited(player)))
                .isFalse();
        assertThat(goalOf(next)).isEqualTo(corner(FIRST.x(), FIRST.y()));
    }

    @Test
    void answers_shouldTakeTheirShareOfAPass_howeverManyComeAtOnce() {
        when(geo.straighten(any(), any(), anyInt(), anyBoolean())).thenAnswer(call -> {
            nanos += 100_000;
            return call.getArgument(0);
        });
        final List<Player> crowd = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            crowd.add(player());
        }
        WorldLoopExtension.runInPass(() -> crowd.forEach(player -> order(player, FIRST)));
        while (!handedOut.isEmpty()) {
            handedOut.remove().run();
        }

        long most = 0;
        for (int pass = 0; pass < 10; pass++) {
            final long before = nanos;
            WorldLoopExtension.passAfter(INTERVAL);
            most = Math.max(most, nanos - before);
        }

        assertThat(most).isPositive().isLessThanOrEqualTo(5_100_000);
        assertThat(crowd).allSatisfy(player -> assertThat(goalOf(player)).isNotNull());
    }

    @Test
    void answers_shouldGoBeforeTheSearchesOfMonsters_andInTheirOrder() {
        final List<String> order = new ArrayList<>();
        final List<Player> players = List.of(player(), player(), player());
        when(geo.straighten(any(), any(), anyInt(), anyBoolean())).thenAnswer(call -> {
            order.add("player");
            nanos += 100_000;
            return call.getArgument(0);
        });
        WorldLoopExtension.runInPass(() -> players.forEach(player -> order(player, FIRST)));
        WorldLoopExtension.runInPass(() -> {
            for (int i = 0; i < 40; i++) {
                MassWork.run(Kind.WAY, () -> {
                    order.add("monster");
                    nanos += 1_200_000;
                });
            }
        });
        final int before = order.size();
        assertThat(before).as("the pack has taken its share").isLessThan(40);

        while (!handedOut.isEmpty()) {
            handedOut.remove().run();
        }
        WorldLoopExtension.passAfter(INTERVAL);

        assertThat(order.subList(before, order.size())).startsWith("player", "player", "player", "monster");
    }
}
