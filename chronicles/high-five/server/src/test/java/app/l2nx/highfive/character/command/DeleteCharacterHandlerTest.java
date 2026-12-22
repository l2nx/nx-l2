/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.l2nx.engine.core.session.outbound.ClientPort;
import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.character.DeleteFailure;
import app.l2nx.highfive.character.view.CharacterDeleteFailed;
import app.l2nx.highfive.character.view.CharacterDeleted;
import app.l2nx.highfive.data.xml.SecondaryAuthData;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.security.SecondaryPasswordAuth;
import app.l2nx.highfive.session.GameContexts;
import app.l2nx.highfive.util.FloodProtectors;
import java.util.function.Consumer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;

class DeleteCharacterHandlerTest {
    private static final int SLOT = 1;
    private static final int FIRST_SLOT = 0;

    private final CharacterService characters = mock(CharacterService.class);
    private final DeleteCharacterHandler handler = new DeleteCharacterHandler(characters);
    private final GameClient client = mock(GameClient.class);
    private final ClientPort port = mock(ClientPort.class);

    DeleteCharacterHandlerTest() {
        when(client.port()).thenReturn(port);
        when(client.getFloodProtectors()).thenReturn(mock(FloodProtectors.class, _ -> true));
    }

    private void answer(byte result) {
        doAnswer(invocation -> {
                    invocation.<Consumer<Byte>>getArgument(1).accept(result);
                    return null;
                })
                .when(client)
                .markToDeleteChar(eq(SLOT), any());
    }

    @Test
    void handle_shouldMarkNothing_whileTheSecondaryPasswordIsMissing() {
        final SecondaryPasswordAuth password = mock(SecondaryPasswordAuth.class);
        when(client.getSecondaryAuth()).thenReturn(password);
        try (MockedStatic<SecondaryAuthData> settings = mockStatic(SecondaryAuthData.class)) {
            final SecondaryAuthData enabled = mock(SecondaryAuthData.class);
            when(enabled.isEnabled()).thenReturn(true);
            settings.when(SecondaryAuthData::getInstance).thenReturn(enabled);

            handler.handle(client, new DeleteCharacter(SLOT));
            verify(client, never()).markToDeleteChar(anyInt(), any());
            verify(password).openDialog();
            verify(port).emit(new CharacterDeleteFailed(DeleteFailure.SECONDARY_PASSWORD_MISSING));

            when(password.isAuthed()).thenReturn(true);
            handler.handle(client, new DeleteCharacter(SLOT));
            verify(client).markToDeleteChar(eq(SLOT), any());
        }
    }

    @Nested
    class Context {
        @Test
        void context_shouldBeTheLobby() {
            assertThat(handler.context()).isSameAs(GameContexts.LOBBY);
        }
    }

    @Nested
    class Handle {
        @Test
        void handle_shouldConfirmAndShowTheListFromTheFirstSlot_whenDeleted() {
            answer((byte) 0);

            handler.handle(client, new DeleteCharacter(SLOT));

            verify(port).emit(CharacterDeleted.INSTANCE);
            verify(characters).showCharacterList(client, FIRST_SLOT);
        }

        @ParameterizedTest(name = "{0} -> {1}")
        @CsvSource({"1, CLAN_MEMBER", "2, CLAN_LEADER", "3, LOADED"})
        void handle_shouldRefuseAndStillShowTheList_whenTheCharacterIsHeld(byte result, DeleteFailure failure) {
            answer(result);

            handler.handle(client, new DeleteCharacter(SLOT));

            verify(port).emit(new CharacterDeleteFailed(failure));
            verify(characters).showCharacterList(client, FIRST_SLOT);
        }

        @Test
        void handle_shouldStillShowTheList_whenTheDeletionThrows() {
            doThrow(new IllegalStateException("clan table down")).when(client).markToDeleteChar(eq(SLOT), any());

            handler.handle(client, new DeleteCharacter(SLOT));

            verify(characters).showCharacterList(client, FIRST_SLOT);
        }
    }
}
