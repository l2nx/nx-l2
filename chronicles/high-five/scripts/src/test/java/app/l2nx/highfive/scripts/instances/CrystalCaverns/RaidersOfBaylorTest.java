/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.CrystalCaverns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

/** Between the question to the oracle and the fight half a minute passes. */
@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class RaidersOfBaylorTest {
    private static final int INSTANCE = 300_010;

    private static Player player(int handle, int instance) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getInstanceId()).thenReturn(instance);
        return player;
    }

    @Test
    void getRaiders_shouldBeThoseStillInside_whenOneLeftTheGameAndOneTheInstance() {
        final Player stays = player(1, INSTANCE);
        final Player isGone = player(2, INSTANCE);
        final Player isOutside = player(3, 0);

        try (MockedStatic<World> world = mockStatic(World.class)) {
            world.when(() -> World.getPlayer(1)).thenReturn(stays);
            world.when(() -> World.getPlayer(3)).thenReturn(isOutside);

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                final CrystalCaverns.CCWorld run = new CrystalCaverns.CCWorld(0L);
                run.setInstance(new Instance(INSTANCE));
                List.of(stays, isGone, isOutside).forEach(run::addRaiders);
                return run.getRaiders();
            });

            assertThat(actual).containsExactly(stays);
        }
    }
}
