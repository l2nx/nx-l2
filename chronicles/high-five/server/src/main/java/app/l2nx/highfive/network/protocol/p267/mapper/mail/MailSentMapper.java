/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.highfive.network.protocol.p267.mapper.mail;

import app.l2nx.engine.mail.view.MailSent;
import app.l2nx.highfive.network.protocol.p267.mapper.SharedMapper;
import app.l2nx.protocol.game.p267.serverpackets.GameServerPacket;
import app.l2nx.protocol.game.p267.serverpackets.SExReplyWritePost;
import org.springframework.stereotype.Component;

@Component
public final class MailSentMapper implements SharedMapper<MailSent> {
    private static final SExReplyWritePost SENT = new SExReplyWritePost(true);

    @Override
    public Class<MailSent> eventType() {
        return MailSent.class;
    }

    @Override
    public GameServerPacket map(MailSent event) {
        return SENT;
    }
}
