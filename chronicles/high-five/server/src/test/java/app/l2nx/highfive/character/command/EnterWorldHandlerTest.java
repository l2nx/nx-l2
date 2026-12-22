/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.view.ServerClosed;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.PlayerWorldEntry;
import app.l2nx.highfive.managers.PunishmentManager;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.session.GameContexts;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class EnterWorldHandlerTest {
    private final EnterWorldHandler handler = new EnterWorldHandler();
    private final GameClient client = mock(GameClient.class);
    private final Player player = mock(Player.class);
    private static final Inet4Address ZERO = (Inet4Address) InetAddress.ofLiteral("0.0.0.0");
    private final EnterWorld command = new EnterWorld(List.of(ZERO));
    private final PunishmentManager punishments = mock(PunishmentManager.class);
    private MockedStatic<PunishmentManager> managers;

    @BeforeEach
    void bindPunishments() {
        when(player.getClient()).thenReturn(client);
        managers = mockStatic(PunishmentManager.class);
        managers.when(PunishmentManager::getInstance).thenReturn(punishments);
    }

    @AfterEach
    void closeStatics() {
        managers.close();
    }

    @Nested
    class Context {
        @Test
        void context_shouldBeASelectedCharacter() {
            assertThat(handler.context()).isSameAs(GameContexts.CHARACTER);
        }
    }

    @Nested
    class Handle {
        @Test
        void handle_shouldEnterThePlayer() {

            try (MockedStatic<PlayerWorldEntry> entry = mockStatic(PlayerWorldEntry.class)) {
                handler.handle(player, command);

                entry.verify(() -> PlayerWorldEntry.enter(player, command.route()));
            }
            verify(client, never()).closeNow();
        }

        @Test
        void handle_shouldEnterNobody_whoWasBannedSinceTheSelection() {
            final ClientPort port = mock(ClientPort.class);
            when(client.port()).thenReturn(port);
            when(punishments.isBanned(client, player.getObjectId())).thenReturn(true);

            try (MockedStatic<PlayerWorldEntry> entry = mockStatic(PlayerWorldEntry.class)) {
                handler.handle(player, command);

                entry.verifyNoInteractions();
            }
            verify(port).emitAndClose(ServerClosed.INSTANCE);
        }

        @Test
        void handle_shouldCloseAndRethrow_whenEnteringFails() {
            final IllegalStateException failure = new IllegalStateException("broken");

            try (MockedStatic<PlayerWorldEntry> entry = mockStatic(PlayerWorldEntry.class)) {
                entry.when(() -> PlayerWorldEntry.enter(player, command.route()))
                        .thenThrow(failure);

                assertThatThrownBy(() -> handler.handle(player, command)).isSameAs(failure);
            }

            verify(client).closeNow();
        }
    }
}
