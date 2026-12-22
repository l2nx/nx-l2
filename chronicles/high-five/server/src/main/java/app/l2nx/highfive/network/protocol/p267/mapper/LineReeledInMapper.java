/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.fishing.view.LineReeledIn;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExFishingEnd;
import org.springframework.stereotype.Component;

@Component
public final class LineReeledInMapper implements SharedMapper<LineReeledIn> {
    @Override
    public Class<LineReeledIn> eventType() {
        return LineReeledIn.class;
    }

    @Override
    public ExFishingEnd map(LineReeledIn event) {
        return new ExFishingEnd(event.handle(), event.caught());
    }
}
