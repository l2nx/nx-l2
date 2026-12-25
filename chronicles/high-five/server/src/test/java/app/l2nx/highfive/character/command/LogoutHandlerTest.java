/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.action.view.ActionCancelled;
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.view.WorldLeft;
import app.l2nx.highfive.clock.ClockBridgeExtension;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.network.Disconnection;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.npcservice.RefusalLog;
import app.l2nx.highfive.partition.BusyMassWork;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.logging.RecordedLogs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.InOrder;
import org.mockito.MockedStatic;

@ExtendWith({ClockBridgeExtension.class, WorldLoopExtension.class})
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(ClockBridgeExtension.LOCK)
@ResourceLock(WorldLoopExtension.LOCK)
class LogoutHandlerTest {
    private final CharacterService characters = mock(CharacterService.class);
    private final GameClient client = mock(GameClient.class);
    private final Player player = mock(Player.class);
    private final ClientPort port = mock(ClientPort.class);
    private final Disconnection disconnection = mock(Disconnection.class);
    private final LogoutHandler handler = new LogoutHandler(characters);

    @BeforeEach
    void setUp() {
        when(client.getPlayer()).thenReturn(player);
        when(player.getPort()).thenReturn(port);
        when(player.hasEnteredWorld()).thenReturn(true);
        when(player.canLogout()).thenReturn(true);
    }

    @Test
    void context_shouldBeAnAccountWithOrWithoutACharacter() {
        assertThat(handler.context()).isSameAs(GameContexts.ACCOUNT);
    }

    @Test
    void handle_shouldSaveTheCharacterAndAnswerBeforeTheClose() {
        handle();

        final InOrder order = inOrder(characters, disconnection);
        order.verify(characters).endActivities(player);
        order.verify(characters).enteredOfflineMode(player);
        order.verify(disconnection).storeAndCloseWith(WorldLeft.INSTANCE);
    }

    @Test
    void handle_shouldCloseTheConnection_whenNoCharacterIsSelected() {
        when(client.getPlayer()).thenReturn(null);

        handle();

        verify(client).disconnect();
        verifyNoInteractions(characters, disconnection);
    }

    @Test
    void handle_shouldRefuse_whenTheCharacterIsStillEntering() {
        when(player.hasEnteredWorld()).thenReturn(false);

        // At once, whatever waits: the entry asked for right behind it would overtake the request.
        try (RecordedLogs logs = RecordedLogs.of(RefusalLog.class);
                BusyMassWork _ = new BusyMassWork()) {
            handle();

            assertThat(logs.events())
                    .singleElement()
                    .satisfies(line -> assertThat(line.getFormattedMessage()).contains("STILL_ENTERS"));
            verify(port).emit(ActionCancelled.INSTANCE);
        }
        verifyNoInteractions(characters, disconnection);
    }

    @Test
    void handle_shouldRefuse_whenTheCharacterMayNotLeave() {
        when(player.canLogout()).thenReturn(false);

        handle();

        verify(port).emit(ActionCancelled.INSTANCE);
        verifyNoInteractions(characters, disconnection);
    }

    @Test
    void handle_shouldLeaveTheCharacterInTheWorld_whenItTradesOffline() {
        when(characters.enteredOfflineMode(player)).thenReturn(true);

        handle();

        verifyNoInteractions(disconnection);
    }

    private void handle() {
        try (MockedStatic<Disconnection> disconnections = mockStatic(Disconnection.class)) {
            disconnections.when(() -> Disconnection.of(client, player)).thenReturn(disconnection);
            WorldLoopExtension.runInPass(() -> handler.handle(client, Logout.INSTANCE));
        }
    }
}
