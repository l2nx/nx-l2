/*
 * SPDX-FileCopyrightText: 2026 L2NX contributors
 * SPDX-License-Identifier: Apache-2.0
 */
package app.l2nx.protocol.game.p557.wire;

import app.l2nx.protocol.codec.Bodies;
import app.l2nx.protocol.codec.Wire;
import io.netty.buffer.ByteBuf;

public record CExReorganizePledgeMember(int selected, String name, int pledgeType, String otherName)
        implements WirePacket {
    public static final int EX_OPCODE = 0x2C;

    public static CExReorganizePledgeMember decode(ByteBuf body) {
        return Bodies.parse(
                "CExReorganizePledgeMember",
                body,
                in -> new CExReorganizePledgeMember(
                        in.readIntLE(), Wire.readString(in), in.readIntLE(), Wire.readString(in)));
    }

    @Override
    public void write(ByteBuf out) {
        out.writeByte(0xD0);
        out.writeShortLE(EX_OPCODE);
        out.writeIntLE(selected);
        Wire.writeString(out, name);
        out.writeIntLE(pledgeType);
        Wire.writeString(out, otherName);
    }
}
