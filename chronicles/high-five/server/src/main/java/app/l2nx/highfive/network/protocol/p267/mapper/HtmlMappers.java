/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import static app.l2nx.highfive.network.protocol.ViewMapping.shared;

import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.network.protocol.ViewMapping;
import app.l2nx.highfive.network.protocol.p267.wire.STutorialCloseHtml;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
final class HtmlMappers implements P267Table {
    @Override
    public List<ViewMapping<?>> rows() {
        return List.of(shared(TutorialClosed.class, _ -> STutorialCloseHtml.INSTANCE));
    }
}
