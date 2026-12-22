/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ScriptManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.question.Questions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminCommandHandlerTest {
    @ParameterizedTest(name = "in the world {0}, a game master {1}, may use the command {2}")
    @CsvSource({"true, true, true, 1", "false, true, true, 0", "true, false, true, 0", "true, true, false, 0"})
    void onCommand_shouldAskForTheRightAgain_whenTheQueuedCommandRuns(
            boolean online, boolean gameMaster, boolean allowed, int runs) {
        final Player player = mock(Player.class);
        when(player.isOnline()).thenReturn(true);
        when(player.isGM()).thenReturn(true);
        final IAdminCommandHandler snoop = mock(IAdminCommandHandler.class);
        when(snoop.getCommandList()).thenReturn(new String[] {"admin_snoop"});
        final AdminData rights = mock(AdminData.class);
        when(rights.hasAccess("admin_snoop", player.getAccessLevel())).thenReturn(true);

        try (MockedStatic<AdminData> data = mockStatic(AdminData.class);
                MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class)) {
            data.when(AdminData::getInstance).thenReturn(rights);
            scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
            WorldLoopExtension.runInPass(() -> {
                final AdminCommandHandler commands = new AdminCommandHandler();
                commands.registerHandler(snoop);
                commands.onCommand(player, "admin_snoop Bob", false);
                when(player.isOnline()).thenReturn(online);
                when(player.isGM()).thenReturn(gameMaster);
                when(rights.hasAccess("admin_snoop", player.getAccessLevel())).thenReturn(allowed);
            });
            WorldLoopExtension.runInPass(() -> {});
        }

        verify(snoop, times(runs)).onCommand("admin_snoop Bob", player);
    }

    @Test
    void onCommand_shouldRunOnceAndOnlyAfterAYes_whenTheCommandNeedsConfirmation() {
        final Player player = mock(Player.class);
        when(player.isGM()).thenReturn(true);
        when(player.isOnline()).thenReturn(true);
        final IAdminCommandHandler delete = mock(IAdminCommandHandler.class);
        when(delete.getCommandList()).thenReturn(new String[] {"admin_delete"});
        final AdminData rights = mock(AdminData.class);
        when(rights.hasAccess("admin_delete", player.getAccessLevel())).thenReturn(true);
        when(rights.requireConfirm("admin_delete")).thenReturn(true);

        try (MockedStatic<AdminData> data = mockStatic(AdminData.class);
                MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class)) {
            data.when(AdminData::getInstance).thenReturn(rights);
            scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
            WorldLoopExtension.runInPass(() -> {
                final AdminCommandHandler commands = new AdminCommandHandler();
                commands.registerHandler(delete);
                commands.onCommand(player, "admin_delete 5", true);
            });
            WorldLoopExtension.runInPass(() -> {});
            verify(delete, never()).onCommand(any(), any());

            for (int i = 0; i < 2; i++) {
                WorldLoopExtension.runInPass(() -> Questions.answer(player, 1, true));
            }
            WorldLoopExtension.runInPass(() -> {});
        }

        verify(delete).onCommand("admin_delete 5", player);
    }
}
