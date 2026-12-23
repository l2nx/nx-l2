/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.chat.command;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.IUserCommandHandler;
import app.l2nx.highfive.handler.UserCommandHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class RunUserCommandHandlerTest {
    private static final int UNSTUCK = 52;

    private final Player player = mock(Player.class);
    private final UserCommandHandler commands = mock(UserCommandHandler.class);
    private MockedStatic<UserCommandHandler> registry;

    @BeforeEach
    void bind() {
        registry = mockStatic(UserCommandHandler.class);
        registry.when(UserCommandHandler::getInstance).thenReturn(commands);
    }

    @AfterEach
    void release() {
        registry.close();
    }

    @Test
    void handle_shouldRunTheCommandOfTheNumber() {
        final IUserCommandHandler unstuck = mock(IUserCommandHandler.class);
        when(commands.getHandler(UNSTUCK)).thenReturn(unstuck);

        new RunUserCommandHandler().handle(player, new RunUserCommand(UNSTUCK));

        verify(unstuck).onCommand(UNSTUCK, player);
    }

    @Test
    void handle_shouldDoNothing_whenTheServerHasNoSuchCommand() {
        assertThatCode(() -> new RunUserCommandHandler().handle(player, new RunUserCommand(1_000)))
                .doesNotThrowAnyException();
    }
}
