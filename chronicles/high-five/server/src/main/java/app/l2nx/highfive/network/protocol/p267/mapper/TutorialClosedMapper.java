/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.html.view.TutorialClosed;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.wire.STutorialCloseHtml;
import app.l2nx.highfive.network.protocol.p267.wire.WirePacket;
import org.springframework.stereotype.Component;

@Component
public final class TutorialClosedMapper implements OutboundMapper<TutorialClosed> {
    @Override
    public Class<TutorialClosed> eventType() {
        return TutorialClosed.class;
    }

    @Override
    public WirePacket map(TutorialClosed event, GameClient viewer) {
        return STutorialCloseHtml.INSTANCE;
    }
}
