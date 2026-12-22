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

    // TODO: the position, the fading and the effect (#384).
    private static SExShowScreenMessage screenLine(ScreenLineShown event) {
        final int millis = Math.toIntExact(event.duration().toMillis());
        return switch (event.line()) {
            case NpcLine.Text(String text) -> ownText(millis, text);
            case NpcLine.Localized line
            when P557NpcStrings.has(line.string().getId()) ->
                new SExShowScreenMessage(millis, line.string().getId(), line.parameters());
            case NpcLine.Localized line -> ownText(millis, P557NpcStrings.english(line));
        };
    }

    private static SExShowScreenMessage ownText(int millis, String text) {
        return new SExShowScreenMessage(millis, SExShowScreenMessage.NO_STRING, List.of(text));
    }
}
