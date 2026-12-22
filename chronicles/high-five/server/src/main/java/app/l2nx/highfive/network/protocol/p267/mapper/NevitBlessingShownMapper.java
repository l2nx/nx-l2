/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExNevitAdventEffect;
import app.l2nx.highfive.vitality.view.NevitBlessingShown;
import org.springframework.stereotype.Component;

@Component
public final class NevitBlessingShownMapper implements OutboundMapper<NevitBlessingShown> {
    @Override
    public Class<NevitBlessingShown> eventType() {
        return NevitBlessingShown.class;
    }

    @Override
    public ExNevitAdventEffect map(NevitBlessingShown event, GameClient viewer) {
        return new ExNevitAdventEffect(event.secondsLeft());
    }
}
