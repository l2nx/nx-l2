/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.l2nx.highfive.chat.ChatType;
import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.text.ServerTexts;
import org.junit.jupiter.api.Test;

class ChatMappersTest {
    @Test
    void serverLine_shouldBeALineOfTheChannel_inTheLanguageOfTheReader() {
        final ServerTexts texts = mock(ServerTexts.class);
        final ServerLineShown event = ServerLineShown.saying(ChatType.WHISPER, "B", ServerText.NEXT_RESTART_AT)
                .text("6:00")
                .build();
        when(texts.text(event.key(), event.params(), "ru")).thenReturn("Restart at 6:00");
        final GameClient reader = mock(GameClient.class);
        when(reader.language()).thenReturn("ru");
        final ViewMapping<?> row = new ChatMappers(texts)
                .rows().stream()
                        .filter(mapping -> mapping.event() == ServerLineShown.class)
                        .findFirst()
                        .orElseThrow();

        assertThat(row.map(event, reader))
                .isEqualTo(new ChatMessageMapper().map(ChatMessage.ofServer(ChatType.WHISPER, "B", "Restart at 6:00")));
        assertThat(row.variant(event, reader)).isEqualTo("ru");
    }
}
