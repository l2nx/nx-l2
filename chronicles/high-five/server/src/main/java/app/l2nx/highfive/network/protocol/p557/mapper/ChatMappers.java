/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;
import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.chat.view.ServerLineShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.text.ServerTexts;
import app.l2nx.protocol.game.p557.wire.SExShowScreenMessage;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class ChatMappers implements P557Table {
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
                shared(ScreenLineShown.class, ChatMappers::screenLine),
                perViewer(
                                ScreenTextShown.class,
                                (event, viewer) -> screenLine(
                                        event.line(texts.text(event.key(), event.params(), viewer.language()))))
                        .sharedByLanguage());
    }

    private static SExShowScreenMessage screenLine(ScreenLineShown event) {
        final SExShowScreenMessage.SExShowScreenMessageBuilder packet = SExShowScreenMessage.builder()
                .position(event.position().ordinal() + 1)
                .effect(event.effect())
                .millis(Math.toIntExact(event.duration().toMillis()))
                .fade(event.fade());
        return switch (event.line()) {
            case NpcLine.Text(String text) -> ownText(packet, text);
            case NpcLine.Localized line
            when P557NpcStrings.has(line.string().getId()) ->
                packet.stringId(line.string().getId()).texts(line.parameters()).build();
            case NpcLine.Localized line -> ownText(packet, P557NpcStrings.english(line));
        };
    }

    private static SExShowScreenMessage ownText(SExShowScreenMessage.SExShowScreenMessageBuilder packet, String text) {
        return packet.stringId(SExShowScreenMessage.NO_STRING)
                .texts(List.of(text))
                .build();
    }
}
