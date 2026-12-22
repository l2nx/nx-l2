/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper;

import app.l2nx.highfive.chat.view.LineSnooped;
import app.l2nx.highfive.network.protocol.p267.P267ChatTypes;
import app.l2nx.highfive.network.protocol.p267.wire.SSnoop;
import app.l2nx.highfive.network.protocol.p267.wire.WirePacket;
import org.springframework.stereotype.Component;

@Component
public final class LineSnoopedMapper implements SharedMapper<LineSnooped> {
    @Override
    public Class<LineSnooped> eventType() {
        return LineSnooped.class;
    }

    @Override
    public WirePacket map(LineSnooped event) {
        return SSnoop.builder()
                .snoopedId(event.snoopedHandle())
                .snoopedName(event.snoopedName())
                .channel(P267ChatTypes.channel(event.line().type()))
                .speaker(ChatMessageMapper.speaker(event.line()))
                .text(event.line().text())
                .build();
    }
}
