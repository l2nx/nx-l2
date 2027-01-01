/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.data.xml.SecondaryAuthData;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import app.l2nx.highfive.util.PacketLimit;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

class RestoreCharacterHandlerTest {
    private static final int SLOT = 1;

    private final CharacterService characters = mock(CharacterService.class);
    private final RestoreCharacterHandler handler = new RestoreCharacterHandler(characters);
    private final GameClient client = mock(GameClient.class, RETURNS_DEEP_STUBS);
    private final SecondaryPasswordAuth password = mock(SecondaryPasswordAuth.class);

    @Test
    void handle_shouldShowTheListAndRestoreNothing_whenTheLimitRefuses() {
        handler.handle(client, new RestoreCharacter(SLOT));

        verify(characters).showCharacterList(client, 0);
        verify(client, never()).restore(anyInt(), any());
    }

    @Test
    void handle_shouldRestore_rightAfterAnEntry() {
        when(client.getFloodProtectors().admits(PacketLimit.CHARACTER_SELECT)).thenReturn(false);
        when(client.getFloodProtectors().admits(PacketLimit.COSTLY_READ)).thenReturn(true);
        try (MockedStatic<SecondaryAuthData> settings = mockStatic(SecondaryAuthData.class)) {
            settings.when(SecondaryAuthData::getInstance).thenReturn(mock(SecondaryAuthData.class));

            handler.handle(client, new RestoreCharacter(SLOT));
        }

        verify(client).restore(eq(SLOT), any());
    }

    @Test
    void handle_shouldRestoreNothing_whileTheSecondaryPasswordIsMissing() {
        when(client.getFloodProtectors().admits(PacketLimit.COSTLY_READ)).thenReturn(true);
        when(client.getSecondaryAuth()).thenReturn(password);
        try (MockedStatic<SecondaryAuthData> settings = mockStatic(SecondaryAuthData.class)) {
            final SecondaryAuthData enabled = mock(SecondaryAuthData.class);
            when(enabled.isEnabled()).thenReturn(true);
            settings.when(SecondaryAuthData::getInstance).thenReturn(enabled);

            handler.handle(client, new RestoreCharacter(SLOT));
            verify(client, never()).restore(anyInt(), any());
            verify(password).openDialog();

            when(password.isAuthed()).thenReturn(true);
            handler.handle(client, new RestoreCharacter(SLOT));
            verify(client).restore(eq(SLOT), any());
        }
    }
}
