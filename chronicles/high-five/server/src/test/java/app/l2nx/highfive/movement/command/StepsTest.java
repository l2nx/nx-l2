/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.movement.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.ai.PlayerAI;
import app.l2nx.highfive.config.PlayerConfig;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.geo.Geo;
import app.l2nx.highfive.managers.ZoneManager;
import app.l2nx.highfive.movement.MoveInput;
import app.l2nx.highfive.movement.Perils;
import app.l2nx.highfive.movement.ReportedPlaces;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.replication.ChangedState;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("PlayerConfig")
class StepsTest {
    /** What a client that holds a key down sends in. */
    private static final int STEP_MILLIS = 47;

    private static final int SPEED = 200;
    private static final int STEP = (SPEED * STEP_MILLIS) / 1_000;

    @RegisterExtension
    static final WorldLoopExtension WORLD = WorldLoopExtension.perTest();

    private static MoveTo step(int originX, int originY) {
        return MoveTo.builder()
                .originX(originX)
                .originY(originY)
                .targetX(originX + 500)
                .targetY(originY)
                .input(MoveInput.KEYBOARD)
                .build();
    }

    @Nested
    class MergedWith {
        @Test
        void moveTo_shouldKeepWhereTheEarlierStepsBegan() {
            final MoveTo actual = step(3, 0).mergedWith(step(2, 0).mergedWith(step(1, 0)));

            assertThat(actual.originX()).isEqualTo(3);
            assertThat(actual.steps().inOrder()).extracting(GeoPoint::x).containsExactly(1, 2);
        }

        @Test
        void moveTo_shouldCountTheLatestClickAlone() {
            final MoveTo click = step(2, 0).toBuilder().input(MoveInput.MOUSE).build();

            assertThat(click.mergedWith(click.toBuilder().originX(1).build())).isEqualTo(click);
        }

        @ParameterizedTest(name = "the later one by {0}")
        @ValueSource(strings = {"MOUSE", "KEYBOARD"})
        void moveTo_shouldLeaveAStepAndAClickApart(MoveInput later) {
            final MoveInput earlier = later == MoveInput.MOUSE ? MoveInput.KEYBOARD : MoveInput.MOUSE;

            assertThat(step(2, 0).toBuilder()
                            .input(later)
                            .build()
                            .mergedWith(step(1, 0).toBuilder().input(earlier).build()))
                    .isNull();
        }

        /** A client may send a thousand in a pass: what waits stays as long as the commands themselves. */
        @Test
        void commands_shouldBeCutAfterTwentySteps() {
            MoveTo order = step(0, 0);
            ReportPosition report = ReportPosition.builder().build();
            int orders = 1;
            int reports = 1;
            for (int i = 1; i < 1_000; i++) {
                final MoveTo merged = step(i, 0).mergedWith(order);
                orders += merged == null ? 1 : 0;
                order = merged == null ? step(i, 0) : merged;
                final ReportPosition next = ReportPosition.builder().x(i).build();
                final ReportPosition mergedReport = next.mergedWith(report);
                reports += mergedReport == null ? 1 : 0;
                report = mergedReport == null ? next : mergedReport;
                assertThat(order.steps() == null ? 0 : order.steps().inOrder().size())
                        .isLessThanOrEqualTo(20);
            }

            assertThat(List.of(orders, reports)).containsOnly(48);
        }
    }

    /**
     * A house from (1000, 0) to (1200, 200), walked round by its corner at (1000, 200): up along its side, then along its
     * back.
     */
    @Nested
    class RoundACorner {
        private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        private final ReportedPlaces places = new ReportedPlaces(registry);
        private final GeoEngine geo = mock(GeoEngine.class);
        private final Player player = mock(Player.class);
        private final MockedStatic<ZoneManager> zones = mockStatic(ZoneManager.class);
        private final boolean keyboard = PlayerConfig.ENABLE_KEYBOARD_MOVEMENT;
        private GeoPoint place = new GeoPoint(990, 100, 0);
        private Location last = new Location(990, 100, 0);

        @BeforeEach
        void playerBesideTheHouse() {
            Perils.neverFall(player);
            PlayerConfig.ENABLE_KEYBOARD_MOVEMENT = true;
            zones.when(ZoneManager::getInstance).thenReturn(mock(ZoneManager.class));
            when(geo.covers(anyInt(), anyInt())).thenReturn(true);
            when(geo.standable(anyInt(), anyInt(), anyInt())).thenReturn(true);
            when(geo.reachable(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                    .thenAnswer(call -> untilTheHouse(
                            new GeoPoint(call.getArgument(0), call.getArgument(1), 0),
                            new GeoPoint(call.getArgument(3), call.getArgument(4), 0)));
            WorldLoopExtension.runInPass(() -> Geo.bind(geo, null));

            final PlayerStat stat = mock(PlayerStat.class);
            when(stat.getMoveSpeed()).thenReturn((double) SPEED);
            when(player.getStat()).thenReturn(stat);
            when(player.isMoving()).thenReturn(true);
            when(player.isCursorKeyMovement()).thenReturn(true);
            when(player.getPort()).thenReturn(mock(ClientPort.class));
            when(player.getAI()).thenReturn(mock(PlayerAI.class));
            when(player.changedState(any())).thenReturn(mock(ChangedState.class));
            when(player.getX()).thenAnswer(_ -> place.x());
            when(player.getY()).thenAnswer(_ -> place.y());
            when(player.getLastServerPosition()).thenAnswer(_ -> last);
            doAnswer(call -> place = new GeoPoint(call.getArgument(0), call.getArgument(1), 0))
                    .when(player)
                    .setSyncedXYZ(anyInt(), anyInt(), anyInt());
            doAnswer(call -> last = new Location(call.getArgument(0), call.getArgument(1), 0))
                    .when(player)
                    .setLastServerPosition(anyInt(), anyInt(), anyInt());
        }

        @AfterEach
        void unbind() {
            WorldLoopExtension.runInPass(() -> Geo.bind(null, null));
            PlayerConfig.ENABLE_KEYBOARD_MOVEMENT = keyboard;
            zones.close();
        }

        private static GeoPoint untilTheHouse(GeoPoint from, GeoPoint to) {
            final int samples = Math.max(Math.abs(to.x() - from.x()), Math.abs(to.y() - from.y()));
            GeoPoint open = from;
            for (int i = 1; i <= samples; i++) {
                final int x = from.x() + (((to.x() - from.x()) * i) / samples);
                final int y = from.y() + (((to.y() - from.y()) * i) / samples);
                if ((x > 1_000) && (x < 1_200) && (y > 0) && (y < 200)) {
                    return open;
                }
                open = new GeoPoint(x, y, 0);
            }
            return open;
        }

        static Stream<Arguments> late() {
            return Stream.of(0, 200, 300, 1_000)
                    .flatMap(millis -> Stream.of(Arguments.of(millis, "orders"), Arguments.of(millis, "reports")));
        }

        private static List<GeoPoint> roundTheCorner() {
            final List<GeoPoint> way = new ArrayList<>();
            for (int y = 100 + STEP; y <= 210; y += STEP) {
                way.add(new GeoPoint(990, y, 0));
            }
            way.add(new GeoPoint(990, 210, 0));
            for (int x = 990 + STEP; x < 1_190; x += STEP) {
                way.add(new GeoPoint(x, 210, 0));
            }
            return way;
        }

        /** The straight line from the last step before a stop to the first after it leads through the house. */
        @ParameterizedTest(name = "held up for {0} ms, {1}")
        @MethodSource("late")
        void aWayRoundTheHouse_shouldBeWalked_howeverManyStepsWaitTogether(int heldUp, String kind) {
            final List<GeoPoint> way = roundTheCorner();

            walk(way, heldUp, kind);

            assertThat(place).isEqualTo(way.getLast());
            assertThat(corrections()).isZero();
        }

        @ParameterizedTest(name = "held up for {0} ms, {1}")
        @MethodSource("late")
        void aWayThroughTheHouse_shouldEndAtItsWall(int heldUp, String kind) {
            final List<GeoPoint> way = new ArrayList<>();
            for (int x = 990 + STEP; x < 1_190; x += STEP) {
                way.add(new GeoPoint(x, 100, 0));
            }

            walk(way, heldUp, kind);

            assertThat(place.x()).isLessThanOrEqualTo(1_000);
            assertThat(corrections()).isPositive();
        }

        /** Here a closed door fills the corner: the order that follows asks what stands between the last two places. */
        @ParameterizedTest(name = "held up for {0} ms, {1}")
        @MethodSource("late")
        void aWayRoundAClosedDoor_shouldNotEndAtTheDoor_howeverManyStepsWaitTogether(int heldUp, String kind) {
            when(geo.obstructed(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt()))
                    .thenAnswer(call -> {
                        final GeoPoint to = new GeoPoint(call.getArgument(3), call.getArgument(4), 0);
                        return !untilTheHouse(new GeoPoint(call.getArgument(0), call.getArgument(1), 0), to)
                                .equals(to);
                    });
            final List<GeoPoint> way = roundTheCorner();

            walk(way, heldUp, kind);
            final GeoPoint end = way.getLast();
            WorldLoopExtension.passAfter(Duration.ofMillis(STEP_MILLIS));
            WorldLoopExtension.runInPass(() -> new MoveToHandler(places).handle(player, step(end.x(), end.y())));

            assertThat(place).isEqualTo(end);
            verify(player, never()).stopMove(any());
        }

        private void walk(List<GeoPoint> way, int heldUp, String kind) {
            final int together = Math.max(1, heldUp / STEP_MILLIS);
            for (int from = 0; from < way.size(); from += together) {
                final List<GeoPoint> waiting = way.subList(from, Math.min(way.size(), from + together));
                WorldLoopExtension.passAfter(Duration.ofMillis((long) waiting.size() * STEP_MILLIS));
                if ("orders".equals(kind)) {
                    MoveTo merged =
                            step(waiting.getFirst().x(), waiting.getFirst().y());
                    for (GeoPoint next : waiting.subList(1, waiting.size())) {
                        merged = step(next.x(), next.y()).mergedWith(merged);
                    }
                    final MoveTo command = merged;
                    WorldLoopExtension.runInPass(() -> new MoveToHandler(places).handle(player, command));
                } else {
                    ReportPosition merged = report(waiting.getFirst());
                    for (GeoPoint next : waiting.subList(1, waiting.size())) {
                        merged = report(next).mergedWith(merged);
                    }
                    final ReportPosition command = merged;
                    WorldLoopExtension.runInPass(() -> new ReportPositionHandler(places).handle(player, command));
                }
            }
        }

        private static ReportPosition report(GeoPoint place) {
            return ReportPosition.builder().x(place.x()).y(place.y()).build();
        }

        private double corrections() {
            return registry.find("l2nx.movement.corrections").counters().stream()
                    .mapToDouble(Counter::count)
                    .sum();
        }
    }
}
