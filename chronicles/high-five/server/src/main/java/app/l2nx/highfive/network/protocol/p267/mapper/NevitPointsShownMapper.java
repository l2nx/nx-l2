/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExNevitAdventPointInfoPacket;
import app.l2nx.highfive.vitality.view.NevitPointsShown;
import org.springframework.stereotype.Component;

@Component
public final class NevitPointsShownMapper implements OutboundMapper<NevitPointsShown> {
    @Override
    public Class<NevitPointsShown> eventType() {
        return NevitPointsShown.class;
    }

    @Override
    public ExNevitAdventPointInfoPacket map(NevitPointsShown event, GameClient viewer) {
        return new ExNevitAdventPointInfoPacket(event.points());
    }
}
