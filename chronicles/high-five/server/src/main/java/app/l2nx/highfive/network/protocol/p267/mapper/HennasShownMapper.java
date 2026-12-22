/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.henna.view.HennasShown;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.HennaInfo;
import org.springframework.stereotype.Component;

@Component
public final class HennasShownMapper implements OutboundMapper<HennasShown> {
    @Override
    public Class<HennasShown> eventType() {
        return HennasShown.class;
    }

    @Override
    public HennaInfo map(HennasShown event, GameClient viewer) {
        return new HennaInfo(event);
    }
}
