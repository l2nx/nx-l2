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
import static org.mockito.ArgumentMatchers.gt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoEngine;
import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.geo.Geo;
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
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerWalkTest {
    private static final int SPEED = 200;

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);

    @BeforeEach
    void standingPlayer() {
        final PlayerStat stat = mock(PlayerStat.class);
        when(stat.getMoveSpeed()).thenReturn((double) SPEED);
        ReflectionTestUtils.setField(player, "stat", stat);
        ReflectionTestUtils.setField(player, "location", new Location(100, 0, 0));
        doReturn(mock(WorldRegion.class)).when(player).getWorldRegion();
        doReturn(false).when(player).isMovementDisabled();
        doReturn(false).when(player).isInsideZone(any());
        doNothing().when(player).setLastServerPosition(anyInt(), anyInt(), anyInt());
        doNothing().when(player).broadcastMoveToLocation(anyBoolean());
        WorldLoopExtension.runInPass(() -> Movement.bind(mock(MovementSystems.class)));
    }

    @AfterEach
    void unbind() {
        WorldLoopExtension.runInPass(() -> Movement.bind(null));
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
        verify(player).setLastServerPosition(100, 0, 0);
    }

    static Stream<Named<Consumer<Player>>> uncheckedWalks() {
        return Stream.of(
                Named.of("farther than a way is looked for", player -> player.moveToLocation(3_150, 0, 0, 0)),
                Named.of("as far as no way is looked for any more", player -> player.moveToLocation(3_100, 0, 0, 0)),
                Named.of("with the keys, let go on the way", player -> {
                    player.setCursorKeyMovement(true);
                    player.moveToLocation(1_100, 0, 0, 0);
                    player.setCursorKeyMovement(false);
                }));
    }

    /** Where no way was looked for at the start, the step is asked about: the step it takes, wherever it looks. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("uncheckedWalks")
    void updatePosition_shouldStopBeforeAWall_whereNoWayWasLookedFor(Consumer<Player> walk) {
        final AtomicBoolean open = new AtomicBoolean(true);
        final GeoEngine geo = mock(GeoEngine.class);
        when(geo.canMove(anyInt(), anyInt(), anyInt(), gt(200), eq(0), anyInt(), anyInt()))
                .thenAnswer(_ -> open.get());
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
        WorldLoopExtension.passAfter(Duration.ofMillis(100));
        return WorldLoopExtension.callInPass(player::updatePosition);
    }

    @ParameterizedTest(name = "to {0}, {1} away, the ground at {2}: a fall {3}")
    @CsvSource({"-400, 200, -400, true", "-400, 200, 0, false", "-400, 300, -400, false", "-200, 200, -200, false"})
    void isFall_shouldBelieveTheGround_notTheGoal(int z, double away, int ground, boolean fall) {
        final GeoEngine geo = mock(GeoEngine.class);
        when(geo.height(anyInt(), anyInt(), anyInt())).thenReturn(ground);

        final boolean actual = WorldLoopExtension.callInPass(() -> {
            Geo.bind(geo, null);
            try {
                return Routes.isFall(0, 0, 0, z, away);
            } finally {
                Geo.bind(null, null);
            }
        });

        assertThat(actual).isEqualTo(fall);
    }
}
