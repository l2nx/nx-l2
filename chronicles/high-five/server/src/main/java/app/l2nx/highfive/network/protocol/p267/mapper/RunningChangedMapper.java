/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.movement.view.RunningChanged;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ChangeMoveType;
import org.springframework.stereotype.Component;

@Component
public final class RunningChangedMapper implements SharedMapper<RunningChanged> {
    @Override
    public Class<RunningChanged> eventType() {
        return RunningChanged.class;
    }

    @Override
    public Object map(RunningChanged event) {
        return new ChangeMoveType(event.handle(), event.running());
    }

    @Override
    public int sizeHint() {
        return 13;
    }
}
