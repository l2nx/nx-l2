/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.handler;

import static org.assertj.core.api.Assertions.assertThat;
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
import app.l2nx.logging.RecordedLogs;
import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.Set;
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

    /** The holdings of the player are played in the scenes of the server; here only whether a line is written at all. */
    @ParameterizedTest(name = "a marked command {0}, a right to it {1}: {2} lines")
    @CsvSource({"true, true, 1", "true, false, 1", "false, true, 0", "false, false, 0"})
    void onCommand_shouldWriteALine_forEveryCommandThatMovesValues_alsoARefusedOne(
            boolean marked, boolean allowed, int lines) {
        final Player player = mock(Player.class);
        when(player.isGM()).thenReturn(true);
        when(player.isOnline()).thenReturn(true);
        final IAdminCommandHandler gift = mock(IAdminCommandHandler.class);
        when(gift.getCommandList()).thenReturn(new String[] {"admin_gift"});
        when(gift.valueCommands()).thenReturn(marked ? Set.of("admin_gift") : Set.of());
        final AdminData rights = mock(AdminData.class);
        when(rights.hasAccess("admin_gift", player.getAccessLevel())).thenReturn(allowed);

        try (RecordedLogs logs = RecordedLogs.of("gmvalues");
                MockedStatic<AdminData> data = mockStatic(AdminData.class);
                MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class)) {
            data.when(AdminData::getInstance).thenReturn(rights);
            scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
            WorldLoopExtension.runInPass(() -> {
                final AdminCommandHandler commands = new AdminCommandHandler();
                commands.registerHandler(gift);
                commands.onCommand(player, "admin_gift 57 1", false);
            });
            WorldLoopExtension.runInPass(() -> {});

            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .filteredOn(line -> line.contains("admin_gift 57 1"))
                    .hasSize(lines)
                    .allMatch(line -> line.endsWith(allowed ? "nothing changed" : "refused: no right to it"));
        }
    }

    @Test
    void onCommand_shouldWriteThatItIsRefused_whenTheRightIsGoneBeforeTheCommandRuns() {
        final Player player = mock(Player.class);
        when(player.isGM()).thenReturn(true);
        when(player.isOnline()).thenReturn(true);
        final IAdminCommandHandler gift = mock(IAdminCommandHandler.class);
        when(gift.getCommandList()).thenReturn(new String[] {"admin_gift"});
        when(gift.valueCommands()).thenReturn(Set.of("admin_gift"));
        final AdminData rights = mock(AdminData.class);
        when(rights.hasAccess("admin_gift", player.getAccessLevel())).thenReturn(true, false);

        try (RecordedLogs logs = RecordedLogs.of("gmvalues");
                MockedStatic<AdminData> data = mockStatic(AdminData.class);
                MockedStatic<ScriptManager> scripts = mockStatic(ScriptManager.class)) {
            data.when(AdminData::getInstance).thenReturn(rights);
            scripts.when(ScriptManager::getInstance).thenReturn(mock(ScriptManager.class));
            WorldLoopExtension.runInPass(() -> {
                final AdminCommandHandler commands = new AdminCommandHandler();
                commands.registerHandler(gift);
                commands.onCommand(player, "admin_gift 57 1", false);
            });
            WorldLoopExtension.runInPass(() -> {});

            assertThat(logs.events())
                    .extracting(ILoggingEvent::getFormattedMessage)
                    .singleElement()
                    .satisfies(line -> assertThat(line).endsWith("refused: no right to it"));
        }
        verify(gift, never()).onCommand(any(), any());
    }
}
