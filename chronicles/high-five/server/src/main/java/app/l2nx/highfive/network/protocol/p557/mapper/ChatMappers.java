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
        final NpcLine.Localized line = event.line();
        final int millis = Math.toIntExact(event.duration().toMillis());
        return P557NpcStrings.has(line.string().getId())
                ? new SExShowScreenMessage(millis, line.string().getId(), line.parameters())
                : new SExShowScreenMessage(
                        millis, SExShowScreenMessage.NO_STRING, List.of(P557NpcStrings.english(line)));
    }
}
