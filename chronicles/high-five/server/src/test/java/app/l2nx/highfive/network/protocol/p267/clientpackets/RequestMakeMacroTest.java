/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.entity.actor.holders.player.MacroList;
import app.l2nx.highfive.partition.WorldLoopExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ExtendWith(WorldLoopExtension.class)
@Execution(ExecutionMode.SAME_THREAD)
@ResourceLock(WorldLoopExtension.LOCK)
class RequestMakeMacroTest {
    @ParameterizedTest(name = "name of {0}, acronym of {1}: {2}")
    @CsvSource({"32, 32, true", "33, 1, false", "1, 33, false"})
    void run_shouldStoreAMacro_onlyWithShortTexts(int name, int acronym, boolean stored) {
        final Player player = mock(Player.class);
        when(player.getMacros()).thenReturn(mock(MacroList.class));

        Packets.send(
                player,
                new RequestMakeMacro(),
                0,
                "n".repeat(name),
                "description",
                "a".repeat(acronym),
                (byte) 1,
                (byte) 0);

        verify(player, times(stored ? 1 : 0)).registerMacro(any());
    }
}
