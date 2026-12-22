/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.movement.view.MovementStopped;
import app.l2nx.protocol.game.p557.serverpackets.SStopMove;
import org.springframework.stereotype.Component;

@Component
public final class MovementStoppedMapper implements OutboundMapper<MovementStopped> {
    @Override
    public Class<MovementStopped> eventType() {
        return MovementStopped.class;
    }

    @Override
    public Object map(MovementStopped event) {
        return SStopMove.builder()
                .objectId(event.handle())
                .x(event.place().x())
                .y(event.place().y())
                .z(event.place().z())
                .heading(event.place().heading())
                .build();
    }
}
