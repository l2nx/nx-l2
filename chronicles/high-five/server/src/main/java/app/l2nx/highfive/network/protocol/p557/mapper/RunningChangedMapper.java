/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.movement.view.RunningChanged;
import app.l2nx.protocol.game.p557.wire.SChangeMoveType;
import org.springframework.stereotype.Component;

@Component
public final class RunningChangedMapper implements OutboundMapper<RunningChanged> {
    @Override
    public Class<RunningChanged> eventType() {
        return RunningChanged.class;
    }

    @Override
    public Object map(RunningChanged event) {
        return new SChangeMoveType(event.handle(), event.running());
    }
}
