/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.spawns.AutoSpawnHandler;
import app.l2nx.highfive.mechanics.sevensigns.SevenSigns;
import app.l2nx.highfive.message.MessageKey;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminMammonTest {
    @Test
    void onCommand_shouldActOnThePeriodOfToday_whenItHasChangedSinceTheStart() {
        final Player admin = mock(Player.class);
        final SevenSigns sevenSigns = mock(SevenSigns.class);
        final AutoSpawnHandler spawns = mock(AutoSpawnHandler.class);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<SevenSigns> periods = mockStatic(SevenSigns.class);
                    MockedStatic<AutoSpawnHandler> handlers = mockStatic(AutoSpawnHandler.class)) {
                periods.when(SevenSigns::getInstance).thenReturn(sevenSigns);
                handlers.when(AutoSpawnHandler::getInstance).thenReturn(spawns);
                final AdminMammon command = new AdminMammon();
                command.onCommand("admin_mammon_find", admin);
                when(sevenSigns.isSealValidationPeriod()).thenReturn(true);
                command.onCommand("admin_mammon_find", admin);
            }
        });

        verify(admin).tell(MessageKey.THE_SSQ_COMPETITION_PERIOD_IS_UNDERWAY);
        verify(admin).sendSysMessage("Blacksmith of Mammon isn't registered for spawn.");
    }
}
