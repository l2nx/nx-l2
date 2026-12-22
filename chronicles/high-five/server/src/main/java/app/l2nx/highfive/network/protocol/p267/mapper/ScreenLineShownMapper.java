/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.chat.view.ScreenLineShown;
import app.l2nx.highfive.config.custom.MultilingualSupportConfig;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ExShowScreenMessage;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import org.springframework.stereotype.Component;

@Component
public final class ScreenLineShownMapper implements OutboundMapper<ScreenLineShown> {
    @Override
    public Class<ScreenLineShown> eventType() {
        return ScreenLineShown.class;
    }

    @Override
    public boolean sharesFrames() {
        return !MultilingualSupportConfig.MULTILANG_ENABLE;
    }

    @Override
    public ServerPacket map(ScreenLineShown event, GameClient viewer) {
        return new ExShowScreenMessage(
                event.line().string(),
                ExShowScreenMessage.TOP_CENTER,
                Math.toIntExact(event.duration().toMillis()),
                event.line().parameters().toArray(String[]::new));
    }
}
