/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

public record CDlgAnswer(int messageId, int answer, int requesterId) implements WirePacket {
    public static final int OPCODE = 0xC6;

    public static CDlgAnswer decode(ByteBuf body) {
        return Bodies.parse("CDlgAnswer", body, in -> new CDlgAnswer(in.readIntLE(), in.readIntLE(), in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(messageId);
        out.writeIntLE(answer);
        out.writeIntLE(requesterId);
    }
}
