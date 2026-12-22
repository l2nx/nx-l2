/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.chat.view.ChatMessage;
import app.l2nx.highfive.network.protocol.p557.P557ChatTypes;
import app.l2nx.protocol.game.p557.wire.SSay2;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
public final class ChatMessageMapper implements OutboundMapper<ChatMessage> {
    private static final String ECHO_PREFIX = "->";

    @Override
    public Class<ChatMessage> eventType() {
        return ChatMessage.class;
    }

    @Override
    public Object map(ChatMessage event) {
        return SSay2.builder()
                .speakerId(event.senderHandle())
                .channel(P557ChatTypes.code(event.type()))
                .speaker(speaker(event))
                .text(event.text())
                .whisper(whisper(event.whisper()))
                .build();
    }

    /** A whisper echoed to its sender shows the addressee after an arrow. */
    static String speaker(ChatMessage message) {
        final String recipient = message.recipientName();
        return (recipient == null) ? StringUtils.trimToNull(message.senderName()) : (ECHO_PREFIX + recipient);
    }

    private static SSay2.Whisper whisper(ChatMessage.Whisper whisper) {
        return (whisper == null)
                ? null
                : SSay2.Whisper.builder()
                        .friend(whisper.friend())
                        .sameClan(whisper.sameClan())
                        .sameAlliance(whisper.sameAlliance())
                        .gameMaster(whisper.gameMaster())
                        .level(whisper.level())
                        .build();
    }

    @Override
    public int sizeHint() {
        return 256;
    }
}
