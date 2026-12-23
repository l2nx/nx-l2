/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.shortcut.command;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import app.l2nx.highfive.entity.actor.Player;
import app.l2nx.highfive.shortcut.KeyMappings;
import org.junit.jupiter.api.Test;

class SaveKeyMappingHandlerTest {
    private final Player player = mock(Player.class);
    private final KeyMappings keyMappings = mock(KeyMappings.class);

    @Test
    void save_shouldStoreAMappingUpToTheLimit_andRefuseALongerOne() {
        final SaveKeyMappingHandler handler = new SaveKeyMappingHandler(keyMappings);
        final byte[] longest = new byte[KeyMappings.MAX_BYTES];

        handler.handle(player, new SaveKeyMapping("p557", new byte[KeyMappings.MAX_BYTES + 1]));
        handler.handle(player, new SaveKeyMapping("p557", longest));

        verify(keyMappings).store(player, "p557", longest);
        verifyNoMoreInteractions(keyMappings);
    }

    @Test
    void save_shouldStoreTheLargestMappingAStockClientUploads() {
        final byte[] mapping = new byte[8_741];

        new SaveKeyMappingHandler(keyMappings).handle(player, new SaveKeyMapping("p557", mapping));

        verify(keyMappings).store(player, "p557", mapping);
    }
}
