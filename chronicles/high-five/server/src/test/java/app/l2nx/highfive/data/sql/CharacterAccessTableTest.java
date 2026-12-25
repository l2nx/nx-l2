/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data.sql;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.boot.settings.ChangedSetting;
import app.l2nx.highfive.config.AdminSettings;
import app.l2nx.highfive.config.GameSettings;
import app.l2nx.highfive.data.holders.AccessLevel;
import app.l2nx.highfive.entity.World;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.mockito.MockedStatic;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
@ResourceLock("GameSettings.ADMIN")
class CharacterAccessTableTest {
    private final CharacterAccessTable table = new CharacterAccessTable(null, null, null);
    private final Player gameMaster = player(70);
    private final Player plain = player(0);
    private final ChangedSetting<AdminSettings> everybody = ChangedSetting.of(GameSettings.ADMIN);

    @AfterEach
    void restore() {
        everybody.close();
    }

    @Test
    void refreshOnline_shouldSetTheLevelAgain_onlyForWhoHasOne() {
        refreshOnline();

        verify(gameMaster).setAccessLevel(70);
        verify(plain, never()).setAccessLevel(anyInt());
    }

    @Test
    void refreshOnline_shouldMakeNobodyAMaster_whileEverybodyShowsAsOne() {
        everybody.to("rights-for-everybody=true");

        refreshOnline();

        verify(gameMaster, never()).setAccessLevel(anyInt());
    }

    private void refreshOnline() {
        WorldLoopExtension.runInPass(() -> {
            try (MockedStatic<World> world = mockStatic(World.class)) {
                world.when(World::getPlayers).thenReturn(List.of(gameMaster, plain));
                table.refreshOnline();
            }
        });
    }

    private static Player player(int level) {
        final Player player = mock(Player.class);
        final AccessLevel accessLevel = mock(AccessLevel.class);
        when(accessLevel.getLevel()).thenReturn(level);
        when(player.getAccessLevel()).thenReturn(accessLevel);
        return player;
    }
}
