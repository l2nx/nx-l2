/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.geo.GeoPoint;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.WorldRegion;
import app.l2nx.highfive.entity.actor.stat.PlayerStat;
import app.l2nx.highfive.movement.Movement;
import app.l2nx.highfive.movement.model.WalkAllowance;
import app.l2nx.highfive.movement.system.MovementSystems;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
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
        doReturn(mock(WorldRegion.class)).when(player).getWorldRegion();
        doReturn(100).when(player).getX();
        doReturn(0).when(player).getY();
        doReturn(0).when(player).getZ();
        doReturn(false).when(player).isMovementDisabled();
        doReturn(false).when(player).isInsideZone(any());
        doNothing().when(player).setLastServerPosition(anyInt(), anyInt(), anyInt());
        doNothing().when(player).broadcastMoveToLocation(anyBoolean());
        doNothing().when(player).setHeading(anyInt());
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
}
