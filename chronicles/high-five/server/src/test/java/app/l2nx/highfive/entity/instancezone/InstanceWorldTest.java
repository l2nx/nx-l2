/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.instancezone;

import static app.l2nx.highfive.entity.WorldTestObjects.player;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Npc;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.instance.Monster;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.message.view.MessageShown;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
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
class InstanceWorldTest {
    private static final int INSTANCE_ID = 300_002;

    private final Instance instance = new Instance(INSTANCE_ID);
    private final InstanceWorld world = new InstanceWorld();

    @BeforeEach
    void bindInstance() {
        WorldLoopExtension.runInPass(() -> world.setInstance(instance));
    }

    private static Npc npc(int npcId, double hp) {
        final Npc npc = mock(Npc.class);
        when(npc.getId()).thenReturn(npcId);
        when(npc.getCurrentHp()).thenReturn(hp);
        return npc;
    }

    @Nested
    class Allowed {
        @Test
        void getAllowed_shouldListOnlinePlayersInAllowOrder() {
            final Player first = player(0x7ffe_2001);
            final Player second = player(0x7ffe_2002);
            final Player offline = player(0x7ffe_2003);

            final List<Player> actual = WorldLoopExtension.callInPass(() -> {
                World.addObject(first);
                World.addObject(second);
                try {
                    world.addAllowed(second);
                    world.addAllowed(offline);
                    world.addAllowed(first);
                    world.addAllowed(second);
                    return world.getAllowed();
                } finally {
                    World.removeObject(first);
                    World.removeObject(second);
                }
            });

            assertThat(actual).containsExactly(second, first);
        }

        @Test
        void removeAllowed_shouldForbidTheEntry() {
            final Player allowed = player(0x7ffe_2011);
            final Player removed = player(0x7ffe_2012);

            final List<Boolean> actual = WorldLoopExtension.callInPass(() -> {
                world.addAllowed(allowed);
                world.addAllowed(removed);
                world.removeAllowed(removed);
                return List.of(world.isAllowed(allowed), world.isAllowed(removed));
            });

            assertThat(actual).containsExactly(true, false);
        }
    }

    @Nested
    class ForgetPlayer {
        @Test
        void forgetPlayer_shouldKeepNoPlaceForWhoLeavesTheGame() {
            final Player player = player(0x7ffe_2015);
            when(player.getInstanceId()).thenReturn(INSTANCE_ID);
            final InstanceManager instances = mock(InstanceManager.class);
            when(instances.getInstance(INSTANCE_ID)).thenReturn(instance);

            try (MockedStatic<InstanceManager> manager = mockStatic(InstanceManager.class)) {
                manager.when(InstanceManager::getInstance).thenReturn(instances);
                WorldLoopExtension.runInPass(() -> {
                    instance.addPlayer(player.getObjectId());
                    world.forgetPlayer(player);
                    InstancePlaces.leave(player, new Location(1, 2, 3));
                });
            }

            assertThat(WorldLoopExtension.callInPass(() -> instance.containsPlayer(player.getObjectId())))
                    .isFalse();
        }
    }

    @Nested
    class Tell {
        @Test
        void tell_shouldReachEverybodyInside() {
            final Player first = player(0x7ffe_2021);
            final Player second = player(0x7ffe_2022);
            final Player outside = player(0x7ffe_2023);
            when(first.getInstanceId()).thenReturn(INSTANCE_ID);
            when(second.getInstanceId()).thenReturn(INSTANCE_ID);
            final Set<Player> told = new HashSet<>();
            for (Player player : List.of(first, second, outside)) {
                final ClientPort port = mock(ClientPort.class);
                when(player.getPort()).thenReturn(port);
                doAnswer(_ -> told.add(player)).when(port).emitShared(any());
            }

            WorldLoopExtension.runInPass(() -> {
                for (Player player : List.of(first, second, outside)) {
                    World.addObject(player);
                    instance.addPlayer(player.getObjectId());
                }
                try {
                    world.tell(MessageShown.of(MessageKey.YOUR_CLAN_S_LEVEL_HAS_INCREASED));
                } finally {
                    List.of(first, second, outside).forEach(World::removeObject);
                }
            });

            assertThat(told).containsExactlyInAnyOrder(first, second);
        }
    }

    @Nested
    class Npcs {
        @Test
        void getNpcs_shouldFilterTheInstanceNpcsInSpawnOrder() {
            final Npc alive = npc(7, 100);
            final Npc dead = npc(7, 0);
            final Npc other = npc(8, 100);
            final Monster monster = mock(Monster.class);
            when(monster.getId()).thenReturn(8);
            when(monster.getCurrentHp()).thenReturn(100.0);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                List.of(alive, dead, other, monster).forEach(instance::addNpc);
                return List.of(
                        world.getNpcs(7),
                        world.getAliveNpcs(7),
                        world.getAliveNpcs(),
                        world.getNpcs(Monster.class),
                        world.getAliveNpcs(Monster.class, 7),
                        world.getNpc(8));
            });

            assertThat(actual)
                    .containsExactly(
                            List.of(alive, dead),
                            List.of(alive),
                            List.of(alive, other, monster),
                            List.of(monster),
                            List.of(),
                            other);
        }
    }

    @Nested
    class EmptyIds {
        @Test
        void getNpcs_shouldMatchNothing_whenTheIdArrayIsEmpty() {
            final Npc npc = npc(7, 100);

            final List<Object> actual = WorldLoopExtension.callInPass(() -> {
                instance.addNpc(npc);
                return List.of(
                        world.getNpcs(new int[0]),
                        world.getAliveNpcs(new int[0]),
                        world.getNpcs(Npc.class, new int[0]),
                        world.getAliveNpcs(Npc.class, new int[0]),
                        world.getNpcs(Npc.class),
                        world.getAliveNpcs(Npc.class),
                        world.getAliveNpcs());
            });

            assertThat(actual)
                    .containsExactly(
                            List.of(), List.of(), List.of(), List.of(), List.of(npc), List.of(npc), List.of(npc));
        }
    }

    @Nested
    class CloseIn {
        private final InstanceManager manager = mock(InstanceManager.class);
        private final Player inside = player(0x7ffe_2031);

        @Test
        void closeIn_shouldClose_whenItsTimeIsUp() {
            somebodyComesIn();
            WorldLoopExtension.runInPass(() -> world.closeIn(Duration.ofMinutes(1)));

            pass(60);
            verify(manager, never()).destroyInstance(INSTANCE_ID);
            pass(1);

            verify(manager).destroyInstance(INSTANCE_ID);
        }

        @Test
        void closeIn_shouldClose_withTheLastWhoLeaves() {
            somebodyComesIn();
            WorldLoopExtension.runInPass(() -> world.closeIn(Duration.ofMinutes(1)));
            pass(10);

            WorldLoopExtension.runInPass(() -> instance.removePlayer(inside.getObjectId()));
            pass(1);

            verify(manager).destroyInstance(INSTANCE_ID);
        }

        private void somebodyComesIn() {
            WorldLoopExtension.runInPass(() -> instance.addPlayer(inside.getObjectId()));
        }

        private void pass(int seconds) {
            try (MockedStatic<InstanceManager> managers = mockStatic(InstanceManager.class)) {
                managers.when(InstanceManager::getInstance).thenReturn(manager);
                for (int i = 0; i < seconds * 2; i++) {
                    WorldLoopExtension.passAfter(Duration.ofMillis(500));
                }
            }
        }
    }
}
