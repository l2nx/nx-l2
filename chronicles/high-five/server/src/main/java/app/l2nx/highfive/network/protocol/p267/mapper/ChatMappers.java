/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;
import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.matching.view.PartyRoomAnnounced;
import app.l2nx.highfive.matching.view.RoomShown;
import app.l2nx.highfive.message.MessageParam;
import app.l2nx.highfive.message.ServerText;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowScreenMessage;
import app.l2nx.highfive.network.protocol.text.ServerTexts;
import app.l2nx.protocol.game.p267.ChatChannel;
import app.l2nx.protocol.game.p267.serverpackets.SSay2;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class ChatMappers implements P267Table {
    private final ServerTexts texts;
    private final ChatMessageMapper lines = new ChatMessageMapper();

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                perViewer(
                                ServerLineShown.class,
                                (event, viewer) -> lines.map(
                                        event.line(texts.text(event.key(), event.params(), viewer.language()))))
                        .sharedByLanguage()
                        .sizeHint(256),
                perViewer(
                                ScreenTextShown.class,
                                (event, viewer) -> new ExShowScreenMessage(
                                        event.line(texts.text(event.key(), event.params(), viewer.language()))))
                        .sharedByLanguage(),
                shared(ScreenLineShown.class, ExShowScreenMessage::new),
                perViewer(PartyRoomAnnounced.class, this::announcement)
                        .sharedByLanguage()
                        .sizeHint(256));
    }

    /** This client has no window for it: the owner of the room shouts, in the language of the reader. */
    private SSay2 announcement(PartyRoomAnnounced event, GameClient viewer) {
        final RoomShown room = event.room();
        final List<MessageParam> words = List.of(
                new MessageParam.Text(room.title()),
                new MessageParam.Numeric(room.minLevel()),
                new MessageParam.Numeric(room.maxLevel()),
                new MessageParam.Numeric(event.memberCount()),
                new MessageParam.Numeric(room.maxMembers()));
        return SSay2.builder()
                .senderId(event.ownerHandle())
                .channel(ChatChannel.SHOUT)
                .senderName(event.ownerName())
                .messageId(SSay2.NO_MESSAGE)
                .text(texts.text(ServerText.PARTY_ROOM_ANNOUNCED, words, viewer.language()))
                .parameters(List.of())
                .build();
    }
}
