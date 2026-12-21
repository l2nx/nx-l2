/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.character.command;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import app.l2nx.highfive.character.CharacterService;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.session.GameContexts;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ListCharactersHandlerTest {
    private final CharacterService characters = mock(CharacterService.class);
    private final ListCharactersHandler handler = new ListCharactersHandler(characters);
    private final GameClient client = mock(GameClient.class);

    @Nested
    class Handle {
        @Test
        void handle_shouldShowTheCharacterListThroughTheService() {
            handler.handle(client, new ListCharacters());

            verify(characters).showCharacterList(client);
        }
    }

    @Nested
    class Context {
        @Test
        void context_shouldBeTheLobby_soASelectedCharacterGetsNoList() {
            assertThat(handler.context()).isSameAs(GameContexts.LOBBY);
        }
    }
}
