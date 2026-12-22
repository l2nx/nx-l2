/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** Answers the question for an exchange. */
public record CTradeStart(boolean accepted) implements WirePacket {
    public static final int OPCODE = 0x55;

    public static CTradeStart decode(ByteBuf body) {
        return Bodies.parse("CTradeStart", body, in -> new CTradeStart(in.readIntLE() == 1));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(accepted ? 1 : 0);
    }
}
