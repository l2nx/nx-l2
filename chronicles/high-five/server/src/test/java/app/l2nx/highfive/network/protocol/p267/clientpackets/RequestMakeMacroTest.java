/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.clientpackets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.SavedRows;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.partition.WorldLoopExtension;
import app.l2nx.highfive.shortcut.Macros;
import app.l2nx.highfive.shortcut.repository.CharacterMacroRepository;
import app.l2nx.highfive.shortcut.repository.MacroTable;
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
        when(player.getPort()).thenReturn(mock(ClientPort.class));
        final Macros macros = new Macros(new MacroTable(mock(CharacterMacroRepository.class)));
        WorldLoopExtension.runInPass(() -> macros.loaded(player, SavedRows.NONE));

        Packets.send(
                player,
                new RequestMakeMacro(),
                0,
                "n".repeat(name),
                "description",
                "a".repeat(acronym),
                (byte) 1,
                (byte) 0);

        assertThat(WorldLoopExtension.callInPass(() -> Macros.of(player))).hasSize(stored ? 1 : 0);
    }
}
