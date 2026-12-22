/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExVitalityPointInfo;
import app.l2nx.highfive.vitality.view.VitalityShown;
import org.springframework.stereotype.Component;

@Component
public final class VitalityShownMapper implements OutboundMapper<VitalityShown> {
    @Override
    public Class<VitalityShown> eventType() {
        return VitalityShown.class;
    }

    @Override
    public ExVitalityPointInfo map(VitalityShown event, GameClient viewer) {
        return new ExVitalityPointInfo(event.points());
    }
}
