/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.message.view.RadarChanged;
import app.l2nx.highfive.network.protocol.p267.serverpackets.RadarControl;
import org.springframework.stereotype.Component;

@Component
public final class RadarChangedMapper implements SharedMapper<RadarChanged> {
    private static final int ARROW = 1;
    private static final int FLAG = 2;
    private static final int SHOW = 0;
    private static final int REMOVE = 1;
    private static final int REMOVE_ALL = 2;

    @Override
    public Class<RadarChanged> eventType() {
        return RadarChanged.class;
    }

    @Override
    public RadarControl map(RadarChanged event) {
        return switch (event.change()) {
            case ARROW_SHOWN -> new RadarControl(SHOW, ARROW, event.x(), event.y(), event.z());
            case ARROW_REMOVED -> new RadarControl(REMOVE, ARROW, event.x(), event.y(), event.z());
            case FLAGS_REMOVED -> new RadarControl(REMOVE_ALL, FLAG, event.x(), event.y(), event.z());
        };
    }
}
