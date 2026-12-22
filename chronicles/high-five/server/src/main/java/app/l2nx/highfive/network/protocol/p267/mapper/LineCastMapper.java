/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.fishing.view.LineCast;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExFishingStart;
import org.springframework.stereotype.Component;

@Component
public final class LineCastMapper implements SharedMapper<LineCast> {
    @Override
    public Class<LineCast> eventType() {
        return LineCast.class;
    }

    @Override
    public ExFishingStart map(LineCast event) {
        return new ExFishingStart(event.handle(), event.fishGroup().getClientId(), event.bait(), event.nightLure());
    }
}
