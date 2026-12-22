/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.message.view.CameraMoved;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SpecialCamera;
import org.springframework.stereotype.Component;

@Component
public final class CameraMovedMapper implements SharedMapper<CameraMoved> {
    @Override
    public Class<CameraMoved> eventType() {
        return CameraMoved.class;
    }

    @Override
    public ServerPacket map(CameraMoved event) {
        return new SpecialCamera(
                event.target(),
                event.distance(),
                event.yaw(),
                event.pitch(),
                Math.toIntExact(event.travel().toMillis()),
                Math.toIntExact(event.stay().toMillis()));
    }
}
