/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.movement.view.PositionCorrected;
import app.l2nx.protocol.game.p557.serverpackets.SValidateLocation;
import org.springframework.stereotype.Component;

@Component
public final class PositionCorrectedMapper implements OutboundMapper<PositionCorrected> {
    @Override
    public Class<PositionCorrected> eventType() {
        return PositionCorrected.class;
    }

    @Override
    public Object map(PositionCorrected event) {
        return SValidateLocation.builder()
                .objectId(event.handle())
                .x(event.x())
                .y(event.y())
                .z(event.z())
                .heading(event.heading())
                .build();
    }
}
