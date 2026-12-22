/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExNevitAdventTimeChange;
import app.l2nx.highfive.vitality.view.NevitHuntShown;
import org.springframework.stereotype.Component;

@Component
public final class NevitHuntShownMapper implements OutboundMapper<NevitHuntShown> {
    @Override
    public Class<NevitHuntShown> eventType() {
        return NevitHuntShown.class;
    }

    @Override
    public ExNevitAdventTimeChange map(NevitHuntShown event, GameClient viewer) {
        return new ExNevitAdventTimeChange(event.secondsUsed(), event.paused());
    }
}
