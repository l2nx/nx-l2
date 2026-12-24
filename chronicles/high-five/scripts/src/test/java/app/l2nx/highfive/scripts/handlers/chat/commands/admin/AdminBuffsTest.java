/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.item.instance.GroundItem;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminBuffsTest {
    private final Player admin = mock(Player.class);

    @Nested
    class OnCommand {
        /** An item on the ground answers the question for its creature with null. */
        @ParameterizedTest(name = "{0}, something lies there: {1}")
        @CsvSource({
            "admin_viewskilleffects 7 1 1, true",
            "admin_viewskilleffects_ps 7 1 1, true",
            "admin_viewskilleffects 7 1 1, false",
            "admin_viewblockedeffects 7, true",
            "admin_viewblockedeffects 7, false",
            "admin_stopbuff 7 1, true",
            "admin_stopbuff 7 1, false",
            "admin_stopallbuffs 7, true",
            "admin_stopallbuffs 7, false"
        })
        void onCommand_shouldSayThatNobodyIsThere_whenTheIdIsOfNoCreature(String command, boolean lies) {
            final GroundItem item = lies ? mock(GroundItem.class) : null;

            WorldLoopExtension.runInPass(() -> {
                try (MockedStatic<World> world = mockStatic(World.class)) {
                    world.when(() -> World.findObject(7)).thenReturn(item);
                    new AdminBuffs().onCommand(command, admin);
                }
            });

            verify(admin).sendSysMessage("Target with object id 7 not found.");
            verifyNoMoreInteractions(admin);
        }
    }
}
