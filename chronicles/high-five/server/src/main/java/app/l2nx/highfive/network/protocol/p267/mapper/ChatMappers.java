/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;

import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.chat.view.ScreenTextShown;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowScreenMessage;
import app.l2nx.highfive.network.protocol.text.ServerTexts;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
final class ChatMappers implements P267Table {
    private final ServerTexts texts;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(
                perViewer(
                                ScreenTextShown.class,
                                (event, viewer) -> new ExShowScreenMessage(
                                        event.line(texts.text(event.key(), event.params(), viewer.language()))))
                        .sharedByLanguage(),
                // The packet puts the line into the language of its receiver.
                perViewer(ScreenLineShown.class, (event, viewer) -> new ExShowScreenMessage(event))
                        .sharedWhen(() -> !MultilingualSupportConfig.MULTILANG_ENABLE));
    }
}
