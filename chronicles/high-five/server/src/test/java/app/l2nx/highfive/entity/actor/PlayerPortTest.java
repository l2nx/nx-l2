/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.entity.actor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.instance.Trap;
import app.l2nx.highfive.entity.groups.Party;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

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
    }

    @Nested
    class ViewerPorts {
        @ParameterizedTest(name = "includeSelf {0}")
        @ValueSource(booleans = {true, false})
        void viewerPorts_shouldBeThePortsOfThePlayersWhoSeeIt(boolean includeSelf) {
            when(client.port()).thenReturn(port);
            final Player watching = observer();
            doAnswer(invocation -> {
                        invocation.<Consumer<Player>>getArgument(0).accept(watching);
                        return null;
                    })
                    .when(player)
                    .forEachViewer(any());

            final List<ClientPort> actual = WorldLoopExtension.callInPass(() -> {
                player.setClient(client);
                return player.viewerPorts(includeSelf);
            });

            assertThat(actual).isEqualTo(includeSelf ? List.of(port, watching.getPort()) : List.of(watching.getPort()));
        }

        private static Player observer() {
            final Player observer = mock(Player.class);
            when(observer.getPort()).thenReturn(mock(ClientPort.class));
            return observer;
        }
    }
}
