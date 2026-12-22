/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.message.view.EarthquakeFelt;
import app.l2nx.highfive.network.protocol.p267.serverpackets.Earthquake;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import org.springframework.stereotype.Component;

@Component
public final class EarthquakeFeltMapper implements SharedMapper<EarthquakeFelt> {
    @Override
    public Class<EarthquakeFelt> eventType() {
        return EarthquakeFelt.class;
    }

    @Override
    public ServerPacket map(EarthquakeFelt event) {
        return new Earthquake(
                event.x(),
                event.y(),
                event.z(),
                event.intensity(),
                Math.toIntExact(event.duration().toSeconds()));
    }
}
