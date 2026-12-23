/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CAnswerJoinAlliance(int response) implements WirePacket {
    public static final int OPCODE = 0x8D;

    public static CAnswerJoinAlliance decode(ByteBuf body) {
        return Bodies.parse("CAnswerJoinAlliance", body, in -> new CAnswerJoinAlliance(in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(response);
    }
}
