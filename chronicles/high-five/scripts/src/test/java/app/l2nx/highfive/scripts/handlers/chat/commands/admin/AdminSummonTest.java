/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.handler.AdminCommandHandler;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

class AdminSummonTest {
    private final Player master = mock(Player.class);
    private final AdminCommandHandler commands = mock(AdminCommandHandler.class);

    private boolean summon(String arguments) {
        try (MockedStatic<AdminCommandHandler> handlers = mockStatic(AdminCommandHandler.class)) {
            handlers.when(AdminCommandHandler::getInstance).thenReturn(commands);
            return new AdminSummon().onCommand("admin_summon " + arguments, master);
        }
    }

    @Nested
    class OnCommand {
        @ParameterizedTest
        @ValueSource(strings = {"1020001 0", "1020001 -1", "57 0", "57 -1", "0", "-1"})
        void onCommand_shouldAnswerWithTheUsageAlone_whenTheNumberOrTheCountIsBelowOne(String arguments) {
            final boolean done = summon(arguments);

            assertThat(done).isFalse();
            verify(master).sendSysMessage("Usage: //summon <id> [count]");
            verifyNoMoreInteractions(master);
            verifyNoInteractions(commands);
        }

        @ParameterizedTest
        @CsvSource({
            "1020001 2, admin_spawn_once 20001 2",
            "57 2, admin_create_item 57 2",
            "' 57', admin_create_item 57 1",
            "57  2, admin_create_item 57 2",
            "1000000, admin_spawn_once 0 1"
        })
        void onCommand_shouldCallTheCommandOfTheNpcOrTheItem(String arguments, String expected) {
            final boolean done = summon(arguments);

            assertThat(done).isTrue();
            verify(commands).onCommand(master, expected, true);
        }
    }
}
