/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.scripts.handlers.chat.commands.admin;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.data.sql.CharInfoTable;
import app.l2nx.highfive.entity.Location;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.managers.AdminCharacterManager;
import app.l2nx.highfive.managers.InstanceManager;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class AdminTeleportTest {
    private static final String NAME = "Called";
    private static final int HANDLE = 0x7ffe_2001;

    /** It would come back into the instance it has left the game in, and not to who called it. */
    @Test
    void recall_shouldHaveTheInstanceForgetThePlayer_whoIsAway() {
        final AdminCharacterManager characters = mock(AdminCharacterManager.class);
        when(characters.moveCharacter(eq(NAME), anyInt(), anyInt(), anyInt(), any()))
                .thenReturn(true);
        final CharInfoTable names = mock(CharInfoTable.class);
        when(names.getIdByName(NAME)).thenReturn(HANDLE);
        final InstanceManager instances = mock(InstanceManager.class);

        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<AdminCharacterManager> manager = mockStatic(AdminCharacterManager.class);
                    MockedStatic<CharInfoTable> table = mockStatic(CharInfoTable.class);
                    MockedStatic<InstanceManager> instanceManager = mockStatic(InstanceManager.class);
                    MockedStatic<World> world = mockStatic(World.class)) {
                manager.when(AdminCharacterManager::getInstance).thenReturn(characters);
                table.when(CharInfoTable::getInstance).thenReturn(names);
                instanceManager.when(InstanceManager::getInstance).thenReturn(instances);

                ReflectionTestUtils.invokeMethod(
                        new AdminTeleport(), "recall", (Object) null, new Location(1, 2, 3), NAME);
            }
        });

        verify(characters).moveCharacter(eq(NAME), eq(1), eq(2), eq(3), any());
        verify(instances).forgetPlayer(HANDLE);
    }
}
