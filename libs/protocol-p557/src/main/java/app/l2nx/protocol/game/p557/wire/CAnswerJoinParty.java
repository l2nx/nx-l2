/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** @param response 1 to accept, 0 to decline, -1 when the client is set to refuse all invitations */
public record CAnswerJoinParty(int response) implements WirePacket {
    public static final int OPCODE = 0x43;

    public static CAnswerJoinParty decode(ByteBuf body) {
        return Bodies.parse("CAnswerJoinParty", body, in -> new CAnswerJoinParty(in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(response);
    }
}
