/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p557.mapper;

import app.l2nx.highfive.chat.view.LineSnooped;
import app.l2nx.highfive.network.protocol.p557.P557ChatTypes;
import app.l2nx.protocol.game.p557.wire.SSnoop;
import org.springframework.stereotype.Component;

@Component
public final class LineSnoopedMapper implements OutboundMapper<LineSnooped> {
    @Override
    public Class<LineSnooped> eventType() {
        return LineSnooped.class;
    }

    @Override
    public Object map(LineSnooped event) {
        return SSnoop.builder()
                .snoopedId(event.snoopedHandle())
                .snoopedName(event.snoopedName())
                .channel(P557ChatTypes.code(event.line().type()))
                .speaker(ChatMessageMapper.speaker(event.line()))
                .text(event.line().text())
                .build();
    }

    @Override
    public int sizeHint() {
        return 256;
    }
}
