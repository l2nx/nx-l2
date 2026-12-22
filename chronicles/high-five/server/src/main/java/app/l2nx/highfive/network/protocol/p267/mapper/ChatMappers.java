/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;

import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowScreenMessage;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class ChatMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                // The packet puts the line into the language of its receiver.
                perViewer(ScreenLineShown.class, ChatMappers::screenLine)
                        .sharedWhen(() -> !MultilingualSupportConfig.MULTILANG_ENABLE));
    }

    private static ExShowScreenMessage screenLine(ScreenLineShown event, GameClient viewer) {
        return new ExShowScreenMessage(
                event.line().string(),
                ExShowScreenMessage.TOP_CENTER,
                Math.toIntExact(event.duration().toMillis()),
                event.line().parameters().toArray(String[]::new));
    }
}
