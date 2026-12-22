/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record CExViewPledgeMemberInfo(int unknown, String name) implements WirePacket {
    public static final int EX_OPCODE = 0x16;

    public static CExViewPledgeMemberInfo decode(ByteBuf body) {
        return Bodies.parse(
                "CExViewPledgeMemberInfo",
                body,
                in -> new CExViewPledgeMemberInfo(in.readIntLE(), Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(unknown);
        Wire.writeString(out, name);
    }
}
