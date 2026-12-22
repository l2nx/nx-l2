/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper.mail;

import app.l2nx.engine.mail.view.MailRefused;
import app.l2nx.highfive.network.GameClient;
import app.l2nx.highfive.network.protocol.mail.MailMessages;
import app.l2nx.highfive.network.protocol.p267.mapper.MessageShownMapper;
import app.l2nx.highfive.network.protocol.p267.mapper.OutboundMapper;
import app.l2nx.protocol.game.p267.serverpackets.GameServerPacket;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public final class MailRefusedMapper implements OutboundMapper<MailRefused> {
    private final MessageShownMapper messages;

    @Override
    public Class<MailRefused> eventType() {
        return MailRefused.class;
    }

    @Override
    public GameServerPacket map(MailRefused event, GameClient viewer) {
        return messages.map(MailMessages.of(event), viewer);
    }
}
