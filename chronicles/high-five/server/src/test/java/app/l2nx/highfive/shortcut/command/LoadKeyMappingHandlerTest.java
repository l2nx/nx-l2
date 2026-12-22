/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.shortcut.KeyMappings;
import app.l2nx.highfive.shortcut.view.KeyMappingLoaded;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class LoadKeyMappingHandlerTest {
    private final Player player = mock(Player.class);
    private final KeyMappings keyMappings = mock(KeyMappings.class);

    /** The client enters the world only after the answer. */
    @Test
    void load_shouldAnswer_whenNothingIsStored() {
        final ClientPort port = mock(ClientPort.class);
        when(player.getPort()).thenReturn(port);

        new LoadKeyMappingHandler(keyMappings).handle(player, new LoadKeyMapping("p557"));

        final ArgumentCaptor<KeyMappingLoaded> event = ArgumentCaptor.forClass(KeyMappingLoaded.class);
        verify(port).emit(event.capture());
        assertThat(event.getValue().mapping()).isNull();
    }
}
