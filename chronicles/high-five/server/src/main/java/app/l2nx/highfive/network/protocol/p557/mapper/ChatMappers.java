/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.chat.NpcLine;
import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.protocol.game.p557.wire.SExShowScreenMessage;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ChatMappers implements P557Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(ScreenLineShown.class, ChatMappers::screenLine));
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
