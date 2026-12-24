/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.instances.IceQueensCastleBattle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.RecordingPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.instancezone.Instance;
import app.l2nx.highfive.entity.instancezone.InstanceWorld;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.view.FreyaHallShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class IceQueensCastleBattleTest {
    private static final int INSTANCE = 300_144;

    private final Map<Player, RecordingPort> ports = new HashMap<>();
    private final Player first = inside(268_200_001);
    private final Player second = inside(268_200_002);

    /** Shown by each player to those around, everybody would get it once from each of the others. */
    @Test
    void finish_shouldShowEverybodyInsideTheHallOnce() {
        final IceQueensCastleBattle script = mock(
                IceQueensCastleBattle.class,
                call -> call.getMethod().getName().equals("finishInstance") ? null : call.callRealMethod());
        final InstanceManager manager = mock(InstanceManager.class);
        final Npc controller = mock(Npc.class);

        try (MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class);
                MockedStatic<World> players = mockStatic(World.class)) {
            managers.when(InstanceManager::getInstance).thenReturn(manager);
            players.when(() -> World.getPlayer(first.getObjectId())).thenReturn(first);
            players.when(() -> World.getPlayer(second.getObjectId())).thenReturn(second);
            WorldLoopExtension.runInPass(() -> {
                final Instance instance = new Instance(INSTANCE);
                instance.addPlayer(first.getObjectId());
                instance.addPlayer(second.getObjectId());
                final InstanceWorld world = new InstanceWorld();
                world.setInstance(instance);
                world.setParameter("playersInside", List.of(first, second));
                when(manager.getWorld(controller)).thenReturn(world);

                script.onEvent("FINISH_WORLD", controller, null);
            });
        }

        assertThat(ports.get(first).events()).containsExactly(new FreyaHallShown(false));
        assertThat(ports.get(second).events()).containsExactly(new FreyaHallShown(false));
    }

    private Player inside(int handle) {
        final Player player = mock(Player.class);
        when(player.getObjectId()).thenReturn(handle);
        when(player.getInstanceId()).thenReturn(INSTANCE);
        final RecordingPort port = new RecordingPort();
        when(player.getPort()).thenReturn(port);
        ports.put(player, port);
        return player;
    }
}
