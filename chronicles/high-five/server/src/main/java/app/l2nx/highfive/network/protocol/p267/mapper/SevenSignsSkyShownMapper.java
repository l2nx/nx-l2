/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.wire.SSsqInfo;
import app.l2nx.highfive.network.protocol.p267.wire.WirePacket;
import app.l2nx.highfive.sevensigns.view.SevenSignsSkyShown;
import org.springframework.stereotype.Component;

@Component
public final class SevenSignsSkyShownMapper implements OutboundMapper<SevenSignsSkyShown> {
    @Override
    public Class<SevenSignsSkyShown> eventType() {
        return SevenSignsSkyShown.class;
    }

    @Override
    public WirePacket map(SevenSignsSkyShown event, GameClient viewer) {
        return new SSsqInfo(
                switch (event.sky()) {
                    case NORMAL -> 0x100;
                    case DUSK -> 0x101;
                    case DAWN -> 0x102;
                });
    }
}
