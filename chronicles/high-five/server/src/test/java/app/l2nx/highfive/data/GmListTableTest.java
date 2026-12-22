/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class GmListTableTest {
    private final GmListTable table = new GmListTable();
    private final Player shown = gameMaster("Shown");
    private final Player hidden = gameMaster("Hidden");

    @BeforeEach
    void enter() {
        WorldLoopExtension.runInPass(() -> {
            table.addGm(shown, false);
            table.addGm(hidden, true);
        });
    }

    @Test
    void getAllGmNames_shouldMarkTheHiddenOnes() {
        WorldLoopExtension.runInPass(() -> {
            assertThat(table.getAllGmNames(false)).containsExactly("Shown");
            assertThat(table.getAllGmNames(true)).containsExactly("Shown", "Hidden (invis)");
        });
    }

    @Test
    void broadcastMessageToGMs_shouldPassByWhoLostTheRight() {
        when(shown.isGM()).thenReturn(false);

        WorldLoopExtension.runInPass(() -> {
            table.broadcastMessageToGMs("staff only");
            assertThat(table.isGmOnline(false)).isFalse();
        });

        verify(shown, never()).sendMessage("staff only");
        verify(hidden).sendMessage("staff only");
    }

    @Test
    void addNewGm_shouldKeepAnEntryAndHideANewOne() {
        final Player promoted = gameMaster("Promoted");

        WorldLoopExtension.runInPass(() -> {
            table.addNewGm(shown);
            table.addNewGm(promoted);
            assertThat(table.getAllGms(false)).containsExactly(shown);
            assertThat(table.getAllGms(true)).containsExactly(shown, hidden, promoted);
        });
    }

    private static Player gameMaster(String name) {
        final Player player = mock(Player.class);
        when(player.getName()).thenReturn(name);
        when(player.isGM()).thenReturn(true);
        return player;
    }
}
