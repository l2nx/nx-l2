/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.perViewer;

import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.question.view.QuestionAsked;
import app.l2nx.protocol.game.p557.wire.SConfirmDlg;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
final class QuestionMappers implements P557Table {
    private final MessageShownMapper messages;

    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(perViewer(
                QuestionAsked.class,
                (event, viewer) ->
                        new SConfirmDlg(messages.map(event.text(), viewer), millis(event.time()), event.number())));
    }

    private static int millis(Duration time) {
        return time == null ? 0 : (int) time.toMillis();
    }
}
