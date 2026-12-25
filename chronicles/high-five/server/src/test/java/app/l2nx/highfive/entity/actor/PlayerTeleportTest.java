/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.mechanics.skill.Skill;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerTeleportTest {
    private static final int LOWEST_FLIGHT = -1_005;

    private final Player player = mock(Player.class, CALLS_REAL_METHODS);

    @BeforeEach
    void setUp() {
        doNothing().when(player).teleToLocation(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt());
    }

    @Test
    void teleToLocation_shouldSendAFlyingMountOnce_toTheLowestHeightItFliesAt() {
        doReturn(true).when(player).isFlyingMounted();

        teleportTo(LOWEST_FLIGHT - 1);

        verifyTheOnlyTeleportIsTo(LOWEST_FLIGHT);
    }

    @Test
    void teleToLocation_shouldSendAFlyingMountWhereItIsAskedTo_whenThatIsHighEnough() {
        doReturn(true).when(player).isFlyingMounted();

        teleportTo(LOWEST_FLIGHT);

        verifyTheOnlyTeleportIsTo(LOWEST_FLIGHT);
    }

    @Test
    void teleToLocation_shouldSendAWalkerBelowThatHeight() {
        doReturn(false).when(player).isFlyingMounted();

        teleportTo(-3_500);

        verifyTheOnlyTeleportIsTo(-3_500);
    }

    @Test
    void cast_shouldBeRefused_whileTheClientLoadsThePlace() {
        doReturn(true).when(player).isTeleporting();
        doNothing().when(player).tell(ActionCancelled.INSTANCE);

        assertThat(WorldLoopExtension.callInPass(() -> player.checkDoCastConditions(mock(Skill.class))))
                .isFalse();

        verify(player).tell(ActionCancelled.INSTANCE);
    }

    private void teleportTo(int z) {
        WorldLoopExtension.runInPass(() -> player.teleToLocation(new Location(10, 20, z), false));
    }

    private void verifyTheOnlyTeleportIsTo(int z) {
        verify(player, times(1)).teleToLocation(anyInt(), anyInt(), anyInt(), anyInt(), anyInt(), anyInt());
        verify(player).teleToLocation(10, 20, z, 0, 0, 0);
    }
}
