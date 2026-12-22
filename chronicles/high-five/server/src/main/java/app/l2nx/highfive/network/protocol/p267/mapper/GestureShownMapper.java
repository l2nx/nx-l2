/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.message.view.GestureShown;
import app.l2nx.highfive.network.protocol.p267.serverpackets.ServerPacket;
import app.l2nx.highfive.network.protocol.p267.serverpackets.SocialAction;
import org.springframework.stereotype.Component;

@Component
public final class GestureShownMapper implements SharedMapper<GestureShown> {
    @Override
    public Class<GestureShown> eventType() {
        return GestureShown.class;
    }

    @Override
    public ServerPacket map(GestureShown event) {
        return new SocialAction(event.handle(), event.gesture());
    }
}
