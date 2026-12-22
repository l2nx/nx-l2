/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.movement.view.Teleported;
import app.l2nx.protocol.game.p557.serverpackets.STeleportToLocation;
import org.springframework.stereotype.Component;

@Component
public final class TeleportedMapper implements OutboundMapper<Teleported> {
    @Override
    public Class<Teleported> eventType() {
        return Teleported.class;
    }

    @Override
    public Object map(Teleported event) {
        return STeleportToLocation.builder()
                .objectId(event.handle())
                .x(event.x())
                .y(event.y())
                .z(event.z())
                .heading(event.heading())
                .build();
    }
}
