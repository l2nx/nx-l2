/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import io.netty.buffer.ByteBuf;

/** To a server of the Essence type the client sends the name of the clan instead. */
public record CJoinAlliance(int targetId) implements WirePacket {
    public static final int OPCODE = 0x8C;

    public static CJoinAlliance decode(ByteBuf body) {
        return Bodies.parse("CJoinAlliance", body, in -> new CJoinAlliance(in.readIntLE()));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(OPCODE);
        out.writeIntLE(targetId);
    }
}
