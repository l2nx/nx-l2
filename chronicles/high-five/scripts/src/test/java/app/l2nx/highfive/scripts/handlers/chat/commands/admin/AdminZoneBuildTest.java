/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.data.xml.AdminData;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.managers.ZoneBuildManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.question.Questions;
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
class AdminZoneBuildTest {
    @ParameterizedTest(name = "game master {0}, has the right {1}: saved {2}")
    @CsvSource({"true, true, 1", "false, true, 0", "true, false, 0"})
    void answer_shouldSaveTheZone_onlyWhenTheRightIsStillThere(boolean gameMaster, boolean right, int saved) {
        final Player player = mock(Player.class);
        when(player.getPort()).thenReturn(ClientPort.DETACHED);
        when(player.isGM()).thenReturn(gameMaster);
        final AdminData rights = mock(AdminData.class);
        when(rights.hasAccess("admin_zone_build_save", player.getAccessLevel())).thenReturn(right);
        final ZoneBuildManager zones = mock(ZoneBuildManager.class);

        try (MockedStatic<AdminData> data = mockStatic(AdminData.class);
                MockedStatic<ZoneBuildManager> manager = mockStatic(ZoneBuildManager.class)) {
            data.when(AdminData::getInstance).thenReturn(rights);
            manager.when(ZoneBuildManager::getInstance).thenReturn(zones);
            WorldLoopExtension.runInPass(() -> new AdminZoneBuild().onCommand("admin_zone_build_save", player));
            WorldLoopExtension.runInPass(() -> Questions.answer(player, 1, true));
        }

        verify(zones, times(saved)).buildZone(player);
    }
}
