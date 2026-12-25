/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.OfflinePlays;
import app.l2nx.highfive.entity.ClientView;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.appearance.PlayerAppearance;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class PlayerPortTest {
    private final Player player = mock(Player.class, CALLS_REAL_METHODS);
    private final GameClient client = mock(GameClient.class);
    private final ClientPort port = mock(ClientPort.class);

    @Nested
    class GetPort {
        @Test
        void getPort_shouldBeTheClientPort() {
            when(client.port()).thenReturn(port);

            final ClientPort actual = WorldLoopExtension.callInPass(() -> {
                player.setClient(client);
                return player.getPort();
            });

            assertThat(actual).isSameAs(port);
        }

        @Test
        void getPort_shouldBeDetached_whenThePlayerHasNoClient() {
            final ClientPort actual = WorldLoopExtension.callInPass(() -> {
                player.setClient(null);
                return player.getPort();
            });

            assertThat(actual).isSameAs(ClientPort.DETACHED);
        }

        @Test
        void getPort_shouldBeDetached_whenTheClientIsDetached() {
            when(client.isDetached()).thenReturn(true);

            final ClientPort actual = WorldLoopExtension.callInPass(() -> {
                player.setClient(client);
                return player.getPort();
            });

            assertThat(actual).isSameAs(ClientPort.DETACHED);
        }
    }

    @Nested
    class StartOfflinePlay {
        /** In a crowd it stands in thousands of lists: to leave all of them at once holds the world. */
        @Test
        void startOfflinePlay_shouldLeaveTheListsOfItsViewersInTurns() {
            final ClientView view = mock(ClientView.class);
            ReflectionTestUtils.setField(player, "clientView", view);
            when(client.port()).thenReturn(port);
            doNothing().when(player).broadcastUserInfo();
            doReturn(mock(PlayerAppearance.class)).when(player).getAppearance();

            WorldLoopExtension.runInPass(() -> {
                player.setClient(client);
                OfflinePlays.leave(player);
            });

            final InOrder inOrder = inOrder(client, view);
            inOrder.verify(client).setDetached(true);
            inOrder.verify(view).close();
            verify(view, never()).clear();
        }
    }

    @Nested
    class SetParty {
        @Test
        void setParty_shouldUpdateWhoSeesTheTrapsOfTheParty() {
            final Trap trap = mock(Trap.class);

            try (MockedStatic<World> world = mockStatic(World.class)) {
                WorldLoopExtension.runInPass(() -> {
                    player.setTrap(trap);
                    player.setParty(mock(Party.class));
                });

                world.verify(() -> World.updateVisibility(player));
                world.verify(() -> World.updateVisibility(trap));
            }
        }

        /** In a crowd that asks thousands of viewers who forget the player right after. */
        @Test
        void setParty_shouldAskNobodyWhoSeesThePlayer_whenItLeavesTheGame() {
            final Trap trap = mock(Trap.class);

            try (MockedStatic<World> world = mockStatic(World.class)) {
                WorldLoopExtension.runInPass(() -> {
                    player.setTrap(trap);
                    ReflectionTestUtils.setField(player, "leftWorldAt", 1L);
                    player.setParty(null);
                });

                world.verify(() -> World.updateVisibility(player), never());
                world.verify(() -> World.updateVisibility(trap));
            }
        }
    }
}
